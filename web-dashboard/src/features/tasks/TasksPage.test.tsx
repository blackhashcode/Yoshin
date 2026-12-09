import { screen, waitFor, within } from '@testing-library/react'
import { http, HttpResponse } from 'msw'
import { describe, expect, it } from 'vitest'
import { page, problem, tasks } from '../../test/fixtures'
import { renderRoute } from '../../test/render'
import { server } from '../../test/server'

describe('TasksPage', () => {
  it('shows a loading state first', () => {
    renderRoute('/tasks')
    expect(screen.getByRole('status')).toHaveTextContent('Loading')
  })

  it('lists open tasks with overdue ones marked', async () => {
    const urls: URL[] = []
    server.use(
      http.get('/api/v1/tasks', ({ request }) => {
        urls.push(new URL(request.url))
        return HttpResponse.json(page(tasks))
      }),
    )
    renderRoute('/tasks')
    const row = (await screen.findByText('Call about missed doses')).closest('tr') as HTMLElement
    expect(within(row).getByText('Overdue')).toBeInTheDocument()
    expect(within(row).getByRole('link', { name: 'Karim Ali' })).toHaveAttribute(
      'href',
      '/patients/p-high',
    )
    const other = screen.getByText('Review BP log').closest('tr') as HTMLElement
    expect(within(other).queryByText('Overdue')).not.toBeInTheDocument()
    expect(urls[0]?.searchParams.get('status')).toBe('OPEN')
  })

  it('shows empty and error states', async () => {
    server.use(http.get('/api/v1/tasks', () => HttpResponse.json(page([]))))
    renderRoute('/tasks')
    expect(await screen.findByText('No tasks.')).toBeInTheDocument()

    server.use(
      http.get('/api/v1/tasks', () => HttpResponse.json(problem(500, 'x'), { status: 500 })),
    )
    renderRoute('/tasks')
    expect(await screen.findByRole('button', { name: 'Try again' })).toBeInTheDocument()
  })

  it('marks a task done and reopens a done one', async () => {
    const calls: unknown[] = []
    server.use(
      http.get('/api/v1/tasks', () =>
        HttpResponse.json(page([tasks[0], { ...tasks[1], status: 'DONE', overdue: false }])),
      ),
      http.patch('/api/v1/tasks/:taskId', async ({ request, params }) => {
        calls.push({ id: params.taskId, body: await request.json() })
        return HttpResponse.json(tasks[0])
      }),
    )
    const { user } = renderRoute('/tasks?status=ALL')
    await user.click(await screen.findByRole('button', { name: 'Mark done' }))
    await user.click(screen.getByRole('button', { name: 'Reopen' }))
    await waitFor(() => {
      expect(calls).toEqual([
        { id: 't-1', body: { status: 'DONE' } },
        { id: 't-2', body: { status: 'OPEN' } },
      ])
    })
  })
})
