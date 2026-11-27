import { afterEach, beforeEach, expect, test, vi } from 'vitest'
import { cleanup, fireEvent, render, screen } from '@testing-library/react'
import AuthCard, { validate } from './AuthCard.jsx'
import { ApiError } from './api.js'

let calls
let registerResponse

function respond(body, status = 200) {
  return Promise.resolve({
    ok: status < 400, status, text: () => Promise.resolve(body === null ? '' : JSON.stringify(body)),
    json: () => Promise.resolve(body),
  })
}

beforeEach(() => {
  calls = []
  registerResponse = () => respond({ userId: '9', username: 'yeni' }, 201)
  vi.stubGlobal('fetch', vi.fn((url, options = {}) => {
    calls.push({ url, method: options.method || 'GET' })
    if (url === '/api/auth/csrf') return respond({ headerName: 'X-CSRF-TOKEN', token: 't' })
    if (url === '/api/auth/register') return registerResponse()
    if (url === '/api/auth/login') return respond({ code: 'INVALID_CREDENTIALS', message: 'Kullanıcı adı veya parola geçersiz.' }, 401)
    return respond(null, 404)
  }))
})

afterEach(() => { cleanup(); vi.unstubAllGlobals() })

function openRegister() {
  render(<AuthCard onLogin={() => {}} />)
  fireEvent.click(screen.getByRole('button', { name: /Kayıt ol/ }))
}

function fill(values) {
  for (const [label, value] of Object.entries(values)) {
    fireEvent.change(screen.getByLabelText(label), { target: { value } })
  }
  fireEvent.submit(screen.getByRole('button', { name: 'Kayıt ol' }).closest('form'))
}

test('alanların görünür etiketi ve kayıt ipuçları var', () => {
  openRegister()
  expect(screen.getByText('Kullanıcı adı', { selector: 'label' })).toBeTruthy()
  expect(screen.getByText('En az 8 karakter')).toBeTruthy()
  expect(screen.getByText('3–60 karakter')).toBeTruthy()
})

test('kısa parola ve hatalı e-posta istek atılmadan alanın altında gösterilir', async () => {
  openRegister()
  fill({ 'Kullanıcı adı': 'yunus', 'E-posta': 'yunus', Parola: 'kisa' })
  expect(await screen.findByText('Parola en az 8 karakter olmalı.')).toBeTruthy()
  expect(screen.getByText('Geçerli bir e-posta girin (ör. ad@ornek.com).')).toBeTruthy()
  expect(screen.getByLabelText('Parola').getAttribute('aria-invalid')).toBe('true')
  expect(calls.some((c) => c.url === '/api/auth/register')).toBe(false)
})

test('sunucunun alan hatası ilgili alanın altına yazılır', async () => {
  registerResponse = () => respond({ code: 'VALIDATION_ERROR', message: 'Geçersiz kayıt bilgileri.',
    details: { username: '3–60 karakterlik geçerli kullanıcı adı gerekli.' } }, 400)
  openRegister()
  fill({ 'Kullanıcı adı': 'yunus', 'E-posta': 'y@example.test', Parola: 'Parola1234' })
  expect(await screen.findByText('3–60 karakterlik geçerli kullanıcı adı gerekli.')).toBeTruthy()
  expect(screen.getByRole('alert').textContent).toBe('Lütfen işaretli alanları düzeltin.')
})

test('alınmış kullanıcı adı anlaşılır mesaj verir; başarılı kayıtta ad girişe taşınır', async () => {
  registerResponse = () => respond({ code: 'CONFLICT', message: 'Kayıt mevcut veya veri kısıtı ihlal edildi.' }, 409)
  openRegister()
  fill({ 'Kullanıcı adı': 'bob', 'E-posta': 'b@example.test', Parola: 'Parola1234' })
  expect((await screen.findByRole('alert')).textContent).toBe('Bu kullanıcı adı veya e-posta zaten kullanılıyor.')

  registerResponse = () => respond({ userId: '9', username: 'yeni' }, 201)
  fill({ 'Kullanıcı adı': 'yeni', 'E-posta': 'yeni@example.test', Parola: 'Parola1234' })
  expect((await screen.findByRole('status')).textContent).toMatch(/Kayıt oluşturuldu/)
  expect(screen.getByLabelText('Kullanıcı adı').value).toBe('yeni')
  expect(screen.getByLabelText('Parola').value).toBe('')
})

test('yanlış parola girişte hata olarak gösterilir', async () => {
  render(<AuthCard onLogin={() => {}} />)
  fireEvent.change(screen.getByLabelText('Kullanıcı adı'), { target: { value: 'bob' } })
  fireEvent.change(screen.getByLabelText('Parola'), { target: { value: 'yanlis-parola' } })
  fireEvent.submit(screen.getByRole('button', { name: 'Giriş' }).closest('form'))
  expect((await screen.findByRole('alert')).textContent).toBe('Kullanıcı adı veya parola geçersiz.')
})

test('validate ve ApiError alan ayrıntılarını korur', () => {
  expect(validate({ username: 'ab', password: 'x' }, 'login')).toEqual({ username: 'Kullanıcı adı 3–60 karakter olmalı.' })
  const error = new ApiError(400, { code: 'VALIDATION_ERROR', message: 'Geçersiz istek.', details: { price: 'Fiyat hatalı.' } })
  expect(error.message).toBe('Fiyat hatalı.')
  expect(error.details).toEqual({ price: 'Fiyat hatalı.' })
  expect(new ApiError(500, null).message).toMatch(/Sunucuya ulaşılamadı/)
})
