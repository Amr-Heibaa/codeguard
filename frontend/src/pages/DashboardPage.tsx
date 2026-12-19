import { useMemo, useState } from 'react'
import { Link, useNavigate } from 'react-router'
import { AnalysisStatusPanel } from '@/components/AnalysisStatusPanel'
import { DefectDetails } from '@/components/DefectDetails'
import { PageHeader } from '@/components/PageHeader'
import { ConfidenceBadge, SeverityBadge, SeverityBar } from '@/components/StatusBadges'
import { Button } from '@/components/ui/button'
import { Card } from '@/components/ui/card'
import { useAnalysis } from '@/hooks/analysis-context'
import { NO_FILTERS, facets, filterDefects, isFiltering, toggle, type DefectFilters } from '@/lib/filters'
import { buildReport, formatLocation } from '@/lib/report'
import { CATEGORIES, CONFIDENCES, SEVERITIES, type AnalysisResult, type RuleId, type Severity } from '@/types/contract'

const categoryLabels = { SYNTAX: 'Syntax', VARIABLE: 'Variables', LOGIC: 'Logic', QUALITY: 'Quality' } as const

export function DashboardPage() {
  const { result, pending, error } = useAnalysis()

  return (
    <>
      <PageHeader title="Dashboard">Counts and filters for the current analysis.</PageHeader>
      {result ? (
        // A new analysis starts with fresh filters.
        <ResultDashboard key={result.analysisId} result={result} />
      ) : (
        <Card>
          <p className="text-sm text-muted-foreground" role="status">
            {pending ? (
              'Analysis running… results appear here when it finishes.'
            ) : (
              <>
                No current result{error ? ` (${error.message})` : ''}. <Link to="/" className="underline">Run an analysis</Link> first.
              </>
            )}
          </p>
        </Card>
      )}
    </>
  )
}

