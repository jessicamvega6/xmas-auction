import { useState } from 'react'
import { api } from '../api'

// Spec 002: pick the winner, enter the winning bid, record it.
export default function SaleScreen({ game, token, reload }) {
  const [pickedId, setPickedId] = useState(null)
  const [amount, setAmount] = useState('')
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  const winner = game.players.find((p) => p.id === pickedId && !p.out)
  const n = /^\d+$/.test(amount) ? Number(amount) : NaN
  const valid = winner && n >= 1 && n <= winner.balance

  async function record(event) {
    event.preventDefault()
    if (!valid) return
    setError('')
    setBusy(true)
    try {
      await api('/api/admin/sales', { method: 'POST', body: { playerId: winner.id, amount: n }, adminToken: token })
      setAmount('')
      await reload()
    } catch (e) {
      setError(e.message)
    } finally {
      setBusy(false)
    }
  }

  // Spec 004
  async function undo() {
    const last = game.lastSale
    if (!window.confirm(`Undo the last sale? ${last.name} gets $${last.amount} back.`)) return
    setError('')
    try {
      await api('/api/admin/sales/undo', { method: 'POST', adminToken: token })
      await reload()
    } catch (e) {
      setError(e.message)
    }
  }

  return (
    <form className="sale" onSubmit={record}>
      <div className="section-head">
        <h1>Record a sale</h1>
        <span className="status"><span className="dot live" />Live</span>
      </div>

      <p className="step">1 · Who won the gift?</p>
      <div className="chips">
        {game.players.map((p) => (
          <button key={p.id} type="button" disabled={p.out} aria-pressed={p.id === winner?.id}
            className={`chip-btn${p.id === winner?.id ? ' picked' : ''}${p.out ? ' out' : ''}`}
            onClick={() => setPickedId(p.id)}>
            <span className="name">{p.name}</span>
            {p.out ? <span className="tag">OUT</span> : <span className="amount">${p.balance}</span>}
          </button>
        ))}
      </div>

      <label className="step" htmlFor="bid">2 · Winning bid</label>
      <div className="money-input">
        <span>$</span>
        <input id="bid" inputMode="numeric" value={amount} onChange={(e) => setAmount(e.target.value)} />
      </div>

      {valid && (
        <p className="preview" data-testid="preview">
          <span>{winner.name}</span>
          <span><s>${winner.balance}</s><strong>${winner.balance - n}</strong></span>
        </p>
      )}
      {error && <p className="error" role="alert">{error}</p>}

      <button type="submit" className="primary" disabled={!valid || busy}>
        {valid ? `Record sale −$${n}` : 'Record sale'}
      </button>
      {game.lastSale && (
        <button type="button" className="secondary" onClick={undo}>
          Undo last sale · {game.lastSale.name}, ${game.lastSale.amount}
        </button>
      )}
    </form>
  )
}
