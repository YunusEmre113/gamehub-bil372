import { useEffect, useState } from 'react'
import { api, login, logout } from './api.js'
import Catalog from './Catalog.jsx'
import Library from './Library.jsx'
import Publisher from './Publisher.jsx'
import Admin from './Admin.jsx'
import Market from './Market.jsx'

export default function App() {
  const [user, setUser] = useState(null)
  const [error, setError] = useState('')

  useEffect(() => {
    api('/api/auth/me').then(setUser).catch(() => setUser(null))
  }, [])

  async function submit(event) {
    event.preventDefault()
    const form = new FormData(event.currentTarget)
    try {
      setUser(await login(form.get('username'), form.get('password')))
      setError('')
    } catch (failure) {
      setError(failure.message)
    }
  }

  return (
    <main>
      <h1>GameHub</h1>
      {user ? (
        <>
          <p>
            {user.username}{' '}
            <button type="button" onClick={async () => { await logout(); setUser(null) }}>Çıkış</button>
          </p>
          <Library />
          <Market user={user} />
          {user.publisherIds?.length > 0 && <Publisher />}
          {user.isAdmin && <Admin user={user} />}
        </>
      ) : (
        <form onSubmit={submit}>
          <input name="username" aria-label="Kullanıcı adı" />
          <input name="password" type="password" aria-label="Parola" />
          <button type="submit">Giriş</button>
          {error && <p role="alert">{error}</p>}
        </form>
      )}
      <Catalog user={user} />
    </main>
  )
}
