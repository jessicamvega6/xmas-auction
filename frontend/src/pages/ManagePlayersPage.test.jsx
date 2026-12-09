import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, describe, expect, it, vi } from 'vitest'
import ManagePlayersPage from './ManagePlayersPage'
import { mockApi } from '../testUtils'

// Spec: specs/005-manage-players.md
const game = {
  state: 'STARTED',
  startingBalance: 100,
  lastSale: null,
  players: [
    { id: 'r', name: 'Uncle Rob', balance: 80, out: false },
    { id: 'm', name: 'Aunt May', balance: 60, out: false },
    { id: 's', name: 'Sam', balance: 0, out: true },
  ],
}
const routes = [
  ['GET', '/api/admin/game', 200, game],
  ['PATCH', '/api/admin/players/r', 200, { id: 'r', name: 'Uncle Robert', balance: 80, out: false }],
  ['PUT', '/api/admin/players/r/pin', 204, {}],
  ['DELETE', '/api/admin/players/r', 204, {}],
  ['POST', '/api/admin/new-auction', 200, { state: 'LOBBY', startingBalance: 100 }],
]
const sent = (fetch, method, path) => fetch.mock.calls.filter(([u, o]) => u === path && o?.method === method)

describe('ManagePlayersPage', () => {
  afterEach(() => vi.restoreAllMocks())

  // AC-005-8
  it('opens one player panel at a time with rename, set PIN and remove', async () => {
    const fetch = mockApi(routes)
    render(<ManagePlayersPage token="secret" />)

    await userEvent.click(await screen.findByRole('button', { name: /Uncle Rob/ }))
    expect(screen.getByRole('button', { name: 'Rename' })).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Set PIN' })).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Remove Uncle Rob' })).toBeInTheDocument()

    const name = screen.getByLabelText('Name')
    await userEvent.clear(name)
    await userEvent.type(name, 'Uncle Robert')
    await userEvent.click(screen.getByRole('button', { name: 'Rename' }))
    expect(JSON.parse(sent(fetch, 'PATCH', '/api/admin/players/r')[0][1].body)).toEqual({ name: 'Uncle Robert' })

    await userEvent.type(screen.getByLabelText(/new one/), '1234')
    await userEvent.click(screen.getByRole('button', { name: 'Set PIN' }))
    expect(JSON.parse(sent(fetch, 'PUT', '/api/admin/players/r/pin')[0][1].body)).toEqual({ pin: '1234' })

    await userEvent.click(screen.getByRole('button', { name: /Aunt May/ }))
    expect(screen.queryByRole('button', { name: 'Remove Uncle Rob' })).not.toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Remove Aunt May' })).toBeInTheDocument()
  })

  // AC-005-9
  it('confirms before removing a player', async () => {
    const fetch = mockApi(routes)
    const confirm = vi.spyOn(window, 'confirm').mockReturnValue(false)
    render(<ManagePlayersPage token="secret" />)
    await userEvent.click(await screen.findByRole('button', { name: /Uncle Rob/ }))

    await userEvent.click(screen.getByRole('button', { name: 'Remove Uncle Rob' }))
    expect(confirm).toHaveBeenCalled()
    expect(sent(fetch, 'DELETE', '/api/admin/players/r')).toHaveLength(0)

    confirm.mockReturnValue(true)
    await userEvent.click(screen.getByRole('button', { name: 'Remove Uncle Rob' }))
    expect(sent(fetch, 'DELETE', '/api/admin/players/r')).toHaveLength(1)
  })

  // AC-005-9
  it('confirms before starting a new auction', async () => {
    const fetch = mockApi(routes)
    const confirm = vi.spyOn(window, 'confirm').mockReturnValue(false)
    render(<ManagePlayersPage token="secret" />)

    await userEvent.click(await screen.findByRole('button', { name: 'Start a new auction' }))
    expect(sent(fetch, 'POST', '/api/admin/new-auction')).toHaveLength(0)

    confirm.mockReturnValue(true)
    await userEvent.click(screen.getByRole('button', { name: 'Start a new auction' }))
    expect(sent(fetch, 'POST', '/api/admin/new-auction')).toHaveLength(1)
  })
})
