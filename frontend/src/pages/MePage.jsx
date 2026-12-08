import { useEffect } from 'react'
import { session } from '../api'

// Batch 1: shows what the join returned. Spec 003 adds login, live balance and the board.
export default function MePage() {
  const me = session.get()

  useEffect(() => {
    if (!me) window.location.hash = '#/'
  }, [me])

  if (!me) return null

  return (
    <>
      <h1 className="greeting">Hi, {me.name}</h1>
      <div className="balance-card">
        <span className="label">YOUR BALANCE</span>
        <span className="balance">${me.balance}</span>
      </div>
    </>
  )
}
