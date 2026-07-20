import type { AxiosResponse } from 'axios'

export type UnknownRecord = Record<string, unknown>

export function isRecord(value: unknown): value is UnknownRecord {
  return typeof value === 'object' && value !== null && !Array.isArray(value)
}

export function asRecord(value: unknown): UnknownRecord {
  return isRecord(value) ? value : {}
}

export function asNumber(value: unknown, fallback = 0): number {
  const parsed = Number(value)
  return Number.isFinite(parsed) ? parsed : fallback
}

export function asString(value: unknown, fallback = ''): string {
  return typeof value === 'string' ? value : value == null ? fallback : String(value)
}

export function asBoolean(value: unknown, fallback = false): boolean {
  if (typeof value === 'boolean') return value
  if (value === 1 || value === '1' || value === 'true') return true
  if (value === 0 || value === '0' || value === 'false') return false
  return fallback
}

export function asList<T>(value: unknown, keys: string[] = []): T[] {
  if (Array.isArray(value)) return value as T[]
  const record = asRecord(value)
  for (const key of keys) {
    if (Array.isArray(record[key])) return record[key] as T[]
  }
  return []
}

/** Axios 拦截器会把业务响应转换成 { code, message, data } 本身。 */
export async function unwrapData<T>(promise: Promise<unknown>): Promise<T> {
  const response = await promise
  return asRecord(response).data as T
}

export function responseBlob(response: AxiosResponse<Blob>): Blob {
  return response.data instanceof Blob ? response.data : new Blob([response.data])
}

export function responseFilename(response: AxiosResponse<Blob>, fallback: string): string {
  const disposition = asString(response.headers?.['content-disposition'])
  const utf8 = disposition.match(/filename\*=UTF-8''([^;]+)/i)?.[1]
  const plain = disposition.match(/filename="?([^";]+)"?/i)?.[1]
  const encoded = utf8 || plain
  if (!encoded) return fallback
  try {
    return decodeURIComponent(encoded)
  } catch {
    return encoded
  }
}

export function saveBlob(blob: Blob, filename: string): void {
  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = filename
  link.style.display = 'none'
  document.body.appendChild(link)
  link.click()
  link.remove()
  window.setTimeout(() => URL.revokeObjectURL(url), 1000)
}
