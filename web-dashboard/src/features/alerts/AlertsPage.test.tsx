import { screen, waitFor, within } from '@testing-library/react'
import { http, HttpResponse } from 'msw'
import { describe, expect, it } from 'vitest'
import { alerts, page, problem } from '../../test/fixtures'
import { renderRoute } from '../../test/render'
import { server } from '../../test/server'

function recordPatches() {
  const calls: { url: string; body: unknown }[] = []
  server.use(
    http.patch('/api/v1/alerts/:alertId', async ({ request }) => {
      calls.push({ url: new URL(request.url).pathname, body: await request.json() })
      return HttpResponse.json(alerts[0])
    }),
  )
  return calls
}

describe('AlertsPage', () => {
  it('shows a loading state first', () => {
    renderRoute('/alerts')
    expect(screen.getByRole('status')).toHaveTextContent('Loading')
  })

  it('asks for open alerts by default and lists them with names and labels', async () => {
    const urls: URL[] = []
    server.use(
      http.get('/api/v1/alerts', ({ request }) => {
        urls.push(new URL(request.url))
        return HttpResponse.json(page(alerts))
      }),
    )
    renderRoute('/alerts')
    expect(await screen.findByRole('link', { name: 'Karim Ali' })).toHaveAttribute(
      'href',
      '/patients/p-high',
    )
    expect(screen.getByText('Emergency answer in check-in')).toBeInTheDocument()
    expect(screen.getByText('Missed medication doses')).toBeInTheDocument()
    expect(urls[0]?.searchParams.get('status')).toBe('OPEN')
  })

  it('shows empty and error states', async () => {
    server.use(http.get('/api/v1/alerts', () => HttpResponse.json(page([]))))
    renderRoute('/alerts')
    expect(await screen.findByText('No alerts.')).toBeInTheDocument()

    server.use(
      http.get('/api/v1/alerts', () => HttpResponse.json(problem(500, 'x'), { status: 500 })),
    )
    renderRoute('/alerts')
    expect(await screen.findByRole('button', { name: 'Try again' })).toBeInTheDocument()
  })

  it('filters by status and severity', async () => {
    const urls: URL[] = []
    server.use(
      http.get('/api/v1/alerts', ({ request }) => {
        urls.push(new URL(request.url))
        return HttpResponse.json(page(alerts))
      }),
    )
    const { user } = renderRoute('/alerts')
    await screen.findByRole('link', { name: 'Karim Ali' })
    await user.selectOptions(screen.getByLabelText('Status'), 'ALL')
    await user.selectOptions(screen.getByLabelText('Severity'), 'HIGH')
    await waitFor(() => {
      expect(urls.at(-1)?.searchParams.get('severity')).toBe('HIGH')
    })
    expect(urls.at(-1)?.searchParams.has('status')).toBe(false)
  })

  it('acknowledges an open alert', async () => {
    const calls = recordPatches()
    const { user } = renderRoute('/alerts')
    const row = (await screen.findByRole('link', { name: 'Karim Ali' })).closest(
      'tr',
    ) as HTMLElement
    await user.click(within(row).getByRole('button', { name: 'Acknowledge' }))
    await waitFor(() => {
      expect(calls).toEqual([
        { url: '/api/v1/alerts/a-1', body: { status: 'ACKNOWLEDGED', note: null } },
      ])
    })
  })

  it('resolves an alert with a note; acknowledged alerts cannot be acknowledged again', async () => {
    const calls = recordPatches()
    const { user } = renderRoute('/alerts')
    const row = (await screen.findByRole('link', { name: 'Amina Begum' })).closest(
      'tr',
    ) as HTMLElement
    expect(within(row).queryByRole('button', { name: 'Acknowledge' })).not.toBeInTheDocument()

    await user.click(within(row).getByRole('button', { name: 'Resolve…' }))
    await user.type(within(row).getByLabelText('Note (optional)'), 'Doses back on track')
    await user.click(within(row).getByRole('button', { name: 'Resolve' }))
    await waitFor(() => {
      expect(calls).toEqual([
        { url: '/api/v1/alerts/a-2', body: { status: 'RESOLVED', note: 'Doses back on track' } },
      ])
    })
  })

  it('reports a failed update', async () => {
    server.use(
      http.patch('/api/v1/alerts/:alertId', () =>
        HttpResponse.json(problem(409, 'Alert is already resolved'), { status: 409 }),
      ),
    )
    const { user } = renderRoute('/alerts')
    const row = (await screen.findByRole('link', { name: 'Karim Ali' })).closest(
      'tr',
    ) as HTMLElement
    await user.click(within(row).getByRole('button', { name: 'Acknowledge' }))
    expect(await within(row).findByRole('alert')).toHaveTextContent('Alert is already resolved')
  })
})
