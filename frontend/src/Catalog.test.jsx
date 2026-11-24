import { afterEach, beforeEach, expect, test, vi } from 'vitest'
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import Catalog from './Catalog.jsx'

const GAME = { gameId: '7', title: 'Starfall', price: '49.90', publisherName: 'Nebula Works', coverUrl: null, status: 'ACTIVE' }
let calls
let gamesResponse
let purchaseResponse

function respond(body, status = 200) {
  return Promise.resolve({
    ok: status < 400, status, text: () => Promise.resolve(body === null ? '' : JSON.stringify(body)),
    json: () => Promise.resolve(body),
  })
}

beforeEach(() => {
  calls = []
  gamesResponse = () => respond({ items: [GAME], page: 0, size: 10, totalItems: 12 })
  purchaseResponse = () => respond({ purchaseId: '55', gameId: '7', pricePaid: '49.90' }, 201)
  vi.stubGlobal('fetch', vi.fn((url, options = {}) => {
    calls.push(options.method && options.method !== 'GET' ? `${options.method} ${url}` : url)
    if (url === '/api/genres') return respond({ items: [{ genreId: '3', name: 'RPG' }] })
    if (url.startsWith('/api/games?')) return gamesResponse(url)
    if (url === '/api/games/7') {
      return respond({ ...GAME, description: 'Uzay macerası', genres: [{ genreId: '3', name: 'RPG' }] })
    }
    if (url === '/api/games/8') return respond({ code: 'NOT_FOUND', message: 'Oyun bulunamadı.' }, 404)
    if (url === '/api/auth/csrf') return respond({ headerName: 'X-CSRF-TOKEN', token: 't' })
    if (url === '/api/games/7/purchase') return purchaseResponse()
    return respond(null, 404)
  }))
})

afterEach(() => { cleanup(); vi.unstubAllGlobals() })

test('katalog listesi, sayfa bilgisi ve detay gösterilir', async () => {
  render(<Catalog />)
  expect(await screen.findByText(/Nebula Works — 49.90/)).toBeTruthy()
  expect(screen.getByText(/Sayfa 1 \/ 2 \(12 oyun\)/)).toBeTruthy()
  expect(calls).toContain('/api/games?page=0&size=10')

  fireEvent.click(screen.getByRole('button', { name: 'Starfall' }))
  expect(await screen.findByText('Uzay macerası')).toBeTruthy()
  expect(screen.getByText('Türler: RPG')).toBeTruthy()
})

test('arama ve tür filtresi sayfayı sıfırlayarak sorguya eklenir', async () => {
  render(<Catalog />)
  await screen.findByText(/Nebula Works/)
  fireEvent.click(screen.getByRole('button', { name: 'Sonraki' }))
  await waitFor(() => expect(calls).toContain('/api/games?page=1&size=10'))

  await screen.findByRole('option', { name: 'RPG' })
  fireEvent.change(screen.getByLabelText('Tür'), { target: { value: '3' } })
  await waitFor(() => expect(calls).toContain('/api/games?page=0&size=10&genreId=3'))

  fireEvent.change(screen.getByLabelText('Oyun ara'), { target: { value: '  star ' } })
  fireEvent.click(screen.getByRole('button', { name: 'Ara' }))
  await waitFor(() => expect(calls).toContain('/api/games?page=0&size=10&q=star&genreId=3'))
})

test('boş sonuç ve hata durumları görünür', async () => {
  gamesResponse = () => respond({ items: [], page: 0, size: 10, totalItems: 0 })
  render(<Catalog />)
  expect(await screen.findByText('Oyun bulunamadı.')).toBeTruthy()
  cleanup()

  gamesResponse = () => respond({ code: 'VALIDATION_ERROR', message: 'Geçersiz istek.' }, 400)
  render(<Catalog />)
  expect((await screen.findByRole('alert')).textContent).toBe('Geçersiz istek.')
})

async function openDetail(user) {
  render(<Catalog user={user} />)
  fireEvent.click(await screen.findByRole('button', { name: 'Starfall' }))
  await screen.findByText('Uzay macerası')
}

test('giriş yapmamış kullanıcıya satın al butonu gösterilmez', async () => {
  await openDetail(null)
  expect(screen.queryByRole('button', { name: 'Satın al' })).toBeNull()
  expect(screen.getByText('Satın almak için giriş yapın.')).toBeTruthy()
})

test('satın alma CSRF ile POST edilir ve sonuç gösterilir', async () => {
  await openDetail({ userId: '8' })
  fireEvent.click(screen.getByRole('button', { name: 'Satın al' }))
  expect((await screen.findByRole('status')).textContent).toMatch(/Satın alındı: 49.90/)
  expect(calls).toContain('POST /api/games/7/purchase')
})

test('yetersiz bakiye ve sahiplik hataları anlaşılır mesaja çevrilir', async () => {
  purchaseResponse = () => respond({ code: 'INSUFFICIENT_FUNDS', message: 'Yetersiz bakiye.' }, 409)
  await openDetail({ userId: '8' })
  fireEvent.click(screen.getByRole('button', { name: 'Satın al' }))
  expect((await screen.findByRole('status')).textContent).toBe('Yetersiz bakiye.')

  purchaseResponse = () => respond({ code: 'ALREADY_OWNED', message: 'x' }, 409)
  fireEvent.click(screen.getByRole('button', { name: 'Satın al' }))
  await waitFor(() => expect(screen.getByRole('status').textContent).toBe('Bu oyuna zaten sahipsiniz.'))
})
