import { Link } from 'react-router'
import { PageHeader } from '@/components/PageHeader'
import { SeverityBadge, StatusBadge } from '@/components/StatusBadges'
import { Card } from '@/components/ui/card'
import { useAnalysis } from '@/hooks/analysis-context'

export function DashboardPage() {
  const { result } = useAnalysis()

  return (
    <>
      <PageHeader title="Dashboard">Defects found in the current analysis. Filters arrive in CG-37.</PageHeader>
      {result ? (
        <Card className="space-y-4">
          <div className="flex flex-wrap items-center gap-2 text-sm">
            <span className="font-medium">{result.fileName}</span>
            <StatusBadge status={result.status} />
            <span className="text-muted-foreground">{result.summary.totalDefects} defects</span>
          </div>
          <ul className="divide-y">
            {result.defects.map((d) => (
              <li key={d.id} className="flex flex-wrap items-center gap-2 py-2 text-sm">
                <SeverityBadge severity={d.severity} />
                <span className="font-mono text-xs">{d.ruleId}</span>
                <span>{d.title}</span>
                <span className="text-muted-foreground">
                  {d.location ? `line ${d.location.startLine}` : 'location unknown'}
                </span>
              </li>
            ))}
          </ul>
        </Card>
      ) : (
        <Card>
          <p className="text-sm text-muted-foreground">
            No current result. <Link to="/" className="underline">Run an analysis</Link> first.
          </p>
        </Card>
      )}
    </>
  )
}
