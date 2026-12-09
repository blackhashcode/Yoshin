import { screen } from '@testing-library/react'
import { http, HttpResponse } from 'msw'
import { describe, expect, it } from 'vitest'
import { session } from '../../api/session'
import { problem } from '../../test/fixtures'
import { renderRoute } from '../../test/render'
import { server } from '../../test/server'

async function fillAndSubmit(
  user: ReturnType<typeof renderRoute>['user'],
  email: string,
  password: string,
) {
  await user.type(screen.getByLabelText('Email'), email)
  await user.type(screen.getByLabelText('Password'), password)
  await user.click(screen.getByRole('button', { name: 'Sign in' }))
}

describe('LoginPage', () => {
  it('sends signed-out users to the login page', async () => {
    renderRoute('/alerts', { signedIn: false })
    expect(await screen.findByRole('heading', { name: 'Clinician sign in' })).toBeInTheDocument()
  })

  it('validates the form before calling the API', async () => {
    const { user } = renderRoute('/login', { signedIn: false })
    await user.click(screen.getByRole('button', { name: 'Sign in' }))
    expect(await screen.findByText('Enter a valid email address.')).toBeInTheDocument()
    expect(screen.getByText('This field is required.')).toBeInTheDocument()
    expect(session.get()).toBeNull()
  })

  it('signs in and goes back to the page that was asked for', async () => {
    let body: unknown
    server.use(
      http.post('/api/v1/auth/staff/login', async ({ request }) => {
        body = await request.json()
        return HttpResponse.json({
          accessToken: 'a',
          refreshToken: 'r',
          user: { role: 'CLINICIAN', displayName: 'Dr. Test' },
        })
      }),
    )
    const { user } = renderRoute('/tasks', { signedIn: false })
    await screen.findByRole('heading', { name: 'Clinician sign in' })
    await fillAndSubmit(user, 'dr.test@yoshin.local', 'secret')

    expect(await screen.findByRole('heading', { name: 'Follow-up tasks' })).toBeInTheDocument()
    expect(body).toEqual({ email: 'dr.test@yoshin.local', password: 'secret' })
    expect(session.get()?.accessToken).toBe('a')
  })

  it('shows a message for wrong credentials', async () => {
    server.use(
      http.post('/api/v1/auth/staff/login', () =>
        HttpResponse.json(problem(401, 'Bad credentials'), { status: 401 }),
      ),
    )
    const { user } = renderRoute('/login', { signedIn: false })
    await fillAndSubmit(user, 'dr.test@yoshin.local', 'wrong')
    expect(await screen.findByRole('alert')).toHaveTextContent('Email or password is incorrect.')
  })

  it('shows a message when the account is locked', async () => {
    server.use(
      http.post('/api/v1/auth/staff/login', () =>
        HttpResponse.json(problem(429, 'Locked'), { status: 429 }),
      ),
    )
    const { user } = renderRoute('/login', { signedIn: false })
    await fillAndSubmit(user, 'dr.test@yoshin.local', 'wrong')
    expect(await screen.findByRole('alert')).toHaveTextContent('Too many attempts')
  })

  it('refuses accounts that are not clinicians', async () => {
    server.use(
      http.post('/api/v1/auth/staff/login', () =>
        HttpResponse.json({ accessToken: 'a', refreshToken: 'r', user: { role: 'ADMIN' } }),
      ),
    )
    const { user } = renderRoute('/login', { signedIn: false })
    await fillAndSubmit(user, 'admin@yoshin.local', 'secret')
    expect(await screen.findByRole('alert')).toHaveTextContent('This dashboard is for clinicians.')
    expect(session.get()).toBeNull()
  })

  it('signs out from the header', async () => {
    const { user } = renderRoute('/patients')
    await user.click(await screen.findByRole('button', { name: 'Sign out' }))
    expect(await screen.findByRole('heading', { name: 'Clinician sign in' })).toBeInTheDocument()
    expect(session.get()).toBeNull()
  })
})