function ResultDashboard({ result }: { result: AnalysisResult }) {
  const [filters, setFilters] = useState<DefectFilters>(NO_FILTERS)
  const [selectedId, setSelectedId] = useState<string | null>(null)
  const navigate = useNavigate()
  const all = useMemo(() => facets(result.defects), [result])
  const shown = useMemo(() => filterDefects(result.defects, filters), [result, filters])
  const { summary } = result
  // Details follow the filters: a finding that is filtered out is no longer selected.
  const selected = shown.find((d) => d.id === selectedId) ?? null

  return (
    <div className="space-y-4">
      <Card className="space-y-4">
        <section aria-label="Summary" className="space-y-4">
          <div className="flex flex-wrap items-center gap-2 text-sm">
            <span className="font-medium">{result.fileName}</span>
            <span data-testid="total">
              {summary.totalDefects} finding{summary.totalDefects === 1 ? '' : 's'}
            </span>
          </div>
          <SeverityChart counts={{ CRITICAL: summary.critical, HIGH: summary.high, MEDIUM: summary.medium, LOW: summary.low }} total={summary.totalDefects} />
          <AnalysisStatusPanel result={result} />
          <dl className="grid grid-cols-2 gap-2 sm:grid-cols-4" aria-label="By category">
            {CATEGORIES.map((c) => (
              <div key={c} className="rounded-md border px-3 py-2">
                <dt className="text-xs text-muted-foreground">{categoryLabels[c]}</dt>
                <dd className="text-lg font-semibold">{summary.byCategory[c]}</dd>
              </div>
            ))}
          </dl>
        </section>
      </Card>

      <Card className="space-y-4">
        <section aria-label="Filters" className="space-y-3">
          <FilterGroup legend="Severity">
            {SEVERITIES.map((s) => (
              <ToggleChip key={s} label={s} count={all.severity[s]} pressed={filters.severities.has(s)}
                onToggle={() => setFilters({ ...filters, severities: toggle(filters.severities, s) })} />
            ))}
          </FilterGroup>
          <FilterGroup legend="Category">
            {CATEGORIES.map((c) => (
              <ToggleChip key={c} label={categoryLabels[c]} count={all.category[c]} pressed={filters.categories.has(c)}
                onToggle={() => setFilters({ ...filters, categories: toggle(filters.categories, c) })} />
            ))}
          </FilterGroup>
          <FilterGroup legend="Confidence">
            {CONFIDENCES.map((c) => (
              <ToggleChip key={c} label={c === 'DEFINITE' ? 'Definite' : 'Potential'} count={all.confidence[c]} pressed={filters.confidences.has(c)}
                onToggle={() => setFilters({ ...filters, confidences: toggle(filters.confidences, c) })} />
            ))}
          </FilterGroup>
          <div className="flex flex-wrap items-end gap-3">
            <label className="flex flex-col gap-1 text-sm font-medium">
              Rule
              <select className="h-9 rounded-md border bg-background px-2 text-sm" value={filters.ruleId ?? ''}
                onChange={(e) => setFilters({ ...filters, ruleId: (e.target.value || null) as RuleId | null })}>
                <option value="">All rules</option>
                {all.rules.map(([id, n]) => (
                  <option key={id} value={id}>{`${id} (${n})`}</option>
                ))}
              </select>
            </label>
            <label className="flex flex-col gap-1 text-sm font-medium">
              Search
              <input type="search" className="h-9 w-56 rounded-md border bg-background px-3 text-sm" value={filters.text}
                placeholder="Title, description or rule" onChange={(e) => setFilters({ ...filters, text: e.target.value })} />
            </label>
            <Button variant="outline" disabled={!isFiltering(filters)} onClick={() => setFilters(NO_FILTERS)}>
              Reset filters
            </Button>
          </div>
        </section>
      </Card>

      <div className="grid gap-4 lg:grid-cols-[3fr_2fr]">
      <Card className="space-y-3">
        <section aria-label="Findings" className="space-y-3">
          <p className="text-sm text-muted-foreground" role="status" data-testid="shown">
            Showing {shown.length} of {result.defects.length} finding{result.defects.length === 1 ? '' : 's'}
          </p>
          {result.defects.length === 0 ? (
            <p className="text-sm">{buildReport(result).noFindingsMessage}</p>
          ) : shown.length === 0 ? (
            <p className="text-sm">No findings match the filters.</p>
          ) : (
            <ul className="divide-y rounded-md border text-sm">
              {shown.map((d) => (
                <li key={d.id}>
                  <button type="button" aria-pressed={d.id === selected?.id} onClick={() => setSelectedId(d.id)}
                    className={`flex w-full flex-wrap items-center gap-2 px-3 py-2 text-left focus-visible:ring-[3px] focus-visible:outline-none ${d.id === selected?.id ? 'bg-muted' : 'hover:bg-muted/60'}`}>
                    <SeverityBadge severity={d.severity} />
                    <ConfidenceBadge confidence={d.confidence} />
                    <span className="font-mono text-xs">{d.ruleId}</span>
                    <span className="flex-1">{d.title}</span>
                    <span className="text-muted-foreground">{formatLocation(d.location)}</span>
                  </button>
                </li>
              ))}
            </ul>
          )}
        </section>
      </Card>
      <Card>
        <section aria-label="Finding details">
          {selected ? (
            <DefectDetails defect={selected} onShowInEditor={(location) => void navigate('/', { state: { reveal: location } })} />
          ) : (
            <p className="text-sm text-muted-foreground">Select a finding to see its details and suggested fix.</p>
          )}
        </section>
      </Card>
      </div>
    </div>
  )
}

function SeverityChart({ counts, total }: { counts: Record<Severity, number>; total: number }) {
  return (
    <ul className="space-y-1" aria-label="By severity">
      {SEVERITIES.map((s) => (
        <li key={s} className="grid grid-cols-[6rem_1fr_2.5rem] items-center gap-2 text-sm">
          <span className="text-xs font-medium">{s}</span>
          <SeverityBar severity={s} share={total ? counts[s] / total : 0} />
          <span className="text-right tabular-nums" data-testid={`count-${s}`}>
            {counts[s]}
          </span>
        </li>
      ))}
    </ul>
  )
}

function FilterGroup({ legend, children }: { legend: string; children: React.ReactNode }) {
  return (
    <fieldset className="flex flex-wrap items-center gap-2">
      <legend className="mb-1 w-full text-sm font-medium">{legend}</legend>
      {children}
    </fieldset>
  )
}

function ToggleChip({ label, count, pressed, onToggle }: { label: string; count: number; pressed: boolean; onToggle: () => void }) {
  return (
    <button type="button" aria-pressed={pressed} onClick={onToggle}
      className={`h-8 rounded-full border px-3 text-sm transition-colors focus-visible:ring-[3px] focus-visible:outline-none ${pressed ? 'border-primary bg-primary text-primary-foreground' : 'bg-background hover:bg-muted'}`}>
      {label} <span className="tabular-nums opacity-75">{count}</span>
    </button>
  )
}
