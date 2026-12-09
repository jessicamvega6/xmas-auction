import { useEffect, useState } from 'react'
import { api, session } from '../api'

const REFRESH_MS = 5000

// Spec 003: your balance and who's still bidding, refreshed every 5 seconds. No log out.
export default function MePage() {
  const [me, setMe] = useState(null)
  const [board, setBoard] = useState([])

  useEffect(() => {
    const token = session.get()?.token
    if (!token) {
      window.location.hash = '#/login'
      return undefined
    }
    let stopped = false
    async function refresh() {
      try {
        const [m, b] = await Promise.all([api('/api/me', { token }), api('/api/board', { token })])
        if (!stopped) {
          setMe(m)
          setBoard(b)
        }
      } catch (e) {
        if (e.status === 401) {
          session.clear()
          window.location.hash = '#/login'
        }
        // Other errors (e.g. a cold start timing out): keep the last numbers and try again next tick.
      }
    }
    refresh()
    const timer = setInterval(refresh, REFRESH_MS)
    return () => {
      stopped = true
      clearInterval(timer)
    }
  }, [])

  if (!me) return null

  const left = board.filter((p) => !p.out).length
  const isMe = (name) => name.toLowerCase() === me.name.toLowerCase()

  return (
    <>
      <h1 className="greeting">Hi, {me.name}</h1>
      <div className="balance-card">
        <span className="label">YOUR BALANCE</span>
        <span className="balance">${me.balance}</span>
        <span className="sub">of ${me.startingBalance} · you've won {me.giftsWon} {me.giftsWon === 1 ? 'gift' : 'gifts'}</span>
        <span className="live"><span className="dot" />Live · updates every few seconds</span>
      </div>

      <div className="section-head">
        <h2>Who's still bidding</h2>
        <span>{left} of {board.length} left</span>
      </div>
      <ul className="list">
        {board.map((p) => (
          <li key={p.name} className={p.out ? 'out' : ''}>
            <span className={isMe(p.name) ? 'you' : ''}>{isMe(p.name) ? `${p.name} (you)` : p.name}</span>
            {p.out && <span className="tag-out">OUT</span>}
          </li>
        ))}
      </ul>
    </>
  )
}
