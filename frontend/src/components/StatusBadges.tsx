import { Badge } from '@/components/ui/badge'
import type { AnalysisStatus, RuleExecutionStatus, Severity } from '@/types/contract'

// One place for severity/status colours so every page renders them the same way.
const severityStyles: Record<Severity, string> = {
  CRITICAL: 'border-red-300 bg-red-100 text-red-900',
  HIGH: 'border-orange-300 bg-orange-100 text-orange-900',
  MEDIUM: 'border-amber-300 bg-amber-100 text-amber-900',
  LOW: 'border-sky-300 bg-sky-100 text-sky-900',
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
