import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { render } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { createMemoryRouter, RouterProvider } from 'react-router'
import { session } from '../api/session'
import { routes } from '../routes'
import { clinicianUser } from './fixtures'

export function signIn() {
  session.set({ accessToken: 'access-1', refreshToken: 'refresh-1', user: clinicianUser })
}

/** Renders the real app routes at `path`, signed in unless `signedIn: false`. */
export function renderRoute(path: string, { signedIn = true } = {}) {
  if (signedIn) signIn()
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
  })
  const router = createMemoryRouter(routes, { initialEntries: [path] })
  const user = userEvent.setup()
  const result = render(
    <QueryClientProvider client={queryClient}>
      <RouterProvider router={router} />
    </QueryClientProvider>,
  )
  return { ...result, router, user, queryClient }
}
