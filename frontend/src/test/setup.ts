// Monaco needs a real browser (canvas, workers, CSS), so under jsdom the editor is replaced by a
// plain textarea with the same props. Real Monaco is exercised by `npm run build` and the browser.
import { createElement } from 'react'
import { vi } from 'vitest'

vi.mock('@/components/CodeEditor', () => ({
  CodeEditor: ({ value, onChange }: { value: string; onChange: (value: string) => void }) =>
    createElement('textarea', {
      'aria-label': 'Java source',
      'data-testid': 'code-editor',
      value,
      onChange: (e: { target: { value: string } }) => onChange(e.target.value),
    }),
}))
