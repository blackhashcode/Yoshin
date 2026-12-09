import type {
  ClinicianAlert,
  Me,
  Note,
  Page,
  PatientDetail,
  PatientSummary,
  Task,
  TrendResponse,
} from '../api/types'

/** Sample data only, shaped like the backend's responses (docs/api-contract.md). */
export const clinicianUser: Me = {
  id: 'u-1',
  role: 'CLINICIAN',
  displayName: 'Dr. Test',
  preferredLanguage: 'EN',
  email: 'dr.test@yoshin.local',
  clinicianId: 'c-1',
}

export const patients: PatientSummary[] = [
  {
    id: 'p-high',
    displayName: 'Karim Ali',
    phone: '+8801700000011',
    riskLevel: 'HIGH',
    surgeryType: 'CABG',
    surgeryDate: '2026-11-02',
    lastCheckInAt: '2026-12-01T03:00:00Z',
    openAlerts: 2,
  },
  {
    id: 'p-watch',
    displayName: 'Amina Begum',
    phone: '+8801700000012',
    riskLevel: 'WATCH',
    surgeryType: 'PCI',
    lastCheckInAt: null,
    openAlerts: 1,
  },
  {
    id: 'p-stable',
    displayName: 'Rahim Uddin',
    phone: '+8801700000013',
    riskLevel: 'STABLE',
    lastCheckInAt: '2026-12-09T03:00:00Z',
    openAlerts: 0,
  },
]

export const patientDetail: PatientDetail = {
  id: 'p-high',
  displayName: 'Karim Ali',
  phone: '+8801700000011',
  preferredLanguage: 'BN',
  surgeryType: 'CABG',
  surgeryDate: '2026-11-02',
  dischargeDate: '2026-11-09',
  emergencyPhone: '+8801710000011',
  timezone: 'Asia/Dhaka',
  riskLevel: 'HIGH',
  assignedClinicianId: 'c-1',
  assignedClinicianName: 'Dr. Test',
  stats: {
    lastCheckInAt: '2026-12-08T03:00:00Z',
    checkInsLast7Days: 5,
    dosesDue: 14,
    dosesTaken: 12,
    medicationAdherence: 12 / 14,
    exerciseSessionsCompleted: 3,
    exerciseSessionsPlanned: 5,
    openAlerts: { HIGH: 1, WATCH: 1 },
  },
}

export const painTrend: TrendResponse = {
  metric: 'PAIN',
  days: 30,
  points: [
    { at: '2026-12-01T03:00:00Z', values: { pain: 3 } },
    { at: '2026-12-02T03:00:00Z', values: { pain: 5 } },
  ],
}

export const alerts: ClinicianAlert[] = [
  {
    patientName: 'Karim Ali',
    alert: {
      id: 'a-1',
      patientId: 'p-high',
      type: 'EMERGENCY_ANSWER',
      severity: 'HIGH',
      messageKey: 'alert.emergencyAnswer',
      status: 'OPEN',
      createdAt: '2026-12-09T03:00:00Z',
    },
  },
  {
    patientName: 'Amina Begum',
    alert: {
      id: 'a-2',
      patientId: 'p-watch',
      type: 'MISSED_MEDICATION',
      severity: 'WATCH',
      messageKey: 'alert.missedMedication',
      status: 'ACKNOWLEDGED',
      createdAt: '2026-12-08T03:00:00Z',
    },
  },
]

export const notes: Note[] = [
  {
    id: 'n-1',
    patientId: 'p-high',
    clinicianName: 'Dr. Test',
    body: 'Called patient; BP fine on recheck.',
    createdAt: '2026-12-08T05:00:00Z',
  },
]

export const tasks: Task[] = [
  {
    id: 't-1',
    patientId: 'p-high',
    patientName: 'Karim Ali',
    title: 'Call about missed doses',
    dueDate: '2026-12-01',
    status: 'OPEN',
    overdue: true,
  },
  {
    id: 't-2',
    patientId: 'p-watch',
    patientName: 'Amina Begum',
    title: 'Review BP log',
    dueDate: '2026-12-20',
    status: 'OPEN',
    overdue: false,
  },
]

export function page<T>(content: T[], totalPages = 1, number = 0): Page<T> {
  return { content, page: number, size: 20, totalElements: content.length, totalPages }
}

export function problem(status: number, detail: string) {
  return { type: 'about:blank', title: 'Error', status, detail }
}
