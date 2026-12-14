package com.codeguard.worker;

import com.codeguard.core.ast.AstParser;
import com.codeguard.core.ast.ParsedSource;
import com.codeguard.core.contract.AnalysisRequest;
import com.codeguard.core.contract.AnalysisResult;
import com.codeguard.core.contract.AnalysisStatus;
import com.codeguard.core.contract.Limitation;
import com.codeguard.core.contract.RequestValidator;
import com.codeguard.core.contract.RuleCatalog;
import com.codeguard.core.contract.RuleExecutionStatus;
import com.codeguard.core.contract.RuleStatus;
import com.codeguard.core.contract.Summary;
import com.codeguard.core.contract.WorkerRequest;
import com.codeguard.core.contract.WorkerResponse;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.io.InputStream;
import java.io.OutputStream;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Worker JVM entry point (API_CONTRACT.md "Worker IPC"): one WorkerRequest on stdin, one WorkerResponse on stdout, exit 0.
 * Only parses the source as text (D-018): nothing is compiled to bytecode, loaded or executed, and nothing is written to disk.
 */
public final class WorkerMain {
    public static final int EXIT_BAD_REQUEST = 2;
    public static final int EXIT_INTERNAL_ERROR = 1;
    /** 128 KiB of source can grow up to 6x when JSON-escaped (\\uXXXX), plus the envelope. */
    static final int MAX_STDIN_BYTES = 6 * RequestValidator.MAX_SOURCE_BYTES + 4096;

    static final ObjectMapper JSON = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
            .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .enable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)
            .enable(DeserializationFeature.FAIL_ON_MISSING_CREATOR_PROPERTIES);

    private WorkerMain() {}

    public static void main(String[] args) {
        OutputStream stdout = System.out;
        // Nothing else may write to stdout: it carries exactly one JSON object.
        System.setOut(System.err);
        WorkerRequest request;
        try {
            byte[] input = readBounded(System.in, MAX_STDIN_BYTES);
            request = input == null ? null : JSON.readValue(input, WorkerRequest.class);
        } catch (Exception e) {
            request = null;
        }
        if (request == null || request.protocolVersion() != WorkerRequest.PROTOCOL_VERSION || request.analysisId() == null
                || RequestValidator.validate(new AnalysisRequest(request.fileName(), request.sourceCode())).isPresent()) {
            System.err.println("codeguard-worker: rejected request (malformed, wrong protocol version or over limits)");
            System.exit(EXIT_BAD_REQUEST);
            return;
        }
        try {
            JSON.writeValue(stdout, new WorkerResponse(WorkerRequest.PROTOCOL_VERSION, analyze(request)));
            stdout.flush();
        } catch (Exception e) {
            // Class name only: exception messages may quote source.
            System.err.println("codeguard-worker: analysis failed: " + e.getClass().getName());
            System.exit(EXIT_INTERNAL_ERROR);
        }
    }

    /** Returns null when the stream exceeds {@code max} bytes. */
    static byte[] readBounded(InputStream in, int max) throws java.io.IOException {
        byte[] bytes = in.readNBytes(max + 1);
        return bytes.length > max ? null : bytes;
    }

    // shortcut: parse slice only; the rule engine and aggregation replace this in CG-18.
    static AnalysisResult analyze(WorkerRequest request) {
        long start = System.nanoTime();
        ParsedSource parsed = AstParser.parse(request.sourceCode());
        List<Limitation> limitations = new ArrayList<>(parsed.limitations());
        limitations.add(new Limitation("ANALYSIS_FAILURE",
                "Rules are not run by the worker prototype yet; only parsing and JDK symbol resolution were performed."));
        List<RuleStatus> statuses = RuleCatalog.V1.stream()
                .map(r -> new RuleStatus(r.id(), RuleExecutionStatus.SKIPPED, "Not run by the worker prototype."))
                .toList();
        return new AnalysisResult(request.analysisId(), request.fileName(), AnalysisStatus.from(statuses), Instant.now(),
                (System.nanoTime() - start) / 1_000_000, Summary.of(List.of()), List.of(), limitations, statuses);
    }
}
