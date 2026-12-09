import { useState } from 'react'
import { api, session } from '../api'

// Spec 003: get back in on a phone that doesn't remember you.
export default function LoginPage() {
  const [name, setName] = useState('')
  const [pin, setPin] = useState('')
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  async function login(event) {
    event.preventDefault()
    setError('')
    setBusy(true)
    try {
      const me = await api('/api/players/login', { method: 'POST', body: { name, pin } })
      session.save({ token: me.sessionToken, name: me.name })
      window.location.hash = '#/me'
    } catch (e) {
      setError(e.message)
    } finally {
      setBusy(false)
    }
  }

  return (
    <>
      <div className="hero">
        <h1>Welcome back</h1>
        <p>Log in with the name and PIN you joined with.</p>
      </div>
      <form className="sheet" onSubmit={login}>
        <label htmlFor="name">Your name</label>
        <input id="name" autoComplete="nickname" maxLength={40} value={name} onChange={(e) => setName(e.target.value)} />
        <label htmlFor="pin">Your 4-digit PIN</label>
        <input id="pin" className="pin" inputMode="numeric" autoComplete="off" maxLength={4} value={pin}
          onChange={(e) => setPin(e.target.value.replace(/\D/g, ''))} />
        <p className="hint">Forgot it? Ask the auctioneer to set a new one.</p>
        {error && <p className="error" role="alert">{error}</p>}
        <button type="submit" className="primary" disabled={busy}>Log in</button>
        <a href="#/">New here? Join the auction</a>
      </form>
    </>
  )
}
