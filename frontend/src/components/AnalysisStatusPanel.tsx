import { RuleStatusBadge, StatusBadge } from '@/components/StatusBadges'
import { buildReport } from '@/lib/report'
import type { AnalysisResult } from '@/types/contract'

/** COMPLETE/PARTIAL/FAILED with what it means, every limitation and every rule that did not run (CG-38). */
export function AnalysisStatusPanel({ result }: { result: AnalysisResult }) {
  const notRun = result.ruleStatuses.filter((r) => r.status !== 'EXECUTED')
  const executed = result.ruleStatuses.length - notRun.length

  return (
    <section aria-label="Analysis status" className="space-y-3 text-sm">
      <div className="flex flex-wrap items-center gap-2">
        <StatusBadge status={result.status} />
        <span>{buildReport(result).statusNote}</span>
        <span className="text-muted-foreground">
          {executed} of {result.ruleStatuses.length} rules ran.
        </span>
      </div>
      {result.limitations.length > 0 && (
        <div>
          <h2 className="font-medium">Limitations</h2>
          <ul className="list-disc space-y-1 pl-5 text-muted-foreground" aria-label="Limitations">
            {result.limitations.map((l, i) => (
              // The same code can appear twice with different messages (ANALYSIS_ENGINE.md), so it is not a key.
              <li key={`${l.code}-${i}`}>
                <span className="font-mono text-xs">{l.code}</span>: {l.message}
              </li>
            ))}
          </ul>
        </div>
      )}
      {notRun.length > 0 && (
        <div>
          <h2 className="font-medium">Rules that did not run</h2>
          <ul className="divide-y rounded-md border" aria-label="Rules that did not run">
            {notRun.map((r) => (
              <li key={r.ruleId} className="flex flex-wrap items-center gap-2 px-3 py-1.5">
                <span className="w-16 font-mono text-xs">{r.ruleId}</span>
                <RuleStatusBadge status={r.status} />
                <span className="text-muted-foreground">{r.reason}</span>
              </li>
            ))}
          </ul>
        </div>
      )}
    </section>
  )
}
