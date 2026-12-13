import { describe, expect, test } from 'vitest'
import complete from '../../../docs/architecture/fixtures/complete.example.json'
import enums from '../../../docs/architecture/fixtures/enums.json'
import error from '../../../docs/architecture/fixtures/error.example.json'
import failed from '../../../docs/architecture/fixtures/failed.example.json'
import partial from '../../../docs/architecture/fixtures/partial.example.json'
import request from '../../../docs/architecture/fixtures/request.example.json'
import rules from '../../../docs/architecture/fixtures/rules.example.json'
import {
  ANALYSIS_STATUSES,
  CATEGORIES,
  CONFIDENCES,
  ERROR_CODES,
  RULE_EXECUTION_STATUSES,
  RULE_IDS,
  SEVERITIES,
  type AnalysisRequest,
  type AnalysisResult,
  type Defect,
  type ErrorResponse,
  type Limitation,
  type RuleInfo,
  type RuleStatus,
  type SourceLocation,
  type Summary,
} from './contract'

// `satisfies Record<keyof T, 1>` fails to compile if a key is missing from or extra to the interface.
const keys = {
  result: { analysisId: 1, fileName: 1, status: 1, analyzedAt: 1, durationMs: 1, summary: 1, defects: 1, limitations: 1, ruleStatuses: 1 } satisfies Record<keyof AnalysisResult, 1>,
  summary: { totalDefects: 1, critical: 1, high: 1, medium: 1, low: 1, byCategory: 1 } satisfies Record<keyof Summary, 1>,
  defect: { id: 1, ruleId: 1, category: 1, severity: 1, confidence: 1, title: 1, description: 1, fileName: 1, location: 1, suggestedFix: 1 } satisfies Record<keyof Defect, 1>,
  location: { startLine: 1, startColumn: 1, endLine: 1, endColumn: 1 } satisfies Record<keyof SourceLocation, 1>,
  limitation: { code: 1, message: 1 } satisfies Record<keyof Limitation, 1>,
  ruleStatus: { ruleId: 1, status: 1, reason: 1 } satisfies Record<keyof RuleStatus, 1>,
  request: { fileName: 1, sourceCode: 1 } satisfies Record<keyof AnalysisRequest, 1>,
  error: { code: 1, message: 1 } satisfies Record<keyof ErrorResponse, 1>,
  rule: { id: 1, category: 1, requirementId: 1, name: 1, scope: 1, defaultSeverity: 1, defaultConfidence: 1, checklistEntries: 1, threshold: 1, limitations: 1 } satisfies Record<keyof RuleInfo, 1>,
}

const sameKeys = (obj: object, shape: object) => expect(Object.keys(obj).sort()).toEqual(Object.keys(shape).sort())
const oneOf = (values: readonly string[], v: string) => expect(values).toContain(v)

describe('contract v1 parity with shared fixtures', () => {
  test('enum values and rule IDs match enums.json in order', () => {
    expect(SEVERITIES).toEqual(enums.severity)
    expect(CONFIDENCES).toEqual(enums.confidence)
    expect(CATEGORIES).toEqual(enums.category)
    expect(ANALYSIS_STATUSES).toEqual(enums.analysisStatus)
    expect(RULE_EXECUTION_STATUSES).toEqual(enums.ruleExecutionStatus)
    expect(ERROR_CODES).toEqual(enums.errorCode)
    expect(RULE_IDS).toEqual(enums.ruleId)
    expect(new Set(RULE_IDS).size).toBe(21)
  })

  test.each([['complete', complete], ['partial', partial], ['failed', failed]])('%s result matches the TS types', (_, r) => {
    sameKeys(r, keys.result)
    oneOf(ANALYSIS_STATUSES, r.status)
    sameKeys(r.summary, keys.summary)
    expect(Object.keys(r.summary.byCategory)).toEqual([...CATEGORIES])
    for (const d of r.defects as Record<string, unknown>[]) {
      sameKeys(d, keys.defect)
      oneOf(RULE_IDS, d.ruleId as string)
      oneOf(SEVERITIES, d.severity as string)
      oneOf(CONFIDENCES, d.confidence as string)
      oneOf(CATEGORIES, d.category as string)
      if (d.location !== null) sameKeys(d.location as object, keys.location)
    }
    for (const l of r.limitations) sameKeys(l, keys.limitation)
    expect(r.ruleStatuses.map((s) => s.ruleId)).toEqual([...RULE_IDS])
    for (const s of r.ruleStatuses) {
      sameKeys(s, keys.ruleStatus)
      oneOf(RULE_EXECUTION_STATUSES, s.status)
      expect(s.reason === null).toBe(s.status === 'EXECUTED')
    }
  })

  test('partial fixture represents an unknown location as null', () => {
    expect(partial.defects[0].location).toBeNull()
  })

  test('request, error and rule catalog fixtures match the TS types', () => {
    sameKeys(request, keys.request)
    sameKeys(error, keys.error)
    oneOf(ERROR_CODES, error.code)
    expect(rules.rules.map((r) => r.id)).toEqual([...RULE_IDS])
    for (const r of rules.rules) sameKeys(r, keys.rule)
    expect(rules.rules.reduce((n, r) => n + r.checklistEntries, 0)).toBe(22)
  })
})
