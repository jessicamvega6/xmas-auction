import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it } from 'vitest'
import AdminPage from './AdminPage'
import { mockApi } from '../testUtils'

// Spec: specs/001-setup-and-join.md
describe('AdminPage', () => {
  // AC-001-13
  it('sets the starting balance with the admin token and lists players', async () => {
    let game = { state: 'LOBBY', startingBalance: null, players: [] }
    const fetch = mockApi([
      ['GET', '/api/admin/game', 200, () => game],
      ['PUT', '/api/admin/settings', 200, () => {
        game = { state: 'LOBBY', startingBalance: 100, players: [{ id: '1', name: 'Grandma', balance: 100, out: false }] }
        return { state: 'LOBBY', startingBalance: 100 }
      }],
    ])
    render(<AdminPage token="secret" />)
    expect(await screen.findByText('0 of 40 joined')).toBeInTheDocument()

    await userEvent.type(screen.getByLabelText(/Everyone starts with/), '100')
    await userEvent.click(screen.getByRole('button', { name: 'Set balance' }))

    const put = fetch.mock.calls.find(([, o]) => o?.method === 'PUT')
    expect(put[1].headers['X-Admin-Token']).toBe('secret')
    expect(JSON.parse(put[1].body)).toEqual({ startingBalance: 100 })
    expect(await screen.findByText('1 of 40 joined')).toBeInTheDocument()
    expect(screen.getByText('Grandma')).toBeInTheDocument()
    expect(screen.getByLabelText(/Everyone starts with/)).toHaveValue('100')
  })
})
