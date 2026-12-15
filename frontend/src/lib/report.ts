import {
  CATEGORIES,
  SEVERITIES,
  type AnalysisResult,
  type AnalysisStatus,
  type Category,
  type Defect,
  type Severity,
  type SourceLocation,
} from '@/types/contract'

/**
 * Display text for one analysis result, shared by the report preview and the HTML export (CG-48).
 * Strings are plain text, not HTML: an exporter must escape them. JSON export uses the result itself.
 */
export interface Report {
  metadata: { label: string; value: string }[]
  statusNote: string
  severityCounts: { label: Severity; count: number }[]
  categoryCounts: { label: Category; count: number }[]
  findings: { defect: Defect; location: string; suggestedFix: string }[]
  /** Shown instead of the findings when there are none. */
  noFindingsMessage: string
}

const STATUS_NOTES: Record<AnalysisStatus, string> = {
  COMPLETE: 'Every rule ran. This is not a proof that the code is correct.',
  PARTIAL: 'Some rules did not run, so defects may be missing from this report.',
  FAILED: 'No rule ran, so this report says nothing about the code.',
}

const NO_FINDINGS: Record<AnalysisStatus, string> = {
  COMPLETE: 'No findings. Every rule ran.',
  PARTIAL: 'No findings from the rules that ran.',
  FAILED: 'No rule ran. This does not mean the code has no defects.',
}

export function formatLocation(location: SourceLocation | null): string {
  if (!location) return 'Location unknown'
  const { startLine, startColumn, endLine, endColumn } = location
  const lastLine = endColumn === 1 ? endLine - 1 : endLine // the end is exclusive
  const start = `Line ${startLine}, column ${startColumn}`
  return lastLine > startLine ? `${start}, to line ${lastLine}` : start
}

/** The contract guarantees a UTC ISO-8601 instant, possibly with a fraction. */
export function formatTimestamp(instant: string): string {
  return instant.replace('T', ' ').replace(/(\.\d+)?Z$/, ' UTC')
}

export function formatDuration(durationMs: number): string {
  return `${durationMs.toLocaleString('en-US')} ms`
}

export function buildReport(result: AnalysisResult): Report {
  const { summary, ruleStatuses } = result
  const executed = ruleStatuses.filter((r) => r.status === 'EXECUTED').length
  const bySeverity: Record<Severity, number> = {
    CRITICAL: summary.critical,
    HIGH: summary.high,
    MEDIUM: summary.medium,
    LOW: summary.low,
  }
  return {
    metadata: [
      { label: 'File', value: result.fileName },
      { label: 'Analysis ID', value: result.analysisId },
      { label: 'Analyzed at', value: formatTimestamp(result.analyzedAt) },
      { label: 'Duration', value: formatDuration(result.durationMs) },
      { label: 'Rules run', value: `${executed} of ${ruleStatuses.length}` },
    ],
    statusNote: STATUS_NOTES[result.status],
    severityCounts: SEVERITIES.map((label) => ({ label, count: bySeverity[label] })),
    categoryCounts: CATEGORIES.map((label) => ({ label, count: summary.byCategory[label] })),
    findings: result.defects.map((defect) => ({
      defect,
      location: formatLocation(defect.location),
      suggestedFix: defect.suggestedFix ?? 'No suggested fix',
    })),
    noFindingsMessage: NO_FINDINGS[result.status],
  }
}
