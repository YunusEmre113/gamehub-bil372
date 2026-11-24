import { afterEach, beforeEach, expect, test, vi } from 'vitest'
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import Library, { formatDuration } from './Library.jsx'

const GAME = { gameId: '7', title: 'Starfall', purchaseId: '55', purchasedAt: '2026-11-24T09:00:00Z', totalPlaySeconds: 5400 }
let calls
let startResponse
let libraryItems

function respond(body, status = 200) {
  return Promise.resolve({
    ok: status < 400, status, text: () => Promise.resolve(body === null ? '' : JSON.stringify(body)),
    json: () => Promise.resolve(body),
  })
}

beforeEach(() => {
  calls = []
  libraryItems = [GAME]
  startResponse = () => respond({ sessionId: '90', gameId: '7', startedAt: '2026-11-24T10:00:00Z', endedAt: null }, 201)
  vi.stubGlobal('fetch', vi.fn((url, options = {}) => {
    calls.push(options.method && options.method !== 'GET' ? `${options.method} ${url}` : url)
    if (url === '/api/auth/csrf') return respond({ headerName: 'X-CSRF-TOKEN', token: 't' })
    if (url.startsWith('/api/library')) return respond({ items: libraryItems, page: 0, size: 100, totalItems: 1 })
    if (url === '/api/games/7/sessions') return startResponse()
    if (url === '/api/sessions/90/stop') {
      return respond({ sessionId: '90', gameId: '7', startedAt: '2026-11-24T10:00:00Z',
        endedAt: '2026-11-24T10:45:00Z', durationSeconds: 2700 })
    }
    return respond(null, 404)
  }))
})

afterEach(() => { cleanup(); vi.unstubAllGlobals() })

test('süre biçimi saat ve dakika gösterir', () => {
  expect(formatDuration(5400)).toBe('1 sa 30 dk')
  expect(formatDuration(59)).toBe('0 dk')
})

test('kütüphane listelenir, Oyna ve Durdur oturumu açıp kapatır', async () => {
  render(<Library />)
  expect(await screen.findByText(/Starfall — toplam 1 sa 30 dk/)).toBeTruthy()

  fireEvent.click(screen.getByRole('button', { name: 'Oyna' }))
  expect(await screen.findByText(/Oynanıyor: Starfall/)).toBeTruthy()
  expect(screen.getByRole('button', { name: 'Oyna' }).disabled).toBe(true)
  expect(calls).toContain('POST /api/games/7/sessions')

  fireEvent.click(screen.getByRole('button', { name: 'Durdur' }))
  expect((await screen.findByRole('status')).textContent).toBe('Starfall oturumu kapandı: 45 dk.')
  expect(calls).toContain('POST /api/sessions/90/stop')
  await waitFor(() => expect(screen.queryByText(/Oynanıyor/)).toBeNull())
})

test('sayfa yenilendiğinde sunucudaki açık oturum için Durdur gösterilir', async () => {
  libraryItems = [{ ...GAME, openSessionId: '90' }]
  render(<Library />)
  expect(await screen.findByText(/Oynanıyor: Starfall/)).toBeTruthy()
  libraryItems = [GAME]
  fireEvent.click(screen.getByRole('button', { name: 'Durdur' }))
  expect((await screen.findByRole('status')).textContent).toBe('Starfall oturumu kapandı: 45 dk.')
  expect(calls).toContain('POST /api/sessions/90/stop')
})

test('açık oturum hatası anlaşılır mesaj gösterir', async () => {
  startResponse = () => respond({ code: 'SESSION_ALREADY_OPEN', message: 'x' }, 409)
  render(<Library />)
  const playButton = await screen.findByRole('button', { name: 'Oyna' })
  // another tab opened a session meanwhile: the refreshed list brings back Stop
  libraryItems = [{ ...GAME, openSessionId: '90' }]
  fireEvent.click(playButton)
  expect((await screen.findByRole('status')).textContent).toBe('Zaten açık bir oyun oturumunuz var; önce onu durdurun.')
  expect(await screen.findByRole('button', { name: 'Durdur' })).toBeTruthy()
})
