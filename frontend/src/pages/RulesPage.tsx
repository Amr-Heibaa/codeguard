import { PageHeader } from '@/components/PageHeader'
import { SeverityBadge } from '@/components/StatusBadges'
import { Card } from '@/components/ui/card'
import { mockRuleCatalog } from '@/services/mocks'

export function RulesPage() {
  return (
    <>
      <PageHeader title="Rules">The read-only v1 rule catalog (mock data until CG-46 wires GET /api/v1/rules).</PageHeader>
      <Card className="overflow-x-auto p-0 sm:p-0">
        <table className="w-full text-left text-sm">
          <thead className="border-b bg-muted text-xs text-muted-foreground">
            <tr>
              <th className="px-4 py-2">ID</th>
              <th className="px-4 py-2">Name</th>
              <th className="px-4 py-2">Category</th>
              <th className="px-4 py-2">Default severity</th>
            </tr>
          </thead>
          <tbody className="divide-y">
            {mockRuleCatalog.rules.map((r) => (
              <tr key={r.id}>
                <td className="px-4 py-2 font-mono text-xs">{r.id}</td>
                <td className="px-4 py-2">{r.name}</td>
                <td className="px-4 py-2">{r.category}</td>
                <td className="px-4 py-2">
                  <SeverityBadge severity={r.defaultSeverity} />
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </Card>
    </>
  )
}
