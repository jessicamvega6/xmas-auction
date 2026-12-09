import { useCallback, useEffect, useState } from 'react'
import { api } from '../api'
import SaleScreen from './SaleScreen'

const MAX_PLAYERS = 40

export default function AdminPage({ token }) {
  const [game, setGame] = useState(null)
  const [amount, setAmount] = useState('')
  const [error, setError] = useState('')

  const load = useCallback(async () => {
    try {
      const g = await api('/api/admin/game', { adminToken: token })
      setGame(g)
      setAmount((a) => a || (g.startingBalance ? String(g.startingBalance) : ''))
    } catch (e) {
      setError(e.status === 401 ? "This admin link isn't right." : e.message)
    }
  }, [token])

  useEffect(() => {
    load()
  }, [load])

  const players = game?.players ?? []

  // Spec 004: setting the balance again resets everyone, so ask first once anyone has joined.
  async function setBalance(event) {
    event.preventDefault()
    setError('')
    const n = Number(amount)
    if (!Number.isInteger(n) || n < 1) {
      setError('Enter a whole number, 1 or more.')
      return
    }
    if (players.length > 0 && !window.confirm(
      `Set everyone back to $${n}? All sales are cleared and joining re-opens.`)) return
    try {
      await api('/api/admin/settings', { method: 'PUT', body: { startingBalance: n }, adminToken: token })
      await load()
    } catch (e) {
      setError(e.message)
    }
  }

  async function start() {
    if (!window.confirm('Start now? Joining closes for everyone.')) return
    setError('')
    try {
      await api('/api/admin/start', { method: 'POST', adminToken: token })
      await load()
    } catch (e) {
      setError(e.message)
    }
  }

  const balanceForm = (
    <form className="card" onSubmit={setBalance}>
      <h2>Starting balance</h2>
      <label htmlFor="balance">Everyone starts with this much pretend money</label>
      <div className="money-input">
        <span>$</span>
        <input id="balance" inputMode="numeric" value={amount} onChange={(e) => setAmount(e.target.value)} />
      </div>
      <button type="submit" className="primary">Set balance</button>
      <p className="hint">Changing it resets everyone to the new amount, clears all sales and re-opens joining.</p>
      {error && <p className="error" role="alert">{error}</p>}
    </form>
  )

  const manageLink = <a className="admin-link" href={`#/admin/${encodeURIComponent(token)}/players`}>Manage players</a>

  if (game?.state === 'STARTED') {
    return (
      <>
        <SaleScreen game={game} token={token} reload={load} />
        {manageLink}
        {balanceForm}
      </>
    )
  }

  return (
    <>
      <p className="status">
        <span className="dot" />
        {game?.startingBalance ? 'Lobby · joining is open' : 'Set a starting balance to open joining'}
      </p>

      {balanceForm}

      <div className="section-head">
        <h2>Players</h2>
        <span>{players.length} of {MAX_PLAYERS} joined</span>
      </div>
      <ul className="list">
        {players.length === 0 && <li className="muted">No one has joined yet.</li>}
        {players.map((p) => (
          <li key={p.id} className={p.out ? 'out' : ''}>
            <span>{p.name}</span>
            <span className="amount">${p.balance}</span>
          </li>
        ))}
      </ul>
      {players.length > 0 && manageLink}

      {game?.startingBalance && (
        <section className="start">
          <h2>Everyone in? Let the bidding begin.</h2>
          <button type="button" className="start-button" onClick={start} disabled={players.length === 0}>
            <span className="big">START</span>
            <span>the auction</span>
          </button>
          <p className="muted">Joining closes for everyone when you tap START.</p>
        </section>
      )}
    </>
  )
}
