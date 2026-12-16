import { cleanup, fireEvent, render, screen, within } from '@testing-library/react'
import { afterEach, expect, test, vi } from 'vitest'
import { RulesPage } from '@/pages/RulesPage'
import { fetchRuleCatalog, type RulesOutcome } from '@/services/api'
import { mockRuleCatalog } from '@/services/mocks'

vi.mock('@/services/api', async (original) => ({
  ...(await original<typeof import('@/services/api')>()),
  fetchRuleCatalog: vi.fn(),
}))

afterEach(() => {
  cleanup()
  vi.clearAllMocks()
})

test('loads all 21 registry-parity entries and displays every contracted field', async () => {
  vi.mocked(fetchRuleCatalog).mockResolvedValue({ ok: true, catalog: mockRuleCatalog })
  render(<RulesPage />)
  expect(screen.getByText(/Loading the rule catalog/)).toBeDefined()
  expect(await screen.findAllByRole('row')).toHaveLength(22)
  expect(screen.getByText(/does not mean it is currently implemented/)).toBeDefined()

  const duplicate = screen.getByText('QUAL-01').closest('tr')!
  for (const value of ['Duplicate code block', 'QUALITY', 'MEDIUM', 'DEFINITE', '>= 30 tokens', 'Lexical clones only']) {
    expect(within(duplicate).getByText(new RegExp(value.replace(/[>=]/g, '\\$&')))).toBeDefined()
  }
})

test.each([
  ['SYNTAX', 3],
  ['VARIABLE', 5],
  ['LOGIC', 7],
  ['QUALITY', 6],
] as const)('filters the catalog to %s rules', async (category, count) => {
  vi.mocked(fetchRuleCatalog).mockResolvedValue({ ok: true, catalog: mockRuleCatalog })
  render(<RulesPage />)
  await screen.findByText('SYN-01')
  fireEvent.click(screen.getByRole('button', { name: category }))
  expect(screen.getAllByRole('row')).toHaveLength(count + 1)
  expect(screen.getByRole('button', { name: category }).getAttribute('aria-pressed')).toBe('true')
})

test('shows an explicit empty state', async () => {
  vi.mocked(fetchRuleCatalog).mockResolvedValue({ ok: true, catalog: { rules: [] } })
  render(<RulesPage />)
  expect(await screen.findByText('The API returned an empty rule catalog.')).toBeDefined()
})

test('shows an actionable error and retries successfully', async () => {
  let finish!: (outcome: RulesOutcome) => void
  vi.mocked(fetchRuleCatalog)
    .mockResolvedValueOnce({ ok: false, error: { code: 'NETWORK_ERROR', httpStatus: null, message: 'Start the API, then try again.', retryable: true } })
    .mockImplementationOnce(() => new Promise((resolve) => { finish = resolve }))
  render(<RulesPage />)
  expect(await screen.findByRole('alert')).toBeDefined()
  fireEvent.click(screen.getByRole('button', { name: 'Retry' }))
  expect(screen.getByText(/Loading the rule catalog/)).toBeDefined()
  finish({ ok: true, catalog: mockRuleCatalog })
  expect(await screen.findByText('SYN-01')).toBeDefined()
  expect(fetchRuleCatalog).toHaveBeenCalledTimes(2)
})
