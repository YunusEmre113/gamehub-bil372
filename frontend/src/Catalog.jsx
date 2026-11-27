import { useEffect, useState } from 'react'
import { api } from './api.js'

const PAGE_SIZE = 10

function errorText(error) {
  return error?.message || 'Katalog yüklenemedi.'
}

const PURCHASE_ERRORS = {
  ALREADY_OWNED: 'Bu oyuna zaten sahipsiniz.',
  INSUFFICIENT_FUNDS: 'Yetersiz bakiye.',
  NOT_FOUND: 'Oyun artık satışta değil.',
}

function GameDetail({ gameId, onClose, user, onChange }) {
  const [game, setGame] = useState(null)
  const [error, setError] = useState('')
  const [message, setMessage] = useState('')
  const [buying, setBuying] = useState(false)

  async function buy() {
    setBuying(true)
    setMessage('')
    try {
      const receipt = await api(`/api/games/${gameId}/purchase`, { method: 'POST' })
      setMessage(`Satın alındı: ${receipt.pricePaid}. Oyun kütüphanenize eklendi.`)
      onChange?.()
    } catch (failure) {
      setMessage(PURCHASE_ERRORS[failure.code] || errorText(failure))
    } finally {
      setBuying(false)
    }
  }

  useEffect(() => {
    let active = true
    setGame(null)
    setError('')
    api(`/api/games/${gameId}`)
      .then((data) => { if (active) setGame(data) })
      .catch((failure) => { if (active) setError(failure.status === 404 ? 'Oyun bulunamadı.' : errorText(failure)) })
    return () => { active = false }
  }, [gameId])

  return (
    <section aria-label="Oyun detayı">
      <button type="button" onClick={onClose}>Kataloğa dön</button>
      {error && <p role="alert">{error}</p>}
      {!error && !game && <p>Yükleniyor…</p>}
      {game && (
        <>
          <h3>{game.title}</h3>
          {game.coverUrl && <img src={game.coverUrl} alt={`${game.title} kapak`} width="240" />}
          <p>Yayıncı: {game.publisherName}</p>
          <p>Fiyat: {game.price}</p>
          <p>Türler: {game.genres.length ? game.genres.map((genre) => genre.name).join(', ') : '—'}</p>
          {game.description && <p>{game.description}</p>}
          {user
            ? <button type="button" disabled={buying} onClick={buy}>Satın al</button>
            : <p>Satın almak için giriş yapın.</p>}
          {message && <p role="status">{message}</p>}
        </>
      )}
    </section>
  )
}

export default function Catalog({ user = null, onChange }) {
  const [genres, setGenres] = useState([])
  const [search, setSearch] = useState('')
  const [filters, setFilters] = useState({ q: '', genreId: '' })
  const [page, setPage] = useState(0)
  const [result, setResult] = useState(null)
  const [error, setError] = useState('')
  const [selected, setSelected] = useState(null)

  useEffect(() => {
    api('/api/genres').then((data) => setGenres(data.items)).catch(() => setGenres([]))
  }, [])

  useEffect(() => {
    let active = true
    const params = new URLSearchParams({ page: String(page), size: String(PAGE_SIZE) })
    if (filters.q) params.set('q', filters.q)
    if (filters.genreId) params.set('genreId', filters.genreId)
    setResult(null)
    setError('')
    api(`/api/games?${params}`)
      .then((data) => { if (active) setResult(data) })
      .catch((failure) => { if (active) setError(errorText(failure)) })
    return () => { active = false }
  }, [filters, page])

  function submit(event) {
    event.preventDefault()
    setPage(0)
    setFilters((current) => ({ ...current, q: search.trim() }))
  }

  function changeGenre(event) {
    setPage(0)
    setFilters((current) => ({ ...current, genreId: event.target.value }))
  }

  if (selected) return <GameDetail gameId={selected} user={user} onChange={onChange} onClose={() => setSelected(null)} />

  const lastPage = result ? Math.max(0, Math.ceil(result.totalItems / PAGE_SIZE) - 1) : 0

  return (
    <section aria-label="Katalog">
      <h2>Katalog</h2>
      <form onSubmit={submit}>
        <input aria-label="Oyun ara" placeholder="Oyun adı ara…" value={search} maxLength={100} onChange={(event) => setSearch(event.target.value)} />
        <select aria-label="Tür" value={filters.genreId} onChange={changeGenre}>
          <option value="">Tüm türler</option>
          {genres.map((genre) => <option key={genre.genreId} value={genre.genreId}>{genre.name}</option>)}
        </select>
        <button type="submit">Ara</button>
      </form>
      {error && <p role="alert">{error}</p>}
      {!error && !result && <p>Yükleniyor…</p>}
      {result && result.items.length === 0 && <p>Oyun bulunamadı.</p>}
      {result && result.items.length > 0 && (
        <>
          <ul>
            {result.items.map((game) => (
              <li key={game.gameId}>
                <button type="button" onClick={() => setSelected(game.gameId)}>{game.title}</button>
                {' '}— {game.publisherName} — {game.price}
              </li>
            ))}
          </ul>
          <p>
            <button type="button" disabled={page === 0} onClick={() => setPage(page - 1)}>Önceki</button>
            {' '}Sayfa {page + 1} / {lastPage + 1} ({result.totalItems} oyun){' '}
            <button type="button" disabled={page >= lastPage} onClick={() => setPage(page + 1)}>Sonraki</button>
          </p>
        </>
      )}
    </section>
  )
}
