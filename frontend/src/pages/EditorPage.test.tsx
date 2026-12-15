import { act, cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { useEffect } from 'react'
import { createMemoryRouter, RouterProvider } from 'react-router'
import { afterEach, expect, test, vi } from 'vitest'
import { AnalysisProvider } from '@/hooks/AnalysisProvider'
import { useAnalysis } from '@/hooks/analysis-context'
import { routes } from '@/routes'
import { analyzeSource, type AnalyzeOutcome, type ClientError } from '@/services/api'
import { mockResults } from '@/services/mocks'
import type { AnalysisResult } from '@/types/contract'
import { SAMPLE_FILE_NAME, SAMPLE_SOURCE } from '@/services/sample'
import { MAX_SOURCE_LINES } from '@/types/contract'

vi.mock('@/services/api', async (original) => ({
  ...(await original<typeof import('@/services/api')>()),
  analyzeSource: vi.fn(),
}))

afterEach(() => {
  cleanup()
  vi.mocked(analyzeSource).mockReset()
})

let state: ReturnType<typeof useAnalysis>
function Spy() {
  const current = useAnalysis()
  useEffect(() => {
    state = current
  })
  return null
}

function renderEditor() {
  render(
    <AnalysisProvider>
      <Spy />
      <RouterProvider router={createMemoryRouter(routes, { initialEntries: ['/'] })} />
    </AnalysisProvider>,
  )
}

const editor = () => screen.getByLabelText('Java source') as HTMLTextAreaElement
const fileNameInput = () => screen.getByLabelText('File name') as HTMLInputElement

async function upload(file: File) {
  await act(async () => {
    fireEvent.change(screen.getByTestId('file-input'), { target: { files: [file] } })
  })
}

test('typing updates the shared source snapshot and the size counter', () => {
  renderEditor()
  fireEvent.change(editor(), { target: { value: 'class A {}\nclass B {}\n' } })
  expect(state.sourceCode).toBe('class A {}\nclass B {}\n')
  expect(screen.getByTestId('source-size').textContent).toMatch(/^2 \/ 5,000 lines/)
})

test('sample loads a file name and code; clear empties the code', () => {
  renderEditor()
  fireEvent.click(screen.getByRole('button', { name: 'Load sample' }))
  expect(fileNameInput().value).toBe(SAMPLE_FILE_NAME)
  expect(editor().value).toBe(SAMPLE_SOURCE)
  expect(screen.getByText(/Input is valid/)).toBeDefined()

  fireEvent.click(screen.getByRole('button', { name: 'Clear' }))
  expect(editor().value).toBe('')
  expect(state.sourceCode).toBe('')
  expect((screen.getByRole('button', { name: 'Clear' }) as HTMLButtonElement).disabled).toBe(true)
})

test('editing the code invalidates an existing result (no stale snapshot)', () => {
  renderEditor()
  fireEvent.click(screen.getByRole('button', { name: 'Load sample' }))
  act(() => state.setResult(mockResults.partial))
  expect(state.result).not.toBeNull()
  fireEvent.change(editor(), { target: { value: `${SAMPLE_SOURCE}// edit\n` } })
  expect(state.result).toBeNull()
})

test('invalid file name is flagged', () => {
  renderEditor()
  fireEvent.change(fileNameInput(), { target: { value: 'my file.txt' } })
  expect(fileNameInput().getAttribute('aria-invalid')).toBe('true')
  expect(screen.getByText(/plain Java identifier/)).toBeDefined()
})

test('empty input is not reported as an error until something is typed, but is not ready', () => {
  renderEditor()
  expect(screen.queryAllByRole('alert')).toHaveLength(0)
  expect(screen.getByText(/Enter a valid file name and some Java code/)).toBeDefined()
})

test('too many lines are reported', () => {
  renderEditor()
  fireEvent.change(editor(), { target: { value: 'x\n'.repeat(MAX_SOURCE_LINES + 1) } })
  expect(screen.getByText(/more than 5,000 lines/)).toBeDefined()
})

test('uploading a valid .java file fills the name and the code', async () => {
  renderEditor()
  await upload(new File(['class Upload {}\n'], 'Upload.java'))
  await waitFor(() => expect(editor().value).toBe('class Upload {}\n'))
  expect(fileNameInput().value).toBe('Upload.java')
})

test('uploading an invalid file shows the error and keeps the current code', async () => {
  renderEditor()
  fireEvent.change(editor(), { target: { value: 'class Keep {}' } })
  await upload(new File(['hello'], 'notes.txt'))
  expect(await screen.findByText('Only .java files can be analyzed.')).toBeDefined()
  expect(editor().value).toBe('class Keep {}')

  await upload(new File([new Uint8Array([0xff, 0xfe, 0xfd])], 'Bad.java'))
  expect(await screen.findByText('The file is not valid UTF-8 text.')).toBeDefined()
})

// --- CG-29: Analyze, markers, navigation, errors ---

const located: AnalysisResult = {
  ...mockResults.partial,
  status: 'COMPLETE',
  limitations: [],
  summary: { ...mockResults.partial.summary, totalDefects: 2 },
  defects: [
    { ...mockResults.partial.defects[0], id: 'd1', ruleId: 'SYN-01', severity: 'CRITICAL', title: 'Missing semicolon',
      location: { startLine: 3, startColumn: 18, endLine: 3, endColumn: 18 } },
    { ...mockResults.partial.defects[0], id: 'd2', ruleId: 'VAR-02', severity: 'CRITICAL', title: 'Undefined variable',
      location: { startLine: 5, startColumn: 16, endLine: 5, endColumn: 17 } },
  ],
}

const failure = (code: ClientError['code'], httpStatus: number, message: string, retryable: boolean): AnalyzeOutcome => ({
  ok: false,
  error: { code, httpStatus, message, retryable },
})

const analyzeButton = () => screen.getByRole('button', { name: /^Analyz/ }) as HTMLButtonElement

function loadSampleAndAnalyze() {
  fireEvent.click(screen.getByRole('button', { name: 'Load sample' }))
  fireEvent.click(analyzeButton())
}

test('Analyze is disabled until the input is valid', () => {
  renderEditor()
  expect(analyzeButton().disabled).toBe(true)
  fireEvent.click(screen.getByRole('button', { name: 'Load sample' }))
  expect(analyzeButton().disabled).toBe(false)
})

test('Analyze sends the current input, shows pending, then the result with markers', async () => {
  let resolve!: (o: AnalyzeOutcome) => void
  vi.mocked(analyzeSource).mockReturnValueOnce(new Promise((r) => (resolve = r)))
  renderEditor()
  loadSampleAndAnalyze()

  expect(vi.mocked(analyzeSource).mock.calls[0][0]).toEqual({ fileName: SAMPLE_FILE_NAME, sourceCode: SAMPLE_SOURCE })
  expect(analyzeButton().textContent).toBe('Analyzing…')
  expect(analyzeButton().disabled).toBe(true)

  await act(async () => resolve({ ok: true, result: located }))
  expect(screen.getByText('COMPLETE')).toBeDefined()
  expect(screen.getByText(/2 findings/)).toBeDefined()
  expect(editor().dataset.markers).toBe('SYN-01@3:18 VAR-02@5:16')
})

test('clicking a finding navigates the editor to its location', async () => {
  vi.mocked(analyzeSource).mockResolvedValueOnce({ ok: true, result: located })
  renderEditor()
  loadSampleAndAnalyze()
  fireEvent.click(await screen.findByRole('button', { name: 'Line 5, col 16' }))
  expect(editor().dataset.revealed).toBe('5:16')
})

test('a finding with an unknown position is listed but never placed; partial limitations are shown', async () => {
  vi.mocked(analyzeSource).mockResolvedValueOnce({ ok: true, result: mockResults.partial })
  renderEditor()
  loadSampleAndAnalyze()
  expect(await screen.findByText('No position')).toBeDefined()
  expect(screen.getByText('PARTIAL')).toBeDefined()
  expect(screen.getByText(mockResults.partial.limitations[0].message)).toBeDefined()
  expect(editor().dataset.markers).toBe('')
})

test('429 busy shows the message and Try again recovers', async () => {
  vi.mocked(analyzeSource)
    .mockResolvedValueOnce(failure('ANALYZER_BUSY', 429, 'Another analysis is running.', true))
    .mockResolvedValueOnce({ ok: true, result: located })
  renderEditor()
  loadSampleAndAnalyze()
  expect((await screen.findByRole('alert')).textContent).toContain('Another analysis is running.')
  fireEvent.click(screen.getByRole('button', { name: 'Try again' }))
  await waitFor(() => expect(screen.getByText('COMPLETE')).toBeDefined())
  expect(screen.queryByText('Another analysis is running.')).toBeNull()
})

test('504 timeout shows that no partial result exists', async () => {
  vi.mocked(analyzeSource).mockResolvedValueOnce(failure('ANALYSIS_TIMEOUT', 504, 'Stopped after 10 seconds. No partial result.', true))
  renderEditor()
  loadSampleAndAnalyze()
  expect((await screen.findByRole('alert')).textContent).toContain('No partial result')
  expect(state.result).toBeNull()
})

test('editing during the request discards its result and says so', async () => {
  let resolve!: (o: AnalyzeOutcome) => void
  vi.mocked(analyzeSource).mockReturnValueOnce(new Promise((r) => (resolve = r)))
  renderEditor()
  loadSampleAndAnalyze()
  fireEvent.change(editor(), { target: { value: `${SAMPLE_SOURCE}// edit\n` } })
  expect(screen.getByRole('alert').textContent).toMatch(/changed during the analysis/)
  await act(async () => resolve({ ok: true, result: located }))
  expect(state.result).toBeNull()
  expect(screen.queryByText('COMPLETE')).toBeNull()
  expect(editor().dataset.markers).toBe('')
})
