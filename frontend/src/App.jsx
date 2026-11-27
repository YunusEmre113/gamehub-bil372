import { useEffect, useState } from 'react'
import { api, login, logout } from './api.js'
import Catalog from './Catalog.jsx'
import Library from './Library.jsx'
import Publisher from './Publisher.jsx'
import Admin from './Admin.jsx'
import Market from './Market.jsx'
import Wallet from './Wallet.jsx'

export default function App() {
  const [user, setUser] = useState(null)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const [mode, setMode] = useState('login')
  // Satın alma/pazar işlemlerinden sonra cüzdan ve kütüphane yeniden yüklensin diye
  const [version, setVersion] = useState(0)
  const refresh = () => setVersion((current) => current + 1)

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

  async function register(event) {
    event.preventDefault()
    const form = new FormData(event.currentTarget)
    try {
      await api('/api/auth/register', {
        method: 'POST',
        body: {
          username: form.get('username'),
          email: form.get('email'),
          password: form.get('password'),
        },
      })
      setError('')
      setNotice('Kayıt oluşturuldu. Şimdi giriş yapabilirsiniz.')
      setMode('login')
    } catch (failure) {
      setNotice('')
      setError(failure.message)
    }
  }

  function switchMode(next) {
    setMode(next)
    setError('')
    setNotice('')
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
          <Wallet key={`wallet-${version}`} />
          <Library key={`library-${version}`} />
          <Market user={user} onChange={refresh} />
          {user.publisherIds?.length > 0 && <Publisher />}
          {user.isAdmin && <Admin user={user} />}
        </>
      ) : mode === 'login' ? (
        <>
          {/* distinct keys: React must not reuse the register form's inputs (email value leaked into Parola) */}
          <form key="login" onSubmit={submit}>
            <input name="username" aria-label="Kullanıcı adı" />
            <input name="password" type="password" aria-label="Parola" />
            <button type="submit">Giriş</button>
            {notice && <p role="status">{notice}</p>}
            {error && <p role="alert">{error}</p>}
          </form>
          <p><button type="button" onClick={() => switchMode('register')}>Hesabın yok mu? Kayıt ol</button></p>
        </>
      ) : (
        <>
          <form key="register" onSubmit={register}>
            <input name="username" aria-label="Kullanıcı adı" />
            <input name="email" type="email" aria-label="E-posta" />
            <input name="password" type="password" aria-label="Parola" />
            <button type="submit">Kayıt ol</button>
            {error && <p role="alert">{error}</p>}
          </form>
          <p><button type="button" onClick={() => switchMode('login')}>Girişe dön</button></p>
        </>
      )}
      {/* remount per account so a previous user's detail view and purchase message never carry over */}
      <Catalog key={user ? `user-${user.userId}` : 'guest'} user={user} onChange={refresh} />
    </main>
  )
}
