import { Badge } from '@/components/ui/badge'
import type { AnalysisStatus, Confidence, RuleExecutionStatus, Severity } from '@/types/contract'

// One place for severity/status colours so every page renders them the same way.
const severityStyles: Record<Severity, string> = {
  CRITICAL: 'border-red-300 bg-red-100 text-red-900',
  HIGH: 'border-orange-300 bg-orange-100 text-orange-900',
  MEDIUM: 'border-amber-300 bg-amber-100 text-amber-900',
  LOW: 'border-sky-300 bg-sky-100 text-sky-900',
}

/** Bar colours for charts, matching the badges. */
const severityBarStyles: Record<Severity, string> = {
  CRITICAL: 'bg-red-500',
  HIGH: 'bg-orange-500',
  MEDIUM: 'bg-amber-400',
  LOW: 'bg-sky-400',
}

const confidenceStyles: Record<Confidence, string> = {
  DEFINITE: 'border-slate-300 bg-slate-100 text-slate-900',
  POTENTIAL: 'border-dashed border-violet-300 bg-violet-50 text-violet-900',
}

const statusStyles: Record<AnalysisStatus, string> = {
  COMPLETE: 'border-emerald-300 bg-emerald-100 text-emerald-900',
  PARTIAL: 'border-amber-300 bg-amber-100 text-amber-900',
  FAILED: 'border-red-300 bg-red-100 text-red-900',
}

const ruleStatusStyles: Record<RuleExecutionStatus, string> = {
  EXECUTED: statusStyles.COMPLETE,
  SKIPPED: statusStyles.PARTIAL,
  FAILED: statusStyles.FAILED,
}

export function SeverityBadge({ severity }: { severity: Severity }) {
  return <Badge className={severityStyles[severity]}>{severity}</Badge>
}

export function StatusBadge({ status }: { status: AnalysisStatus }) {
  return <Badge className={statusStyles[status]}>{status}</Badge>
}

export function RuleStatusBadge({ status }: { status: RuleExecutionStatus }) {
  return <Badge className={ruleStatusStyles[status]}>{status}</Badge>
}

/** POTENTIAL is drawn dashed and worded so it is never read as a definite defect. */
export function ConfidenceBadge({ confidence }: { confidence: Confidence }) {
  return (
    <Badge className={confidenceStyles[confidence]} title={confidence === 'POTENTIAL' ? 'May not be a defect: depends on context the analyzer cannot see' : 'Certain for the supported pattern'}>
      {confidence === 'POTENTIAL' ? 'Potential' : 'Definite'}
    </Badge>
  )
}

/** A horizontal bar for a severity's share of the findings; the count is shown next to it as text. */
export function SeverityBar({ severity, share }: { severity: Severity; share: number }) {
  return (
    <span className="h-3 rounded bg-muted" aria-hidden="true">
      <span className={`block h-3 rounded ${severityBarStyles[severity]}`} style={{ width: `${Math.round(share * 100)}%` }} />
    </span>
  )
}
