# CodeGuard — specification

**Baseline:** approved planning decisions D-001–D-060 and operational amendments; no implementation claim. Source: SWE314 Software Quality Assurance & Evolution (Fall 2026–2027), Presentation & Project brief, pp. 1–2; see [assignment summary](requirements/ASSIGNMENT.md). The brief governs university deliverables; approved decisions govern engineering. This is a Java-only local static-analysis web application for students/developers. It accepts one source file, detects supported syntax, variable, logic and maintainability defects, and returns a detailed report with severity, source location, and rule-based suggestions. No AI is used by the application itself.

## Scope

In: Java source upload/paste/edit/sample; Monaco; one-file standard-JDK analysis; four defect categories; severity and confidence; partial results; navigation/filtering/dashboard; HTML/JSON exports; automated tests; local deployment.

Out: accounts/login, persistent database, external AI/LLM or chatbot, automatic fixes, execution of submitted code, whole Maven/Gradle projects or multi-file dependency resolution, dependency downloads for submitted code, other source languages, cloud deployment, real-time collaboration. Build-time project dependencies are allowed; submitted-code dependencies are not downloaded.

## User workflow

Open workspace → load/write Java → run analysis → inspect issues, locations, severity, confidence and suggestions → edit → invalidate stale result → reanalyze → export current HTML/JSON. A successful analysis operation can find critical defects; this is not an HTTP failure. Unsupported constructs and missing dependencies are not automatically definite user defects. The UI must never advertise exhaustive semantic correctness.

## Functional requirements (approved 45)

| ID | Module | Requirement |
| --- | --- | --- |
| FR-001 | Code input | Upload Java source file |
| FR-002 | Code input | Paste Java source code |
| FR-003 | Code input | Write and edit code using Monaco Editor |
| FR-004 | Code input | Java syntax highlighting |
| FR-005 | Code input | Display line numbers |
| FR-006 | Code input | Validate input file and size |
| FR-007 | Code input | Load predefined sample code |
| FR-008 | Code input | Clear editor content |
| FR-009 | Syntax & compilation | Detect missing semicolons and brackets |
| FR-010 | Syntax & compilation | Detect unclosed parentheses, brackets and quotes |
| FR-011 | Syntax & compilation | Detect invalid variable and method declarations |
| FR-012 | Variable & data | Detect unused variables |
| FR-013 | Variable & data | Detect undefined variables |
| FR-014 | Variable & data | Detect uninitialized variables where detectable |
| FR-015 | Variable & data | Detect incorrect variable types |
| FR-016 | Variable & data | Detect unsafe type conversions |
| FR-017 | Logic & programming | Detect incorrect conditional expressions |
| FR-018 | Logic & programming | Detect dead or unreachable code |
| FR-019 | Logic & programming | Detect empty conditional branches |
| FR-020 | Logic & programming | Detect potential infinite loops |
| FR-021 | Logic & programming | Detect missing return statements |
| FR-022 | Logic & programming | Detect suspicious loop conditions |
| FR-023 | Logic & programming | Detect possible division by zero |
| FR-024 | Maintainability | Detect duplicate code blocks |
| FR-025 | Maintainability | Detect missing documentation |
| FR-026 | Maintainability | Detect poor naming conventions |
| FR-027 | Maintainability | Detect excessive nesting |
| FR-028 | Maintainability | Detect excessively long methods |
| FR-029 | Maintainability | Detect excessive method parameters |
| FR-030 | Dashboard & analysis results | Display total detected defects |
| FR-031 | Dashboard & analysis results | Display defects by severity |
| FR-032 | Dashboard & analysis results | Display defects by category |
| FR-033 | Dashboard & analysis results | Filter defects by severity |
| FR-034 | Dashboard & analysis results | Filter defects by category |
| FR-035 | Dashboard & analysis results | Navigate to defective code line |
| FR-036 | Dashboard & analysis results | Highlight defects inside editor |
| FR-037 | Dashboard & analysis results | Display defect description |
| FR-038 | Dashboard & analysis results | Display suggested solution |
| FR-039 | Dashboard & analysis results | Display analysis status and limitations |
| FR-040 | Dashboard & analysis results | Re-analyze modified source code |
| FR-041 | Reporting | Generate detailed analysis report |
| FR-042 | Reporting | Export report as HTML |
| FR-043 | Reporting | Export report as JSON |
| FR-044 | Reporting | Include source file information |
| FR-045 | Reporting | Include analysis date and duration |

## Non-functional requirements (approved 12)

| ID | Category | Requirement |
| --- | --- | --- |
| NFR-001 | Performance | Analyze a 1,000-line file within 5 seconds on the declared target test environment; record worker startup and elapsed time. |
| NFR-002 | Usability | Clear, easy-to-use UI. |
| NFR-003 | Reliability | Invalid Java input does not crash the application. |
| NFR-004 | Accuracy | Test supported positive and negative cases for each rule. |
| NFR-005 | Security | Never execute submitted Java code. |
| NFR-006 | Privacy | Do not persist or send submitted source to external services. |
| NFR-007 | Maintainability | Each analysis rule is an independent component. |
| NFR-008 | Extensibility | Add rules without major modifications to the engine. |
| NFR-009 | Testability | Test each rule independently. |
| NFR-010 | Portability | Local operation on Windows and Linux. |
| NFR-011 | Compatibility | Java 21 source within the documented supported analysis scope. |
| NFR-012 | Error handling | Clear error messages and explicit partial-analysis failures/limitations. |

## Severity and confidence

Critical: compilation-blocking defect; High: severe confirmed or potential runtime/logic defect; Medium: less severe logical or maintainability problem; Low: style/documentation/unused-variable concern. Assign per rule and context; do not hardcode severity solely from category. Confidence `DEFINITE` vs `POTENTIAL` describes evidentiary strength, not severity. If a defect cannot be established, disclose limitation/skipped rule rather than invent a finding.

## Quality and deliverables

50–70 meaningful automated cases is a planning target, not a measured result. Trace 45 FR + 12 NFR and all 22 official checklist entries. Feature freeze 17 Dec, release candidate 19 Dec, submission 20 Dec 23:59 Cairo. See [test plan](testing/TEST_PLAN.md), [decision register](decisions/DECISIONS.md), [backlog](planning/BACKLOG.md).
