import { expect, test } from 'vitest'
import { mockResults } from '@/services/mocks'
import { buildReport, formatDuration, formatLocation, formatTimestamp } from './report'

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
