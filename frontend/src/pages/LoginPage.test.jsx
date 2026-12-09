import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, describe, expect, it } from 'vitest'
import LoginPage from './LoginPage'
import { mockApi } from '../testUtils'

// Spec: specs/003-player-view.md
describe('LoginPage', () => {
  afterEach(() => {
    localStorage.clear()
    window.location.hash = ''
  })

  // AC-003-9
  it('logs in with name and PIN, saves the session and goes to #/me', async () => {
    const fetch = mockApi([['POST', '/api/players/login', 200, { sessionToken: 'tok', name: 'Grandma', balance: 64 }]])
    render(<LoginPage />)

    await userEvent.type(screen.getByLabelText('Your name'), 'grandma')
    await userEvent.type(screen.getByLabelText('Your 4-digit PIN'), '4821')
    await userEvent.click(screen.getByRole('button', { name: 'Log in' }))

    expect(JSON.parse(fetch.mock.calls[0][1].body)).toEqual({ name: 'grandma', pin: '4821' })
    expect(JSON.parse(localStorage.getItem('auction.session'))).toEqual({ token: 'tok', name: 'Grandma' })
    expect(window.location.hash).toBe('#/me')
  })

  // AC-003-9
  it('shows the error for a wrong name or PIN', async () => {
    mockApi([['POST', '/api/players/login', 401, { message: 'Name or PIN is wrong' }]])
    render(<LoginPage />)

    await userEvent.type(screen.getByLabelText('Your name'), 'Grandma')
    await userEvent.type(screen.getByLabelText('Your 4-digit PIN'), '0000')
    await userEvent.click(screen.getByRole('button', { name: 'Log in' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('Name or PIN is wrong')
    expect(localStorage.getItem('auction.session')).toBeNull()
  })
})
