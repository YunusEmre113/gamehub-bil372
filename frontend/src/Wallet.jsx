import { useCallback, useEffect, useState } from 'react'
import { api } from './api.js'

const PAGE_SIZE = 10

const TYPES = {
  GAME_PURCHASE: 'Oyun satın alma',
  MARKET_TRADE: 'Pazar işlemi',
  DEMO_TOPUP: 'Demo bakiye yükleme',
}

function formatTime(iso) {
  const date = new Date(iso)
  return Number.isNaN(date.getTime()) ? iso : date.toLocaleString('tr-TR')
}

export default function Wallet() {
  const [wallet, setWallet] = useState(null)
  const [entries, setEntries] = useState(null)
  const [page, setPage] = useState(0)
  const [error, setError] = useState('')

  const load = useCallback(async () => {
    try {
      const [view, ledger] = await Promise.all([
        api('/api/wallet'),
        api(`/api/wallet/entries?page=${page}&size=${PAGE_SIZE}`),
      ])
      setWallet(view)
      setEntries(ledger)
      setError('')
    } catch (failure) {
      setError(failure.message || 'Cüzdan yüklenemedi.')
    }
  }, [page])

  useEffect(() => { load() }, [load])

  const lastPage = entries ? Math.max(0, Math.ceil(entries.totalItems / PAGE_SIZE) - 1) : 0

  return (
    <section aria-label="Cüzdan">
      <h2>Cüzdan</h2>
      {error && <p role="alert">{error}</p>}
      {wallet && <p>Bakiye: <strong>{wallet.balance}</strong></p>}
      {entries && entries.items.length === 0 && <p>Henüz hareket yok.</p>}
      {entries && entries.items.length > 0 && (
        <>
          <table>
            <thead>
              <tr><th>Tarih</th><th>Tür</th><th>Tutar</th></tr>
            </thead>
            <tbody>
              {entries.items.map((entry) => (
                <tr key={entry.entryId}>
                  <td>{formatTime(entry.createdAt)}</td>
                  <td>{TYPES[entry.entryType] || entry.entryType}</td>
                  <td>{entry.amountDelta}</td>
                </tr>
              ))}
            </tbody>
          </table>
          <p>
            <button type="button" disabled={page === 0} onClick={() => setPage(page - 1)}>Önceki</button>
            {' '}Sayfa {page + 1} / {lastPage + 1}{' '}
            <button type="button" disabled={page >= lastPage} onClick={() => setPage(page + 1)}>Sonraki</button>
          </p>
        </>
      )}
      <p><button type="button" onClick={load}>Yenile</button></p>
    </section>
  )
}
