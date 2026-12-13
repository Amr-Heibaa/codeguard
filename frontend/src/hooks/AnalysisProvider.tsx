import { useMemo, useState, type ReactNode } from 'react'
import type { AnalysisResult } from '@/types/contract'
import { AnalysisContext } from './analysis-context'

export function AnalysisProvider({ children }: { children: ReactNode }) {
  const [fileName, setFileNameState] = useState('Main.java')
  const [sourceCode, setSourceCodeState] = useState('')
  const [result, setResult] = useState<AnalysisResult | null>(null)

  const value = useMemo(
    () => ({
      fileName,
      sourceCode,
      result,
      // Editing the input invalidates the snapshot so a stale result is never shown as current.
      setFileName: (next: string) => {
        setFileNameState(next)
        setResult(null)
      },
      setSourceCode: (next: string) => {
        setSourceCodeState(next)
        setResult(null)
      },
      setResult: (next: AnalysisResult | null) => setResult(next && Object.freeze(next)),
    }),
    [fileName, sourceCode, result],
  )

  return <AnalysisContext value={value}>{children}</AnalysisContext>
}
