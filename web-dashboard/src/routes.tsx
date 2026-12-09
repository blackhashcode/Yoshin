import { Navigate, type RouteObject } from 'react-router'
import { Layout } from './components/Layout'
import { AlertsPage } from './features/alerts/AlertsPage'
import { LoginPage } from './features/auth/LoginPage'
import { RequireAuth } from './features/auth/RequireAuth'
import { PatientListPage } from './features/patients/PatientListPage'
import { TasksPage } from './features/tasks/TasksPage'

export const routes: RouteObject[] = [
  { path: '/login', element: <LoginPage /> },
  {
    element: <RequireAuth />,
    children: [
      {
        element: <Layout />,
        children: [
          { index: true, element: <Navigate to="/patients" replace /> },
          { path: '/patients', element: <PatientListPage /> },
          {
            path: '/patients/:patientId',
            // Loaded on demand: it carries the chart library.
            lazy: async () => ({
              Component: (await import('./features/patients/PatientDetailPage')).PatientDetailPage,
            }),
          },
          { path: '/alerts', element: <AlertsPage /> },
          { path: '/tasks', element: <TasksPage /> },
          { path: '*', element: <Navigate to="/patients" replace /> },
        ],
      },
    ],
  },
]
