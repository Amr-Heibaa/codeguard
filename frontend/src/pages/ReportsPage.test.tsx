import { act, cleanup, fireEvent, render, screen, within } from '@testing-library/react'
import { useEffect } from 'react'
import { MemoryRouter } from 'react-router'
import { afterEach, expect, test, vi } from 'vitest'
import { AnalysisProvider } from '@/hooks/AnalysisProvider'
import { useAnalysis } from '@/hooks/analysis-context'
import { analyzeSource, type AnalyzeOutcome } from '@/services/api'
import { mockResults } from '@/services/mocks'
import type { AnalysisResult } from '@/types/contract'
import engineResults from '../../../docs/architecture/fixtures/engine-results.example.json'
import actualComplete from '../../../samples/reports/CG-52-complete-api-response.json'
import actualPartial from '../../../samples/reports/CG-52-partial-api-response.json'
import { formatDuration, formatLocation, formatTimestamp } from '@/lib/report'
import { ReportsPage } from './ReportsPage'

// The illustrative v1 fixtures plus real analysis engine output (CG-18).
const results: [string, AnalysisResult][] = [
  ...Object.entries(mockResults),
  ...engineResults.cases.map((c): [string, AnalysisResult] => [`engine ${c.name}`, c.result as AnalysisResult]),
  ['actual API complete', actualComplete as AnalysisResult],
  ['actual API partial', actualPartial as AnalysisResult],
]

vi.mock('@/services/api', async (original) => ({
  ...(await original<typeof import('@/services/api')>()),
  analyzeSource: vi.fn(),
}))

afterEach(() => {
  cleanup()
  vi.mocked(analyzeSource).mockReset()
  vi.restoreAllMocks()
})

let state: ReturnType<typeof useAnalysis>
function Spy() {
  const current = useAnalysis()
  useEffect(() => {
    state = current
  })
  return null
}

function renderReport(result?: AnalysisResult) {
  render(
    <AnalysisProvider>
      <Spy />
      <MemoryRouter>
        <ReportsPage />
      </MemoryRouter>
    </AnalysisProvider>,
  )
  if (result) act(() => state.setResult(result))
}

const region = (name: string) => within(screen.getByRole('region', { name }))

test.each(results)('%s result: every section matches the response', (_, result) => {
  renderReport(result)

  const overview = region('Overview')
  expect(overview.getByText(result.status)).toBeDefined()
  for (const text of [result.fileName, result.analysisId, formatTimestamp(result.analyzedAt), formatDuration(result.durationMs)])
    expect(overview.getByText(text)).toBeDefined()

  const summary = region('Summary')
  const { critical, high, medium, low, byCategory } = result.summary
  for (const [label, count] of Object.entries({ CRITICAL: critical, HIGH: high, MEDIUM: medium, LOW: low, ...byCategory }))
    expect(summary.getByText(label).closest('div')?.textContent).toBe(`${label}${count}`)

  for (const l of result.limitations) expect(region('Limitations').getByText(l.message)).toBeDefined()

  const findings = region('Findings').queryAllByRole('listitem')
  expect(findings).toHaveLength(result.defects.length)
  result.defects.forEach((d, i) => {
    for (const text of [d.title, d.description, d.ruleId, formatLocation(d.location)])
      expect(findings[i].textContent).toContain(text)
  })

  const rows = region('Rule status').getAllByRole('row').slice(1)
  expect(rows.map((r) => within(r).getAllByRole('cell').map((c) => c.textContent))).toEqual(
    result.ruleStatuses.map((r) => [r.ruleId, r.status, r.reason ?? '—']),
  )
})

test('a finding shows its details, fix and known or unknown location', () => {
  const [defect] = mockResults.partial.defects
  const located = { ...defect, id: 'defect-2', location: { startLine: 4, startColumn: 9, endLine: 4, endColumn: 12 } }
  renderReport({ ...mockResults.partial, defects: [defect, { ...located, suggestedFix: null }] })

  const [unknown, known] = region('Findings').getAllByRole('listitem')
  for (const text of [defect.title, defect.description, defect.ruleId, defect.severity, defect.confidence, defect.category])
    expect(within(unknown).getByText(text)).toBeDefined()
  expect(unknown.textContent).toContain('Location unknown')
  expect(unknown.textContent).toContain(defect.suggestedFix)
  expect(known.textContent).toContain('Line 4, column 9')
  expect(known.textContent).toContain('No suggested fix')
})

test('limitations of a COMPLETE result are shown too', () => {
  renderReport({ ...mockResults.complete, limitations: [{ code: 'X', message: 'Something to know' }] })
  expect(region('Limitations').getByText('Something to know')).toBeDefined()
})

test('a long or markup-like message is rendered in full as inert, wrapping text', () => {
  const description = `<img src=x onerror=alert(1)>${'x'.repeat(5000)}`
  const [defect] = mockResults.partial.defects
  renderReport({ ...mockResults.partial, defects: [{ ...defect, description }] })
  expect(screen.getByText(description).closest('.wrap-anywhere')).not.toBeNull()
  expect(document.querySelector('img')).toBeNull()
})

