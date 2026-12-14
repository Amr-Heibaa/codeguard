import { useRef, useState, type ChangeEvent } from 'react'
import { useNavigate } from 'react-router'
import { CodeEditor } from '@/components/CodeEditor'
import { PageHeader } from '@/components/PageHeader'
import { Button } from '@/components/ui/button'
import { Card } from '@/components/ui/card'
import { useAnalysis } from '@/hooks/analysis-context'
import { countLines, readJavaFile, utf8Bytes, validateFileName, validateSource } from '@/lib/source-input'
import { mockResults } from '@/services/mocks'
import { SAMPLE_FILE_NAME, SAMPLE_SOURCE } from '@/services/sample'
import { MAX_SOURCE_BYTES, MAX_SOURCE_LINES } from '@/types/contract'

export function EditorPage() {
  const { fileName, sourceCode, setFileName, setSourceCode, setResult } = useAnalysis()
  const navigate = useNavigate()
  const fileInput = useRef<HTMLInputElement>(null)
  const [uploadError, setUploadError] = useState<string | null>(null)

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

        <CodeEditor value={sourceCode} onChange={setSourceCode} />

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
        <p className="text-sm text-muted-foreground">
          {ready ? 'Input is valid.' : 'Enter a valid file name and some Java code to analyze.'} Sending it to the
          analyzer arrives in CG-29. Until then, the mock result below is contract mock data, not an analysis of this code.
        </p>
        <Button
          onClick={() => {
            setResult(mockResults.partial)
            navigate('/dashboard')
          }}
        >
          Load mock result
        </Button>
      </Card>
    </>
  )
}
