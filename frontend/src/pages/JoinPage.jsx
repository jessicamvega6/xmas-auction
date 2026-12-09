import { useEffect, useState } from 'react'
import { api, session } from '../api'

export default function JoinPage() {
  const [game, setGame] = useState(null)
  const [name, setName] = useState('')
  const [pin, setPin] = useState('')
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  useEffect(() => {
    api('/api/game').then(setGame).catch((e) => setError(e.message))
  }, [])

  async function join(event) {
    event.preventDefault()
    setError('')
    setBusy(true)
    try {
      const me = await api('/api/players', { method: 'POST', body: { name, pin } })
      session.save({ token: me.sessionToken, name: me.name, balance: me.balance })
      window.location.hash = '#/me'
    } catch (e) {
      setError(e.message)
    } finally {
      setBusy(false)
    }
  }

  const open = game?.startingBalance != null && game.state === 'LOBBY'

  return (
    <>
      <div className="hero">
        <svg width="96" height="96" viewBox="0 0 96 96" aria-hidden="true">
          <rect x="14" y="40" width="68" height="48" rx="6" fill="#B3263A" />
          <rect x="8" y="28" width="80" height="16" rx="4" fill="#D13A4E" />
          <rect x="42" y="28" width="12" height="60" fill="#E8B04A" />
          <path d="M48 28c-6-14-24-16-22-5 1 6 14 6 22 5zM48 28c6-14 24-16 22-5-1 6-14 6-22 5z" fill="none" stroke="#E8B04A" strokeWidth="5" strokeLinejoin="round" />
        </svg>
        <h1>Join the auction</h1>
        {game && open && <p>Everyone starts with <strong>${game.startingBalance}</strong> of pretend money. Spend it wisely.</p>}
        {game && !open && (game.state === 'STARTED'
          ? <p>The auction has started, so joining is closed.</p>
          : <p>Joining hasn't opened yet. Ask the auctioneer.</p>)}
      </div>

      <form className="sheet" onSubmit={join}>
        <label htmlFor="name">Your name</label>
        <input id="name" autoComplete="nickname" maxLength={40} value={name} onChange={(e) => setName(e.target.value)} />
        <label htmlFor="pin">Choose a 4-digit PIN</label>
        <input id="pin" className="pin" inputMode="numeric" autoComplete="off" maxLength={4} value={pin}
          onChange={(e) => setPin(e.target.value.replace(/\D/g, ''))} />
        <p className="hint">You'll need it to get back in if you close the page.</p>
        {error && <p className="error" role="alert">{error}</p>}
        <button type="submit" className="primary" disabled={busy}>Join the auction</button>
        {session.get()
          ? <a href="#/me">You've already joined. See your balance</a>
          : <a href="#/login">Already joined? Log in</a>}
      </form>
    </>
  )
}
