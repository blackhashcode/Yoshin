import { screen, waitFor, within } from '@testing-library/react'
import { http, HttpResponse } from 'msw'
import { describe, expect, it } from 'vitest'
import { page, patients, problem } from '../../test/fixtures'
import { renderRoute } from '../../test/render'
import { server } from '../../test/server'

function recordPatientQueries() {
  const urls: URL[] = []
  server.use(
    http.get('/api/v1/patients', ({ request }) => {
      urls.push(new URL(request.url))
      return HttpResponse.json(page(patients, 3))
    }),
  )
  return urls
}

describe('PatientListPage', () => {
  it('shows a loading state first', () => {
    renderRoute('/patients')
    expect(screen.getByRole('status')).toHaveTextContent('Loading')
  })

  it('lists patients in the order the server sorted them, with risk as text', async () => {
    renderRoute('/patients')
    const rows = await screen.findAllByRole('row')
    const names = rows.slice(1).map((r) => within(r).getByRole('link').textContent)
    expect(names).toEqual(['Karim Ali', 'Amina Begum', 'Rahim Uddin'])
    expect(within(rows[1] as HTMLElement).getByText('High risk')).toBeInTheDocument()
    expect(within(rows[2] as HTMLElement).getByText('Never')).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Karim Ali' })).toHaveAttribute(
      'href',
      '/patients/p-high',
    )
  })

  it('shows an empty state', async () => {
    server.use(http.get('/api/v1/patients', () => HttpResponse.json(page([]))))
    renderRoute('/patients')
    expect(await screen.findByText('No patients match.')).toBeInTheDocument()
  })

  it('shows an error with a retry button', async () => {
    let calls = 0
    server.use(
      http.get('/api/v1/patients', () => {
        calls += 1
        return calls === 1
          ? HttpResponse.json(problem(500, 'boom'), { status: 500 })
          : HttpResponse.json(page(patients))
      }),
    )
    const { user } = renderRoute('/patients')
    expect(await screen.findByRole('alert')).toHaveTextContent('Something went wrong.')
    await user.click(screen.getByRole('button', { name: 'Try again' }))
    expect(await screen.findByRole('link', { name: 'Karim Ali' })).toBeInTheDocument()
  })

  it('filters by risk and searches on the server', async () => {
    const urls = recordPatientQueries()
    const { user } = renderRoute('/patients')
    await screen.findByRole('link', { name: 'Karim Ali' })

    await user.selectOptions(screen.getByLabelText('Risk'), 'WATCH')
    await waitFor(() => {
      expect(urls.at(-1)?.searchParams.get('risk')).toBe('WATCH')
    })

    await user.type(screen.getByRole('searchbox'), 'amina')
    await waitFor(() => {
      expect(urls.at(-1)?.searchParams.get('q')).toBe('amina')
    })
    expect(urls.at(-1)?.searchParams.get('risk')).toBe('WATCH')
    expect(urls.at(-1)?.searchParams.get('page')).toBe('0')
  })

  it('pages through results', async () => {
    const urls = recordPatientQueries()
    const { user } = renderRoute('/patients')
    expect(await screen.findByText('Page 1 of 3')).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: 'Next' }))
    await waitFor(() => {
      expect(urls.at(-1)?.searchParams.get('page')).toBe('1')
    })
    expect(await screen.findByText('Page 2 of 3')).toBeInTheDocument()
  })

  it('switches language', async () => {
    const { user } = renderRoute('/patients')
    await screen.findByRole('link', { name: 'Karim Ali' })
    await user.selectOptions(screen.getByLabelText('Language'), 'ja')
    expect(await screen.findByRole('heading', { name: '担当患者' })).toBeInTheDocument()
    expect(within(screen.getByRole('table')).getByText('高リスク')).toBeInTheDocument()
    expect(document.documentElement.lang).toBe('ja')
  })
})
