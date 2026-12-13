package com.codeguard.core.contract;

/** Worker -> API over stdout: exactly one UTF-8 JSON object, then exit code 0. */
public record WorkerResponse(int protocolVersion, AnalysisResult result) {}
