# Rule catalog — baseline coverage / IDs proposed for CG-14 freeze

The assignment has 22 checklist entries; unused variables appears twice and maps to one distinct rule. IDs below are working identifiers to freeze in CG-14; they are not a claim of implementation. Each rule must expose category, description, supported detection pattern, severity/confidence policy, suggestion, prerequisites, limitations and test IDs. Compiler diagnostic codes and dedup ownership are to be validated in CG-14/16 and relevant rule tasks. The source-of-truth numeric thresholds are D-047.

| Proposed ID | FR | Official checklist topic (paraphrased) | Mechanism | Supported scope |
| --- | --- | --- | --- | --- |
| SYN-01 | FR-009 | Missing semicolons or required brackets | Compiler | Missing required separator or brace; no speculative repair. |
| SYN-02 | FR-010 | Unclosed parentheses, brackets or quotes | Compiler | Unclosed delimiters/literals where diagnostics establish it. |
| SYN-03 | FR-011 | Invalid variable or function declarations | Compiler | Supported invalid declaration diagnostics. |
| VAR-01 | FR-012 | Unused variables; variable declared but never used | AST + solver | Local declarations by symbol identity, no external use claim. |
| VAR-02 | FR-013 | Undefined variables | Compiler | Confirmed unresolved variable; missing dependency can be limitation. |
| VAR-03 | FR-014 | Uninitialized variables where detectable | Compiler | Definite assignment diagnostics. |
| VAR-04 | FR-015 | Incorrect variable types | Compiler | Incompatible type diagnostics. |
| VAR-05 | FR-016 | Unsafe type conversions | Compiler + AST | Supported unchecked/narrowing patterns, distinguish safe conversions. |
| LOG-01 | FR-017 | Incorrect conditional expressions | Compiler + AST | Invalid boolean/limited suspicious patterns. |
| LOG-02 | FR-018 | Dead code | Compiler + AST | Unreachable diagnostics and bounded static cases. |
| LOG-03 | FR-019 | Empty conditional branches | AST | Empty or comment-only if/else supported branches. |
| LOG-04 | FR-020 | Detectable infinite loops | AST | Conservative static patterns; potential when uncertain. |
| LOG-05 | FR-021 | Missing return statements | Compiler | Non-void missing-return diagnostics. |
| LOG-06 | FR-022 | Incorrect loop conditions | AST | Supported update/bound mismatch; no arbitrary termination proof. |
| LOG-07 | FR-023 | Possible division by zero | AST + constant analysis | Integral zero divisor, distinguish float semantics. |
| QUAL-01 | FR-024 | Duplicate code blocks | Token analysis | At least 30 identical consecutive non-overlapping tokens. |
| QUAL-02 | FR-025 | Missing or insufficient comments/documentation | AST | Presence of Javadoc for public classes and methods; does not assess adequacy. |
| QUAL-03 | FR-026 | Poor naming conventions | AST | PascalCase classes; camelCase variables/methods; suitable UPPER_SNAKE_CASE constants. |
| QUAL-04 | FR-027 | Excessive nested conditions | AST | More than 3 nested control structures; deterministic semantics. |
| QUAL-05 | FR-028 | Functions that are too long | AST | More than 50 countable method-body lines. |
| QUAL-06 | FR-029 | Too many function parameters | AST | More than 5 formal parameters. |

## Measurement conventions (D-059; exact edge semantics to freeze and test)

- Method length: >50 countable body lines; exclude blank/comment-only/brace-only lines. Boundary 50/51.
- Parameter count: >5 formal parameters; boundary 5/6.
- Nesting: >3 levels; first control construct is depth 1. Boundary 3/4. Freeze else-if, switch, lambda and nested-class handling with fixtures.
- Duplicate code: >=30 identical consecutive non-overlapping lexical tokens, ignoring whitespace/comments; boundary 29/30; exact verification after candidate hashing; bounded algorithm, no semantic clone claims.
- Documentation checks presence of required Javadoc only. Naming exceptions and unsupported constructs must be documented and reviewed.

No rule executes or evaluates arbitrary submitted code. Static analysis cannot prove every runtime behavior; no guessing of unresolved types, synthetic source locations, or fabricated findings.
