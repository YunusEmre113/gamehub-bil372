import { useEffect, useState } from 'react'
import { api, logout } from './api.js'
import AuthCard from './AuthCard.jsx'
import Catalog from './Catalog.jsx'
import Library from './Library.jsx'
import Publisher from './Publisher.jsx'
import Admin from './Admin.jsx'
import Market from './Market.jsx'
import Wallet from './Wallet.jsx'

export default function App() {
  const [user, setUser] = useState(null)
  // Satın alma/pazar işlemlerinden sonra cüzdan ve kütüphane yeniden yüklensin diye
  const [version, setVersion] = useState(0)
  const refresh = () => setVersion((current) => current + 1)

  useEffect(() => {
    api('/api/auth/me').then(setUser).catch(() => setUser(null))
  }, [])

  return (
    <>
      <header className="topbar">
        <div className="topbar-inner">
          <h1>GameHub</h1>
          {user && (
            <div className="session">
              <span className="who">{user.username}</span>
              {user.isAdmin && <span className="badge">Admin</span>}
              {user.publisherIds?.length > 0 && <span className="badge">Yayıncı</span>}
              <button type="button" className="ghost" onClick={async () => { await logout(); setUser(null) }}>Çıkış</button>
            </div>
          )}
        </div>
      </header>
      <main>
        {user ? (
          <div className="grid">
            <Wallet key={`wallet-${version}`} />
            <Library key={`library-${version}`} />
          </div>
        ) : (
          <div className="welcome">
            <div className="intro">
              <h2>Oyun mağazası ve pazar</h2>
              <p>Kataloğa göz atmak için giriş gerekmez. Oyun satın almak, kütüphanende oynamak ve pazarda eşya alıp satmak için giriş yap ya da hesap oluştur.</p>
            </div>
            <AuthCard onLogin={setUser} />
          </div>
        )}
        {/* remount per account so a previous user's detail view and purchase message never carry over */}
        <Catalog key={user ? `user-${user.userId}` : 'guest'} user={user} onChange={refresh} />
        {user && (
          <>
            <Market user={user} onChange={refresh} />
            {user.publisherIds?.length > 0 && <Publisher />}
            {user.isAdmin && <Admin user={user} />}
          </>
        )}
      </main>
    </>
  )
}
