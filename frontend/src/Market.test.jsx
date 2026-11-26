import { afterEach, beforeEach, expect, test, vi } from 'vitest'
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import Market from './Market.jsx'

const ITEM = { inventoryItemId: '101', name: 'Vanguard Helmet', rarity: 'COMMON' }
const LISTING = {
  listingId: '5', inventoryItemId: '102', itemTypeName: 'Crystal Sword', price: '12.50',
  commissionRateLocked: '5.00', sellerId: '8',
}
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
    calls.push({ url, method: options.method || 'GET', body: options.body, headers: options.headers })
    if (url === '/api/auth/csrf') return respond({ headerName: 'X-CSRF-TOKEN', token: 't' })
    if (url.startsWith('/api/inventory')) return respond({ items: [ITEM], page: 0, size: 100, totalItems: 1 })
    if (url.startsWith('/api/market/listings') && options.method === 'GET') {
      return respond({ items: [LISTING], page: 0, size: 100, totalItems: 1 })
    }
    if (url === '/api/market/listings') return respond({}, 201)
    if (url.startsWith('/api/games')) return respond({ items: [{ gameId: '7', title: 'Star Game' }], page: 0, size: 100, totalItems: 1 })
    return respond(null, 204)
  }))
})

afterEach(() => { cleanup(); vi.unstubAllGlobals() })

test('envanter ve pazar gerçek API yanıtlarından listelenir', async () => {
  render(<Market user={{ userId: '8' }} />)
  expect(await screen.findByText(/Vanguard Helmet/)).toBeTruthy()
  expect(screen.getByText(/Crystal Sword — 12.50/)).toBeTruthy()
})

test('geçersiz fiyat istek göndermeden reddedilir', async () => {
  render(<Market user={{ userId: '8' }} />)
  fireEvent.change(await screen.findByLabelText('Vanguard Helmet fiyatı'), { target: { value: '12.5' } })
  fireEvent.click(screen.getByText('İlan ver'))
  expect((await screen.findByRole('alert')).textContent).toMatch(/iki ondalıklı/)
  expect(calls.some((call) => call.method === 'POST')).toBe(false)
})

test('ilan oluşturma fiyatı string ve CSRF header ile gönderir', async () => {
  render(<Market user={{ userId: '8' }} />)
  fireEvent.change(await screen.findByLabelText('Vanguard Helmet fiyatı'), { target: { value: '12.50' } })
  fireEvent.click(screen.getByText('İlan ver'))
  await waitFor(() => expect(calls.some((call) => call.method === 'POST')).toBe(true))
  const post = calls.find((call) => call.method === 'POST')
  expect(JSON.parse(post.body)).toEqual({ inventoryItemId: '101', price: '12.50' })
  expect(post.headers['X-CSRF-TOKEN']).toBe('t')
})

test('başkasının ilanı için satın alma isteği CSRF header ile gönderilir', async () => {
  render(<Market user={{ userId: '9' }} />)
  fireEvent.click(await screen.findByText('Satın al'))
  await waitFor(() => expect(calls.some((call) => call.url === '/api/market/listings/5/purchase')).toBe(true))
  const post = calls.find((call) => call.url === '/api/market/listings/5/purchase')
  expect(post.method).toBe('POST')
  expect(post.headers['X-CSRF-TOKEN']).toBe('t')
})

test('iptal düğmesi yalnız kendi ilanında görünür ve cancel çağırır', async () => {
  render(<Market user={{ userId: '8' }} />)
  fireEvent.click(await screen.findByText('İptal et'))
  await waitFor(() => expect(calls.some((call) => call.url === '/api/market/listings/5/cancel')).toBe(true))
  cleanup()
  render(<Market user={{ userId: '9' }} />)
  await screen.findByText(/Crystal Sword/)
  expect(screen.queryByText('İptal et')).toBeNull()
})

test('oyuna göre süzme gameId parametresiyle listeyi yeniden ister', async () => {
  render(<Market user={{ userId: '9' }} />)
  await screen.findByText(/Crystal Sword/)
  fireEvent.change(await screen.findByLabelText('Oyuna göre süz'), { target: { value: '7' } })
  await waitFor(() => expect(calls.some((call) => call.url === '/api/market/listings?size=100&gameId=7')).toBe(true))
})

test('yetersiz bakiye hata olarak (alert) gösterilir, başarı olarak değil', async () => {
  const base = globalThis.fetch
  vi.stubGlobal('fetch', vi.fn((url, options = {}) => {
    if (url === '/api/market/listings/5/purchase') {
      return respond({ code: 'INSUFFICIENT_FUNDS', message: 'Bakiye yetersiz.' }, 409)
    }
    return base(url, options)
  }))
  render(<Market user={{ userId: '9' }} />)
  fireEvent.click(await screen.findByText('Satın al'))
  const alert = await screen.findByRole('alert')
  expect(alert.textContent).toBe('Yetersiz bakiye.')
  expect(screen.queryByRole('status')).toBeNull()
})
