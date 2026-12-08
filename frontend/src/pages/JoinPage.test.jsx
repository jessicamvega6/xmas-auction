import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, describe, expect, it } from 'vitest'
import JoinPage from './JoinPage'
import { mockApi } from '../testUtils'

// Spec: specs/001-setup-and-join.md
describe('JoinPage', () => {
  afterEach(() => {
    localStorage.clear()
    window.location.hash = ''
  })

  // AC-001-14
  it('joins, saves the session and goes to #/me', async () => {
    const fetch = mockApi([
      ['GET', '/api/game', 200, { state: 'LOBBY', startingBalance: 100 }],
      ['POST', '/api/players', 201, { id: '1', name: 'Grandma', balance: 100, sessionToken: 'tok' }],
    ])
    render(<JoinPage />)
    expect(await screen.findByText('$100')).toBeInTheDocument()

    await userEvent.type(screen.getByLabelText('Your name'), 'Grandma')
    await userEvent.type(screen.getByLabelText('Choose a 4-digit PIN'), '4821')
    await userEvent.click(screen.getByRole('button', { name: 'Join the auction' }))

    const post = fetch.mock.calls.find(([, o]) => o?.method === 'POST')
    expect(JSON.parse(post[1].body)).toEqual({ name: 'Grandma', pin: '4821' })
    expect(JSON.parse(localStorage.getItem('auction.session'))).toEqual({ token: 'tok', name: 'Grandma', balance: 100 })
    expect(window.location.hash).toBe('#/me')
  })

  // AC-001-15
  it('shows the API error and keeps what was typed', async () => {
    mockApi([
      ['GET', '/api/game', 200, { state: 'LOBBY', startingBalance: 100 }],
      ['POST', '/api/players', 409, { message: 'That name is taken' }],
    ])
    render(<JoinPage />)

    await userEvent.type(screen.getByLabelText('Your name'), 'Grandma')
    await userEvent.type(screen.getByLabelText('Choose a 4-digit PIN'), '4821')
    await userEvent.click(screen.getByRole('button', { name: 'Join the auction' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('That name is taken')
    expect(screen.getByLabelText('Your name')).toHaveValue('Grandma')
    expect(screen.getByLabelText('Choose a 4-digit PIN')).toHaveValue('4821')
    expect(localStorage.getItem('auction.session')).toBeNull()
  })
})
