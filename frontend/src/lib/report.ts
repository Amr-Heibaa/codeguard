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

export type ReportExportFormat = 'html' | 'json'

/** JSON export is the current contract snapshot itself, without a report-specific wrapper. */
export function serializeReportJson(result: AnalysisResult): string {
  return JSON.stringify(result, null, 2)
}

function escapeHtml(value: string): string {
  return value.replace(/[&<>"']/g, (character) => {
    const entities: Record<string, string> = {
      '&': '&amp;',
      '<': '&lt;',
      '>': '&gt;',
      '"': '&quot;',
      "'": '&#39;',
    }
    return entities[character]
  })
}

const cell = (value: string | number) => `<td>${escapeHtml(String(value))}</td>`

/** Standalone, inert HTML matching every section of the on-screen report preview. */
export function renderReportHtml(result: AnalysisResult): string {
  const report = buildReport(result)
  const metadata = report.metadata
    .map(({ label, value }) => `<div><dt>${escapeHtml(label)}</dt><dd>${escapeHtml(value)}</dd></div>`)
    .join('')
  const limitations = result.limitations.length
    ? `<section><h2>Limitations</h2><ul>${result.limitations
        .map(({ code, message }) => `<li>${escapeHtml(message)} <code>${escapeHtml(code)}</code></li>`)
        .join('')}</ul></section>`
    : ''
  const counts = (items: { label: string; count: number }[]) =>
    `<dl class="counts">${items
      .map(({ label, count }) => `<div><dt>${escapeHtml(label)}</dt><dd>${count}</dd></div>`)
      .join('')}</dl>`
  const findings = report.findings.length
    ? `<ol>${report.findings
        .map(
          ({ defect, location, suggestedFix }) => `<li>
<p class="tags"><strong>${escapeHtml(defect.severity)}</strong> ${escapeHtml(defect.confidence)} ${escapeHtml(defect.category)} <code>${escapeHtml(defect.ruleId)}</code> ${escapeHtml(location)}</p>
<h3>${escapeHtml(defect.title)}</h3><p>${escapeHtml(defect.description)}</p>
<p><strong>Suggested fix:</strong> ${escapeHtml(suggestedFix)}</p>
</li>`,
        )
        .join('')}</ol>`
    : `<p>${escapeHtml(report.noFindingsMessage)}</p>`
  const statuses = result.ruleStatuses
    .map(({ ruleId, status, reason }) => `<tr>${cell(ruleId)}${cell(status)}${cell(reason ?? '—')}</tr>`)
    .join('')

  return `<!doctype html>
<html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<meta http-equiv="Content-Security-Policy" content="default-src 'none'; style-src 'unsafe-inline'">
<title>CodeGuard report — ${escapeHtml(result.fileName)}</title>
<style>body{font:15px/1.5 system-ui,sans-serif;color:#172033;max-width:960px;margin:0 auto;padding:32px}h1,h2,h3{line-height:1.2}section{border:1px solid #ccd3df;border-radius:8px;margin:16px 0;padding:20px}dl{display:grid;grid-template-columns:repeat(auto-fit,minmax(180px,1fr));gap:12px}dt{color:#526070}dd{font-weight:600;margin:0}.counts div{border:1px solid #d8dee8;border-radius:6px;padding:10px}.counts dd{font-size:1.35rem}li{overflow-wrap:anywhere;padding:8px 0}.tags{word-spacing:.4rem}table{border-collapse:collapse;width:100%}th,td{border-bottom:1px solid #d8dee8;padding:7px;text-align:left;overflow-wrap:anywhere}code{font-size:.85em}</style></head><body>
<main><h1>CodeGuard analysis report</h1>
<section><h2>Overview</h2><p><strong>${escapeHtml(result.status)}</strong> ${escapeHtml(report.statusNote)}</p><dl>${metadata}</dl></section>
${limitations}
<section><h2>Summary</h2><p>${result.summary.totalDefects} finding${result.summary.totalDefects === 1 ? '' : 's'}</p>${counts(report.severityCounts)}${counts(report.categoryCounts)}</section>
<section><h2>Findings</h2>${findings}</section>
<section><h2>Rule status</h2><table><thead><tr><th>Rule</th><th>Status</th><th>Reason</th></tr></thead><tbody>${statuses}</tbody></table></section>
</main></body></html>`
}

export function reportFileName(fileName: string, format: ReportExportFormat): string {
  const base = fileName
    .replace(/\.java$/i, '')
    .replace(/[^A-Za-z0-9._-]+/g, '-')
    .replace(/^[.-]+|[.-]+$/g, '')
    .slice(0, 80)
  return `${base || 'analysis'}-codeguard-report.${format}`
}

export function downloadReport(result: AnalysisResult, format: ReportExportFormat): void {
  const content = format === 'json' ? serializeReportJson(result) : renderReportHtml(result)
  const type = format === 'json' ? 'application/json;charset=utf-8' : 'text/html;charset=utf-8'
  const url = URL.createObjectURL(new Blob([content], { type }))
  try {
    const link = document.createElement('a')
    link.href = url
    link.download = reportFileName(result.fileName, format)
    link.click()
  } finally {
    URL.revokeObjectURL(url)
  }
}
