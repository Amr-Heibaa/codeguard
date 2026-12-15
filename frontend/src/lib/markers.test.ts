import { expect, test } from 'vitest'
import { toMarkers, toRange } from '@/lib/markers'
import { mockResults } from '@/services/mocks'
import type { Defect } from '@/types/contract'

const base: Defect = mockResults.partial.defects[0]

test('a contract location maps to the same Monaco range', () => {
  expect(toRange({ startLine: 3, startColumn: 16, endLine: 3, endColumn: 17 })).toEqual({
    startLineNumber: 3,
    startColumn: 16,
    endLineNumber: 3,
    endColumn: 17,
  })
  expect(toRange({ startLine: 2, startColumn: 5, endLine: 4, endColumn: 1 }).endLineNumber).toBe(4)
})

test('a zero-width parser position is widened by one column so it is visible', () => {
  expect(toRange({ startLine: 1, startColumn: 31, endLine: 1, endColumn: 31 }).endColumn).toBe(32)
})

test('severity maps to marker level and unknown positions are not placed', () => {
  const at = { startLine: 1, startColumn: 1, endLine: 1, endColumn: 2 }
  const markers = toMarkers([
    { ...base, severity: 'CRITICAL', location: at },
    { ...base, severity: 'HIGH', location: at },
    { ...base, severity: 'MEDIUM', location: at },
    { ...base, severity: 'LOW', location: at },
    { ...base, location: null },
  ])
  expect(markers.map((m) => m.severity)).toEqual(['error', 'error', 'warning', 'info'])
  expect(markers[0].code).toBe(base.ruleId)
  expect(markers[0].message).toContain(base.title)
})
