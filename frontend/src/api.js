// Küçük REST istemcisi: aynı origin (/api, Vite proxy), session cookie + CSRF header.
let csrf = null

async function csrfToken(force = false) {
  if (!csrf || force) {
    const response = await fetch('/api/auth/csrf', { credentials: 'same-origin' })
    csrf = await response.json()
  }
  return csrf
}

/**
 * Error from the API. Validation errors carry per-field `details` ({field: message}); the message then
 * names what is wrong ("Parola 8–72 UTF-8 byte olmalı.") instead of only "Geçersiz istek.".
 */
export class ApiError extends Error {
  constructor(status, body) {
    const details = body?.details && typeof body.details === 'object' ? body.details : null
    const specific = details ? Object.values(details).join(' ') : ''
    const fallback = status >= 500 ? 'Sunucuya ulaşılamadı ya da sunucu hatası oluştu. Biraz sonra tekrar deneyin.' : `HTTP ${status}`
    super(specific || body?.message || fallback)
    this.status = status
    this.code = body?.code
    this.details = details || {}
  }
}

function parseBody(text) {
  if (!text) return null
  try {
    return JSON.parse(text)
  } catch {
    return null // e.g. an HTML error page from the dev proxy
  }
}

export async function api(path, { method = 'GET', body } = {}) {
  const headers = { Accept: 'application/json' }
  if (method !== 'GET') {
    const token = await csrfToken()
    headers[token.headerName] = token.token
  }
  if (body !== undefined) headers['Content-Type'] = 'application/json'
  const response = await fetch(path, {
    method,
    headers,
    credentials: 'same-origin',
    body: body === undefined ? undefined : JSON.stringify(body),
  })
  if (response.status === 204) return null
  const text = await response.text()
  const data = parseBody(text)
  if (!response.ok) throw new ApiError(response.status, data)
  return data
}

/** Giriş/çıkıştan sonra CSRF token yenilenir (docs/interfaces.md §2). */
export async function login(username, password) {
  const user = await api('/api/auth/login', { method: 'POST', body: { username, password } })
  csrf = null
  return user
}

export async function logout() {
  await api('/api/auth/logout', { method: 'POST' })
  csrf = null
}
