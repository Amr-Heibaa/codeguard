import { render, screen } from '@testing-library/react'
import { expect, test } from 'vitest'
import App from './App'

test('renders the CodeGuard heading', () => {
  render(<App />)
  expect(screen.getByRole('heading', { name: 'CG-13 deliberate failure' })).toBeDefined()
})
