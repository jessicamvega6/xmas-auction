import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, describe, expect, it, vi } from 'vitest'
import AdminPage from './AdminPage'
import { mockApi } from '../testUtils'

// Spec: specs/004-undo-and-reset.md
const may = { id: 'm', name: 'Aunt May', balance: 60, out: false }
const lastSale = { saleId: 's1', playerId: 'm', name: 'Aunt May', amount: 40 }
const calls = (fetch, path) => fetch.mock.calls.filter(([u]) => u === path)

describe('Undo last sale', () => {
  afterEach(() => vi.restoreAllMocks())

  // AC-004-7
  it('undoes the last sale after confirming and refreshes the chips', async () => {
    let game = { state: 'STARTED', startingBalance: 100, players: [may], lastSale }
    const fetch = mockApi([
      ['GET', '/api/admin/game', 200, () => game],
      ['POST', '/api/admin/sales/undo', 200, () => {
        game = { ...game, players: [{ ...may, balance: 100 }], lastSale: null }
        return { saleId: 's1', playerId: 'm', amount: 40, balanceAfter: 100 }
      }],
    ])
    const confirm = vi.spyOn(window, 'confirm').mockReturnValue(true)
    render(<AdminPage token="secret" />)

    await userEvent.click(await screen.findByRole('button', { name: 'Undo last sale · Aunt May, $40' }))

    expect(confirm).toHaveBeenCalled()
    expect(calls(fetch, '/api/admin/sales/undo')).toHaveLength(1)
    expect(await screen.findByRole('button', { name: /Aunt May.*\$100/ })).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: /Undo last sale/ })).not.toBeInTheDocument()
  })

  // AC-004-7
  it('does nothing if the admin cancels, and hides the button with no sales', async () => {
    const fetch = mockApi([['GET', '/api/admin/game', 200, { state: 'STARTED', startingBalance: 100, players: [may], lastSale }]])
    vi.spyOn(window, 'confirm').mockReturnValue(false)
    const { unmount } = render(<AdminPage token="secret" />)

    await userEvent.click(await screen.findByRole('button', { name: /Undo last sale/ }))
    expect(calls(fetch, '/api/admin/sales/undo')).toHaveLength(0)
    unmount()

    mockApi([['GET', '/api/admin/game', 200, { state: 'STARTED', startingBalance: 100, players: [may], lastSale: null }]])
    render(<AdminPage token="secret" />)
    await screen.findByRole('heading', { name: 'Record a sale' })
    expect(screen.queryByRole('button', { name: /Undo last sale/ })).not.toBeInTheDocument()
  })
})

describe('Reset by setting the starting balance', () => {
  afterEach(() => vi.restoreAllMocks())

  // AC-004-8
  it('asks before resetting players, and cancel changes nothing', async () => {
    const fetch = mockApi([
      ['GET', '/api/admin/game', 200, { state: 'STARTED', startingBalance: 100, players: [may], lastSale }],
      ['PUT', '/api/admin/settings', 200, { state: 'LOBBY', startingBalance: 150 }],
    ])
    const confirm = vi.spyOn(window, 'confirm').mockReturnValue(false)
    render(<AdminPage token="secret" />)
    await screen.findByRole('heading', { name: 'Record a sale' })
    const input = screen.getByLabelText(/Everyone starts with/)

    await userEvent.clear(input)
    await userEvent.type(input, '150')
    await userEvent.click(screen.getByRole('button', { name: 'Set balance' }))

    expect(confirm).toHaveBeenCalledWith(expect.stringMatching(/\$150.*sales are cleared.*joining re-opens/i))
    expect(calls(fetch, '/api/admin/settings')).toHaveLength(0)

    confirm.mockReturnValue(true)
    await userEvent.click(screen.getByRole('button', { name: 'Set balance' }))
    expect(calls(fetch, '/api/admin/settings')).toHaveLength(1)
  })
})
