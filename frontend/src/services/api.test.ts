import { afterEach, expect, test, vi } from 'vitest'
import { analyzeSource, API_BASE_URL } from '@/services/api'
import { mockError, mockResults } from '@/services/mocks'

const request = { fileName: 'A.java', sourceCode: 'class A {}' }

function respond(status: number, body: unknown) {
  const fetchMock = vi.fn().mockResolvedValue(
    new Response(typeof body === 'string' ? body : JSON.stringify(body), {
      status,
      headers: { 'Content-Type': 'application/json' },
    }),
  )
  vi.stubGlobal('fetch', fetchMock)
  return fetchMock
}

afterEach(() => vi.unstubAllGlobals())

test('posts the request as JSON to the local v1 endpoint and returns the result', async () => {
  const fetchMock = respond(200, mockResults.partial)
  const outcome = await analyzeSource(request)
  expect(outcome).toEqual({ ok: true, result: mockResults.partial })
  const [url, init] = fetchMock.mock.calls[0]
  expect(url).toBe(`${API_BASE_URL}/analyses`)
  expect(API_BASE_URL).toBe('http://127.0.0.1:8080/api/v1')
  expect(init.method).toBe('POST')
  expect(init.headers).toEqual({ 'Content-Type': 'application/json' })
  expect(JSON.parse(init.body)).toEqual(request)
})

test.each([
  [400, 'INVALID_REQUEST'],
  [413, 'SOURCE_TOO_LARGE'],
  [429, 'ANALYZER_BUSY'],
  [500, 'INTERNAL_ERROR'],
  [504, 'ANALYSIS_TIMEOUT'],
] as const)('HTTP %i returns the contract error %s with a readable message', async (status, code) => {
  respond(status, { code, message: 'server text' })
  const outcome = await analyzeSource(request)
  expect(outcome.ok).toBe(false)
  if (outcome.ok) return
  expect(outcome.error.code).toBe(code)
  expect(outcome.error.httpStatus).toBe(status)
  expect(outcome.error.message.length).toBeGreaterThan(10)
  expect(outcome.error.retryable).toBe(code === 'ANALYZER_BUSY' || code === 'ANALYSIS_TIMEOUT' || code === 'INTERNAL_ERROR')
})

test('the fixture error body parses', async () => {
  respond(400, mockError)
  const outcome = await analyzeSource(request)
  expect(!outcome.ok && outcome.error.code).toBe(mockError.code)
})

test('a body that is not the contract is an internal error, not a crash', async () => {
  respond(200, { hello: 'world' })
  const bad = await analyzeSource(request)
  expect(!bad.ok && bad.error.code).toBe('INTERNAL_ERROR')

  respond(403, 'Invalid CORS request')
  const forbidden = await analyzeSource(request)
  expect(!forbidden.ok && forbidden.error.httpStatus).toBe(403)
})

test('an unreachable API is reported with the address, and is retryable', async () => {
  vi.stubGlobal('fetch', vi.fn().mockRejectedValue(new TypeError('Failed to fetch')))
  const outcome = await analyzeSource(request)
  expect(outcome.ok).toBe(false)
  if (outcome.ok) return
  expect(outcome.error.code).toBe('NETWORK_ERROR')
  expect(outcome.error.message).toContain('127.0.0.1:8080')
  expect(outcome.error.retryable).toBe(true)
})

test('an aborted request is reported as aborted', async () => {
  vi.stubGlobal('fetch', vi.fn().mockRejectedValue(new DOMException('aborted', 'AbortError')))
  const outcome = await analyzeSource(request, new AbortController().signal)
  expect(!outcome.ok && outcome.error.code).toBe('ABORTED')
})
