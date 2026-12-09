import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { api, call } from './client'
import type {
  AlertSeverity,
  AlertStatus,
  ClinicianAlert,
  Note,
  Page,
  PatientDetail,
  PatientSummary,
  RiskLevel,
  Task,
  TaskStatus,
  TrendMetric,
  TrendResponse,
} from './types'

export const PAGE_SIZE = 20

// ---- patients ----

export interface PatientListParams {
  page: number
  risk?: RiskLevel
  q?: string
}

export function usePatients({ page, risk, q }: PatientListParams) {
  return useQuery({
    queryKey: ['patients', { page, risk, q }],
    // Sorting (risk, then longest since last check-in) is done by the server.
    queryFn: () =>
      call<Page<PatientSummary>>(
        api.GET('/api/v1/patients', {
          params: { query: { page, size: PAGE_SIZE, risk, q: q || undefined } },
        }),
      ),
    placeholderData: keepPreviousData,
  })
}

export function usePatient(patientId: string) {
  return useQuery({
    queryKey: ['patient', patientId],
    queryFn: () =>
      call<PatientDetail>(
        api.GET('/api/v1/patients/{patientId}', { params: { path: { patientId } } }),
      ),
  })
}

export function useTrends(patientId: string, metric: TrendMetric | undefined, days: number) {
  return useQuery({
    queryKey: ['trends', patientId, metric, days],
    queryFn: () =>
      call<TrendResponse>(
        api.GET('/api/v1/patients/{patientId}/trends', {
          params: { path: { patientId }, query: { metric, days } },
        }),
      ),
  })
}

// ---- alerts ----

export interface AlertListParams {
  page: number
  status?: AlertStatus
  severity?: AlertSeverity
  patientId?: string
}

export function useAlerts({ page, status, severity, patientId }: AlertListParams) {
  return useQuery({
    queryKey: ['alerts', { page, status, severity, patientId }],
    queryFn: () =>
      call<Page<ClinicianAlert>>(
        api.GET('/api/v1/alerts', {
          params: { query: { page, size: PAGE_SIZE, status, severity, patientId } },
        }),
      ),
    placeholderData: keepPreviousData,
  })
}

export function useUpdateAlert() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: ({
      alertId,
      status,
      note,
    }: {
      alertId: string
      status: 'ACKNOWLEDGED' | 'RESOLVED'
      note?: string
    }) =>
      call<ClinicianAlert>(
        api.PATCH('/api/v1/alerts/{alertId}', {
          params: { path: { alertId } },
          body: { status, note: note || null },
        }),
      ),
    // The risk level changes too, so patient lists and details are refreshed as well.
    onSuccess: () =>
      Promise.all(
        ['alerts', 'patients', 'patient'].map((key) =>
          queryClient.invalidateQueries({ queryKey: [key] }),
        ),
      ),
  })
}

// ---- notes ----

export function useNotes(patientId: string, page: number) {
  return useQuery({
    queryKey: ['notes', patientId, page],
    queryFn: () =>
      call<Page<Note>>(
        api.GET('/api/v1/patients/{patientId}/notes', {
          params: { path: { patientId }, query: { page, size: PAGE_SIZE } },
        }),
      ),
    placeholderData: keepPreviousData,
  })
}

export function useAddNote(patientId: string) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (body: string) =>
      call<Note>(
        api.POST('/api/v1/patients/{patientId}/notes', {
          params: { path: { patientId } },
          body: { body },
        }),
      ),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['notes', patientId] }),
  })
}

// ---- tasks ----

export interface TaskListParams {
  page: number
  status?: TaskStatus
  patientId?: string
}

export function useTasks({ page, status, patientId }: TaskListParams) {
  return useQuery({
    queryKey: ['tasks', { page, status, patientId }],
    queryFn: () =>
      call<Page<Task>>(
        api.GET('/api/v1/tasks', {
          params: { query: { page, size: PAGE_SIZE, status, patientId } },
        }),
      ),
    placeholderData: keepPreviousData,
  })
}

export function useCreateTask() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (body: { patientId: string; title: string; dueDate: string }) =>
      call<Task>(api.POST('/api/v1/tasks', { body })),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['tasks'] }),
  })
}

export function useUpdateTask() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: ({ taskId, status }: { taskId: string; status: TaskStatus }) =>
      call<Task>(
        api.PATCH('/api/v1/tasks/{taskId}', { params: { path: { taskId } }, body: { status } }),
      ),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['tasks'] }),
  })
}
