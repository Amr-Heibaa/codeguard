// Typed client for the local CodeGuard API (contract v1). Only talks to the loopback API: no remote services.
import {
  ANALYSIS_STATUSES,
  CATEGORIES,
  CONFIDENCES,
  ERROR_CODES,
  RULE_IDS,
  SEVERITIES,
  type AnalysisRequest,
  type AnalysisResult,
  type ErrorCode,
  type RuleCatalogResponse,
  type RuleInfo,
} from '@/types/contract'

export const API_BASE_URL = 'http://127.0.0.1:8080/api/v1'

/** Contract error codes plus the two client-side cases. */
export type ClientErrorCode = ErrorCode | 'NETWORK_ERROR' | 'ABORTED'

export interface ClientError {
  code: ClientErrorCode
  /** null when no HTTP response arrived. */
  httpStatus: number | null
  message: string
  /** Whether sending the same input again can succeed. */
  retryable: boolean
}

export type AnalyzeOutcome = { ok: true; result: AnalysisResult } | { ok: false; error: ClientError }
export type RulesOutcome = { ok: true; catalog: RuleCatalogResponse } | { ok: false; error: ClientError }

const MESSAGES: Record<ClientErrorCode, string> = {
  INVALID_REQUEST: 'The analyzer rejected the request. Check the file name and code.',
  SOURCE_TOO_LARGE: 'The code is over the 128 KiB or 5,000-line limit.',
  ANALYZER_BUSY: 'Another analysis is running. Try again in a moment.',
  INTERNAL_ERROR: 'The analyzer failed unexpectedly. Try again.',
  ANALYSIS_TIMEOUT: 'The analysis took longer than 10 seconds and was stopped. No partial result is available.',
  NETWORK_ERROR: `Cannot reach the CodeGuard API at ${API_BASE_URL}. Start it, then try again.`,
  ABORTED: 'The analysis was cancelled.',
}

const RETRYABLE = new Set<ClientErrorCode>(['ANALYZER_BUSY', 'ANALYSIS_TIMEOUT', 'INTERNAL_ERROR', 'NETWORK_ERROR'])

function clientError(code: ClientErrorCode, httpStatus: number | null): ClientError {
  return { code, httpStatus, message: MESSAGES[code], retryable: RETRYABLE.has(code) }
}

function error(code: ClientErrorCode, httpStatus: number | null): AnalyzeOutcome {
  return { ok: false, error: clientError(code, httpStatus) }
}

function isResult(body: unknown): body is AnalysisResult {
  const r = body as AnalysisResult | null
  return (
    typeof r === 'object' && r !== null && typeof r.analysisId === 'string' &&
    (ANALYSIS_STATUSES as readonly string[]).includes(r.status) &&
    Array.isArray(r.defects) && Array.isArray(r.limitations) && Array.isArray(r.ruleStatuses) &&
    typeof r.summary === 'object' && r.summary !== null
  )
}

function errorCodeOf(body: unknown): ErrorCode | null {
  const code = (body as { code?: unknown } | null)?.code
  return typeof code === 'string' && (ERROR_CODES as readonly string[]).includes(code) ? (code as ErrorCode) : null
}

function isRuleInfo(value: unknown): value is RuleInfo {
  const rule = value as RuleInfo | null
  return (
    typeof rule === 'object' && rule !== null &&
    typeof rule.id === 'string' && (RULE_IDS as readonly string[]).includes(rule.id) &&
    typeof rule.category === 'string' && (CATEGORIES as readonly string[]).includes(rule.category) &&
    typeof rule.requirementId === 'string' &&
    typeof rule.name === 'string' &&
    typeof rule.scope === 'string' &&
    typeof rule.defaultSeverity === 'string' && (SEVERITIES as readonly string[]).includes(rule.defaultSeverity) &&
    typeof rule.defaultConfidence === 'string' && (CONFIDENCES as readonly string[]).includes(rule.defaultConfidence) &&
    Number.isInteger(rule.checklistEntries) && rule.checklistEntries > 0 &&
    (typeof rule.threshold === 'string' || rule.threshold === null) &&
    typeof rule.limitations === 'string'
  )
}

function isRuleCatalog(body: unknown): body is RuleCatalogResponse {
  const catalog = body as RuleCatalogResponse | null
  if (typeof catalog !== 'object' || catalog === null || !Array.isArray(catalog.rules)) return false
  if (!catalog.rules.every(isRuleInfo)) return false
  const ids = new Set<string>()
  for (const rule of catalog.rules) {
    if (ids.has(rule.id)) return false
    ids.add(rule.id)
  }
  return true
}

/** POST /analyses. Never throws: every failure becomes a typed {@link ClientError}. */
export async function analyzeSource(request: AnalysisRequest, signal?: AbortSignal): Promise<AnalyzeOutcome> {
  let response: Response
  try {
    response = await fetch(`${API_BASE_URL}/analyses`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ fileName: request.fileName, sourceCode: request.sourceCode }),
      signal,
    })
  } catch (e) {
    return error(e instanceof DOMException && e.name === 'AbortError' ? 'ABORTED' : 'NETWORK_ERROR', null)
  }

  let body: unknown = null
  try {
    body = await response.json()
  } catch {
    // Not JSON (e.g. Spring's plain-text CORS 403): handled below as a non-contract body.
  }
  if (response.ok) {
    return isResult(body) ? { ok: true, result: body } : error('INTERNAL_ERROR', response.status)
  }
  return error(errorCodeOf(body) ?? 'INTERNAL_ERROR', response.status)
}

/** GET /rules. Returns the frozen catalog; entries do not imply that a rule is implemented or executed. */
export async function fetchRuleCatalog(signal?: AbortSignal): Promise<RulesOutcome> {
  let response: Response
  try {
    response = await fetch(`${API_BASE_URL}/rules`, { signal })
  } catch (e) {
    const code = e instanceof DOMException && e.name === 'AbortError' ? 'ABORTED' : 'NETWORK_ERROR'
    return { ok: false, error: clientError(code, null) }
  }

  let body: unknown = null
  try {
    body = await response.json()
  } catch {
    // A non-JSON response is not the frozen response contract.
  }
  if (response.ok) {
    return isRuleCatalog(body)
      ? { ok: true, catalog: body }
      : { ok: false, error: clientError('INTERNAL_ERROR', response.status) }
  }
  return { ok: false, error: clientError(errorCodeOf(body) ?? 'INTERNAL_ERROR', response.status) }
}
