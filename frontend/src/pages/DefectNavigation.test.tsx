import { act, cleanup, fireEvent, render, screen, within } from '@testing-library/react'
import { useEffect } from 'react'
import { createMemoryRouter, RouterProvider } from 'react-router'
import { afterEach, expect, test } from 'vitest'
import { AnalysisProvider } from '@/hooks/AnalysisProvider'
import { useAnalysis } from '@/hooks/analysis-context'
import { routes } from '@/routes'
import { mixedResult } from '@/test/results'

afterEach(cleanup)

let state: ReturnType<typeof useAnalysis>
function Spy() {
  const current = useAnalysis()
  useEffect(() => {
    state = current
  })
  return null
}

function renderApp() {
  const router = createMemoryRouter(routes, { initialEntries: ['/dashboard'] })
  render(
    <AnalysisProvider>
      <Spy />
      <RouterProvider router={router} />
    </AnalysisProvider>,
  )
  act(() => state.setResult(mixedResult))
  return router
}

const findings = () => within(screen.getByRole('region', { name: 'Findings' }))
const details = () => within(screen.getByRole('region', { name: 'Finding details' }))

test('selecting a finding shows its details; status stays visible with findings', () => {
  renderApp()
  expect(details().getByText(/Select a finding/)).toBeDefined()
  expect(screen.getByRole('region', { name: 'Analysis status' }).textContent).toContain('PARTIAL')

  const item = findings().getByRole('button', { name: /LOG-04/ })
  fireEvent.click(item)
  expect(item.getAttribute('aria-pressed')).toBe('true')
  expect(details().getByRole('heading', { name: 'Title LOG-04' })).toBeDefined()
  expect(details().getByText(/Potential finding/)).toBeDefined()
})

test('a selected finding that is filtered out is deselected', () => {
  renderApp()
  fireEvent.click(findings().getByRole('button', { name: /LOG-04/ }))
  fireEvent.click(within(screen.getByRole('group', { name: 'Severity' })).getByRole('button', { name: /^LOW/ }))
  expect(details().getByText(/Select a finding/)).toBeDefined()
})

test('show in editor opens the editor at the finding', () => {
  const router = renderApp()
  fireEvent.click(findings().getByRole('button', { name: /LOG-07/ }))
  fireEvent.click(details().getByRole('button', { name: 'Show in editor' }))
  expect(router.state.location.pathname).toBe('/')
  expect(screen.getByTestId('code-editor').dataset.revealed).toBe('8:5')
})

test('a finding without a location cannot be opened in the editor', () => {
  renderApp()
  fireEvent.click(findings().getByRole('button', { name: /LOG-03/ }))
  expect(details().queryByRole('button', { name: 'Show in editor' })).toBeNull()
})

test('after an edit the old result and its details are gone, and no stale position is revealed', () => {
  const router = renderApp()
  fireEvent.click(findings().getByRole('button', { name: /LOG-07/ }))
  act(() => state.setSourceCode('class Edited {}'))
  expect(screen.queryByRole('region', { name: 'Finding details' })).toBeNull()
  act(() => void router.navigate('/', { state: { reveal: mixedResult.defects[3].location } }))
  expect(screen.getByTestId('code-editor').dataset.revealed).toBe('')
})
