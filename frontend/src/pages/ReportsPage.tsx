import { useId, type ReactNode } from 'react'
import { Link } from 'react-router'
import { PageHeader } from '@/components/PageHeader'
import { RuleStatusBadge, SeverityBadge, StatusBadge } from '@/components/StatusBadges'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Card } from '@/components/ui/card'
import { useAnalysis } from '@/hooks/analysis-context'
import { buildReport, downloadReport, type ReportExportFormat } from '@/lib/report'
import type { AnalysisResult } from '@/types/contract'

export function ReportsPage() {
  const { result, pending, error } = useAnalysis()
  const canExport = result !== null && !pending
  const download = (format: ReportExportFormat) => {
    if (canExport) downloadReport(result, format)
  }

  return (
    <>
      <PageHeader title="Reports">Preview and export of the current analysis result.</PageHeader>
      <div className="mb-4 flex flex-wrap gap-2" aria-label="Report exports">
        <Button disabled={!canExport} onClick={() => download('html')}>Download HTML</Button>
        <Button disabled={!canExport} variant="outline" onClick={() => download('json')}>Download JSON</Button>
      </div>
      {result ? (
        <ReportPreview result={result} />
      ) : (
        <Card className="space-y-2 text-sm">
          {error && (
            <p role="alert" className="text-destructive">
              {error.message}
            </p>
          )}
          {pending ? (
            <p role="status">Analysis in progress…</p>
          ) : (
            <p className="text-muted-foreground">
              No current result to report. Changing the code or file name clears the previous one.{' '}
              <Link to="/" className="underline">
                Run an analysis
              </Link>
            </p>
          )}
        </Card>
      )}
    </>
  )
}

function ReportSection({ title, children }: { title: string; children: ReactNode }) {
  const id = useId()
  return (
    <Card aria-labelledby={id} className="space-y-3 text-sm wrap-anywhere">
      <h2 id={id} className="text-lg font-semibold">
        {title}
      </h2>
      {children}
    </Card>
  )
}

function ReportPreview({ result }: { result: AnalysisResult }) {
  const report = buildReport(result)

  return (
    <div className="space-y-4">
      <ReportSection title="Overview">
        <p className="flex flex-wrap items-center gap-2">
          <StatusBadge status={result.status} />
          <span>{report.statusNote}</span>
        </p>
        <dl className="grid gap-3 sm:grid-cols-2">
          {report.metadata.map(({ label, value }) => (
            <div key={label}>
              <dt className="text-muted-foreground">{label}</dt>
              <dd className="font-medium">{value}</dd>
            </div>
          ))}
        </dl>
      </ReportSection>

      {result.limitations.length > 0 && (
        <ReportSection title="Limitations">
          <ul className="list-disc space-y-1 pl-5">
            {result.limitations.map((l, i) => (
              <li key={i}>
                <span>{l.message}</span> <span className="font-mono text-xs text-muted-foreground">{l.code}</span>
              </li>
            ))}
          </ul>
        </ReportSection>
      )}

      <ReportSection title="Summary">
        <p>
          {result.summary.totalDefects} finding{result.summary.totalDefects === 1 ? '' : 's'}
        </p>
        {[report.severityCounts, report.categoryCounts].map((counts) => (
          <dl key={counts[0].label} className="grid grid-cols-2 gap-2 sm:grid-cols-4">
            {counts.map(({ label, count }) => (
              <div key={label} className="rounded-md border px-3 py-2">
                <dt className="text-xs text-muted-foreground">{label}</dt>
                <dd className="text-xl font-semibold">{count}</dd>
              </div>
            ))}
          </dl>
        ))}
      </ReportSection>

      <ReportSection title="Findings">
        {report.findings.length === 0 ? (
          <p className="text-muted-foreground">{report.noFindingsMessage}</p>
        ) : (
          <ol className="divide-y">
            {report.findings.map(({ defect, location, suggestedFix }) => (
              <li key={defect.id} className="space-y-2 py-3">
                <div className="flex flex-wrap items-center gap-2">
                  <SeverityBadge severity={defect.severity} />
                  <Badge>{defect.confidence}</Badge>
                  <Badge>{defect.category}</Badge>
                  <span className="font-mono text-xs">{defect.ruleId}</span>
                  <span className="text-muted-foreground">{location}</span>
                </div>
                <h3 className="font-medium">{defect.title}</h3>
                <p>{defect.description}</p>
                <p>
                  <span className="text-muted-foreground">Suggested fix:</span> {suggestedFix}
                </p>
              </li>
            ))}
          </ol>
        )}
      </ReportSection>

      <ReportSection title="Rule status">
        <table className="w-full text-left">
          <thead className="text-muted-foreground">
            <tr>
              <th scope="col" className="py-1 pr-4 font-medium">Rule</th>
              <th scope="col" className="py-1 pr-4 font-medium">Status</th>
              <th scope="col" className="py-1 font-medium">Reason</th>
            </tr>
          </thead>
          <tbody className="divide-y">
            {result.ruleStatuses.map((r) => (
              <tr key={r.ruleId}>
                <td className="py-1 pr-4 font-mono text-xs whitespace-nowrap">{r.ruleId}</td>
                <td className="py-1 pr-4">
                  <RuleStatusBadge status={r.status} />
                </td>
                <td className="py-1">{r.reason ?? '—'}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </ReportSection>
    </div>
  )
}
