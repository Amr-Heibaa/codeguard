import { useMemo, useRef, useState, type ReactNode } from 'react'
import { analyzeSource, type ClientError } from '@/services/api'
import type { AnalysisResult } from '@/types/contract'
import { AnalysisContext } from './analysis-context'

const CHANGED_DURING_ANALYSIS: ClientError = {
  code: 'ABORTED',
  httpStatus: null,
  message: 'The code changed during the analysis, so that result was discarded. Analyze again.',
  retryable: true,
}

export function AnalysisProvider({ children }: { children: ReactNode }) {
  const [fileName, setFileNameState] = useState('Main.java')
  const [sourceCode, setSourceCodeState] = useState('')
  const [result, setResult] = useState<AnalysisResult | null>(null)
  const [pending, setPending] = useState(false)
  const [error, setError] = useState<ClientError | null>(null)
  // The one in-flight request; a response is applied only if it is still this one.
  const inFlight = useRef<{ id: number; controller: AbortController } | null>(null)
  const lastId = useRef(0)

  const value = useMemo(() => {
    function cancel(): boolean {
      const current = inFlight.current
      if (!current) return false
      current.controller.abort()
      inFlight.current = null
      setPending(false)
      return true
    }

    // Editing the input invalidates the snapshot so a stale result is never shown as current.
    function edited() {
      setResult(null)
      setError(cancel() ? CHANGED_DURING_ANALYSIS : null)
    }

    async function analyze() {
      cancel()
      const snapshot = Object.freeze({ fileName, sourceCode })
      const request = { id: ++lastId.current, controller: new AbortController() }
      inFlight.current = request
      setPending(true)
      setError(null)
      setResult(null)

      const outcome = await analyzeSource(snapshot, request.controller.signal)
      if (inFlight.current !== request) return // superseded, cancelled or out of order
      inFlight.current = null
      setPending(false)
      if (outcome.ok) setResult(Object.freeze(outcome.result))
      else setError(outcome.error)
    }

    return {
      fileName,
      sourceCode,
      result,
      pending,
      error,
      analyze,
      setFileName: (next: string) => {
        setFileNameState(next)
        edited()
      },
      setSourceCode: (next: string) => {
        setSourceCodeState(next)
        edited()
      },
      setResult: (next: AnalysisResult | null) => setResult(next && Object.freeze(next)),
    }
  }, [fileName, sourceCode, result, pending, error])

  return <AnalysisContext value={value}>{children}</AnalysisContext>
}
