import { useCallback, useEffect, useState } from 'react'
import { api } from './api.js'

const PRICE = /^\d{1,10}\.\d{2}$/

/** Publisher owner panel: stats, own games (all statuses), create, price/status edit. */
export default function Publisher() {
  const [publishers, setPublishers] = useState([])
  const [publisherId, setPublisherId] = useState('')
  const [games, setGames] = useState([])
  const [stats, setStats] = useState(null)
  const [genres, setGenres] = useState([])
  const [form, setForm] = useState({ title: '', price: '', genreIds: [] })
  const [prices, setPrices] = useState({})
  const [message, setMessage] = useState('')

  useEffect(() => {
    api('/api/publishers/mine').then((data) => {
      setPublishers(data.items)
      if (data.items.length) setPublisherId(data.items[0].publisherId)
    }).catch((failure) => setMessage(failure.message))
    api('/api/genres').then((data) => setGenres(data.items)).catch(() => setGenres([]))
  }, [])

  const load = useCallback(async () => {
    if (!publisherId) return
    try {
      const [page, summary] = await Promise.all([
        api(`/api/publishers/${publisherId}/games?size=100`),
        api(`/api/publishers/${publisherId}/stats`),
      ])
      setGames(page.items)
      setStats(summary)
    } catch (failure) {
      setMessage(failure.message)
    }
  }, [publisherId])

  useEffect(() => { load() }, [load])

  async function create(event) {
    event.preventDefault()
    if (!form.title.trim() || !PRICE.test(form.price)) {
      setMessage('Ad zorunlu; fiyat iki ondalıklı olmalı (ör. 19.99).')
      return
    }
    try {
      const game = await api(`/api/publishers/${publisherId}/games`, { method: 'POST', body: form })
      setMessage(`${game.title} eklendi.`)
      setForm({ title: '', price: '', genreIds: [] })
      await load()
    } catch (failure) {
      setMessage(failure.message)
    }
  }

  async function patch(game, body, done) {
    try {
      await api(`/api/publishers/${publisherId}/games/${game.gameId}`, { method: 'PATCH', body })
      setMessage(done)
      await load()
    } catch (failure) {
      setMessage(failure.message)
    }
  }

  function toggleGenre(genreId) {
    setForm((current) => ({
      ...current,
      genreIds: current.genreIds.includes(genreId)
        ? current.genreIds.filter((id) => id !== genreId)
        : [...current.genreIds, genreId],
    }))
  }

  if (!publishers.length) return null

  return (
    <section aria-label="Yayıncı paneli">
      <h2>Yayıncı paneli</h2>
      {publishers.length > 1 && (
        <select aria-label="Yayıncı" value={publisherId} onChange={(event) => setPublisherId(event.target.value)}>
          {publishers.map((p) => <option key={p.publisherId} value={p.publisherId}>{p.name}</option>)}
        </select>
      )}
      {stats && <p>Satış: {stats.salesCount} — brüt {stats.grossRevenue} — net {stats.netRevenue}</p>}
      {message && <p role="status">{message}</p>}
      <ul>
        {games.map((game) => (
          <li key={game.gameId}>
            {game.title} — {game.price} — {game.status}{' '}
            <button type="button" onClick={() => patch(game, { status: game.status === 'ACTIVE' ? 'INACTIVE' : 'ACTIVE' },
              `${game.title} ${game.status === 'ACTIVE' ? 'satıştan kaldırıldı' : 'satışa açıldı'}.`)}>
              {game.status === 'ACTIVE' ? 'Satıştan kaldır' : 'Satışa aç'}
            </button>{' '}
            <input aria-label={`${game.title} yeni fiyat`} placeholder="yeni fiyat" value={prices[game.gameId] || ''}
              onChange={(event) => setPrices({ ...prices, [game.gameId]: event.target.value })} />
            <button type="button" onClick={() => {
              const price = (prices[game.gameId] || '').trim()
              if (!PRICE.test(price)) { setMessage('Fiyat iki ondalıklı olmalı (ör. 19.99).'); return }
              patch(game, { price }, `${game.title} fiyatı ${price} oldu.`)
            }}>Fiyatı güncelle</button>
          </li>
        ))}
      </ul>
      <form onSubmit={create} aria-label="Yeni oyun">
        <input aria-label="Oyun adı" placeholder="Yeni oyun adı" value={form.title} maxLength={220}
          onChange={(event) => setForm({ ...form, title: event.target.value })} />
        <input aria-label="Fiyat" placeholder="19.99" value={form.price}
          onChange={(event) => setForm({ ...form, price: event.target.value.trim() })} />
        {genres.map((genre) => (
          <label key={genre.genreId}>
            <input type="checkbox" checked={form.genreIds.includes(genre.genreId)}
              onChange={() => toggleGenre(genre.genreId)} /> {genre.name}
          </label>
        ))}
        <button type="submit">Oyun ekle</button>
      </form>
    </section>
  )
}
