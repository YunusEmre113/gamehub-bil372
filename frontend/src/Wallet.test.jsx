import { afterEach, beforeEach, expect, test, vi } from 'vitest'
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import Wallet from './Wallet.jsx'

let calls

function respond(body, status = 200) {
  return Promise.resolve({
    ok: status < 400, status, text: () => Promise.resolve(body === null ? '' : JSON.stringify(body)),
    json: () => Promise.resolve(body),
  })
}

function entries(page, items, totalItems) {
  return { items, page, size: 10, totalItems }
}

const FIRST = [
  { entryId: '3', entryType: 'MARKET_TRADE', amountDelta: '-12.50', createdAt: '2026-11-25T10:00:00Z' },
  { entryId: '2', entryType: 'GAME_PURCHASE', amountDelta: '-19.99', createdAt: '2026-11-24T10:00:00Z' },
]

beforeEach(() => {
  calls = []
  vi.stubGlobal('fetch', vi.fn((url, options = {}) => {
    calls.push(url)
    if (url === '/api/wallet') return respond({ balance: '67.51' })
    if (url.startsWith('/api/wallet/entries?page=0')) return respond(entries(0, FIRST, 12))
    if (url.startsWith('/api/wallet/entries?page=1')) {
      return respond(entries(1, [{ entryId: '1', entryType: 'DEMO_TOPUP', amountDelta: '100.00', createdAt: '2026-11-23T10:00:00Z' }], 12))
    }
    return respond(null, 204)
  }))
})

afterEach(() => { cleanup(); vi.unstubAllGlobals() })

test('bakiye ve hareketler Türkçe etiketlerle listelenir', async () => {
  render(<Wallet />)
  expect(await screen.findByText('67.51')).toBeTruthy()
  expect(screen.getByText('Pazar işlemi')).toBeTruthy()
  expect(screen.getByText('Oyun satın alma')).toBeTruthy()
  expect(screen.getByText('-12.50')).toBeTruthy()
  expect(screen.getByText(/Sayfa 1 \/ 2/)).toBeTruthy()
})

test('sonraki sayfa ikinci sayfayı yükler', async () => {
  render(<Wallet />)
  await screen.findByText('67.51')
  fireEvent.click(screen.getByRole('button', { name: 'Sonraki' }))
  expect(await screen.findByText('Demo bakiye yükleme')).toBeTruthy()
  await waitFor(() => expect(calls.some((url) => url.startsWith('/api/wallet/entries?page=1'))).toBe(true))
})
