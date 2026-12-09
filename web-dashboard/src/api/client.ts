import createClient from 'openapi-fetch'
import type { paths } from './schema'
import { session } from './session'
import type { ProblemDetail, TokenResponse } from './types'

/** An error response from the API, with the RFC 9457 problem details when the server sent them. */
export class ApiError extends Error {
  readonly status: number
  readonly problem: ProblemDetail | undefined

  constructor(status: number, problem?: ProblemDetail) {
    super(problem?.detail ?? problem?.title ?? `HTTP ${status}`)
    this.name = 'ApiError'
    this.status = status
    this.problem = problem
  }
}

const baseUrl = (import.meta.env.VITE_API_BASE_URL as string | undefined) ?? window.location.origin

let refreshing: Promise<boolean> | null = null

/** Exchanges the refresh token for new tokens; concurrent callers share one request. */
function refreshTokens(): Promise<boolean> {
  refreshing ??= (async () => {
    const current = session.get()
    if (!current) return false
    try {
      const res = await globalThis.fetch(`${baseUrl}/api/v1/auth/refresh`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ refreshToken: current.refreshToken }),
      })
      if (!res.ok) return false
      const tokens = (await res.json()) as TokenResponse
      if (!tokens.accessToken || !tokens.refreshToken) return false
      session.set({
        accessToken: tokens.accessToken,
        refreshToken: tokens.refreshToken,
        user: tokens.user ?? current.user,
      })
      return true
    } catch {
      return false
    }
  })().finally(() => {
    refreshing = null
  })
  return refreshing
}

function withToken(request: Request): Request {
  const token = session.get()?.accessToken
  if (token) request.headers.set('Authorization', `Bearer ${token}`)
  return request
}

/** Adds the access token; on a 401 refreshes once and retries, otherwise signs the user out. */
async function authFetch(request: Request): Promise<Response> {
  const retry = request.clone()
  const response = await globalThis.fetch(withToken(request))
  if (response.status !== 401 || request.url.includes('/api/v1/auth/') || !session.get()) {
    return response
  }
  if (await refreshTokens()) {
    return globalThis.fetch(withToken(retry))
  }
  session.set(null)
  return response
}

export const api = createClient<paths>({ baseUrl, fetch: authFetch })

/** Returns the body of a successful call, or throws an {@link ApiError}. */
export async function call<T>(
  promise: Promise<{ data?: T; error?: unknown; response: Response }>,
): Promise<T> {
  const { data, error, response } = await promise
  if (!response.ok) {
    throw new ApiError(response.status, error as ProblemDetail | undefined)
  }
  return data as T
}
