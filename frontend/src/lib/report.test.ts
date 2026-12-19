import { afterEach, expect, test, vi } from 'vitest'
import { mockResults } from '@/services/mocks'
import type { AnalysisResult } from '@/types/contract'
import sampleExport from '../../../samples/reports/Example-codeguard-report.json'
import actualComplete from '../../../samples/reports/CG-52-complete-api-response.json'
import actualPartial from '../../../samples/reports/CG-52-partial-api-response.json'
import actualCompleteHtml from '../../../samples/reports/CG-52-complete-codeguard-report.html?raw'
import actualPartialHtml from '../../../samples/reports/CG-52-partial-codeguard-report.html?raw'
import {
  buildReport,
  downloadReport,
  formatDuration,
  formatLocation,
  formatTimestamp,
  renderReportHtml,
  reportFileName,
  serializeReportJson,
} from './report'

afterEach(() => vi.restoreAllMocks())

const at = (startLine: number, startColumn: number, endLine: number, endColumn: number) => ({
  startLine,
  startColumn,
  endLine,
  endColumn,
})

test('formatLocation names the start, the last covered line of a range, and an unknown position', () => {
  expect(formatLocation(at(3, 5, 3, 9))).toBe('Line 3, column 5')
  expect(formatLocation(at(3, 5, 7, 2))).toBe('Line 3, column 5, to line 7')
  expect(formatLocation(at(3, 5, 4, 1))).toBe('Line 3, column 5') // end is exclusive: line 4 is not covered
  expect(formatLocation(at(3, 5, 5, 1))).toBe('Line 3, column 5, to line 4')
  expect(formatLocation(null)).toBe('Location unknown')
})

test('formatTimestamp shows the UTC instant without shifting it', () => {
  expect(formatTimestamp('2026-12-13T00:00:00Z')).toBe('2026-12-13 00:00:00 UTC')
  expect(formatTimestamp('2026-12-15T23:59:59.123456789Z')).toBe('2026-12-15 23:59:59 UTC')
})

test('formatDuration keeps the exact milliseconds', () => {
  expect(formatDuration(0)).toBe('0 ms')
  expect(formatDuration(1234)).toBe('1,234 ms')
})

test.each(Object.entries(mockResults))('buildReport matches the %s response', (_, result) => {
  const report = buildReport(result)
  expect(report.metadata).toEqual([
    { label: 'File', value: result.fileName },
    { label: 'Analysis ID', value: result.analysisId },
    { label: 'Analyzed at', value: '2026-12-13 00:00:00 UTC' },
    { label: 'Duration', value: '450 ms' },
    { label: 'Rules run', value: `${result.ruleStatuses.filter((r) => r.status === 'EXECUTED').length} of 21` },
  ])
  const { critical, high, medium, low, byCategory } = result.summary
  expect(report.severityCounts.map((c) => [c.label, c.count])).toEqual([
    ['CRITICAL', critical],
    ['HIGH', high],
    ['MEDIUM', medium],
    ['LOW', low],
  ])
  expect(Object.fromEntries(report.categoryCounts.map((c) => [c.label, c.count]))).toEqual(byCategory)
  expect(report.findings.map((f) => f.defect)).toEqual(result.defects)
})

test('a finding without a location or fix says so', () => {
  const [defect] = mockResults.partial.defects
  const [finding] = buildReport({ ...mockResults.partial, defects: [{ ...defect, location: null, suggestedFix: null }] }).findings
  expect(finding.location).toBe('Location unknown')
  expect(finding.suggestedFix).toBe('No suggested fix')
})

test('zero findings never reads as clean code unless every rule ran', () => {
  const empty = (key: keyof typeof mockResults) => buildReport({ ...mockResults[key], defects: [] }).noFindingsMessage
  expect(empty('complete')).toBe('No findings. Every rule ran.')
  expect(empty('partial')).toMatch(/from the rules that ran/)
  expect(empty('failed')).toMatch(/does not mean the code has no defects/)
})

test('buildReport only reads the result, so a fully frozen snapshot works', () => {
  const deepFreeze = <T>(value: T): T => {
    if (value && typeof value === 'object') Object.values(Object.freeze(value)).forEach(deepFreeze)
    return value
  }
  const frozen = deepFreeze(structuredClone(mockResults.partial))
  expect(buildReport(frozen)).toEqual(buildReport(mockResults.partial))
  expect(frozen).toEqual(mockResults.partial)
})

test.each(Object.entries(mockResults))('JSON export round-trips the unchanged %s result', (_, result) => {
  expect(JSON.parse(serializeReportJson(result))).toEqual(result)
})

test.each(Object.entries(mockResults))('HTML export has preview parity for the %s result', (_, result) => {
  const html = renderReportHtml(result)
  const report = buildReport(result)
  for (const heading of ['Overview', 'Summary', 'Findings', 'Rule status']) expect(html).toContain(`<h2>${heading}</h2>`)
  for (const { label, value } of report.metadata) {
    expect(html).toContain(`<dt>${label}</dt>`)
    expect(html).toContain(`<dd>${value}</dd>`)
  }
  for (const limitation of result.limitations) {
    expect(html).toContain(limitation.code)
    expect(html).toContain(limitation.message)
  }
  for (const finding of report.findings) {
    expect(html).toContain(finding.defect.ruleId)
    expect(html).toContain(finding.location)
  }
  for (const status of result.ruleStatuses) expect(html).toContain(status.ruleId)
})

