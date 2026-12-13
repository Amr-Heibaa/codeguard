package com.codeguard.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ToolchainSmokeTest {

    @Test
    void runsOnJava21() {
        assertEquals(-1, Runtime.version().feature(), "D-001 requires Java 21");
    }
}
