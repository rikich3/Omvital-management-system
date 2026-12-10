export class ApiError extends Error {
  constructor(public status: number, public code: string, message: string) { super(message) }
}

const TOKEN = 'oms.token'
export const tokenStore = {
  get: () => localStorage.getItem(TOKEN),
  set: (t: string) => localStorage.setItem(TOKEN, t),
  clear: () => localStorage.removeItem(TOKEN),
}

let sedeParam: number | null = null
/** Sede activa elegida por gerencia (las cajeras siempre quedan en la sede de su token). */
export const setSedeParam = (id: number | null) => { sedeParam = id }

let onUnauthorized: () => void = () => {}
export const setUnauthorizedHandler = (fn: () => void) => { onUnauthorized = fn }

type Query = Record<string, string | number | boolean | null | undefined>

function url(path: string, query?: Query, withSede = true) {
  const u = new URL('/api' + path, window.location.origin)
  if (withSede && sedeParam != null && !(query && 'sedeId' in query)) u.searchParams.set('sedeId', String(sedeParam))
  Object.entries(query ?? {}).forEach(([k, v]) => { if (v !== undefined && v !== null && v !== '') u.searchParams.set(k, String(v)) })
  return u.toString()
}

async function request<T>(method: string, path: string, body?: unknown, query?: Query): Promise<T> {
  const headers: Record<string, string> = {}
  const t = tokenStore.get()
  if (t) headers.Authorization = `Bearer ${t}`
  let payload: BodyInit | undefined
  if (body instanceof FormData) payload = body
  else if (body !== undefined) { headers['Content-Type'] = 'application/json'; payload = JSON.stringify(body) }
  const res = await fetch(url(path, query), { method, headers, body: payload })
  if (res.status === 401 && !path.startsWith('/auth/login')) onUnauthorized()
  if (!res.ok) {
    let code = 'HTTP-' + res.status, message = 'No se pudo completar la operación'
    try { const j = await res.json(); code = j.code ?? code; message = j.message ?? message } catch { /* sin cuerpo */ }
    throw new ApiError(res.status, code, message)
  }
  if (res.status === 204) return undefined as T
  const ct = res.headers.get('content-type') ?? ''
  return (ct.includes('json') ? res.json() : res.text()) as Promise<T>
}

export const api = {
  get: <T,>(p: string, q?: Query) => request<T>('GET', p, undefined, q),
  post: <T,>(p: string, b?: unknown, q?: Query) => request<T>('POST', p, b, q),
  put: <T,>(p: string, b?: unknown, q?: Query) => request<T>('PUT', p, b, q),
  patch: <T,>(p: string, b?: unknown, q?: Query) => request<T>('PATCH', p, b, q),
  del: <T,>(p: string, q?: Query) => request<T>('DELETE', p, undefined, q),
  /** Descarga binaria autenticada (Excel / PDF). */
  async download(path: string, filename: string, query?: Query) {
    const res = await fetch(url(path, query), { headers: { Authorization: `Bearer ${tokenStore.get()}` } })
    if (!res.ok) {
      let msg = 'No se pudo descargar el archivo', code = 'HTTP-' + res.status
      try { const j = await res.json(); msg = j.message ?? msg; code = j.code ?? code } catch { /* */ }
      throw new ApiError(res.status, code, msg)
    }
    const blob = await res.blob()
    const a = document.createElement('a')
    a.href = URL.createObjectURL(blob)
    a.download = filename
    a.click()
    setTimeout(() => URL.revokeObjectURL(a.href), 2000)
  },
}

export interface ApiMessage<T = unknown> { code: string; message: string; data: T }