test('HTML export escapes malicious markup and quotes while preserving Unicode', () => {
  const attack = `<script>alert("x" & 'سلام')</script><img src=x onerror=x>`
  const [defect] = mockResults.partial.defects
  const html = renderReportHtml({
    ...mockResults.partial,
    fileName: attack,
    defects: [{ ...defect, title: attack, description: attack, suggestedFix: attack }],
    limitations: [{ code: attack, message: attack }],
    ruleStatuses: [{ ruleId: attack as never, status: 'FAILED', reason: attack }],
  })
  expect(html).not.toContain('<script>')
  expect(html).not.toContain('<img')
  expect(html).toContain('&lt;script&gt;alert(&quot;x&quot; &amp; &#39;سلام&#39;)&lt;/script&gt;')
  expect(html).toContain('سلام')
  expect(html).not.toContain('javascript:')
})

test('HTML export describes zero findings correctly for complete, partial and failed results', () => {
  for (const key of ['complete', 'partial', 'failed'] as const) {
    const result = { ...mockResults[key], defects: [], summary: { ...mockResults[key].summary, totalDefects: 0 } }
    expect(renderReportHtml(result)).toContain(buildReport(result).noFindingsMessage)
  }
})

test('report filenames are bounded and contain no path or unsafe characters', () => {
  expect(reportFileName('../../evil file<script>.java', 'html')).toBe('evil-file-script-codeguard-report.html')
  expect(reportFileName('ملف «ضار».java', 'json')).toBe('analysis-codeguard-report.json')
  expect(reportFileName(`${'a'.repeat(100)}.java`, 'json')).toBe(`${'a'.repeat(80)}-codeguard-report.json`)
})

test.each(['html', 'json'] as const)('download %s uses a Blob, safe filename and always revokes the object URL', (format) => {
  const create = vi.fn((_blob: Blob) => 'blob:report')
  const revoke = vi.fn()
  Object.defineProperty(URL, 'createObjectURL', { configurable: true, value: create })
  Object.defineProperty(URL, 'revokeObjectURL', { configurable: true, value: revoke })
  const click = vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(function (this: HTMLAnchorElement) {
    expect(this.href).toBe('blob:report')
    expect(this.download).toBe(`Sample-codeguard-report.${format}`)
  })

  downloadReport({ ...mockResults.partial, fileName: 'Sample.java' }, format)

  expect(create).toHaveBeenCalledOnce()
  expect(create.mock.calls[0][0]).toBeInstanceOf(Blob)
  expect(click).toHaveBeenCalledOnce()
  expect(revoke).toHaveBeenCalledWith('blob:report')
})

test('the synthetic JSON sample is a complete contract snapshot', () => {
  const result = sampleExport as AnalysisResult
  expect(result.ruleStatuses).toHaveLength(21)
  expect(JSON.parse(serializeReportJson(result))).toEqual(result)
})

const actualApiReports: [string, AnalysisResult, string][] = [
  ['complete', actualComplete as AnalysisResult, actualCompleteHtml.replaceAll('\r\n', '\n')],
  ['partial', actualPartial as AnalysisResult, actualPartialHtml.replaceAll('\r\n', '\n')],
]

test.each(actualApiReports)('CG-52 actual %s API response round-trips and reproduces its committed HTML export', (_, result, fixture) => {
  expect(JSON.parse(serializeReportJson(result))).toEqual(result)
  expect(renderReportHtml(result)).toBe(fixture)

  const report = buildReport(result)
  expect(report.metadata).toEqual(expect.arrayContaining([
    { label: 'File', value: result.fileName },
    { label: 'Analysis ID', value: result.analysisId },
    { label: 'Duration', value: `${result.durationMs} ms` },
  ]))
  expect(report.findings.map(({ defect }) => defect)).toEqual(result.defects)
  for (const limitation of result.limitations) expect(fixture).toContain(limitation.message)
  for (const status of result.ruleStatuses) expect(fixture).toContain(status.ruleId)
})

test.each(actualApiReports)('CG-52 actual %s HTML fixture is standalone and offline-readable', (_, _result, fixture) => {
  expect(fixture).toMatch(/^<!doctype html>/)
  expect(fixture).toContain(`<meta http-equiv="Content-Security-Policy" content="default-src 'none'; style-src 'unsafe-inline'">`)
  expect(fixture).not.toMatch(/<(?:script|iframe|object|embed)\b/i)
  expect(fixture).not.toMatch(/\b(?:src|href)\s*=/i)
  expect(fixture).not.toMatch(/https?:\/\//i)
})

test('CG-52 escapes script-like text, quotes and Unicode when applied to an actual API response', () => {
  const hostile = `<script>alert("x" & 'مرحبا Ω')</script><img src=x onerror=x>`
  const result = actualPartial as AnalysisResult
  const html = renderReportHtml({
    ...result,
    fileName: hostile,
    defects: result.defects.map((defect) => ({
      ...defect,
      title: hostile,
      description: hostile,
      suggestedFix: hostile,
    })),
    limitations: [{ code: hostile, message: hostile }],
    ruleStatuses: [{ ruleId: hostile as never, status: 'FAILED', reason: hostile }],
  })

  expect(html).not.toContain('<script>')
  expect(html).not.toContain('<img')
  expect(html).toContain('&lt;script&gt;alert(&quot;x&quot; &amp; &#39;مرحبا Ω&#39;)&lt;/script&gt;')
  expect(html).toContain('مرحبا Ω')
})
