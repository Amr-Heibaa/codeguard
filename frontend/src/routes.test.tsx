import { cleanup, fireEvent, render, screen } from '@testing-library/react'
import { createMemoryRouter, RouterProvider } from 'react-router'
import { afterEach, beforeEach, expect, test, vi } from 'vitest'
import { AnalysisProvider } from '@/hooks/AnalysisProvider'
import { routes } from '@/routes'
import { analyzeSource, fetchRuleCatalog } from '@/services/api'
import { mockResults, mockRuleCatalog } from '@/services/mocks'

vi.mock('@/services/api', async (original) => ({
  ...(await original<typeof import('@/services/api')>()),
  analyzeSource: vi.fn(),
  fetchRuleCatalog: vi.fn(),
}))

afterEach(cleanup)
beforeEach(() => vi.mocked(fetchRuleCatalog).mockResolvedValue({ ok: true, catalog: mockRuleCatalog }))

function renderAt(path: string) {
  const router = createMemoryRouter(routes, { initialEntries: [path] })
  render(
    <AnalysisProvider>
      <RouterProvider router={router} />
    </AnalysisProvider>,
  )
  return router
}

test.each([
  ['/', 'Editor'],
  ['/dashboard', 'Dashboard'],
  ['/rules', 'Rules'],
  ['/reports', 'Reports'],
])('route %s renders the %s page inside the shared layout', (path, title) => {
  renderAt(path)
  expect(screen.getByRole('heading', { level: 1, name: title })).toBeDefined()
  expect(screen.getByRole('link', { name: title }).getAttribute('aria-current')).toBe('page')
})

test('unknown paths redirect to the editor', () => {
  const router = renderAt('/nope')
  expect(router.state.location.pathname).toBe('/')
})

test('nav links move between pages', async () => {
  const router = renderAt('/')
  fireEvent.click(screen.getByRole('link', { name: 'Rules' }))
  expect(router.state.location.pathname).toBe('/rules')
  expect(await screen.findAllByRole('row')).toHaveLength(mockRuleCatalog.rules.length + 1)
})

test('an analysis result shows on the dashboard and reports page', async () => {
  vi.mocked(analyzeSource).mockResolvedValueOnce({ ok: true, result: mockResults.partial })
  const router = renderAt('/')
  fireEvent.click(screen.getByRole('button', { name: 'Load sample' }))
  fireEvent.click(screen.getByRole('button', { name: 'Analyze' }))
  fireEvent.click(await screen.findByRole('link', { name: 'Open dashboard' }))
  expect(router.state.location.pathname).toBe('/dashboard')
  for (const d of mockResults.partial.defects) expect(screen.getByText(d.title)).toBeDefined()
  fireEvent.click(screen.getByRole('link', { name: 'Reports' }))
  expect(screen.getByText(mockResults.partial.analysisId)).toBeDefined()
})

test('dashboard without a result shows the empty state', () => {
  renderAt('/dashboard')
  expect(screen.getByText(/No current result/)).toBeDefined()
})
