import { act, render, screen, within } from '@testing-library/react'
import { afterEach, describe, expect, it } from 'vitest'
import App from './App'
import { mockApi } from './testUtils'

// Spec: specs/001-setup-and-join.md
describe('App header', () => {
  afterEach(() => {
    window.location.hash = ''
  })

  // AC-001-16
  it.each(['', '#/admin/secret', '#/me'])('reads "Christmas Auction" on %s', async (hash) => {
    window.location.hash = hash
    localStorage.setItem('auction.session', JSON.stringify({ token: 't', name: 'Grandma', balance: 100 }))
    mockApi([
      ['GET', '/api/game', 200, { state: 'LOBBY', startingBalance: 100 }],
      ['GET', '/api/admin/game', 200, { state: 'LOBBY', startingBalance: 100, players: [] }],
    ])

    await act(async () => render(<App />))

    expect(within(screen.getByRole('banner')).getByText('Christmas Auction')).toBeInTheDocument()
    expect(screen.queryByText('Xmas Auction')).not.toBeInTheDocument()
    localStorage.clear()
  })
})
