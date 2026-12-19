# Rule catalog — v1 (FROZEN, CG-14)

The assignment has 22 checklist entries; unused variables appears twice and maps to one distinct rule. IDs below are frozen in contract v1 (`RuleCatalog.V1`, [rules fixture](fixtures/rules.example.json)); they are not a claim of implementation. Default severity/confidence are typical values; each finding sets its own (see [API contract](API_CONTRACT.md)). Each rule must expose category, description, supported detection pattern, severity/confidence policy, suggestion, prerequisites, limitations and test IDs. Diagnostics ownership is defined in the [API contract](API_CONTRACT.md#diagnostics-ownership-and-dedup); the exact javac code table is tested in CG-16. The source-of-truth numeric thresholds are D-047.

| ID | FR | Official checklist topic (paraphrased) | Mechanism | Supported scope | Default severity | Default confidence | Checklist entries |
| --- | --- | --- | --- | --- | --- | --- | --- |
| SYN-01 | FR-009 | Missing semicolons or required brackets | Compiler | Missing required separator or brace; no speculative repair. | CRITICAL | DEFINITE | 1 |
| SYN-02 | FR-010 | Unclosed parentheses, brackets or quotes | Compiler | Unclosed delimiters/literals where diagnostics establish it. | CRITICAL | DEFINITE | 1 |
| SYN-03 | FR-011 | Invalid variable or function declarations | Compiler | Supported invalid declaration diagnostics. | CRITICAL | DEFINITE | 1 |
| VAR-01 | FR-012 | Unused variables; variable declared but never used | AST + solver | Local declarations by symbol identity, no external use claim. | LOW | DEFINITE | 2 |
| VAR-02 | FR-013 | Undefined variables | Compiler | Confirmed unresolved variable; missing dependency can be limitation. | CRITICAL | DEFINITE | 1 |
| VAR-03 | FR-014 | Uninitialized variables where detectable | Compiler | Definite assignment diagnostics. | CRITICAL | DEFINITE | 1 |
| VAR-04 | FR-015 | Incorrect variable types | Compiler | Incompatible type diagnostics. | CRITICAL | DEFINITE | 1 |
| VAR-05 | FR-016 | Unsafe type conversions | Compiler + AST | Supported unchecked/narrowing patterns, distinguish safe conversions. | MEDIUM | POTENTIAL | 1 |
| LOG-01 | FR-017 | Incorrect conditional expressions | Compiler + AST | Invalid boolean/limited suspicious patterns. | HIGH | POTENTIAL | 1 |
| LOG-02 | FR-018 | Dead code | Compiler + AST | Unreachable diagnostics and bounded static cases. | MEDIUM | DEFINITE | 1 |
| LOG-03 | FR-019 | Empty conditional branches | AST | Empty or comment-only if/else supported branches. | MEDIUM | DEFINITE | 1 |
| LOG-04 | FR-020 | Detectable infinite loops | AST | Conservative static patterns; potential when uncertain. | HIGH | POTENTIAL | 1 |
| LOG-05 | FR-021 | Missing return statements | Compiler | Non-void missing-return diagnostics. | CRITICAL | DEFINITE | 1 |
| LOG-06 | FR-022 | Incorrect loop conditions | AST | Supported update/bound mismatch; no arbitrary termination proof. | HIGH | POTENTIAL | 1 |
| LOG-07 | FR-023 | Possible division by zero | AST + constant analysis | Integral zero divisor, distinguish float semantics. | HIGH | DEFINITE | 1 |
| QUAL-01 | FR-024 | Duplicate code blocks | Token analysis | At least 30 identical consecutive non-overlapping tokens. | MEDIUM | DEFINITE | 1 |
| QUAL-02 | FR-025 | Missing or insufficient comments/documentation | AST | Presence of Javadoc for public classes and methods; does not assess adequacy. | LOW | DEFINITE | 1 |
| QUAL-03 | FR-026 | Poor naming conventions | AST | PascalCase classes; camelCase variables/methods; suitable UPPER_SNAKE_CASE constants. | LOW | DEFINITE | 1 |
| QUAL-04 | FR-027 | Excessive nested conditions | AST | More than 3 nested control structures; deterministic semantics. | MEDIUM | DEFINITE | 1 |
| QUAL-05 | FR-028 | Functions that are too long | AST | More than 50 countable method-body lines. | MEDIUM | DEFINITE | 1 |
| QUAL-06 | FR-029 | Too many function parameters | AST | More than 5 formal parameters. | MEDIUM | DEFINITE | 1 |

## Measurement conventions (D-059; exact edge semantics to freeze and test)

- Method length: >50 countable body lines; exclude blank/comment-only/brace-only lines. Boundary 50/51.
  - Applies to every method and constructor with a body, including compact record constructors. Initializer blocks are not methods. `location` is the name.
  - A line counts once if it holds at least one body token other than a comment, `{` or `}`. So `} else {`, `});` and a lone `;` count; `}`, `{ }` and `} // end` do not. A text block counts every line it spans except blank ones; its content is never treated as comments or braces.
  - The signature, annotations and the body's own braces are not counted; code sharing a line with those braces is.
  - Lambda lines belong to the enclosing method. Declarations inside the body (local types, members of anonymous classes) are excluded and their methods are measured on their own; the `new T() {` and `};` lines stay with the enclosing method.
- Parameter count: >5 formal parameters; boundary 5/6.
  - Applies to methods and constructors, with or without a body, overrides included. A varargs parameter counts once. Receiver parameters (`A this`), type parameters, lambda parameters and record components do not count. `location` is the name.
- Nesting: >3 levels; first control construct is depth 1. Boundary 3/4.
  - Control structures are `if`, `for`, enhanced `for`, `while`, `do` and `switch` (statement or expression). `try`, `catch`, `finally`, `synchronized`, labels, plain blocks and `?:` add no level, but structures inside them keep counting.
  - `else if` stays on the level of its chain; an `if` inside an `else { }` block is one level deeper. A `switch` is one level and its cases add none.
  - A lambda adds no level and does not reset the count. A declaration (method, initializer, field, local type, member of an anonymous class) starts again at 0. Everything is checked, including constructors, initializers and field lambdas.
  - One finding per structure at level 4; deeper ones inside it are not reported again, siblings are. `location` is the keyword.
- Duplicate code: >=30 identical consecutive non-overlapping lexical tokens, ignoring whitespace/comments; boundary 29/30; exact verification after candidate hashing; bounded algorithm, no semantic clone claims.
  - Tokens are those of the shared JavaParser stream. Any identical run counts, including array data; a block may begin or end in the middle of a statement or method.
  - One left-to-right pass: each 30-token window is looked up among earlier windows (content hash, then token-by-token equality), extended to the longest match that does not overlap its original, and the scan resumes after the reported copy. Equal lengths prefer the earliest original. Findings therefore never overlap, and a duplicate that only partly overlaps a reported block is reported only if 30 tokens of it remain.
  - Each later copy is one finding. `location` is the later copy; the description gives both ranges as `line:column-line:column` with an exclusive end, because contract v1 has one location per defect.
  - Bound: every earlier copy of a window is considered, so a maximal block is never split by a cap. A candidate that cannot beat the current best is skipped without a full comparison, and the input limits (128 KiB, 5,000 lines) bound the rest; The slowest input found, thousands of near-miss copies of one long run, took about 1 s in the rule; `DuplicateCodeRuleTest` fails above 5 s.
  - Renamed identifiers, changed literals, reordered or semantically equivalent code are out of scope.
- Incorrect conditional expression (LOG-01): javac `incomparable.types` (POTENTIAL, catalog default) plus four bounded AST patterns; an AST finding that contains a javac error is left to the compiler rules. `location` is the expression.
  - Assignment as condition: the condition of an `if`, `while`, `do`, `for` or `?:` is a plain `=` assignment, as in `if (flag = true)`. POTENTIAL. With a non-boolean value javac reports `prob.found.req` (VAR-04) instead.
  - Literal condition: an `if (true)` without `else`, or a `?:` with a `true`/`false` literal. DEFINITE. An `if` with a branch that can never run is LOG-02.
  - Operand compared with itself: both sides of `==`, `!=`, `<`, `<=`, `>`, `>=`, `&&`, `||` or `^` are the same names, literals or `this` fields. DEFINITE. Skipped for `double`, `float`, their boxes and unresolved types (`d != d` is the NaN test), and when an operand calls a method or has side effects.
  - String identity: `==` or `!=` with a string literal on one side and neither side `null`. POTENTIAL, since interned strings can make it work by accident.
  - Not analysed: other constant expressions (`1 > 2`), `operator.cant.be.applied*` (unmapped, also arithmetic), redundant or always-true compound conditions.
- Dead code (LOG-02): javac `unreachable.stmt` (code after `return`, `throw`, `break`, `continue`, an endless loop, or in `while (false)`), plus the branch of an `if` whose condition is the literal `true` or `false` that can never run (javac accepts it on purpose). DEFINITE. `location` is the statement or the branch; a branch without code is not reported (LOG-03 covers empty branches), and javac findings inside a reported branch are part of it.
  - LOG-01 and LOG-02 own javac codes, so the engine skips them when the compiler cannot run its checks (LOG-02 also when the flow pass did not run). Without an AST (for example a local enum, which JavaParser 3.28.2 cannot parse) only their javac findings are reported.
  - Not analysed: code after `System.exit`, branches decided by other constants or by values known from earlier statements, unused private methods.
- Empty branch (LOG-03): an `if` or `else` branch holding nothing but comments, `;` and blocks that are empty themselves. `location` is the branch (the block or the `;`).
  - `else if` is not an `else` branch; its own branches are checked. With nested `if`s only the empty branch itself is reported, not the branches around it. A branch holding any other statement, including an empty loop or a local class, is not empty.
  - Intentional no-op: a comment such as `// intentionally empty` does not suppress the finding, because the rule does not interpret comment text and v1 has no suppression mechanism.
  - Out of scope: empty loops, `switch` cases, `try`/`catch`/`finally`, lambdas, methods and `?:`.
- Infinite loop (LOG-04): `while`, `do` and basic `for` loops in two patterns. `location` is the loop keyword. The enhanced `for` is not analysed.
  - Always true: no condition (`for (;;)`) or the literal `true`, possibly in parentheses, and nothing in the loop leaves it. DEFINITE when the loop calls no method or constructor, otherwise POTENTIAL, because a called method may throw by design.
  - Condition never changes: the condition holds only local variables, parameters, literals and operators without side effects, the loop writes none of those variables (assignment, `++`, `--`, including the `for` update), and nothing leaves it. Always POTENTIAL: whether the loop is entered depends on runtime values. Fields (another thread or method may change them), method calls, array elements and other expressions in the condition are not analysed.
  - Leaving the loop: `return`, `throw`, a `break` that targets the loop or an enclosing statement, a labelled `continue` of an enclosing loop, a `yield` to an enclosing `switch` expression, and `System.exit`. A `break` of an inner loop or `switch`, and statements in lambdas or local and anonymous classes, do not count. A `throw` counts even if it is caught inside the loop (conservative).
  - Other constant conditions (`1 < 2`, `false`) are not reported; javac reports code they make unreachable (LOG-02).
- Incorrect loop condition (LOG-06): a counter that moves away from its bound. The condition compares a local variable or parameter with `<`, `<=`, `>` or `>=`; the loop writes it exactly once, in the `for` update or as a top-level statement of the body, by `++`, `--`, `+= c`, `-= c`, `= v + c`, `= c + v` or `= v - c` with a nonzero numeric literal `c`; and the step goes the wrong way. `location` is the comparison; always POTENTIAL.
  - Not analysed: `==` and `!=` (a step that skips the bound), multiplication and other steps, steps by a variable, counters written more than once or inside a nested statement, and bounds that are locals the loop also changes. Fields and method calls in the bound are accepted as they are.
  - No termination proof: the rule never claims an arbitrary loop terminates; a loop it does not report may still be infinite.
- Missing return (LOG-05): javac `missing.ret.stmt` only (CRITICAL, DEFINITE). `location` is javac's, the method body. Skipped by the engine when the flow pass did not run (`FLOW_ANALYSIS_SKIPPED`). javac's flow rules decide: `if (true) return 1;` alone is still missing a return, an endless loop or a `throw` is not.
- Division by zero (LOG-07): `/`, `%`, `/=` or `%=` with an integral result type (`int`, `long`, `short`, `byte`, `char` and their boxes) and a divisor that is always zero. DEFINITE; `location` is the division.
  - Zero divisors: integer, long and char literals (`0`, `0L`, `0x0`, `'\0'`), with `+`/`-` signs and parentheses; `+`, `-` and `*` of such constants, folded in 64-bit arithmetic (overflow = unknown); a simple name of a `final` field or interface constant, or of a local that is `final` or never written after its initializer, whose initializer is one of these (followed up to 16 names, cycles stopped).
  - Not reported: `double`/`float` division (Infinity or NaN, no exception), unresolved types, qualified names (`A.ZERO`), non-final fields, method results, values that depend on runtime input (`n - n`), and possible zeros that are not certain. Submitted code is never run.
- Documentation checks presence of required Javadoc only. Naming exceptions and unsupported constructs must be documented and reviewed.
- QUAL-02 checks attached Javadoc on public class declarations and public methods, including Java-implied public modifiers. Empty Javadoc satisfies presence; ordinary comments do not. It does not assess content quality. Interfaces, annotations, enums and records are outside the public-class check; their public method declarations are still checked.
- QUAL-03 uses ASCII identifier shapes: `[A-Z][A-Za-z0-9]*` for classes, `[a-z][A-Za-z0-9]*` for methods and local variables, and `[A-Z][A-Z0-9]*(?:_[A-Z0-9]+)*` for constants. A constant is a `static final` field, including Java-implied modifiers. Constructors are not methods; `@Override` methods are exempt because an external declaration constrains their names. Type names other than class declarations, enum constants, non-constant fields, parameters, record components and pattern variables are unsupported rather than guessed; explicit method and local-variable declarations remain checked wherever they occur.
- QUAL-04/05/06 read only the shared AST and are skipped when the source cannot be parsed. JavaParser 3.28.2 does not parse local enums (valid since Java 16), so for such a file every AST-based rule is `SKIPPED` and the result is `PARTIAL` with `AST_UNAVAILABLE`, never `COMPLETE`.

No rule executes or evaluates arbitrary submitted code. Static analysis cannot prove every runtime behavior; no guessing of unresolved types, synthetic source locations, or fabricated findings.
