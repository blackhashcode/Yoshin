import type { components } from './schema'

/** Short names for the generated API schemas. Never hand-write API types: run `npm run gen:api`. */
type S = components['schemas']

export type Me = S['MeResponse']
export type TokenResponse = S['TokenResponse']
export type ProblemDetail = S['ProblemDetail']
export type PatientSummary = S['PatientSummary']
export type PatientDetail = S['PatientDetail']
export type TrendResponse = S['TrendResponse']
export type Alert = S['AlertResponse']
export type ClinicianAlert = S['ClinicianAlertResponse']
export type Note = S['NoteResponse']
export type Task = S['TaskResponse']

export type RiskLevel = NonNullable<PatientSummary['riskLevel']>
export type AlertStatus = NonNullable<Alert['status']>
export type AlertSeverity = NonNullable<Alert['severity']>
export type TrendMetric = NonNullable<TrendResponse['metric']>
export type TaskStatus = NonNullable<Task['status']>

export interface Page<T> {
  content?: T[]
  page?: number
  size?: number
  totalElements?: number
  totalPages?: number
}
