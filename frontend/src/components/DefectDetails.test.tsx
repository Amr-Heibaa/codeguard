import { cleanup, fireEvent, render, screen } from '@testing-library/react'
import { afterEach, expect, test, vi } from 'vitest'
import { mixedResult } from '@/test/results'
import { DefectDetails } from './DefectDetails'

afterEach(cleanup)
const [syntax, unsafe, loop, , unknownLocation] = mixedResult.defects

test('shows title, description, rule, category, severity, confidence, location and fix', () => {
  render(<DefectDetails defect={syntax} onShowInEditor={() => {}} />)
  expect(screen.getByRole('heading', { name: syntax.title })).toBeDefined()
  for (const text of [syntax.description, 'SYN-01', 'Syntax', 'CRITICAL', 'Definite', 'Line 2, column 5', 'Fix 1'])
    expect(screen.getByText(text)).toBeDefined()
  expect(screen.queryByText(/Potential finding/)).toBeNull()
})

test('a potential finding says it may not be a defect', () => {
  render(<DefectDetails defect={unsafe} onShowInEditor={() => {}} />)
  expect(screen.getByText('Potential')).toBeDefined()
  expect(screen.getByText(/Potential finding: it may not be a defect/)).toBeDefined()
  expect(screen.queryByText('Definite')).toBeNull()
})

test('a missing fix is stated, not left blank', () => {
  render(<DefectDetails defect={loop} onShowInEditor={() => {}} />)
  expect(screen.getByText('No suggested fix')).toBeDefined()
})

test('show in editor passes the location; an unknown location offers no jump', () => {
  const show = vi.fn()
  render(<DefectDetails defect={syntax} onShowInEditor={show} />)
  fireEvent.click(screen.getByRole('button', { name: 'Show in editor' }))
  expect(show).toHaveBeenCalledWith(syntax.location)
  cleanup()

  render(<DefectDetails defect={unknownLocation} onShowInEditor={show} />)
  expect(screen.getByText('Location unknown')).toBeDefined()
  expect(screen.queryByRole('button', { name: 'Show in editor' })).toBeNull()
  expect(screen.getByText(/cannot be shown in the editor/)).toBeDefined()
})
