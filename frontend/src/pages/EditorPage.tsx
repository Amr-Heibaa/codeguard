import { useNavigate } from 'react-router'
import { PageHeader } from '@/components/PageHeader'
import { Button } from '@/components/ui/button'
import { Card } from '@/components/ui/card'
import { useAnalysis } from '@/hooks/analysis-context'
import { mockResults } from '@/services/mocks'

export function EditorPage() {
  const { setResult } = useAnalysis()
  const navigate = useNavigate()

  return (
    <>
      <PageHeader title="Editor">Paste or upload one Java file and run the analysis.</PageHeader>
      <Card className="space-y-4">
        <p className="text-sm text-muted-foreground">
          The Monaco editor and file input arrive in CG-28. Until the API is wired, load the contract mock result.
        </p>
        <Button
          onClick={() => {
            setResult(mockResults.partial)
            navigate('/dashboard')
          }}
        >
          Load mock result
        </Button>
      </Card>
    </>
  )
}
