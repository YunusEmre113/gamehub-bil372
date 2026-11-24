// Küçük REST istemcisi: aynı origin (/api, Vite proxy), session cookie + CSRF header.
let csrf = null

async function csrfToken(force = false) {
  if (!csrf || force) {
    const response = await fetch('/api/auth/csrf', { credentials: 'same-origin' })
    csrf = await response.json()
  }
  return csrf
}

export class ApiError extends Error {
  constructor(status, body) {
    super(body?.message || `HTTP ${status}`)
    this.status = status
    this.code = body?.code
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
  const data = text ? JSON.parse(text) : null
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
