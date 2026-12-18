import { expect, test } from 'vitest'
import { mixedResult } from '@/test/results'
import { NO_FILTERS, facets, filterDefects, isFiltering, toggle } from './filters'

const ids = (filters: typeof NO_FILTERS) => filterDefects(mixedResult.defects, filters).map((d) => d.id)

test('no filters keep every defect in order', () => {
  expect(ids(NO_FILTERS)).toEqual(mixedResult.defects.map((d) => d.id))
  expect(isFiltering(NO_FILTERS)).toBe(false)
})

test('values within one filter are alternatives, filters combine with AND', () => {
  expect(ids({ ...NO_FILTERS, severities: new Set(['HIGH', 'MEDIUM']) })).toEqual(['defect-2', 'defect-3', 'defect-4', 'defect-5'])
  expect(ids({ ...NO_FILTERS, severities: new Set(['HIGH', 'MEDIUM']), categories: new Set(['LOGIC']) })).toEqual(['defect-3', 'defect-4', 'defect-5'])
  expect(ids({ ...NO_FILTERS, categories: new Set(['LOGIC']), confidences: new Set(['POTENTIAL']) })).toEqual(['defect-3'])
  expect(ids({ ...NO_FILTERS, ruleId: 'LOG-07' })).toEqual(['defect-4'])
  expect(ids({ ...NO_FILTERS, severities: new Set(['LOW']), ruleId: 'LOG-07' })).toEqual([])
})

test('text matches title, description and rule ID, ignoring case and spaces', () => {
  expect(ids({ ...NO_FILTERS, text: '  qual-04 ' })).toEqual(['defect-6'])
  expect(ids({ ...NO_FILTERS, text: 'FINDING 5' })).toEqual(['defect-5'])
  expect(ids({ ...NO_FILTERS, text: '   ' })).toEqual(mixedResult.defects.map((d) => d.id))
  expect(isFiltering({ ...NO_FILTERS, text: '   ' })).toBe(false)
})

test('toggle returns a new set and leaves the original unchanged', () => {
  const once = toggle(NO_FILTERS.severities, 'LOW')
  expect([...once]).toEqual(['LOW'])
  expect(NO_FILTERS.severities.size).toBe(0)
  expect(toggle(once, 'LOW').size).toBe(0)
})

test('facets count every option, including zeros', () => {
  const f = facets(mixedResult.defects)
  expect(f.severity).toEqual({ CRITICAL: 1, HIGH: 2, MEDIUM: 2, LOW: 1 })
  expect(f.category).toEqual(mixedResult.summary.byCategory)
  expect(f.confidence).toEqual({ DEFINITE: 4, POTENTIAL: 2 })
  expect(f.rules).toEqual([['LOG-03', 1], ['LOG-04', 1], ['LOG-07', 1], ['QUAL-04', 1], ['SYN-01', 1], ['VAR-05', 1]])
  expect(facets([]).severity).toEqual({ CRITICAL: 0, HIGH: 0, MEDIUM: 0, LOW: 0 })
})
