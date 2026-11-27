import { afterEach, beforeEach, expect, test, vi } from 'vitest'
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import App from './App.jsx'

let calls

function respond(body, status = 200) {
  return Promise.resolve({
    ok: status < 400, status, text: () => Promise.resolve(body === null ? '' : JSON.stringify(body)),
    json: () => Promise.resolve(body),
  })
}

beforeEach(() => {
  calls = []
  vi.stubGlobal('fetch', vi.fn((url, options = {}) => {
    calls.push({ url, method: options.method || 'GET', body: options.body })
    if (url === '/api/auth/csrf') return respond({ headerName: 'X-CSRF-TOKEN', token: 't' })
    if (url === '/api/auth/me') return respond({ code: 'UNAUTHORIZED', message: 'Giriş gerekli.' }, 401)
    if (url === '/api/auth/register') return respond({ userId: '9', username: 'yeni' }, 201)
    if (url.startsWith('/api/games')) return respond({ items: [], page: 0, size: 10, totalItems: 0 })
    if (url.startsWith('/api/genres')) return respond({ items: [] })
    return respond(null, 204)
  }))
})

afterEach(() => { cleanup(); vi.unstubAllGlobals() })

test('uygulama başlığını gösterir', () => {
  render(<App />)
  expect(screen.getByRole('heading', { name: 'GameHub' })).toBeTruthy()
})

test('kayıt formu doldurulur, istek gönderilir ve girişe dönülür', async () => {
  render(<App />)
  fireEvent.click(screen.getByRole('button', { name: /Kayıt ol/ }))
  fireEvent.change(screen.getByLabelText('Kullanıcı adı'), { target: { value: 'yeni' } })
  fireEvent.change(screen.getByLabelText('E-posta'), { target: { value: 'yeni@example.test' } })
  fireEvent.change(screen.getByLabelText('Parola'), { target: { value: 'GizliParola123' } })
  fireEvent.submit(screen.getByRole('button', { name: 'Kayıt ol' }).closest('form'))

  expect(await screen.findByText(/Kayıt oluşturuldu/)).toBeTruthy()
  const call = calls.find((c) => c.url === '/api/auth/register')
  expect(call.method).toBe('POST')
  expect(JSON.parse(call.body)).toEqual({ username: 'yeni', email: 'yeni@example.test', password: 'GizliParola123' })
  await waitFor(() => expect(screen.getByRole('button', { name: 'Giriş' })).toBeTruthy())
})

test('kayıttan girişe dönünce e-posta değeri parola alanına taşınmaz', async () => {
  render(<App />)
  fireEvent.click(screen.getByRole('button', { name: /Kayıt ol/ }))
  // real typing leaves the value in the DOM input (uncontrolled form)
  screen.getByLabelText('E-posta').value = 'yeni@example.test'
  screen.getByLabelText('Parola').value = 'GizliParola123'
  fireEvent.click(screen.getByRole('button', { name: 'Girişe dön' }))
  await waitFor(() => expect(screen.getByRole('button', { name: 'Giriş' })).toBeTruthy())
  expect(screen.getByLabelText('Parola').value).toBe('')
  expect(screen.getByLabelText('Kullanıcı adı').value).toBe('')
})
