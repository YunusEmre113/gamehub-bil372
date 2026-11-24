import { afterEach, beforeEach, expect, test, vi } from 'vitest'
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import Publisher from './Publisher.jsx'
import Admin from './Admin.jsx'

let calls

function respond(body, status = 200) {
  return Promise.resolve({
    ok: status < 400, status, text: () => Promise.resolve(body === null ? '' : JSON.stringify(body)),
    json: () => Promise.resolve(body),
  })
}

const GAME = { gameId: '7', title: 'Starfall', price: '19.99', publisherName: 'Nebula', coverUrl: null, status: 'ACTIVE' }

beforeEach(() => {
  calls = []
  vi.stubGlobal('fetch', vi.fn((url, options = {}) => {
    const method = options.method || 'GET'
    calls.push({ url, method, body: options.body ? JSON.parse(options.body) : undefined })
    if (url === '/api/auth/csrf') return respond({ headerName: 'X-CSRF-TOKEN', token: 't' })
    if (url === '/api/publishers/mine') return respond({ items: [{ publisherId: '3', name: 'Nebula', status: 'ACTIVE' }] })
    if (url === '/api/genres') return respond({ items: [{ genreId: '1', name: 'RPG' }] })
    if (url.startsWith('/api/publishers/3/games?')) return respond({ items: [GAME], page: 0, size: 100, totalItems: 1 })
    if (url === '/api/publishers/3/stats') {
      return respond({ publisherId: '3', salesCount: 4, grossRevenue: '79.96', netRevenue: '55.97' })
    }
    if (url === '/api/publishers/3/games' && method === 'POST') return respond({ ...GAME, gameId: '8', title: 'Moonfall' }, 201)
    if (url === '/api/publishers/3/games/7' && method === 'PATCH') return respond({ ...GAME, status: 'INACTIVE' })
    if (url === '/api/admin/commissions' && method === 'GET') return respond({ gameRate: '30.00', marketRate: '5.00' })
    if (url === '/api/admin/commissions/GAME') return respond({ gameRate: '12.50', marketRate: '5.00' })
    if (url.startsWith('/api/admin/users?')) {
      return respond({ items: [
        { userId: '1', username: 'admin', email: 'a@x', loginEnabled: true, isAdmin: true, createdAt: 'x' },
        { userId: '8', username: 'player', email: 'p@x', loginEnabled: true, isAdmin: false, createdAt: 'x' },
        { userId: '2', username: 'SYSTEM', email: 's@x', loginEnabled: false, isAdmin: false, createdAt: 'x' },
      ], page: 0, size: 50, totalItems: 3 })
    }
    if (url === '/api/admin/users/8') return respond({ userId: '8', loginEnabled: false })
    if (url === '/api/admin/topups') return respond({ entryId: '99', targetUserId: '8', amount: '50.00', balance: '150.00' }, 201)
    return respond(null, 404)
  }))
})

afterEach(() => { cleanup(); vi.unstubAllGlobals() })

test('yayıncı paneli istatistik, oyun listesi ve yeni oyun gönderir', async () => {
  render(<Publisher />)
  expect(await screen.findByText(/Satış: 4 — brüt 79.96 — net 55.97/)).toBeTruthy()
  expect(screen.getByText(/Starfall — 19.99 — ACTIVE/)).toBeTruthy()

  fireEvent.click(screen.getByRole('button', { name: 'Satıştan kaldır' }))
  await waitFor(() => expect(calls.find((c) => c.method === 'PATCH')?.body).toEqual({ status: 'INACTIVE' }))

  fireEvent.change(screen.getByLabelText('Oyun adı'), { target: { value: 'Moonfall' } })
  fireEvent.change(screen.getByLabelText('Fiyat'), { target: { value: '9.99' } })
  fireEvent.click(await screen.findByLabelText(/RPG/))
  fireEvent.click(screen.getByRole('button', { name: 'Oyun ekle' }))
  await waitFor(() => expect(calls.find((c) => c.method === 'POST' && c.url === '/api/publishers/3/games')?.body)
    .toEqual({ title: 'Moonfall', price: '9.99', genreIds: ['1'] }))
})

test('yayıncı paneli hatalı fiyatı göndermez', async () => {
  render(<Publisher />)
  await screen.findByText(/Starfall/)
  fireEvent.change(screen.getByLabelText('Oyun adı'), { target: { value: 'X' } })
  fireEvent.change(screen.getByLabelText('Fiyat'), { target: { value: '9.9' } })
  fireEvent.click(screen.getByRole('button', { name: 'Oyun ekle' }))
  expect((await screen.findByRole('status')).textContent).toMatch(/iki ondalıklı/)
  expect(calls.some((c) => c.method === 'POST' && c.url === '/api/publishers/3/games')).toBe(false)
})

test('admin paneli komisyon, demo bakiye ve hesap kapatma çağrılarını yapar', async () => {
  render(<Admin user={{ userId: '1', isAdmin: true }} />)
  expect(await screen.findByText(/Oyun komisyonu: %30.00/)).toBeTruthy()

  fireEvent.change(screen.getByLabelText('Oyun komisyonu'), { target: { value: '12.50' } })
  fireEvent.click(screen.getAllByRole('button', { name: 'Kaydet' })[0])
  expect(await screen.findByText(/Oyun komisyonu: %12.50/)).toBeTruthy()

  // SYSTEM and the admin's own account have no toggle button; player does
  expect(screen.getAllByRole('button', { name: 'Kapat' })).toHaveLength(1)
  fireEvent.click(screen.getByRole('button', { name: 'Kapat' }))
  await waitFor(() => expect(calls.find((c) => c.url === '/api/admin/users/8')?.body).toEqual({ loginEnabled: false }))

  fireEvent.change(screen.getByLabelText('Hedef kullanıcı'), { target: { value: '8' } })
  fireEvent.change(screen.getByLabelText('Tutar'), { target: { value: '50.00' } })
  fireEvent.click(screen.getByRole('button', { name: 'Demo bakiye yükle' }))
  expect((await screen.findByRole('status')).textContent).toBe('Demo bakiye yüklendi: 50.00, yeni bakiye 150.00.')
  expect(screen.queryByRole('option', { name: 'SYSTEM' })).toBeNull()
})
