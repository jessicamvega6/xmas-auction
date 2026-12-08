import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it, vi } from 'vitest'
import App from './App'

// Stubs fetch with one response per call, in order.
function mockFetch(...responses) {
  const fetch = vi.fn()
  for (const { status = 200, body } of responses) {
    fetch.mockResolvedValueOnce({
      ok: status < 400,
      status,
      statusText: '',
      json: async () => body,
      text: async () => (body ? JSON.stringify(body) : ''),
    })
  }
  vi.stubGlobal('fetch', fetch)
  return fetch
}

describe('App', () => {
  it('lists items from the API', async () => {
    mockFetch({ body: [{ id: 1, name: 'Milk', description: 'Two litres' }] })

    render(<App />)

    expect(await screen.findByText('Milk')).toBeInTheDocument()
    expect(screen.getByText('Two litres')).toBeInTheDocument()
  })

  it('shows an empty state when there are no items', async () => {
    mockFetch({ body: [] })

    render(<App />)

    expect(await screen.findByText('No items yet.')).toBeInTheDocument()
  })

  it('shows the error when loading fails', async () => {
    mockFetch({ status: 500, body: { error: 'boom' } })

    render(<App />)

    expect(await screen.findByText(/500/)).toBeInTheDocument()
  })

  it('adds an item and refreshes the list', async () => {
    const fetch = mockFetch(
      { body: [] },
      { status: 201, body: { id: 1, name: 'Eggs', description: '' } },
      { body: [{ id: 1, name: 'Eggs', description: '' }] },
    )
    render(<App />)
    await screen.findByText('No items yet.')

    await userEvent.type(screen.getByPlaceholderText('Name'), 'Eggs')
    await userEvent.click(screen.getByRole('button', { name: 'Add' }))

    expect(await screen.findByText('Eggs')).toBeInTheDocument()
    expect(fetch).toHaveBeenCalledWith(
      '/api/items',
      expect.objectContaining({
        method: 'POST',
        body: JSON.stringify({ name: 'Eggs', description: '' }),
      }),
    )
  })
})
