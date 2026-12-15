import type { Defect, Severity, SourceLocation } from '@/types/contract'

/** Editor-neutral marker; CodeEditor maps it onto Monaco's IMarkerData. */
export interface EditorMarker {
  startLineNumber: number
  startColumn: number
  endLineNumber: number
  endColumn: number
  message: string
  severity: 'error' | 'warning' | 'info'
  code: string
}

const MARKER_SEVERITY: Record<Severity, EditorMarker['severity']> = {
  CRITICAL: 'error',
  HIGH: 'error',
  MEDIUM: 'warning',
  LOW: 'info',
}

/**
 * Monaco range for a contract location (1-based, UTF-16 columns, end exclusive — the same convention).
 * A zero-width location (javac parser errors) is widened by one column so it is visible.
 */
export function toRange(location: SourceLocation) {
  const empty = location.startLine === location.endLine && location.startColumn >= location.endColumn
  return {
    startLineNumber: location.startLine,
    startColumn: location.startColumn,
    endLineNumber: location.endLine,
    endColumn: empty ? location.startColumn + 1 : location.endColumn,
  }
}

/** One marker per defect with a known position; defects without one are listed, never placed. */
export function toMarkers(defects: readonly Defect[]): EditorMarker[] {
  return defects.flatMap((d) =>
    d.location
      ? [{ ...toRange(d.location), message: `${d.title}: ${d.description}`, severity: MARKER_SEVERITY[d.severity], code: d.ruleId }]
      : [],
  )
}
