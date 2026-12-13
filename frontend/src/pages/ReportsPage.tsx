import { PageHeader } from '@/components/PageHeader'
import { StatusBadge } from '@/components/StatusBadges'
import { Card } from '@/components/ui/card'
import { useAnalysis } from '@/hooks/analysis-context'

export function ReportsPage() {
  const { result } = useAnalysis()

  return (
    <>
      <PageHeader title="Reports">Preview and export the current result as HTML or JSON (CG-47).</PageHeader>
      <Card>
        {result ? (
          <p className="flex items-center gap-2 text-sm">
            Report ready for <span className="font-medium">{result.fileName}</span>
            <StatusBadge status={result.status} />
          </p>
        ) : (
          <p className="text-sm text-muted-foreground">No current result to report.</p>
        )}
      </Card>
    </>
  )
}
