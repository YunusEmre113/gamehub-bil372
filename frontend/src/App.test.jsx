import { afterEach, test, expect } from 'vitest'
import { cleanup, render, screen } from '@testing-library/react'
import App from './App.jsx'

afterEach(cleanup)

test('uygulama başlığını gösterir', () => {
  render(<App />)
  expect(screen.getByRole('heading', { name: 'GameHub' })).toBeTruthy()
})
