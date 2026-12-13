import { cleanup, fireEvent, render, screen } from '@testing-library/react'
import { createMemoryRouter, RouterProvider } from 'react-router'
import { afterEach, expect, test } from 'vitest'
import { AnalysisProvider } from '@/hooks/AnalysisProvider'
import { routes } from '@/routes'
import { mockResults, mockRuleCatalog } from '@/services/mocks'

afterEach(cleanup)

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

test('nav links move between pages', () => {
  const router = renderAt('/')
  fireEvent.click(screen.getByRole('link', { name: 'Rules' }))
  expect(router.state.location.pathname).toBe('/rules')
  expect(screen.getAllByRole('row')).toHaveLength(mockRuleCatalog.rules.length + 1)
})

test('loading the mock result shows it on the dashboard and reports page', () => {
  const router = renderAt('/')
  expect(screen.queryByText(/No current result/)).toBeNull()
  fireEvent.click(screen.getByRole('button', { name: 'Load mock result' }))
  expect(router.state.location.pathname).toBe('/dashboard')
  for (const d of mockResults.partial.defects) expect(screen.getByText(d.title)).toBeDefined()
  fireEvent.click(screen.getByRole('link', { name: 'Reports' }))
  expect(screen.getByText(/Report ready for/)).toBeDefined()
})

test('dashboard without a result shows the empty state', () => {
  renderAt('/dashboard')
  expect(screen.getByText(/No current result/)).toBeDefined()
})
