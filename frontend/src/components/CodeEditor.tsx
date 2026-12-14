// Monaco is bundled locally (no CDN loader): the editor core, the Java tokenizer and the editor
// worker come from the pinned monaco-editor package, so the app works offline (local-only, no remote services).
import Editor, { loader } from '@monaco-editor/react'
import * as monaco from 'monaco-editor/editor/editor.api'
import 'monaco-editor/languages/definitions/java/register'
import EditorWorker from 'monaco-editor/editor/editor.worker?worker'

self.MonacoEnvironment = { getWorker: () => new EditorWorker() }
loader.config({ monaco })

export function CodeEditor({ value, onChange }: { value: string; onChange: (value: string) => void }) {
  return (
    <div className="h-[60vh] min-h-80 overflow-hidden rounded-md border" data-testid="code-editor">
      <Editor
        language="java"
        value={value}
        onChange={(next) => onChange(next ?? '')}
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
