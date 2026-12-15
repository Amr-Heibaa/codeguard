package com.codeguard.api;

import com.codeguard.core.contract.WorkerRequest;
import com.codeguard.worker.WorkerLauncher.Kind;
import com.codeguard.worker.WorkerLauncher.Outcome;
import java.util.Optional;
import java.util.concurrent.Semaphore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Allows one analysis at a time (D-046) and fails closed: the permit comes back only once the worker process is known
 * to be dead, so two workers never run together. Logs outcome kinds only, never source, stderr or detail.
 */
@Component
class WorkerManager {
    private static final Logger LOG = LoggerFactory.getLogger(WorkerManager.class);

    private final Semaphore permit = new Semaphore(1);
    private final Worker worker;

    WorkerManager(Worker worker) {
        this.worker = worker;
    }

    /** Empty when another worker is running or may still be alive. */
    Optional<Outcome> tryRun(WorkerRequest request) {
        if (!permit.tryAcquire()) return Optional.empty();
        // No finally: if run() throws, termination is unknown and the permit stays held until a restart.
        Outcome outcome = worker.run(request);
        if (outcome.kind() != Kind.OK) {
            LOG.warn("Analysis {}: worker outcome {}, exit code {}", request.analysisId(), outcome.kind(), outcome.exitCode());
        }
        if (outcome.workerTerminated()) {
            permit.release();
        } else {
            LOG.error("Analysis {}: worker termination unconfirmed; refusing new analyses until it exits", request.analysisId());
            outcome.survivor().onExit().thenRun(permit::release);
            outcome.survivor().destroyForcibly();
        }
        return Optional.of(outcome);
    }
}
