package com.codeguard.core.contract;

import java.util.Objects;

/** Explicit disclosure of what was not analyzed; never a correctness claim. */
public record Limitation(String code, String message) {
    public Limitation {
        Objects.requireNonNull(code, "code");
        Objects.requireNonNull(message, "message");
    }
}
