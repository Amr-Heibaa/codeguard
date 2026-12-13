package com.codeguard.core.contract;

import javax.tools.Diagnostic;

/** A javac diagnostic captured once per request; {@code code} is javac's key, e.g. compiler.err.expected. */
public record CompilerDiagnostic(String code, Diagnostic.Kind kind, String message, SourceLocation location) {}
