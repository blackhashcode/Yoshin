import { useTranslation } from 'react-i18next'
import { Link, useParams } from 'react-router'
import { usePatient } from '../../api/hooks'
import type { PatientDetail } from '../../api/types'
import { RiskPill } from '../../components/Pill'
import { ErrorState, Loading } from '../../components/QueryStates'
import { useFormat } from '../../i18n/format'
import { NewTaskForm } from '../tasks/NewTaskForm'
import { NotesPanel } from './NotesPanel'
import { TrendsPanel } from './TrendsPanel'

export function PatientDetailPage() {
  const { t } = useTranslation()
  const { patientId = '' } = useParams()
  const query = usePatient(patientId)

  return (
    <section className="flex flex-col gap-4">
      <Link to="/patients" className="text-sm text-brand-700 hover:underline">
        ← {t('patient.back')}
      </Link>
      {query.isPending ? (
        <Loading />
      ) : query.isError ? (
        <ErrorState
          error={query.error}
          onRetry={() => void query.refetch()}
          messages={{ 403: t('patient.forbidden'), 404: t('patient.notFound') }}
        />
      ) : (
        <>
          <PatientHeader patient={query.data} />
          <StatsCards patient={query.data} />
          <TrendsPanel patientId={patientId} />
          <div className="grid gap-4 lg:grid-cols-2">
            <NotesPanel patientId={patientId} />
            <NewTaskForm patientId={patientId} />
          </div>
        </>
      )}
    </section>
  )
}

function PatientHeader({ patient }: { patient: PatientDetail }) {
  const { t } = useTranslation()
  const format = useFormat()
  const facts: [string, string | undefined][] = [
    [t('patient.phone'), patient.phone],
    [t('patient.surgery'), patient.surgeryType],
    [t('patient.surgeryDate'), format.date(patient.surgeryDate)],
    [t('patient.dischargeDate'), format.date(patient.dischargeDate)],
    [t('patient.clinician'), patient.assignedClinicianName],
    [t('patient.emergencyPhone'), patient.emergencyPhone],
  ]
  return (
    <div className="rounded-lg border bg-white p-4">
      <div className="flex items-center gap-3">
        <h1 className="text-2xl font-semibold">{patient.displayName}</h1>
        <RiskPill risk={patient.riskLevel} />
      </div>
      <dl className="mt-3 grid grid-cols-2 gap-x-6 gap-y-2 text-sm md:grid-cols-3">
        {facts.map(([label, value]) => (
          <div key={label}>
            <dt className="text-slate-500">{label}</dt>
            <dd>{value ?? t('common.none')}</dd>
          </div>
        ))}
      </dl>
    </div>
  )
}

function StatsCards({ patient }: { patient: PatientDetail }) {
  const { t } = useTranslation()
  const format = useFormat()
  const s = patient.stats ?? {}
  const cards: { label: string; value: string; detail?: string }[] = [
    {
      label: t('patient.stats.lastCheckIn'),
      value: format.dateTime(s.lastCheckInAt) ?? t('common.never'),
    },
    { label: t('patient.stats.checkIns'), value: String(s.checkInsLast7Days ?? 0) },
    {
      label: t('patient.stats.adherence'),
      value:
        s.medicationAdherence == null
          ? t('patient.stats.noDoses')
          : format.percent(s.medicationAdherence),
      detail:
        s.medicationAdherence == null
          ? undefined
          : t('patient.stats.adherenceDetail', { taken: s.dosesTaken ?? 0, due: s.dosesDue ?? 0 }),
    },
    {
      label: t('patient.stats.exercise'),
      value: String(s.exerciseSessionsCompleted ?? 0),
      detail: t('patient.stats.exerciseDetail', {
        done: s.exerciseSessionsCompleted ?? 0,
        planned: s.exerciseSessionsPlanned ?? 0,
      }),
    },
    {
      label: t('patient.stats.openAlerts'),
      value: String((s.openAlerts?.HIGH ?? 0) + (s.openAlerts?.WATCH ?? 0)),
      detail: t('patient.stats.openAlertsDetail', {
        high: s.openAlerts?.HIGH ?? 0,
        watch: s.openAlerts?.WATCH ?? 0,
      }),
    },
  ]
  return (
    <section aria-label={t('patient.stats.title')}>
      <h2 className="mb-2 text-sm font-medium text-slate-600">{t('patient.stats.title')}</h2>
      <div className="grid grid-cols-2 gap-3 md:grid-cols-5">
        {cards.map((c) => (
          <div key={c.label} className="rounded-lg border bg-white p-3">
            <p className="text-xs text-slate-500">{c.label}</p>
            <p className="text-lg font-semibold">{c.value}</p>
            {c.detail && <p className="text-xs text-slate-500">{c.detail}</p>}
          </div>
        ))}
      </div>
    </section>
  )
}
