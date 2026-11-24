import { useCallback, useEffect, useState } from 'react'
import { api } from './api.js'

const ERRORS = {
  SESSION_ALREADY_OPEN: 'Zaten açık bir oyun oturumunuz var; önce onu durdurun.',
  NOT_FOUND: 'Bu oyun kütüphanenizde yok.',
  CONFLICT: 'Oturum zaten kapalı.',
}

export function formatDuration(totalSeconds) {
  const hours = Math.floor(totalSeconds / 3600)
  const minutes = Math.floor((totalSeconds % 3600) / 60)
  return hours > 0 ? `${hours} sa ${minutes} dk` : `${minutes} dk`
}

export default function Library() {
  const [games, setGames] = useState(null)
  const [session, setSession] = useState(null)
  const [message, setMessage] = useState('')

  const load = useCallback(async () => {
    try {
      const page = await api('/api/library?size=100')
      setGames(page.items)
      // after a reload the server still knows the open session, so Stop stays available
      const open = page.items.find((game) => game.openSessionId)
      setSession(open ? { sessionId: open.openSessionId, title: open.title } : null)
    } catch (failure) {
      setMessage(failure.message || 'Kütüphane yüklenemedi.')
    }
  }, [])

  useEffect(() => { load() }, [load])

  async function play(game) {
    setMessage('')
    try {
      setSession({ ...(await api(`/api/games/${game.gameId}/sessions`, { method: 'POST' })), title: game.title })
    } catch (failure) {
      setMessage(ERRORS[failure.code] || failure.message)
      if (failure.code === 'SESSION_ALREADY_OPEN') await load()
    }
  }

  async function stop() {
    setMessage('')
    try {
      const ended = await api(`/api/sessions/${session.sessionId}/stop`, { method: 'POST' })
      setMessage(`${session.title} oturumu kapandı: ${formatDuration(ended.durationSeconds)}.`)
      setSession(null)
      await load()
    } catch (failure) {
      setMessage(ERRORS[failure.code] || failure.message)
    }
  }

  return (
    <section aria-label="Kütüphane">
      <h2>Kütüphane</h2>
      {session && (
        <p>
          Oynanıyor: {session.title}{' '}
          <button type="button" onClick={stop}>Durdur</button>
        </p>
      )}
      {message && <p role="status">{message}</p>}
      {!games && !message && <p>Yükleniyor…</p>}
      {games && games.length === 0 && <p>Henüz oyununuz yok.</p>}
      {games && games.length > 0 && (
        <ul>
          {games.map((game) => (
            <li key={game.purchaseId}>
              {game.title} — toplam {formatDuration(game.totalPlaySeconds)}{' '}
              <button type="button" disabled={Boolean(session)} onClick={() => play(game)}>Oyna</button>
            </li>
          ))}
        </ul>
      )}
    </section>
  )
}
