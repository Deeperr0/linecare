import { render, screen } from '@testing-library/react'
import { expect, test } from 'vitest'
import { App } from './App'

test('shows the app name as the page heading', () => {
  render(<App />)

  const heading = screen.getByRole('heading', { level: 1 })

  expect(heading.textContent).toBe('LineCare')
})
