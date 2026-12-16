import { useEffect, useState } from 'react'
import { PageHeader } from '@/components/PageHeader'
import { SeverityBadge } from '@/components/StatusBadges'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Card } from '@/components/ui/card'
import { fetchRuleCatalog, type ClientError } from '@/services/api'
import { CATEGORIES, type Category, type RuleCatalogResponse } from '@/types/contract'

type CategoryFilter = Category | 'ALL'

export function RulesPage() {
  const [catalog, setCatalog] = useState<RuleCatalogResponse | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState<ClientError | null>(null)
  const [attempt, setAttempt] = useState(0)
  const [category, setCategory] = useState<CategoryFilter>('ALL')

  useEffect(() => {
    const controller = new AbortController()
    void fetchRuleCatalog(controller.signal).then((outcome) => {
      if (controller.signal.aborted) return
      setLoading(false)
      if (outcome.ok) {
        setCatalog(outcome.catalog)
        setError(null)
      } else {
        setCatalog(null)
        setError(outcome.error)
      }
    })
    return () => controller.abort()
  }, [attempt])

  const retry = () => {
    setLoading(true)
    setError(null)
    setAttempt((value) => value + 1)
  }

  const rules = catalog?.rules.filter((rule) => category === 'ALL' || rule.category === category) ?? []

  return (
    <>
      <PageHeader title="Rules">The read-only v1 rule catalog served by the local CodeGuard API.</PageHeader>
      <Card className="mb-4 border-amber-300 bg-amber-50 text-sm text-amber-950" aria-label="Catalog scope">
        Catalog entries define the frozen supported scope. Listing a rule does not mean it is currently implemented or that it ran in an analysis; check each analysis result for rule execution status and limitations.
      </Card>
      <div className="mb-4 flex flex-wrap gap-2" aria-label="Filter rules by category">
        {(['ALL', ...CATEGORIES] as CategoryFilter[]).map((value) => (
          <Button key={value} variant={category === value ? 'default' : 'outline'} aria-pressed={category === value} onClick={() => setCategory(value)}>
            {value === 'ALL' ? 'All categories' : value}
          </Button>
        ))}
      </div>
      {loading ? (
        <Card aria-live="polite">Loading the rule catalog…</Card>
      ) : error ? (
        <Card className="border-red-300" role="alert">
          <p className="font-medium">Could not load the rule catalog.</p>
          <p className="mt-1 text-sm text-muted-foreground">{error.message}</p>
          <Button className="mt-4" onClick={retry}>Retry</Button>
        </Card>
      ) : rules.length === 0 ? (
        <Card aria-live="polite">{catalog?.rules.length === 0 ? 'The API returned an empty rule catalog.' : `No ${category} rules are listed.`}</Card>
      ) : (
        <Card className="overflow-x-auto p-0 sm:p-0" aria-label="Rule catalog">
          <table className="w-full text-left text-sm">
            <thead className="border-b bg-muted text-xs text-muted-foreground">
              <tr>
                <th className="px-4 py-2">ID</th>
                <th className="px-4 py-2">Name</th>
                <th className="px-4 py-2">Category</th>
                <th className="px-4 py-2">Scope</th>
                <th className="px-4 py-2">Defaults</th>
                <th className="px-4 py-2">Threshold</th>
                <th className="px-4 py-2">Limitations</th>
              </tr>
            </thead>
            <tbody className="divide-y">
              {rules.map((r) => (
                <tr key={r.id}>
                  <td className="px-4 py-3 align-top font-mono text-xs">{r.id}<span className="mt-1 block text-muted-foreground">{r.requirementId}</span></td>
                  <td className="px-4 py-3 align-top font-medium">{r.name}</td>
                  <td className="px-4 py-3 align-top"><Badge>{r.category}</Badge></td>
                  <td className="min-w-64 px-4 py-3 align-top">{r.scope}</td>
                  <td className="px-4 py-3 align-top">
                    <SeverityBadge severity={r.defaultSeverity} />
                    <span className="mt-2 block text-xs">{r.defaultConfidence}</span>
                  </td>
                  <td className="whitespace-nowrap px-4 py-3 align-top">{r.threshold ?? 'None'}</td>
                  <td className="min-w-56 px-4 py-3 align-top text-muted-foreground">{r.limitations}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </Card>
      )}
    </>
  )
}
