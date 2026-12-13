// Client-side checks for the editor input. They mirror the backend trust-boundary rules
// (RequestValidator / API_CONTRACT "Request validation") so the user sees problems before sending;
// the backend still validates every request.
import { MAX_SOURCE_BYTES, MAX_SOURCE_LINES } from '@/types/contract'

export const FILE_NAME_PATTERN = /^[A-Za-z_$][A-Za-z0-9_$]{0,99}\.java$/

/** Lines split on CRLF, CR or LF; a single trailing terminator does not start a new line (same as backend). */
export function countLines(source: string): number {
  if (source.length === 0) return 0
  const lines = source.split(/\r\n|\r|\n/).length
  return /[\r\n]$/.test(source) ? lines - 1 : lines
}

export function utf8Bytes(source: string): number {
  return new TextEncoder().encode(source).length
}

export function validateFileName(fileName: string): string | null {
  return FILE_NAME_PATTERN.test(fileName)
    ? null
    : 'File name must be a plain Java identifier ending in .java, for example Main.java.'
}

export function validateSource(source: string): string | null {
  if (source.trim().length === 0) return 'Paste, upload or type some Java code first.'
  if (utf8Bytes(source) > MAX_SOURCE_BYTES) return 'The source is larger than 128 KiB (UTF-8).'
  if (countLines(source) > MAX_SOURCE_LINES) return 'The source has more than 5,000 lines.'
  return null
}

export type ReadResult = { ok: true; fileName: string; source: string } | { ok: false; error: string }

/**
 * Reads an uploaded file as strict UTF-8 (a leading BOM is dropped). Rejects non-.java files,
 * files over the size limit before reading them, invalid UTF-8 and read failures.
 */
export async function readJavaFile(file: File): Promise<ReadResult> {
  if (!file.name.toLowerCase().endsWith('.java')) return { ok: false, error: 'Only .java files can be analyzed.' }
  if (file.size > MAX_SOURCE_BYTES) return { ok: false, error: 'The file is larger than 128 KiB.' }
  let bytes: ArrayBuffer
  try {
    bytes = await file.arrayBuffer()
  } catch {
    return { ok: false, error: 'The file could not be read. Try again or paste the code instead.' }
  }
  let source: string
  try {
    source = new TextDecoder('utf-8', { fatal: true }).decode(bytes)
  } catch {
    return { ok: false, error: 'The file is not valid UTF-8 text.' }
  }
  const error = validateSource(source)
  return error ? { ok: false, error } : { ok: true, fileName: file.name, source }
}
