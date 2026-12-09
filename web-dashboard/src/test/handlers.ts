import { http, HttpResponse } from 'msw'
import {
  alerts,
  clinicianUser,
  notes,
  page,
  painTrend,
  patientDetail,
  patients,
  tasks,
} from './fixtures'

/** Default happy-path handlers mirroring docs/api-contract.md. Tests override them with server.use(). */
export const handlers = [
  http.post('/api/v1/auth/staff/login', () =>
    HttpResponse.json({
      accessToken: 'access-1',
      refreshToken: 'refresh-1',
      tokenType: 'Bearer',
      expiresIn: 900,
      user: clinicianUser,
    }),
  ),
  http.get('/api/v1/patients', () => HttpResponse.json(page(patients))),
  http.get('/api/v1/patients/:patientId', () => HttpResponse.json(patientDetail)),
  http.get('/api/v1/patients/:patientId/trends', () => HttpResponse.json(painTrend)),
  http.get('/api/v1/patients/:patientId/notes', () => HttpResponse.json(page(notes))),
  http.post('/api/v1/patients/:patientId/notes', () =>
    HttpResponse.json({ ...notes[0], id: 'n-new' }, { status: 201 }),
  ),
  http.get('/api/v1/alerts', () => HttpResponse.json(page(alerts))),
  http.patch('/api/v1/alerts/:alertId', () => HttpResponse.json(alerts[0])),
  http.get('/api/v1/tasks', () => HttpResponse.json(page(tasks))),
  http.post('/api/v1/tasks', () =>
    HttpResponse.json({ ...tasks[1], id: 't-new' }, { status: 201 }),
  ),
  http.patch('/api/v1/tasks/:taskId', () => HttpResponse.json({ ...tasks[0], status: 'DONE' })),
]
