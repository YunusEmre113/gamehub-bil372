import { useState } from 'react'
import { api, login } from './api.js'

// Same limits as the backend (docs/interfaces.md §2), checked here first so the user gets a precise message.
const RULES = {
  username: { label: 'Kullanıcı adı', hint: '3–60 karakter' },
  email: { label: 'E-posta', hint: 'ör. ad@ornek.com' },
  password: { label: 'Parola', hint: 'En az 8 karakter' },
}

const EMAIL = /^[^\s@]+@[^\s@]+\.[^\s@]+$/

export function validate(values, mode) {
  const errors = {}
  const username = (values.username || '').trim()
  if (username.length < 3 || username.length > 60) errors.username = 'Kullanıcı adı 3–60 karakter olmalı.'
  if (mode === 'register') {
    const email = (values.email || '').trim()
    if (!EMAIL.test(email) || email.length > 254) errors.email = 'Geçerli bir e-posta girin (ör. ad@ornek.com).'
    const bytes = new TextEncoder().encode(values.password || '').length
    if (bytes < 8) errors.password = 'Parola en az 8 karakter olmalı.'
    else if (bytes > 72) errors.password = 'Parola çok uzun (en fazla 72 bayt).'
  } else if (!values.password) {
    errors.password = 'Parolanızı girin.'
  }
  return errors
}

function Field({ name, type = 'text', mode, error, defaultValue, autoComplete }) {
  const rule = RULES[name]
  const id = `${mode}-${name}`
  const describedBy = error ? `${id}-error` : `${id}-hint`
  return (
    <div className={`field${error ? ' field-invalid' : ''}`}>
      <label htmlFor={id}>{rule.label}</label>
      <input id={id} name={name} type={type} aria-label={rule.label} aria-invalid={Boolean(error)}
        aria-describedby={describedBy} defaultValue={defaultValue} autoComplete={autoComplete} />
      {error
        ? <small id={`${id}-error`} className="field-error">{error}</small>
        : mode === 'register' && <small id={`${id}-hint`} className="field-hint">{rule.hint}</small>}
    </div>
  )
}

/** Login / register card with visible labels, hints and per-field errors (client and server side). */
export default function AuthCard({ onLogin }) {
  const [mode, setMode] = useState('login')
  const [errors, setErrors] = useState({})
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const [lastUsername, setLastUsername] = useState('')
  const [busy, setBusy] = useState(false)

  function switchMode(next) {
    setMode(next)
    setErrors({})
    setError('')
    setNotice('')
  }

  async function submit(event) {
    event.preventDefault()
    const values = Object.fromEntries(new FormData(event.currentTarget))
    const found = validate(values, mode)
    setErrors(found)
    setError('')
    if (Object.keys(found).length) return
    setBusy(true)
    try {
      if (mode === 'login') {
        onLogin(await login(values.username.trim(), values.password))
      } else {
        await api('/api/auth/register', {
          method: 'POST',
          body: { username: values.username.trim(), email: values.email.trim(), password: values.password },
        })
        setLastUsername(values.username.trim())
        switchMode('login')
        setNotice('Kayıt oluşturuldu. Şimdi giriş yapabilirsiniz.')
      }
    } catch (failure) {
      setNotice('')
      if (Object.keys(failure.details || {}).length) {
        setErrors(failure.details)
        setError('Lütfen işaretli alanları düzeltin.')
      } else if (mode === 'register' && failure.code === 'CONFLICT') {
        setError('Bu kullanıcı adı veya e-posta zaten kullanılıyor.')
      } else {
        setError(failure.message)
      }
    } finally {
      setBusy(false)
    }
  }

  const isLogin = mode === 'login'
  return (
    <section className="card auth-card" aria-label={isLogin ? 'Giriş' : 'Kayıt'}>
      <h2>{isLogin ? 'Giriş yap' : 'Hesap oluştur'}</h2>
      {notice && <p role="status">{notice}</p>}
      {/* distinct keys: React must not reuse the register form's inputs (email value leaked into Parola) */}
      <form key={mode} className="stack" onSubmit={submit} noValidate>
        <Field name="username" mode={mode} error={errors.username} autoComplete="username"
          defaultValue={isLogin ? lastUsername : undefined} />
        {!isLogin && <Field name="email" type="email" mode={mode} error={errors.email} autoComplete="email" />}
        <Field name="password" type="password" mode={mode} error={errors.password}
          autoComplete={isLogin ? 'current-password' : 'new-password'} />
        {error && <p role="alert">{error}</p>}
        <button type="submit" className="primary wide" disabled={busy}>{isLogin ? 'Giriş' : 'Kayıt ol'}</button>
      </form>
      <p className="switch">
        {isLogin
          ? <button type="button" className="link" onClick={() => switchMode('register')}>Hesabın yok mu? Kayıt ol</button>
          : <button type="button" className="link" onClick={() => switchMode('login')}>Girişe dön</button>}
      </p>
      {isLogin && <p className="muted small">Demo hesapları ve yerel demo parolası README dosyasında.</p>}
    </section>
  )
}
