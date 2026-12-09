import { act, render, screen, within } from '@testing-library/react'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import MePage from './MePage'
import { mockApi } from '../testUtils'

// Spec: specs/003-player-view.md
const me = (balance, giftsWon) => ({ name: 'Grandma', balance, startingBalance: 100, giftsWon })
const board = [
  { name: 'Grandma', out: false },
  { name: 'Uncle Rob', out: false },
  { name: 'Sam', out: true },
]

describe('MePage', () => {
  beforeEach(() => {
    localStorage.setItem('auction.session', JSON.stringify({ token: 'tok', name: 'Grandma' }))
    window.location.hash = '#/me'
  })
  afterEach(() => {
    vi.useRealTimers()
    localStorage.clear()
    window.location.hash = ''
  })

  // AC-003-6
  it('shows the greeting, balance, gifts won and the board', async () => {
    const fetch = mockApi([
      ['GET', '/api/me', 200, me(64, 2)],
      ['GET', '/api/board', 200, board],
    ])
    render(<MePage />)

    expect(await screen.findByText('$64')).toBeInTheDocument()
    expect(screen.getByRole('heading', { name: 'Hi, Grandma' })).toBeInTheDocument()
    expect(screen.getByText("of $100 · you've won 2 gifts")).toBeInTheDocument()
    expect(screen.getByText('Uncle Rob')).toBeInTheDocument()
    expect(screen.getByText('2 of 3 left')).toBeInTheDocument()
    expect(fetch.mock.calls[0][1].headers.Authorization).toBe('Bearer tok')
  })

  // AC-003-7
  it('refreshes every 5 seconds', async () => {
    vi.useFakeTimers({ shouldAdvanceTime: true })
    let balance = 64
    const fetch = mockApi([
      ['GET', '/api/me', 200, () => me(balance, 2)],
      ['GET', '/api/board', 200, board],
    ])
    render(<MePage />)
    expect(await screen.findByText('$64')).toBeInTheDocument()

    balance = 39
    await act(() => vi.advanceTimersByTimeAsync(5000))

    expect(await screen.findByText('$39')).toBeInTheDocument()
    expect(fetch.mock.calls.filter(([u]) => u === '/api/me')).toHaveLength(2)
    expect(fetch.mock.calls.filter(([u]) => u === '/api/board')).toHaveLength(2)
  })

  // AC-003-8
  it('crosses off players who are out and marks you', async () => {
    mockApi([
      ['GET', '/api/me', 200, me(64, 2)],
      ['GET', '/api/board', 200, board],
    ])
    render(<MePage />)

    const sam = (await screen.findByText('Sam')).closest('li')
    expect(sam).toHaveClass('out')
    expect(within(sam).getByText('OUT')).toBeInTheDocument()
    expect(screen.getByText('Grandma (you)')).toBeInTheDocument()
    expect(within(screen.getByText('Uncle Rob').closest('li')).queryByText('OUT')).not.toBeInTheDocument()
  })

  // AC-003-9
  it('sends you to the login form with no saved token', () => {
    localStorage.clear()
    mockApi([])
    render(<MePage />)

    expect(window.location.hash).toBe('#/login')
  })

  // AC-003-9
  it('sends you to the login form when the token stops working', async () => {
    mockApi([
      ['GET', '/api/me', 401, { message: 'Please log in again' }],
      ['GET', '/api/board', 401, { message: 'Please log in again' }],
    ])
    render(<MePage />)

    await vi.waitFor(() => expect(window.location.hash).toBe('#/login'))
    expect(localStorage.getItem('auction.session')).toBeNull()
  })

  // AC-003-10
  it('has no log out and keeps the saved token', async () => {
    mockApi([
      ['GET', '/api/me', 200, me(64, 2)],
      ['GET', '/api/board', 200, board],
    ])
    render(<MePage />)
    await screen.findByText('$64')

    expect(screen.queryByText(/log out/i)).not.toBeInTheDocument()
    expect(JSON.parse(localStorage.getItem('auction.session')).token).toBe('tok')
  })
})
