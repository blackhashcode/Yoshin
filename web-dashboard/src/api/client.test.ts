import { http, HttpResponse } from 'msw'
import { describe, expect, it } from 'vitest'
import { problem } from '../test/fixtures'
import { signIn } from '../test/render'
import { server } from '../test/server'
import { api, ApiError, call } from './client'
import { session } from './session'

describe('api client', () => {
  it('sends the access token', async () => {
    signIn()
    let auth: string | null = null
    server.use(
      http.get('/api/v1/tasks', ({ request }) => {
        auth = request.headers.get('Authorization')
        return HttpResponse.json({ content: [] })
      }),
    )
    await call(api.GET('/api/v1/tasks'))
    expect(auth).toBe('Bearer access-1')
  })

  it('refreshes an expired token once and retries the request', async () => {
    signIn()
    let refreshes = 0
    server.use(
      http.get('/api/v1/tasks', ({ request }) =>
        request.headers.get('Authorization') === 'Bearer access-2'
          ? HttpResponse.json({ content: [], totalElements: 0 })
          : HttpResponse.json(problem(401, 'expired'), { status: 401 }),
      ),
      http.post('/api/v1/auth/refresh', async ({ request }) => {
        refreshes += 1
        expect(await request.json()).toEqual({ refreshToken: 'refresh-1' })
        return HttpResponse.json({ accessToken: 'access-2', refreshToken: 'refresh-2' })
      }),
    )
    const [a, b] = await Promise.all([
      call(api.GET('/api/v1/tasks')),
      call(api.GET('/api/v1/tasks')),
    ])
    expect(a).toEqual({ content: [], totalElements: 0 })
    expect(b).toEqual(a)
    expect(refreshes).toBe(1)
    expect(session.get()).toMatchObject({ accessToken: 'access-2', refreshToken: 'refresh-2' })
  })

  it('signs out when the refresh token is rejected', async () => {
    signIn()
    server.use(
      http.get('/api/v1/tasks', () => HttpResponse.json(problem(401, 'expired'), { status: 401 })),
      http.post('/api/v1/auth/refresh', () =>
        HttpResponse.json(problem(401, 'revoked'), { status: 401 }),
      ),
    )
    await expect(call(api.GET('/api/v1/tasks'))).rejects.toBeInstanceOf(ApiError)
    expect(session.get()).toBeNull()
  })

  it('turns problem details into an ApiError', async () => {
    signIn()
    server.use(
      http.get('/api/v1/tasks', () =>
        HttpResponse.json(problem(403, 'Not your patient'), { status: 403 }),
      ),
    )
    const error = await call(api.GET('/api/v1/tasks')).catch((e: unknown) => e)
    expect(error).toBeInstanceOf(ApiError)
    expect(error).toMatchObject({ status: 403, message: 'Not your patient' })
  })
})
