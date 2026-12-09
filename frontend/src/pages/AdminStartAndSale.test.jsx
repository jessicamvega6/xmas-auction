import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, describe, expect, it, vi } from 'vitest'
import AdminPage from './AdminPage'
import { mockApi } from '../testUtils'

// Spec: specs/002-start-and-record-sale.md
const rob = { id: 'r', name: 'Uncle Rob', balance: 80, out: false }
const sam = { id: 's', name: 'Sam', balance: 0, out: true }
const started = (players) => ({ state: 'STARTED', startingBalance: 100, players })

describe('Admin START', () => {
  afterEach(() => vi.restoreAllMocks())

  // AC-002-13
  it('starts after confirming and switches to the record-sale screen', async () => {
    let game = { state: 'LOBBY', startingBalance: 100, players: [rob] }
    const fetch = mockApi([
      ['GET', '/api/admin/game', 200, () => game],
      ['POST', '/api/admin/start', 200, () => { game = started([rob]); return { state: 'STARTED', startingBalance: 100 } }],
    ])
    const confirm = vi.spyOn(window, 'confirm').mockReturnValue(true)
    render(<AdminPage token="secret" />)

    await userEvent.click(await screen.findByRole('button', { name: /START/ }))

    expect(confirm).toHaveBeenCalled()
    expect(fetch.mock.calls.some(([u, o]) => u === '/api/admin/start' && o.method === 'POST')).toBe(true)
    expect(await screen.findByRole('heading', { name: 'Record a sale' })).toBeInTheDocument()
  })

  // AC-002-13
  it('does nothing if the admin cancels', async () => {
    const fetch = mockApi([['GET', '/api/admin/game', 200, { state: 'LOBBY', startingBalance: 100, players: [rob] }]])
    vi.spyOn(window, 'confirm').mockReturnValue(false)
    render(<AdminPage token="secret" />)

    await userEvent.click(await screen.findByRole('button', { name: /START/ }))

    expect(fetch.mock.calls.some(([u]) => u === '/api/admin/start')).toBe(false)
  })
})

describe('Admin record sale', () => {
  // AC-002-14
  it('crosses off players who are out and stops them being picked', async () => {
    mockApi([['GET', '/api/admin/game', 200, started([rob, sam])]])
    render(<AdminPage token="secret" />)

    const samChip = await screen.findByRole('button', { name: /Sam/ })
    expect(samChip).toBeDisabled()
    expect(within(samChip).getByText('OUT')).toBeInTheDocument()
  })

  // AC-002-15
  it('previews before and after, and only allows whole amounts the winner can afford', async () => {
    mockApi([['GET', '/api/admin/game', 200, started([rob, sam])]])
    render(<AdminPage token="secret" />)
    const amount = await screen.findByLabelText(/Winning bid/)

    await userEvent.click(screen.getByRole('button', { name: /Uncle Rob/ }))
    await userEvent.type(amount, '25')

    expect(screen.getByTestId('preview')).toHaveTextContent('Uncle Rob$80$55')
    expect(screen.getByRole('button', { name: 'Record sale −$25' })).toBeEnabled()

    for (const bad of ['81', '0', '5.5']) {
      await userEvent.clear(amount)
      await userEvent.type(amount, bad)
      expect(screen.getByRole('button', { name: /Record sale/ })).toBeDisabled()
    }
  })

  // AC-002-16
  it('shows the new balance and clears the amount after a sale', async () => {
    let game = started([rob])
    const fetch = mockApi([
      ['GET', '/api/admin/game', 200, () => game],
      ['POST', '/api/admin/sales', 201, () => {
        game = started([{ ...rob, balance: 55 }])
        return { saleId: 'x', playerId: 'r', amount: 25, balanceAfter: 55 }
      }],
    ])
    render(<AdminPage token="secret" />)
    await userEvent.click(await screen.findByRole('button', { name: /Uncle Rob/ }))
    await userEvent.type(screen.getByLabelText(/Winning bid/), '25')

    await userEvent.click(screen.getByRole('button', { name: 'Record sale −$25' }))

    const post = fetch.mock.calls.find(([u]) => u === '/api/admin/sales')
    expect(JSON.parse(post[1].body)).toEqual({ playerId: 'r', amount: 25 })
    expect(await screen.findByRole('button', { name: /Uncle Rob.*\$55/ })).toBeInTheDocument()
    expect(screen.getByLabelText(/Winning bid/)).toHaveValue('')
  })

  // AC-002-16
  it('shows the API message when a sale fails', async () => {
    mockApi([
      ['GET', '/api/admin/game', 200, started([rob])],
      ['POST', '/api/admin/sales', 409, { message: 'Uncle Rob only has $10' }],
    ])
    render(<AdminPage token="secret" />)
    await userEvent.click(await screen.findByRole('button', { name: /Uncle Rob/ }))
    await userEvent.type(screen.getByLabelText(/Winning bid/), '25')

    await userEvent.click(screen.getByRole('button', { name: 'Record sale −$25' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('Uncle Rob only has $10')
  })
})
