import { describe, expect, test } from 'vitest'
import { MAX_SOURCE_BYTES, MAX_SOURCE_LINES } from '@/types/contract'
import { countLines, readJavaFile, utf8Bytes, validateFileName, validateSource } from './source-input'

describe('countLines (same rule as backend RequestValidator.countLines)', () => {
  test.each([
    ['', 0],
    ['a', 1],
    ['a\n', 1],
    ['a\nb', 2],
    ['a\r\nb\r\n', 2],
    ['a\rb', 2],
    ['a\n\n', 2],
    ['\n', 1],
  ])('%j has %i lines', (source, lines) => expect(countLines(source)).toBe(lines))
})

describe('validateFileName', () => {
  test.each(['Main.java', '_A1.java', '$x.java', `${'a'.repeat(100)}.java`])('accepts %s', (name) =>
    expect(validateFileName(name)).toBeNull(),
  )
  test.each(['', 'Main', 'Main.txt', '1Main.java', 'dir/Main.java', '../Main.java', 'My File.java', `${'a'.repeat(101)}.java`])(
    'rejects %j',
    (name) => expect(validateFileName(name)).not.toBeNull(),
  )
})

describe('validateSource', () => {
  test('empty and blank input are rejected', () => {
    expect(validateSource('')).toMatch(/first/)
    expect(validateSource('  \n\t')).toMatch(/first/)
  })

  test('byte limit boundary is UTF-8, not characters', () => {
    expect(validateSource('a'.repeat(MAX_SOURCE_BYTES))).toBeNull()
    expect(validateSource('a'.repeat(MAX_SOURCE_BYTES + 1))).toMatch(/128 KiB/)
    // 'é' is 2 bytes in UTF-8
    const half = 'é'.repeat(MAX_SOURCE_BYTES / 2)
    expect(utf8Bytes(half)).toBe(MAX_SOURCE_BYTES)
    expect(validateSource(half)).toBeNull()
    expect(validateSource(`${half}a`)).toMatch(/128 KiB/)
  })

  test('line limit boundary', () => {
    expect(validateSource('x\n'.repeat(MAX_SOURCE_LINES))).toBeNull()
    expect(validateSource('x\n'.repeat(MAX_SOURCE_LINES + 1))).toMatch(/5,000 lines/)
  })

  // CG-30 / TC-045: same boundary as the server (VariableWorkspaceIT.lineLimitBoundary), with and without a final terminator.
  test.each([
    ['LF', '\n'],
    ['CRLF', '\r\n'],
    ['CR', '\r'],
  ])('line limit boundary with %s', (_name, eol) => {
    expect(validateSource('x' + eol.repeat(MAX_SOURCE_LINES - 1))).toBeNull()
    expect(validateSource('x' + eol.repeat(MAX_SOURCE_LINES))).toBeNull()
    expect(validateSource('x' + eol.repeat(MAX_SOURCE_LINES) + 'x')).toMatch(/5,000 lines/)
    expect(validateSource('x' + eol.repeat(MAX_SOURCE_LINES + 1))).toMatch(/5,000 lines/)
  })

  test('ordinary Java is valid', () => {
    expect(validateSource('class A {}\n')).toBeNull()
  })
})

describe('readJavaFile', () => {
  const file = (parts: BlobPart[], name = 'Main.java') => new File(parts, name)

  test('reads a valid UTF-8 .java file and drops a BOM', async () => {
    const result = await readJavaFile(file([new Uint8Array([0xef, 0xbb, 0xbf]), 'class Main {}\n']))
    expect(result).toEqual({ ok: true, fileName: 'Main.java', source: 'class Main {}\n' })
  })

  test('rejects other extensions', async () => {
    expect(await readJavaFile(file(['x'], 'notes.txt'))).toEqual({ ok: false, error: 'Only .java files can be analyzed.' })
  })

  test('rejects oversized files without reading them', async () => {
    const big = file(['a'.repeat(MAX_SOURCE_BYTES + 1)])
    big.arrayBuffer = () => Promise.reject(new Error('should not be read'))
    expect(await readJavaFile(big)).toEqual({ ok: false, error: 'The file is larger than 128 KiB.' })
  })

  test('rejects invalid UTF-8', async () => {
    const result = await readJavaFile(file([new Uint8Array([0x63, 0x6c, 0xff, 0xfe])]))
    expect(result).toEqual({ ok: false, error: 'The file is not valid UTF-8 text.' })
  })

  test('reports a read failure', async () => {
    const broken = file(['class A {}'])
    broken.arrayBuffer = () => Promise.reject(new Error('disk'))
    const result = await readJavaFile(broken)
    expect(result.ok).toBe(false)
    expect(!result.ok && result.error).toMatch(/could not be read/)
  })

  test('rejects an empty file and too many lines', async () => {
    expect((await readJavaFile(file(['']))).ok).toBe(false)
    expect((await readJavaFile(file(['x\n'.repeat(MAX_SOURCE_LINES + 1)]))).ok).toBe(false)
  })
})
