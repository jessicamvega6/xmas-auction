import { useCallback, useEffect, useState } from 'react'
import { api } from '../api'

// Spec 005: rename, set a new PIN, remove, start a new auction.
export default function ManagePlayersPage({ token }) {
  const [players, setPlayers] = useState(null)
  const [openId, setOpenId] = useState(null)
  const [draft, setDraft] = useState('')
  const [pin, setPin] = useState('')
  const [message, setMessage] = useState('')
  const [error, setError] = useState('')

  const load = useCallback(async () => {
    try {
      setPlayers((await api('/api/admin/game', { adminToken: token })).players)
    } catch (e) {
      setError(e.status === 401 ? "This admin link isn't right." : e.message)
    }
  }, [token])

  useEffect(() => {
    load()
  }, [load])

  function toggle(p) {
    setOpenId(openId === p.id ? null : p.id)
    setDraft(p.name)
    setPin('')
    setMessage('')
    setError('')
  }

  async function act(call, done) {
    setMessage('')
    setError('')
    try {
      await call()
      setMessage(done)
      await load()
    } catch (e) {
      setError(e.message)
    }
  }

  const rename = (p) => act(
    () => api(`/api/admin/players/${p.id}`, { method: 'PATCH', body: { name: draft }, adminToken: token }),
    'Name saved.')

  const savePin = (p) => act(async () => {
    await api(`/api/admin/players/${p.id}/pin`, { method: 'PUT', body: { pin }, adminToken: token })
    setPin('')
  }, `New PIN set. Tell ${p.name} what it is.`)

  function remove(p) {
    if (!window.confirm(`Remove ${p.name}? Their sales are deleted too.`)) return
    act(async () => {
      await api(`/api/admin/players/${p.id}`, { method: 'DELETE', adminToken: token })
      setOpenId(null)
    }, `${p.name} was removed.`)
  }

  function newAuction() {
    if (!window.confirm('Start a new auction? Every player and sale is deleted, and joining re-opens.')) return
    act(() => api('/api/admin/new-auction', { method: 'POST', adminToken: token }), 'New auction started. Joining is open.')
  }

  return (
    <>
      <a className="admin-link back" href={`#/admin/${encodeURIComponent(token)}`}>Back to the auction</a>
      <div className="section-head">
        <h1>Manage players</h1>
        <span>{players?.length ?? 0} players</span>
      </div>
      <p className="muted intro">Tap a name to rename them, give them a new PIN or remove them.</p>
      {message && <p className="notice" role="status">{message}</p>}
      {error && !openId && <p className="error" role="alert">{error}</p>}

      <ul className="list manage">
        {players?.length === 0 && <li className="muted">No players.</li>}
        {players?.map((p) => (
          <li key={p.id} className={p.out ? 'out' : ''}>
            <button type="button" className="row" aria-expanded={openId === p.id} onClick={() => toggle(p)}>
              <span className="name">{p.name}</span>
              {p.out ? <span className="tag-out">OUT</span> : <span className="amount">${p.balance}</span>}
            </button>
            {openId === p.id && (
              <div className="panel">
                <label htmlFor="rename">Name</label>
                <div className="inline">
                  <input id="rename" maxLength={40} value={draft} onChange={(e) => setDraft(e.target.value)} />
                  <button type="button" onClick={() => rename(p)}>Rename</button>
                </div>
                <label htmlFor="newpin">Forgot their PIN? Set a new one</label>
                <div className="inline">
                  <input id="newpin" className="pin" inputMode="numeric" maxLength={4} placeholder="4 digits" value={pin}
                    onChange={(e) => setPin(e.target.value.replace(/\D/g, ''))} />
                  <button type="button" onClick={() => savePin(p)}>Set PIN</button>
                </div>
                {error && <p className="error" role="alert">{error}</p>}
                <button type="button" className="remove" onClick={() => remove(p)}>Remove {p.name}</button>
                <p className="hint">Their sales are deleted too. You'll be asked to confirm.</p>
              </div>
            )}
          </li>
        ))}
      </ul>

      <div className="danger">
        <p><strong>Next year's auction?</strong> Removes every player and all sales, then goes back to the lobby.</p>
        <button type="button" className="primary" onClick={newAuction}>Start a new auction</button>
      </div>
    </>
  )
}
