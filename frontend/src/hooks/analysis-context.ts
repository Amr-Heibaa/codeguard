import { createContext, useContext } from 'react'
import type { ClientError } from '@/services/api'
import type { AnalysisResult } from '@/types/contract'

export interface AnalysisState {
  fileName: string
  sourceCode: string
  /** Snapshot for the current fileName/sourceCode; null once either changes (never shown stale). */
  result: AnalysisResult | null
  setFileName: (fileName: string) => void
  setSourceCode: (sourceCode: string) => void
  setResult: (result: AnalysisResult | null) => void
  /** True while a request for the current snapshot is in flight. */
  pending: boolean
  /** Last failure for the current snapshot (HTTP, network, or code edited during the request). */
  error: ClientError | null
  /** Sends an immutable snapshot of fileName/sourceCode; a superseded or stale response is dropped. */
  analyze: () => Promise<void>
}

export const AnalysisContext = createContext<AnalysisState | null>(null)

export function useAnalysis(): AnalysisState {
  const state = useContext(AnalysisContext)
  if (!state) throw new Error('useAnalysis must be used inside <AnalysisProvider>')
  return state
}
