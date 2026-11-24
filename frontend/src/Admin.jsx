import { useCallback, useEffect, useState } from 'react'
import { api } from './api.js'

const MONEY = /^\d{1,10}\.\d{2}$/
const RATE = /^\d{1,3}\.\d{2}$/

/** Admin panel: commission rates, demo top-up, account enable/disable. */
export default function Admin({ user }) {
  const [rates, setRates] = useState(null)
  const [rateInput, setRateInput] = useState({ GAME: '', MARKET: '' })
  const [users, setUsers] = useState([])
  const [search, setSearch] = useState('')
  const [topup, setTopup] = useState({ targetUserId: '', amount: '' })
  const [message, setMessage] = useState('')

  const loadUsers = useCallback(async (q = '') => {
    try {
      const params = new URLSearchParams({ size: '50' })
      if (q) params.set('q', q)
      setUsers((await api(`/api/admin/users?${params}`)).items)
    } catch (failure) {
      setMessage(failure.message)
    }
  }, [])

  useEffect(() => {
    api('/api/admin/commissions').then(setRates).catch((failure) => setMessage(failure.message))
    loadUsers()
  }, [loadUsers])

  async function saveRate(kind) {
    const rate = rateInput[kind].trim()
    if (!RATE.test(rate) || Number(rate) > 100) { setMessage('Oran 0.00–100.00 arasında iki ondalıklı olmalı.'); return }
    try {
      setRates(await api(`/api/admin/commissions/${kind}`, { method: 'PATCH', body: { rate } }))
      setMessage(`${kind === 'GAME' ? 'Oyun' : 'Pazar'} komisyonu %${rate} oldu (yalnız yeni satışlar).`)
    } catch (failure) {
      setMessage(failure.message)
    }
  }

  async function sendTopup(event) {
    event.preventDefault()
    if (!topup.targetUserId || !MONEY.test(topup.amount)) { setMessage('Kullanıcı ve iki ondalıklı tutar girin.'); return }
    try {
      const receipt = await api('/api/admin/topups', { method: 'POST', body: topup })
      setMessage(`Demo bakiye yüklendi: ${receipt.amount}, yeni bakiye ${receipt.balance}.`)
      setTopup({ targetUserId: '', amount: '' })
    } catch (failure) {
      setMessage(failure.message)
    }
  }

  async function toggle(target) {
    try {
      await api(`/api/admin/users/${target.userId}`, { method: 'PATCH', body: { loginEnabled: !target.loginEnabled } })
      setMessage(`${target.username} ${target.loginEnabled ? 'kapatıldı' : 'açıldı'}.`)
      await loadUsers(search)
    } catch (failure) {
      setMessage(failure.message)
    }
  }

  return (
    <section aria-label="Admin paneli">
      <h2>Admin paneli</h2>
      {message && <p role="status">{message}</p>}
      {rates && (
        <div>
          {[['GAME', 'Oyun', rates.gameRate], ['MARKET', 'Pazar', rates.marketRate]].map(([kind, label, current]) => (
            <p key={kind}>
              {label} komisyonu: %{current}{' '}
              <input aria-label={`${label} komisyonu`} placeholder="30.00" value={rateInput[kind]}
                onChange={(event) => setRateInput({ ...rateInput, [kind]: event.target.value })} />
              <button type="button" onClick={() => saveRate(kind)}>Kaydet</button>
            </p>
          ))}
        </div>
      )}
      <form onSubmit={sendTopup} aria-label="Demo bakiye">
        <select aria-label="Hedef kullanıcı" value={topup.targetUserId}
          onChange={(event) => setTopup({ ...topup, targetUserId: event.target.value })}>
          <option value="">Kullanıcı seçin</option>
          {users.filter((u) => u.username !== 'SYSTEM').map((u) => (
            <option key={u.userId} value={u.userId}>{u.username}</option>
          ))}
        </select>
        <input aria-label="Tutar" placeholder="50.00" value={topup.amount}
          onChange={(event) => setTopup({ ...topup, amount: event.target.value.trim() })} />
        <button type="submit">Demo bakiye yükle</button>
      </form>
      <form onSubmit={(event) => { event.preventDefault(); loadUsers(search.trim()) }}>
        <input aria-label="Kullanıcı ara" value={search} onChange={(event) => setSearch(event.target.value)} />
        <button type="submit">Ara</button>
      </form>
      <ul>
        {users.map((u) => (
          <li key={u.userId}>
            {u.username} ({u.email}) — {u.loginEnabled ? 'açık' : 'kapalı'}{u.isAdmin ? ' — admin' : ''}{' '}
            {u.username !== 'SYSTEM' && u.userId !== user.userId && (
              <button type="button" onClick={() => toggle(u)}>{u.loginEnabled ? 'Kapat' : 'Aç'}</button>
            )}
          </li>
        ))}
      </ul>
    </section>
  )
}
