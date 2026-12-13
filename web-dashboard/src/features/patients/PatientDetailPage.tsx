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
    <section className="flex flex-col gap-6">
      <Link to="/patients" className="inline-flex w-fit text-label-lg text-primary hover:underline">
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
          <div className="grid items-start gap-6 lg:grid-cols-2">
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
    <section className="flex flex-col gap-6 rounded-lg border border-outline-subtle bg-surface p-6">
      <div className="flex flex-wrap items-center gap-4">
        <h1 className="text-headline-md text-on-surface">{patient.displayName}</h1>
        <RiskPill risk={patient.riskLevel} />
      </div>
      <dl className="grid grid-cols-1 gap-4 sm:grid-cols-3">
        {facts.map(([label, value]) => (
          <div key={label} className="flex flex-col gap-1">
            <dt className="text-label-sm text-on-surface-muted">{label}</dt>
            <dd className="text-body-md text-on-surface tabular-nums">
              {value ?? t('common.none')}
            </dd>
          </div>
        ))}
      </dl>
    </section>
  )
}

function StatsCards({ patient }: { patient: PatientDetail }) {
  const { t } = useTranslation()
  const format = useFormat()
  const s = patient.stats ?? {}
  const cards: { label: string; value: string; detail?: string; compact?: boolean }[] = [
    {
      label: t('patient.stats.lastCheckIn'),
      value: format.dateTime(s.lastCheckInAt) ?? t('common.never'),
      compact: true,
    },
    { label: t('patient.stats.checkIns'), value: format.number(s.checkInsLast7Days ?? 0) },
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
      value: format.number(s.exerciseSessionsCompleted ?? 0),
      detail: t('patient.stats.exerciseDetail', {
        done: s.exerciseSessionsCompleted ?? 0,
        planned: s.exerciseSessionsPlanned ?? 0,
      }),
    },
    {
      label: t('patient.stats.openAlerts'),
      value: format.number((s.openAlerts?.HIGH ?? 0) + (s.openAlerts?.WATCH ?? 0)),
      detail: t('patient.stats.openAlertsDetail', {
        high: s.openAlerts?.HIGH ?? 0,
        watch: s.openAlerts?.WATCH ?? 0,
      }),
    },
  ]
  return (
    <section aria-label={t('patient.stats.title')} className="flex flex-col gap-2">
      <h2 className="text-label-md text-on-surface-muted">{t('patient.stats.title')}</h2>
      <div className="grid grid-cols-1 items-stretch gap-4 sm:grid-cols-2 lg:grid-cols-5">
        {cards.map((c) => (
          <div
            key={c.label}
            className="flex h-full flex-col gap-1 rounded-lg border border-outline-subtle bg-surface p-4"
          >
            <span className="text-label-sm text-on-surface-muted">{c.label}</span>
            <span
              className={`text-on-surface tabular-nums ${
                c.compact ? 'text-title-md' : 'text-headline-md'
              }`}
            >
              {c.value}
            </span>
            {c.detail && (
              <span className="text-label-sm text-on-surface-muted tabular-nums">{c.detail}</span>
            )}
          </div>
        ))}
      </div>
    </section>
  )
}
