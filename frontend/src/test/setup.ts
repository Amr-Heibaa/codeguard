// Monaco needs a real browser (canvas, workers, CSS), so under jsdom the editor is replaced by a
// plain textarea with the same props. Real Monaco is exercised by `npm run build` and the browser.
// The stub records markers and the last revealed location in data attributes so pages can be tested.
import { createElement, useImperativeHandle, useState, type Ref } from 'react'
import { vi } from 'vitest'
import type { EditorMarker } from '@/lib/markers'
import type { SourceLocation } from '@/types/contract'

vi.mock('@/components/CodeEditor', () => ({
  CodeEditor: ({
    value,
    onChange,
    markers = [],
    reveal,
    ref,
  }: {
    value: string
    onChange: (value: string) => void
    markers?: EditorMarker[]
    reveal?: SourceLocation
    ref?: Ref<{ revealLocation: (location: SourceLocation) => void }>
  }) => {
    const [revealed, setRevealed] = useState('')
    useImperativeHandle(ref, () => ({
      revealLocation: (l: SourceLocation) => setRevealed(`${l.startLine}:${l.startColumn}`),
    }))
    return createElement('textarea', {
      'aria-label': 'Java source',
      'data-testid': 'code-editor',
      'data-markers': markers.map((m) => `${m.code}@${m.startLineNumber}:${m.startColumn}`).join(' '),
      'data-revealed': revealed || (reveal ? `${reveal.startLine}:${reveal.startColumn}` : ''),
      value,
      onChange: (e: { target: { value: string } }) => onChange(e.target.value),
    })
  },
}))
