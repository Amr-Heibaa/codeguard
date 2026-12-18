import { act, cleanup, fireEvent, render, screen, within } from '@testing-library/react'
import { useEffect } from 'react'
import { MemoryRouter } from 'react-router'
import { afterEach, expect, test, vi } from 'vitest'
import { AnalysisProvider } from '@/hooks/AnalysisProvider'
import { useAnalysis } from '@/hooks/analysis-context'
import { analyzeSource, type AnalyzeOutcome } from '@/services/api'
import { mockResults } from '@/services/mocks'
import { cleanComplete, mixedResult } from '@/test/results'
import { CATEGORIES, SEVERITIES, type AnalysisResult } from '@/types/contract'
import engineResults from '../../../docs/architecture/fixtures/engine-results.example.json'
import { DashboardPage } from './DashboardPage'

vi.mock('@/services/api', async (original) => ({
  ...(await original<typeof import('@/services/api')>()),
  analyzeSource: vi.fn(),
}))

afterEach(() => {
  cleanup()
  vi.mocked(analyzeSource).mockReset()
})

let state: ReturnType<typeof useAnalysis>
function Spy() {
  const current = useAnalysis()
  useEffect(() => {
    state = current
  })
  return null
}

function renderDashboard(result?: AnalysisResult) {
  render(
    <AnalysisProvider>
      <Spy />
      <MemoryRouter>
        <DashboardPage />
      </MemoryRouter>
    </AnalysisProvider>,
  )
  if (result) act(() => state.setResult(result))
}

const region = (name: string) => within(screen.getByRole('region', { name }))
const shownItems = () => region('Findings').queryAllByRole('listitem')
const chip = (group: string, name: RegExp) => within(screen.getByRole('group', { name: group })).getByRole('button', { name })

const results: [string, AnalysisResult][] = [
  ['mixed', mixedResult],
  ['clean complete', cleanComplete],
  ...Object.entries(mockResults),
  ...engineResults.cases.map((c): [string, AnalysisResult] => [`engine ${c.name}`, c.result as AnalysisResult]),
]

test.each(results)('%s: counts are the backend summary', (_, result) => {
  renderDashboard(result)
  const { summary } = result
  expect(screen.getByTestId('total').textContent).toBe(`${summary.totalDefects} finding${summary.totalDefects === 1 ? '' : 's'}`)
  const bySeverity = { CRITICAL: summary.critical, HIGH: summary.high, MEDIUM: summary.medium, LOW: summary.low }
  for (const s of SEVERITIES) expect(screen.getByTestId(`count-${s}`).textContent).toBe(String(bySeverity[s]))
  const categories = region('Summary').getByRole('list', { hidden: true, name: 'By severity' })
  expect(categories).toBeDefined()
  const dl = screen.getByLabelText('By category')
  for (const c of CATEGORIES) expect(dl.textContent).toContain(String(summary.byCategory[c]))
  expect(shownItems()).toHaveLength(result.defects.length)
})

test('combined filters show the matching subset and reset restores everything', () => {
  renderDashboard(mixedResult)
  fireEvent.click(chip('Severity', /^HIGH/))
  fireEvent.click(chip('Severity', /^MEDIUM/))
  expect(shownItems()).toHaveLength(4)
  fireEvent.click(chip('Category', /^Logic/))
  expect(shownItems()).toHaveLength(3)
  fireEvent.click(chip('Confidence', /^Potential/))
  expect(shownItems().map((li) => li.textContent)).toEqual([expect.stringContaining('LOG-04')])
  expect(chip('Confidence', /^Potential/).getAttribute('aria-pressed')).toBe('true')
  expect(screen.getByTestId('shown').textContent).toBe('Showing 1 of 6 findings')

  fireEvent.click(screen.getByRole('button', { name: 'Reset filters' }))
  expect(shownItems()).toHaveLength(6)
  expect(chip('Severity', /^HIGH/).getAttribute('aria-pressed')).toBe('false')
  expect((screen.getByRole('button', { name: 'Reset filters' }) as HTMLButtonElement).disabled).toBe(true)
})

test('rule and text filters narrow the list; no match is not the same as no findings', () => {
  renderDashboard(mixedResult)
  fireEvent.change(screen.getByLabelText('Rule'), { target: { value: 'LOG-07' } })
  expect(shownItems()).toHaveLength(1)
  fireEvent.change(screen.getByLabelText('Search'), { target: { value: 'nothing like this' } })
  expect(shownItems()).toHaveLength(0)
  expect(screen.getByText('No findings match the filters.')).toBeDefined()
})

test('filter chips show how many findings each option has', () => {
  renderDashboard(mixedResult)
  expect(chip('Severity', /^HIGH/).textContent).toBe('HIGH 2')
  expect(chip('Category', /^Quality/).textContent).toBe('Quality 1')
  expect(chip('Confidence', /^Definite/).textContent).toBe('Definite 4')
})

test('potential findings are labelled, not shown as definite', () => {
  renderDashboard(mixedResult)
  const item = shownItems().find((li) => li.textContent?.includes('LOG-04'))
  expect(item?.textContent).toContain('Potential')
  expect(item?.textContent).not.toContain('Definite')
})

test.each([
  [cleanComplete, 'No findings. Every rule ran.'],
  [{ ...cleanComplete, status: 'PARTIAL' as const }, 'No findings from the rules that ran.'],
  [mockResults.failed, 'No rule ran. This does not mean the code has no defects.'],
])('zero findings are worded by status (%#)', (result, text) => {
  renderDashboard(result)
  expect(screen.getByText(text)).toBeDefined()
  expect(screen.queryByText('No findings match the filters.')).toBeNull()
})

test('no result, a running analysis and a stale snapshot are never shown as current', async () => {
  renderDashboard()
  expect(screen.getByRole('status').textContent).toContain('No current result')

  act(() => state.setResult(mixedResult))
  expect(shownItems()).toHaveLength(6)
  act(() => state.setSourceCode('class Edited {}'))
  expect(screen.getByRole('status').textContent).toContain('No current result')
  expect(screen.queryByRole('region', { name: 'Findings' })).toBeNull()

  let finish: (o: AnalyzeOutcome) => void = () => {}
  vi.mocked(analyzeSource).mockReturnValue(new Promise((resolve) => (finish = resolve)))
  act(() => void state.analyze())
  expect(screen.getByRole('status').textContent).toContain('Analysis running')
  await act(async () => finish({ ok: true, result: cleanComplete }))
  expect(screen.getByText('No findings. Every rule ran.')).toBeDefined()
})

test('a new analysis starts with fresh filters', () => {
  renderDashboard(mixedResult)
  fireEvent.click(chip('Severity', /^LOW/))
  expect(shownItems()).toHaveLength(1)
  act(() => state.setResult({ ...mixedResult, analysisId: '00000000-0000-4000-8000-000000000099' }))
  expect(shownItems()).toHaveLength(6)
})
