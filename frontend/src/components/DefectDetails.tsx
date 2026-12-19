import { ConfidenceBadge, SeverityBadge } from '@/components/StatusBadges'
import { Button } from '@/components/ui/button'
import { formatLocation } from '@/lib/report'
import type { Defect, SourceLocation } from '@/types/contract'

const categoryLabels = { SYNTAX: 'Syntax', VARIABLE: 'Variables', LOGIC: 'Logic', QUALITY: 'Quality' } as const

/** Everything about one finding, with a jump to its position in the editor when it has one (CG-38). */
export function DefectDetails({ defect, onShowInEditor }: { defect: Defect; onShowInEditor: (location: SourceLocation) => void }) {
  const { location } = defect
  return (
    <article aria-labelledby="defect-title" className="space-y-3 text-sm">
      <h2 id="defect-title" className="text-base font-semibold">
        {defect.title}
      </h2>
      <div className="flex flex-wrap items-center gap-2">
        <SeverityBadge severity={defect.severity} />
        <ConfidenceBadge confidence={defect.confidence} />
        <span className="font-mono text-xs">{defect.ruleId}</span>
        <span className="text-muted-foreground">{categoryLabels[defect.category]}</span>
      </div>
      {defect.confidence === 'POTENTIAL' && (
        <p className="rounded-md border border-dashed border-violet-300 bg-violet-50 px-3 py-2 text-violet-900">
          Potential finding: it may not be a defect, because it depends on context the analyzer cannot see. Check it before changing the code.
        </p>
      )}
      <p className="whitespace-pre-line">{defect.description}</p>
      <dl className="grid grid-cols-[8rem_1fr] gap-x-3 gap-y-1">
        <dt className="text-muted-foreground">Location</dt>
        <dd>{formatLocation(location)}</dd>
        <dt className="text-muted-foreground">Suggested fix</dt>
        <dd>{defect.suggestedFix ?? 'No suggested fix'}</dd>
      </dl>
      {location ? (
        <Button variant="outline" onClick={() => onShowInEditor(location)}>
          Show in editor
        </Button>
      ) : (
        <p className="text-muted-foreground">The position is unknown, so this finding cannot be shown in the editor.</p>
      )}
    </article>
  )
}
