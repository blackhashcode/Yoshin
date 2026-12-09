import '@testing-library/jest-dom/vitest'
import { cleanup } from '@testing-library/react'
import { afterAll, afterEach, beforeAll, beforeEach } from 'vitest'
import { session } from '../api/session'
import i18n from '../i18n'
import { server } from './server'

// Recharts' ResponsiveContainer needs ResizeObserver, which jsdom does not have.
class ResizeObserverStub {
  observe() {}
  unobserve() {}
  disconnect() {}
}
globalThis.ResizeObserver = ResizeObserverStub

beforeAll(() => {
  // Every request must be handled: an unexpected call fails the test.
  server.listen({ onUnhandledFrame: 'error' })
})
beforeEach(async () => {
  await i18n.changeLanguage('en')
})
afterEach(() => {
  cleanup()
  server.resetHandlers()
  session.set(null)
})
afterAll(() => {
  server.close()
})
