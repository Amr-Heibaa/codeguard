import { act, cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { useEffect } from 'react'
import { createMemoryRouter, RouterProvider } from 'react-router'
import { afterEach, expect, test } from 'vitest'
import { AnalysisProvider } from '@/hooks/AnalysisProvider'
import { useAnalysis } from '@/hooks/analysis-context'
import { routes } from '@/routes'
import { mockResults } from '@/services/mocks'
import { SAMPLE_FILE_NAME, SAMPLE_SOURCE } from '@/services/sample'
import { MAX_SOURCE_LINES } from '@/types/contract'

afterEach(cleanup)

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
