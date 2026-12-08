import { render, screen } from '@testing-library/react'
import { describe, expect, it, vi } from 'vitest'
import App from './App'

// Spec: specs/000-remove-template-sample.md
describe('App placeholder', () => {
  // AC-000-3
  it('shows the Xmas Auction title and makes no API calls', () => {
    const fetch = vi.fn()
    vi.stubGlobal('fetch', fetch)

    render(<App />)

    expect(screen.getByRole('heading', { name: 'Xmas Auction' })).toBeInTheDocument()
    expect(fetch).not.toHaveBeenCalled()
  })
})
