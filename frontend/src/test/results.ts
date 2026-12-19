// Synthetic results for UI tests: every severity, category and confidence in one result.
import type { AnalysisResult, Category, Confidence, Defect, RuleId, Severity } from '@/types/contract'

function defect(n: number, ruleId: RuleId, category: Category, severity: Severity, confidence: Confidence, line: number | null): Defect {
  return {
    id: `defect-${n}`,
    ruleId,
    category,
    severity,
    confidence,
    title: `Title ${ruleId}`,
    description: `Description of finding ${n}`,
    fileName: 'Mixed.java',
    location: line === null ? null : { startLine: line, startColumn: 5, endLine: line, endColumn: 9 },
    suggestedFix: n === 3 ? null : `Fix ${n}`,
  }
}

export const mixedResult: AnalysisResult = {
  analysisId: '00000000-0000-4000-8000-000000000042',
  fileName: 'Mixed.java',
  status: 'PARTIAL',
  analyzedAt: '2026-12-18T10:00:00Z',
  durationMs: 120,
  summary: { totalDefects: 6, critical: 1, high: 2, medium: 2, low: 1, byCategory: { SYNTAX: 1, VARIABLE: 1, LOGIC: 3, QUALITY: 1 } },
  defects: [
    defect(1, 'SYN-01', 'SYNTAX', 'CRITICAL', 'DEFINITE', 2),
    defect(2, 'VAR-05', 'VARIABLE', 'MEDIUM', 'POTENTIAL', 4),
    defect(3, 'LOG-04', 'LOGIC', 'HIGH', 'POTENTIAL', 6),
    defect(4, 'LOG-07', 'LOGIC', 'HIGH', 'DEFINITE', 8),
    defect(5, 'LOG-03', 'LOGIC', 'MEDIUM', 'DEFINITE', null),
    defect(6, 'QUAL-04', 'QUALITY', 'LOW', 'DEFINITE', 12),
  ],
  limitations: [{ code: 'RULES_SKIPPED', message: 'Some rules did not run: QUAL-02, QUAL-03.' }],
  ruleStatuses: [
    { ruleId: 'SYN-01', status: 'EXECUTED', reason: null },
    { ruleId: 'QUAL-02', status: 'SKIPPED', reason: 'Rule is not implemented yet.' },
    { ruleId: 'QUAL-03', status: 'FAILED', reason: 'The rule failed unexpectedly.' },
  ],
}

export const cleanComplete: AnalysisResult = {
  ...mixedResult,
  analysisId: '00000000-0000-4000-8000-000000000043',
  status: 'COMPLETE',
  summary: { totalDefects: 0, critical: 0, high: 0, medium: 0, low: 0, byCategory: { SYNTAX: 0, VARIABLE: 0, LOGIC: 0, QUALITY: 0 } },
  defects: [],
  limitations: [],
  ruleStatuses: [{ ruleId: 'SYN-01', status: 'EXECUTED', reason: null }],
}
