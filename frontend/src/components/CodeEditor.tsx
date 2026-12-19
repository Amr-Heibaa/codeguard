// Monaco is bundled locally (no CDN loader): the editor core, the Java tokenizer and the editor
// worker come from the pinned monaco-editor package, so the app works offline (local-only, no remote services).
import Editor, { loader } from '@monaco-editor/react'
import { useEffect, useImperativeHandle, useState, type Ref } from 'react'
import * as monaco from 'monaco-editor/editor/editor.api'
import 'monaco-editor/languages/definitions/java/register'
import EditorWorker from 'monaco-editor/editor/editor.worker?worker'
import { toRange, type EditorMarker } from '@/lib/markers'
import type { SourceLocation } from '@/types/contract'

self.MonacoEnvironment = { getWorker: () => new EditorWorker() }
loader.config({ monaco })

const OWNER = 'codeguard'
const SEVERITY = {
  error: monaco.MarkerSeverity.Error,
  warning: monaco.MarkerSeverity.Warning,
  info: monaco.MarkerSeverity.Info,
} as const

export interface CodeEditorHandle {
  /** Scrolls to and selects a finding's location, and focuses the editor. */
  revealLocation: (location: SourceLocation) => void
}

interface CodeEditorProps {
  value: string
  onChange: (value: string) => void
  markers?: EditorMarker[]
  /** Revealed once the editor is ready, e.g. when arriving from the dashboard's "Show in editor" (CG-38). */
  reveal?: SourceLocation
  ref?: Ref<CodeEditorHandle>
}

export function CodeEditor({ value, onChange, markers = [], reveal, ref }: CodeEditorProps) {
  const [editor, setEditor] = useState<monaco.editor.IStandaloneCodeEditor | null>(null)

  useImperativeHandle(ref, () => ({ revealLocation: (location) => editor && revealIn(editor, location) }), [editor])

  useEffect(() => {
    if (editor && reveal) revealIn(editor, reveal)
  }, [editor, reveal])

  useEffect(() => {
    const model = editor?.getModel()
    if (!model) return
    monaco.editor.setModelMarkers(
      model,
      OWNER,
      markers.map((m) => ({ ...m, severity: SEVERITY[m.severity], source: 'CodeGuard' })),
    )
  }, [editor, markers, value])

  return (
    <div className="h-[60vh] min-h-80 overflow-hidden rounded-md border" data-testid="code-editor">
      <Editor
        language="java"
        value={value}
        onChange={(next) => onChange(next ?? '')}
        onMount={(instance) => setEditor(instance)}
        options={{
          lineNumbers: 'on',
          minimap: { enabled: false },
          scrollBeyondLastLine: false,
          automaticLayout: true,
          fontSize: 14,
          tabSize: 4,
        }}
        loading="Loading editor…"
      />
    </div>
  )
}

function revealIn(editor: monaco.editor.IStandaloneCodeEditor, location: SourceLocation) {
  const r = toRange(location)
  const range = new monaco.Range(r.startLineNumber, r.startColumn, r.endLineNumber, r.endColumn)
  editor.setSelection(range)
  editor.revealRangeInCenter(range)
  editor.focus()
}
