import { useMemo, useRef, useState, type ChangeEvent } from 'react'
import { Link, useLocation } from 'react-router'
import { CodeEditor, type CodeEditorHandle } from '@/components/CodeEditor'
import { PageHeader } from '@/components/PageHeader'
import { SeverityBadge, StatusBadge } from '@/components/StatusBadges'
import { Button } from '@/components/ui/button'
import { Card } from '@/components/ui/card'
import { useAnalysis } from '@/hooks/analysis-context'
import { toMarkers } from '@/lib/markers'
import { countLines, readJavaFile, utf8Bytes, validateFileName, validateSource } from '@/lib/source-input'
import { SAMPLE_FILE_NAME, SAMPLE_SOURCE } from '@/services/sample'
import { MAX_SOURCE_BYTES, MAX_SOURCE_LINES, type SourceLocation } from '@/types/contract'

export function EditorPage() {
  const { fileName, sourceCode, setFileName, setSourceCode, result, pending, error, analyze } = useAnalysis()
  const fileInput = useRef<HTMLInputElement>(null)
  const editorRef = useRef<CodeEditorHandle>(null)
  const markers = useMemo(() => toMarkers(result?.defects ?? []), [result])
  const [uploadError, setUploadError] = useState<string | null>(null)
  // "Show in editor" on the dashboard (CG-38) navigates here with the finding's location; only while its result is current.
  const navigationState = useLocation().state as { reveal?: SourceLocation } | null
  const reveal = result ? navigationState?.reveal : undefined

  const fileNameError = validateFileName(fileName)
  const sourceError = sourceCode.length > 0 ? validateSource(sourceCode) : null
  const ready = !fileNameError && !validateSource(sourceCode)

  async function onUpload(event: ChangeEvent<HTMLInputElement>) {
    const file = event.target.files?.[0]
    event.target.value = '' // allow choosing the same file again
    if (!file) return
    const read = await readJavaFile(file)
    if (!read.ok) {
      setUploadError(read.error)
      return
    }
    setUploadError(null)
    setFileName(read.fileName)
    setSourceCode(read.source)
  }

  return (
    <>
      <PageHeader title="Editor">Paste or upload one Java file and run the analysis.</PageHeader>
      <Card className="space-y-4">
        <div className="flex flex-wrap items-end gap-3">
          <label className="flex flex-col gap-1 text-sm font-medium">
            File name
            <input
              className="h-9 w-64 rounded-md border bg-background px-3 font-mono text-sm"
              value={fileName}
              onChange={(e) => setFileName(e.target.value)}
              aria-invalid={fileNameError !== null}
              aria-describedby="file-name-error"
              spellCheck={false}
            />
          </label>
          <Button variant="outline" onClick={() => fileInput.current?.click()}>
            Upload .java
          </Button>
          <input ref={fileInput} type="file" accept=".java" className="hidden" data-testid="file-input" onChange={onUpload} />
          <Button
            variant="outline"
            onClick={() => {
              setUploadError(null)
              setFileName(SAMPLE_FILE_NAME)
              setSourceCode(SAMPLE_SOURCE)
            }}
          >
            Load sample
          </Button>
          <Button
            variant="outline"
            disabled={sourceCode.length === 0}
            onClick={() => {
              setUploadError(null)
              setSourceCode('')
            }}
          >
            Clear
          </Button>
        </div>

        {fileNameError && (
          <p id="file-name-error" role="alert" className="text-sm text-destructive">
            {fileNameError}
          </p>
        )}
        {uploadError && (
          <p role="alert" className="text-sm text-destructive">
            {uploadError}
          </p>
        )}

        <CodeEditor ref={editorRef} value={sourceCode} onChange={setSourceCode} markers={markers} reveal={reveal} />

        <div className="flex flex-wrap items-center justify-between gap-2 text-sm">
          <span className="text-muted-foreground" data-testid="source-size">
            {countLines(sourceCode).toLocaleString('en-US')} / {MAX_SOURCE_LINES.toLocaleString('en-US')} lines ·{' '}
            {(utf8Bytes(sourceCode) / 1024).toFixed(1)} / {MAX_SOURCE_BYTES / 1024} KiB
          </span>
          {sourceError && (
            <span role="alert" className="text-destructive">
              {sourceError}
            </span>
          )}
        </div>
      </Card>

      <Card className="mt-4 space-y-3">
        <div className="flex flex-wrap items-center gap-3">
          <Button disabled={!ready || pending} onClick={() => void analyze()}>
            {pending ? 'Analyzing…' : 'Analyze'}
          </Button>
          {!ready && !pending && (
            <span className="text-sm text-muted-foreground">Enter a valid file name and some Java code to analyze.</span>
          )}
          {ready && !pending && !result && !error && <span className="text-sm text-muted-foreground">Input is valid.</span>}
        </div>

        {error && (
          <div role="alert" className="flex flex-wrap items-center gap-3 text-sm text-destructive">
            <span>{error.message}</span>
            {error.retryable && ready && !pending && (
              <Button variant="outline" onClick={() => void analyze()}>
                Try again
              </Button>
            )}
          </div>
        )}

        {result && (
          <section aria-label="Analysis result" className="space-y-3">
            <div className="flex flex-wrap items-center gap-3 text-sm">
              <StatusBadge status={result.status} />
              <span>
                {result.summary.totalDefects} finding{result.summary.totalDefects === 1 ? '' : 's'} in {result.fileName}
              </span>
              <Link to="/dashboard" className="underline">
                Open dashboard
              </Link>
            </div>
            {result.status !== 'COMPLETE' && result.limitations.length > 0 && (
              <ul className="list-disc space-y-1 pl-5 text-sm text-muted-foreground" aria-label="Limitations">
                {result.limitations.map((l) => (
                  <li key={l.code}>{l.message}</li>
                ))}
              </ul>
            )}
            {result.defects.length > 0 && (
              <ul className="divide-y rounded-md border text-sm" aria-label="Findings">
                {result.defects.map((d) => (
                  <li key={d.id} className="flex flex-wrap items-center gap-3 px-3 py-2">
                    <SeverityBadge severity={d.severity} />
                    <span className="font-mono text-xs">{d.ruleId}</span>
                    <span className="flex-1">{d.title}</span>
                    {d.location ? (
                      <Button variant="outline" onClick={() => d.location && editorRef.current?.revealLocation(d.location)}>
                        Line {d.location.startLine}, col {d.location.startColumn}
                      </Button>
                    ) : (
                      <span className="text-muted-foreground">No position</span>
                    )}
                  </li>
                ))}
              </ul>
            )}
          </section>
        )}
      </Card>
    </>
  )
}
