// CodeGuard contract v1 — mirrors backend com.codeguard.core.contract and docs/architecture/API_CONTRACT.md.
// Parity is enforced by contract.test.ts against the shared fixtures in docs/architecture/fixtures.

export const SEVERITIES = ['CRITICAL', 'HIGH', 'MEDIUM', 'LOW'] as const
export type Severity = (typeof SEVERITIES)[number]

export const CONFIDENCES = ['DEFINITE', 'POTENTIAL'] as const
export type Confidence = (typeof CONFIDENCES)[number]

export const CATEGORIES = ['SYNTAX', 'VARIABLE', 'LOGIC', 'QUALITY'] as const
export type Category = (typeof CATEGORIES)[number]

export const ANALYSIS_STATUSES = ['COMPLETE', 'PARTIAL', 'FAILED'] as const
export type AnalysisStatus = (typeof ANALYSIS_STATUSES)[number]

export const RULE_EXECUTION_STATUSES = ['EXECUTED', 'SKIPPED', 'FAILED'] as const
export type RuleExecutionStatus = (typeof RULE_EXECUTION_STATUSES)[number]

export const ERROR_CODES = [
  'INVALID_REQUEST', // 400
  'SOURCE_TOO_LARGE', // 413
  'ANALYZER_BUSY', // 429
  'INTERNAL_ERROR', // 500
  'ANALYSIS_TIMEOUT', // 504
] as const
export type ErrorCode = (typeof ERROR_CODES)[number]

export const RULE_IDS = [
  'SYN-01', 'SYN-02', 'SYN-03',
  'VAR-01', 'VAR-02', 'VAR-03', 'VAR-04', 'VAR-05',
  'LOG-01', 'LOG-02', 'LOG-03', 'LOG-04', 'LOG-05', 'LOG-06', 'LOG-07',
  'QUAL-01', 'QUAL-02', 'QUAL-03', 'QUAL-04', 'QUAL-05', 'QUAL-06',
] as const
export type RuleId = (typeof RULE_IDS)[number]

export const MAX_SOURCE_BYTES = 128 * 1024
export const MAX_SOURCE_LINES = 5000

/** 1-based lines/columns; columns in UTF-16 code units (Monaco); end exclusive. */
export interface SourceLocation {
  startLine: number
  startColumn: number
  endLine: number
  endColumn: number
}

export interface Defect {
  id: string
  ruleId: RuleId
  category: Category
  severity: Severity
  confidence: Confidence
  title: string
  description: string
  fileName: string
  /** null when the position is unknown — never invented. */
  location: SourceLocation | null
  suggestedFix: string | null
}

export interface Limitation {
  code: string
  message: string
}

export interface RuleStatus {
  ruleId: RuleId
  status: RuleExecutionStatus
  /** null exactly when status is EXECUTED. */
  reason: string | null
}

export interface Summary {
  totalDefects: number
  critical: number
  high: number
  medium: number
  low: number
  byCategory: Record<Category, number>
}

export interface AnalysisRequest {
  fileName: string
  sourceCode: string
}

export interface AnalysisResult {
  analysisId: string
  fileName: string
  status: AnalysisStatus
  /** UTC ISO-8601 instant. */
  analyzedAt: string
  durationMs: number
  summary: Summary
  defects: Defect[]
  limitations: Limitation[]
  ruleStatuses: RuleStatus[]
}

export interface ErrorResponse {
  code: ErrorCode
  message: string
}

export interface RuleInfo {
  id: RuleId
  category: Category
  requirementId: string
  name: string
  scope: string
  defaultSeverity: Severity
  defaultConfidence: Confidence
  checklistEntries: number
  threshold: string | null
  limitations: string
}

export interface RuleCatalogResponse {
  rules: RuleInfo[]
}
