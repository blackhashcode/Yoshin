import { screen, waitFor } from '@testing-library/react'
import { http, HttpResponse } from 'msw'
import { describe, expect, it } from 'vitest'
import i18n from '../../i18n'
import { page, problem } from '../../test/fixtures'
import { renderRoute } from '../../test/render'
import { server } from '../../test/server'

describe('PatientDetailPage', () => {
  it('shows a loading state first', async () => {
    renderRoute('/patients/p-high')
    // The page is a lazy route that pulls in the chart library; on a cold, busy machine that import
    // alone can take longer than the default 1 s wait.
    expect((await screen.findAllByRole('status', {}, { timeout: 5000 }))[0]).toHaveTextContent(
      'Loading',
    )
  })

  it('shows counts with Bangla digits in Bangla', async () => {
    await i18n.changeLanguage('bn')
    try {
      renderRoute('/patients/p-high')
      expect(await screen.findByText('৮৬%')).toBeInTheDocument()
      expect(screen.getByText('১৪টির মধ্যে ১২টি ডোজ')).toBeInTheDocument()
      expect(screen.getByText('পরিকল্পিত ৫টির মধ্যে ৩টি')).toBeInTheDocument()
    } finally {
      await i18n.changeLanguage('en')
    }
  })

  it('shows the profile and 7-day stats', async () => {
    renderRoute('/patients/p-high')
    expect(await screen.findByRole('heading', { name: 'Karim Ali' })).toBeInTheDocument()
    expect(screen.getByText('High risk')).toBeInTheDocument()
    expect(screen.getByText('86%')).toBeInTheDocument()
    expect(screen.getByText('12 of 14 doses')).toBeInTheDocument()
    expect(screen.getByText('3 of 5 planned')).toBeInTheDocument()
    expect(screen.getByText('1 high, 1 watch')).toBeInTheDocument()
  })

  it.each([
    [404, 'Patient not found.'],
    [403, 'This patient is not assigned to you.'],
  ])('explains a %i', async (status, message) => {
    server.use(
      http.get('/api/v1/patients/:patientId', () =>
        HttpResponse.json(problem(status, 'x'), { status }),
      ),
    )
    renderRoute('/patients/p-other')
    expect(await screen.findByRole('alert')).toHaveTextContent(message)
  })

  it('draws the trend chart and reloads it for another measure and period', async () => {
    const urls: URL[] = []
    server.use(
      http.get('/api/v1/patients/:patientId/trends', ({ request }) => {
        urls.push(new URL(request.url))
        return HttpResponse.json({
          metric: 'PAIN',
          days: 30,
          points: [{ at: '2026-12-01T03:00:00Z', values: { pain: 4 } }],
        })
      }),
    )
    const { user } = renderRoute('/patients/p-high')
    expect(await screen.findByRole('figure', { name: 'Pain' })).toBeInTheDocument()
    expect(urls[0]?.searchParams.get('metric')).toBe('PAIN')
    expect(urls[0]?.searchParams.get('days')).toBe('30')

    await user.selectOptions(screen.getByLabelText('Measure'), 'BLOOD_PRESSURE')
    await user.selectOptions(screen.getByLabelText('Period'), '7')
    await waitFor(() => {
      expect(urls.at(-1)?.searchParams.get('metric')).toBe('BLOOD_PRESSURE')
      expect(urls.at(-1)?.searchParams.get('days')).toBe('7')
    })
  })

  it('shows empty and error states for trends', async () => {
    server.use(
      http.get('/api/v1/patients/:patientId/trends', () =>
        HttpResponse.json({ metric: 'PAIN', days: 30, points: [] }),
      ),
    )
    renderRoute('/patients/p-high')
    expect(await screen.findByText('No check-ins in this period.')).toBeInTheDocument()

    server.use(
      http.get('/api/v1/patients/:patientId/trends', () =>
        HttpResponse.json(problem(500, 'x'), { status: 500 }),
      ),
    )
    renderRoute('/patients/p-high')
    expect(await screen.findByRole('button', { name: 'Try again' })).toBeInTheDocument()
  })

  it('lists notes and adds one', async () => {
    let body: unknown
    server.use(
      http.post('/api/v1/patients/:patientId/notes', async ({ request }) => {
        body = await request.json()
        return HttpResponse.json({ id: 'n-2', body: 'x' }, { status: 201 })
      }),
    )
    const { user } = renderRoute('/patients/p-high')
    expect(await screen.findByText('Called patient; BP fine on recheck.')).toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: 'Add note' }))
    expect(await screen.findByText('This field is required.')).toBeInTheDocument()

    await user.type(screen.getByLabelText('New note'), 'Discussed walking plan.')
    await user.click(screen.getByRole('button', { name: 'Add note' }))
    await waitFor(() => {
      expect(body).toEqual({ body: 'Discussed walking plan.' })
    })
    await waitFor(() => {
      expect(screen.getByLabelText('New note')).toHaveValue('')
    })
  })

  it('shows an empty notes state', async () => {
    server.use(http.get('/api/v1/patients/:patientId/notes', () => HttpResponse.json(page([]))))
    renderRoute('/patients/p-high')
    expect(await screen.findByText('No notes yet.')).toBeInTheDocument()
  })

  it('adds a follow-up task for this patient', async () => {
    let body: unknown
    server.use(
      http.post('/api/v1/tasks', async ({ request }) => {
        body = await request.json()
        return HttpResponse.json({ id: 't-9' }, { status: 201 })
      }),
    )
    const { user } = renderRoute('/patients/p-high')
    await screen.findByRole('heading', { name: 'Karim Ali' })
    await user.type(screen.getByLabelText('Task'), 'Call on Friday')
    await user.type(screen.getByLabelText('Due date'), '2026-12-12')
    await user.click(screen.getByRole('button', { name: 'Add task' }))

    expect(await screen.findByText('Task added.')).toBeInTheDocument()
    expect(body).toEqual({ patientId: 'p-high', title: 'Call on Friday', dueDate: '2026-12-12' })
  })
})