test.each([
  ['source code', () => state.setSourceCode('class Edited {}')],
  ['file name', () => state.setFileName('Edited.java')],
])('changing the %s removes the report', (_, edit) => {
  const actual = actualComplete as AnalysisResult
  renderReport(actual)
  expect(region('Overview').getByText(actual.analysisId)).toBeDefined()
  act(edit)
  expect(screen.getByText(/No current result/)).toBeDefined()
  expect(screen.queryByRole('region', { name: 'Overview' })).toBeNull()
  expect(screen.queryByText(actual.analysisId)).toBeNull()
  expect((screen.getByRole('button', { name: 'Download HTML' }) as HTMLButtonElement).disabled).toBe(true)
  expect((screen.getByRole('button', { name: 'Download JSON' }) as HTMLButtonElement).disabled).toBe(true)
})

test('without a result it links to the editor', () => {
  renderReport()
  expect(screen.getByRole('link', { name: 'Run an analysis' }).getAttribute('href')).toBe('/')
  expect((screen.getByRole('button', { name: 'Download HTML' }) as HTMLButtonElement).disabled).toBe(true)
  expect((screen.getByRole('button', { name: 'Download JSON' }) as HTMLButtonElement).disabled).toBe(true)
})

test('the current result downloads HTML and JSON and revokes both object URLs', () => {
  const create = vi.fn().mockReturnValueOnce('blob:html').mockReturnValueOnce('blob:json')
  const revoke = vi.fn()
  Object.defineProperty(URL, 'createObjectURL', { configurable: true, value: create })
  Object.defineProperty(URL, 'revokeObjectURL', { configurable: true, value: revoke })
  const downloads: string[] = []
  vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(function (this: HTMLAnchorElement) {
    downloads.push(this.download)
  })
  renderReport({ ...mockResults.partial, fileName: 'Current.java' })

  fireEvent.click(screen.getByRole('button', { name: 'Download HTML' }))
  fireEvent.click(screen.getByRole('button', { name: 'Download JSON' }))

  expect(downloads).toEqual(['Current-codeguard-report.html', 'Current-codeguard-report.json'])
  expect(create).toHaveBeenCalledTimes(2)
  expect(revoke.mock.calls).toEqual([['blob:html'], ['blob:json']])
})

test('re-analysis hides the old report while running, then reports a failure', async () => {
  let finish!: (outcome: AnalyzeOutcome) => void
  vi.mocked(analyzeSource).mockReturnValueOnce(new Promise((resolve) => (finish = resolve)))
  renderReport(mockResults.complete)

  act(() => void state.analyze())
  expect(screen.getByText(/Analysis in progress/)).toBeDefined()
  expect(screen.queryByText(mockResults.complete.analysisId)).toBeNull()
  expect((screen.getByRole('button', { name: 'Download HTML' }) as HTMLButtonElement).disabled).toBe(true)

  await act(async () =>
    finish({ ok: false, error: { code: 'ANALYSIS_TIMEOUT', httpStatus: 504, message: 'Timed out.', retryable: true } }),
  )
  expect(screen.getByRole('alert').textContent).toBe('Timed out.')
  expect(screen.getByText(/No current result/)).toBeDefined()
})

test('late responses never bring back an outdated report', async () => {
  const finish: ((outcome: AnalyzeOutcome) => void)[] = []
  vi.mocked(analyzeSource).mockImplementation(() => new Promise((resolve) => finish.push(resolve)))
  const respond = (i: number, analysisId: string) =>
    act(async () => finish[i]({ ok: true, result: { ...mockResults.complete, analysisId } }))
  renderReport()

  act(() => void state.analyze())
  act(() => state.setSourceCode('class Edited {}'))
  await respond(0, 'before-edit')
  expect(screen.getByText(/No current result/)).toBeDefined()

  act(() => void state.analyze())
  act(() => void state.analyze())
  await respond(2, 'latest')
  await respond(1, 'superseded')
  expect(region('Overview').getByText('latest')).toBeDefined()
  expect(screen.queryByText(/before-edit|superseded/)).toBeNull()
})

test('markup in any free-text field is shown as text and creates no elements', () => {
  const evil = (field: string) => `${field}</p><script>x</script><img src=x onerror=x><a href="javascript:x">&lt;"'`
  const [defect] = mockResults.partial.defects
  renderReport({
    ...mockResults.partial,
    fileName: evil('file'),
    defects: [{ ...defect, title: evil('title'), description: evil('description'), suggestedFix: evil('fix') }],
    limitations: [{ code: evil('code'), message: evil('message') }],
    ruleStatuses: [{ ruleId: 'VAR-05', status: 'FAILED', reason: evil('reason') }],
  })
  for (const field of ['file', 'title', 'description', 'fix', 'code', 'message', 'reason'])
    expect(document.body.textContent).toContain(evil(field))
  expect(document.querySelector('script, img, a')).toBeNull()
})
