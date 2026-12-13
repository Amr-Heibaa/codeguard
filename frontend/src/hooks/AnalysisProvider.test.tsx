import { act, renderHook } from '@testing-library/react'
import { expect, test } from 'vitest'
import { useAnalysis } from './analysis-context'
import { AnalysisProvider } from './AnalysisProvider'
import { mockResults } from '@/services/mocks'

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
