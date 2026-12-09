import { useEffect, useState } from 'react'
import AdminPage from './pages/AdminPage'
import JoinPage from './pages/JoinPage'
import LoginPage from './pages/LoginPage'
import ManagePlayersPage from './pages/ManagePlayersPage'
import MePage from './pages/MePage'

// Hash routes, because GitHub Pages can't rewrite deep links: #/, #/login, #/me, #/admin/<token>
function useHash() {
  const [hash, setHash] = useState(window.location.hash)
  useEffect(() => {
    const onChange = () => setHash(window.location.hash)
    window.addEventListener('hashchange', onChange)
    return () => window.removeEventListener('hashchange', onChange)
  }, [])
  return hash
}

function Star() {
  return (
    <svg width="26" height="26" viewBox="0 0 24 24" aria-hidden="true">
      <path d="M12 2l2.9 6.3 6.9.7-5.2 4.6 1.5 6.8L12 17l-6.1 3.4 1.5-6.8L2.2 9l6.9-.7z" fill="#E8B04A" />
    </svg>
  )
}

export default function App() {
  const hash = useHash()
  const admin = hash.match(/^#\/admin\/([^/]+)(\/players)?$/)

  let page = <JoinPage />
  if (admin) {
    const token = decodeURIComponent(admin[1])
    page = admin[2] ? <ManagePlayersPage token={token} /> : <AdminPage token={token} />
  }
  else if (hash === '#/me') page = <MePage />
  else if (hash === '#/login') page = <LoginPage />

  return (
    <div className="app">
      <header className="topbar">
        <span className="brand"><Star />Christmas Auction</span>
        {admin && <span className="chip">ADMIN</span>}
      </header>
      <div className="lights" aria-hidden="true" />
      <main className="content">{page}</main>
    </div>
  )
}
