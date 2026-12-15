# analyzer-core — planned module

Java compiler analyzer, JavaParser, symbol solver, shared DTOs, rules, orchestration and unit tests.

Maven module created in CG-13. Contracts: `core.contract` (CG-14). Shared AST and restricted symbol resolver: `core.ast` (CG-23, see docs/architecture/AST_INTERFACE.md). In-memory javac diagnostics, code→rule table and SYN-01..03: `core.compiler` (CG-16, see docs/architecture/COMPILER_ANALYZER.md). Engine, rule registry, aggregation and summary: `core.engine` (CG-18, see docs/architecture/ANALYSIS_ENGINE.md). Follow AGENTS and approved contracts.
