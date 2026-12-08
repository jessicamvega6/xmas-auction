import { render, screen } from '@testing-library/react'
import { afterEach, describe, expect, it } from 'vitest'
import MePage from './MePage'

// Spec: specs/001-setup-and-join.md
describe('MePage', () => {
  afterEach(() => localStorage.clear())

  // AC-001-14
  it('shows the joined player name and balance', () => {
    localStorage.setItem('auction.session', JSON.stringify({ token: 'tok', name: 'Grandma', balance: 100 }))

    render(<MePage />)

    expect(screen.getByText('Hi, Grandma')).toBeInTheDocument()
    expect(screen.getByText('$100')).toBeInTheDocument()
  })
})
