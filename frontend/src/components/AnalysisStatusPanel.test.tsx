import { cleanup, render, screen, within } from '@testing-library/react'
import { afterEach, expect, test } from 'vitest'
import { mockResults } from '@/services/mocks'
import { cleanComplete, mixedResult } from '@/test/results'
import type { AnalysisResult } from '@/types/contract'
import engineResults from '../../../docs/architecture/fixtures/engine-results.example.json'
import { AnalysisStatusPanel } from './AnalysisStatusPanel'

afterEach(cleanup)

const results: [string, AnalysisResult][] = [
  ['mixed', mixedResult],
  ['clean complete', cleanComplete],
  ...Object.entries(mockResults),
  ...engineResults.cases.map((c): [string, AnalysisResult] => [`engine ${c.name}`, c.result as AnalysisResult]),
]

test.each(results)('%s: status, every limitation and every rule that did not run', (_, result) => {
  render(<AnalysisStatusPanel result={result} />)
  const panel = within(screen.getByRole('region', { name: 'Analysis status' }))
  expect(panel.getByText(result.status)).toBeDefined()
  const executed = result.ruleStatuses.filter((r) => r.status === 'EXECUTED').length
  expect(panel.getByText(`${executed} of ${result.ruleStatuses.length} rules ran.`)).toBeDefined()

  const limitations = panel.queryByRole('list', { name: 'Limitations' })
  expect(limitations?.querySelectorAll('li').length ?? 0).toBe(result.limitations.length)
  for (const l of result.limitations) expect(limitations?.textContent).toContain(l.message)

  const notRun = result.ruleStatuses.filter((r) => r.status !== 'EXECUTED')
  const rules = panel.queryByRole('list', { name: 'Rules that did not run' })
  expect(rules?.querySelectorAll('li').length ?? 0).toBe(notRun.length)
  for (const r of notRun) expect(rules?.textContent).toContain(`${r.ruleId}${r.status}${r.reason}`)
})

test('each status is explained in words', () => {
  for (const [result, note] of [
    [cleanComplete, 'Every rule ran. This is not a proof that the code is correct.'],
    [mixedResult, 'Some rules did not run, so defects may be missing from this report.'],
    [mockResults.failed, 'No rule ran, so this report says nothing about the code.'],
  ] as const) {
    render(<AnalysisStatusPanel result={result} />)
    expect(screen.getByText(note)).toBeDefined()
    cleanup()
  }
})
