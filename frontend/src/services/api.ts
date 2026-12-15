// Typed client for the local CodeGuard API (contract v1). Only talks to the loopback API: no remote services.
import { ANALYSIS_STATUSES, ERROR_CODES, type AnalysisRequest, type AnalysisResult, type ErrorCode } from '@/types/contract'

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

function error(code: ClientErrorCode, httpStatus: number | null): AnalyzeOutcome {
  return { ok: false, error: { code, httpStatus, message: MESSAGES[code], retryable: RETRYABLE.has(code) } }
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
