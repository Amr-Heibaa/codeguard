import { act, renderHook } from '@testing-library/react'
import { afterEach, expect, test, vi } from 'vitest'
import { useAnalysis } from './analysis-context'
import { AnalysisProvider } from './AnalysisProvider'
import { mockResults } from '@/services/mocks'
import { analyzeSource, type AnalyzeOutcome } from '@/services/api'

vi.mock('@/services/api', async (original) => ({
  ...(await original<typeof import('@/services/api')>()),
  analyzeSource: vi.fn(),
}))

test('editing the source or file name invalidates the current result', () => {
  const { result } = renderHook(useAnalysis, { wrapper: AnalysisProvider })
  act(() => result.current.setResult(mockResults.complete))
  expect(result.current.result).toBe(mockResults.complete)
  act(() => result.current.setSourceCode('class A {}'))
  expect(result.current.result).toBeNull()

  act(() => result.current.setResult(mockResults.complete))
  act(() => result.current.setFileName('A.java'))
  expect(result.current.result).toBeNull()
})

test('useAnalysis outside the provider fails loudly', () => {
  expect(() => renderHook(useAnalysis)).toThrow(/AnalysisProvider/)
})

// --- CG-29: sending the snapshot to the API ---

function deferred() {
  let resolve!: (outcome: AnalyzeOutcome) => void
  const promise = new Promise<AnalyzeOutcome>((r) => (resolve = r))
  return { promise, resolve }
}

const busy: AnalyzeOutcome = {
  ok: false,
  error: { code: 'ANALYZER_BUSY', httpStatus: 429, message: 'busy', retryable: true },
}

function setup() {
  const hook = renderHook(useAnalysis, { wrapper: AnalysisProvider })
  act(() => {
    hook.result.current.setFileName('A.java')
    hook.result.current.setSourceCode('class A {}')
  })
  return hook
}

afterEach(() => vi.mocked(analyzeSource).mockReset())

test('analyze sends an immutable snapshot, shows pending, then stores the result', async () => {
  const call = deferred()
  vi.mocked(analyzeSource).mockReturnValueOnce(call.promise)
  const { result } = setup()

  let done!: Promise<void>
  act(() => void (done = result.current.analyze()))
  expect(result.current.pending).toBe(true)
  const [snapshot, signal] = vi.mocked(analyzeSource).mock.calls[0]
  expect(snapshot).toEqual({ fileName: 'A.java', sourceCode: 'class A {}' })
  expect(Object.isFrozen(snapshot)).toBe(true)
  expect(signal).toBeInstanceOf(AbortSignal)

  await act(async () => {
    call.resolve({ ok: true, result: mockResults.partial })
    await done
  })
  expect(result.current.pending).toBe(false)
  expect(result.current.result).toEqual(mockResults.partial)
  expect(result.current.error).toBeNull()
})

test('editing during a request cancels it and its late result is never shown', async () => {
  const call = deferred()
  vi.mocked(analyzeSource).mockReturnValueOnce(call.promise)
  const { result } = setup()

  let done!: Promise<void>
  act(() => void (done = result.current.analyze()))
  const signal = vi.mocked(analyzeSource).mock.calls[0][1]!
  act(() => result.current.setSourceCode('class A { int x; }'))
  expect(signal.aborted).toBe(true)
  expect(result.current.pending).toBe(false)
  expect(result.current.error?.message).toMatch(/changed/)

  await act(async () => {
    call.resolve({ ok: true, result: mockResults.complete })
    await done
  })
  expect(result.current.result).toBeNull()
})

test('out-of-order responses: only the latest request wins', async () => {
  const first = deferred()
  const second = deferred()
  vi.mocked(analyzeSource).mockReturnValueOnce(first.promise).mockReturnValueOnce(second.promise)
  const { result } = setup()

  let a!: Promise<void>
  let b!: Promise<void>
  act(() => void (a = result.current.analyze()))
  act(() => void (b = result.current.analyze()))
  expect(vi.mocked(analyzeSource).mock.calls[0][1]!.aborted).toBe(true)

  await act(async () => {
    second.resolve({ ok: true, result: mockResults.complete })
    await b
  })
  await act(async () => {
    first.resolve({ ok: true, result: mockResults.failed })
    await a
  })
  expect(result.current.result).toEqual(mockResults.complete)
  expect(result.current.pending).toBe(false)
})

test('an error is kept for display and a retry can recover', async () => {
  vi.mocked(analyzeSource).mockResolvedValueOnce(busy).mockResolvedValueOnce({ ok: true, result: mockResults.complete })
  const { result } = setup()

  await act(() => result.current.analyze())
  expect(result.current.error).toEqual(busy.error)
  expect(result.current.result).toBeNull()

  await act(() => result.current.analyze())
  expect(result.current.error).toBeNull()
  expect(result.current.result).toEqual(mockResults.complete)
})

test('the stored result is frozen so pages cannot mutate it', async () => {
  vi.mocked(analyzeSource).mockResolvedValueOnce({ ok: true, result: structuredClone(mockResults.partial) })
  const { result } = setup()
  await act(() => result.current.analyze())
  expect(Object.isFrozen(result.current.result)).toBe(true)
})
