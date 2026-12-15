package com.codeguard.api;

import com.codeguard.core.contract.WorkerRequest;
import com.codeguard.worker.WorkerLauncher;

/** One analysis in one worker JVM; production implementation is {@link WorkerLauncher#run}. */
interface Worker {
    WorkerLauncher.Outcome run(WorkerRequest request);
}
