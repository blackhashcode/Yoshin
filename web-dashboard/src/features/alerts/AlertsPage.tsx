import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Link } from 'react-router'
import { useAlerts, useUpdateAlert } from '../../api/hooks'
import type { AlertSeverity, AlertStatus, ClinicianAlert } from '../../api/types'
import { inputClass, secondaryButtonClass } from '../../components/Field'
import { Pagination } from '../../components/Pagination'
import { Pill } from '../../components/Pill'
import { EmptyState, ErrorState, Loading } from '../../components/QueryStates'
import { useFormat } from '../../i18n/format'
import { useListParams } from '../../lib/useListParams'

const STATUSES: AlertStatus[] = ['OPEN', 'ACKNOWLEDGED', 'RESOLVED']
const SEVERITIES: AlertSeverity[] = ['HIGH', 'WATCH']
const KNOWN_KEYS = [
  'missedCheckin',
  'missedMedication',
  'worseningTrend',
  'vitalOutOfRange',
  'emergencyAnswer',
]

const SEVERITY_STYLE: Record<AlertSeverity, string> = {
  HIGH: 'bg-status-high text-on-status-high',
  WATCH: 'bg-status-watch text-on-status-watch',
}

export function AlertsPage() {
  const { t } = useTranslation()
  const { params, page, update, setPage } = useListParams()
  // Open alerts by default: they are the ones that need action.
  const statusParam = params.get('status')
  const status =
    statusParam === 'ALL' ? undefined : (STATUSES.find((s) => s === statusParam) ?? 'OPEN')
  const severity = SEVERITIES.find((s) => s === params.get('severity'))
  const query = useAlerts({ page, status, severity })
  const alerts = query.data?.content ?? []

  return (
    <section className="flex flex-col gap-6">
      <div className="flex flex-wrap items-end justify-between gap-4">
        <h1 className="mr-auto text-headline-md text-on-surface">{t('alerts.title')}</h1>
        <div className="flex flex-wrap items-end gap-4">
          <label className="flex flex-col gap-1">
            <span className="text-label-sm text-on-surface-muted">{t('alerts.status')}</span>
            <select
              className={inputClass}
              value={status ?? 'ALL'}
              onChange={(e) => {
                update({
                  status: e.target.value === 'OPEN' ? undefined : e.target.value,
                  page: undefined,
                })
              }}
            >
              {STATUSES.map((s) => (
                <option key={s} value={s}>
                  {t(`alerts.statusValue.${s}`)}
                </option>
              ))}
              <option value="ALL">{t('common.all')}</option>
            </select>
          </label>
          <label className="flex flex-col gap-1">
            <span className="text-label-sm text-on-surface-muted">{t('alerts.severity')}</span>
            <select
              className={inputClass}
              value={severity ?? ''}
              onChange={(e) => {
                update({ severity: e.target.value || undefined, page: undefined })
              }}
            >
              <option value="">{t('common.all')}</option>
              {SEVERITIES.map((s) => (
                <option key={s} value={s}>
                  {t(`alerts.severityValue.${s}`)}
                </option>
              ))}
            </select>
          </label>
        </div>
      </div>

      {query.isPending ? (
        <Loading />
      ) : query.isError ? (
        <ErrorState error={query.error} onRetry={() => void query.refetch()} />
      ) : alerts.length === 0 ? (
        <EmptyState message={t('alerts.empty')} />
      ) : (
        <>
          <div className="overflow-x-auto rounded-lg border border-outline-subtle bg-surface">
            <table className="w-full min-w-[860px] border-collapse text-left">
              <thead className="border-b border-outline-subtle bg-table-header text-on-surface-muted">
                <tr>
                  <th scope="col" className="px-4 py-2 text-label-md">
                    {t('alerts.col.patient')}
                  </th>
                  <th scope="col" className="px-4 py-2 text-label-md">
                    {t('alerts.col.alert')}
                  </th>
                  <th scope="col" className="px-4 py-2 text-label-md">
                    {t('alerts.col.severity')}
                  </th>
                  <th scope="col" className="px-4 py-2 text-label-md">
                    {t('alerts.col.status')}
                  </th>
                  <th scope="col" className="px-4 py-2 text-label-md">
                    {t('alerts.col.raised')}
                  </th>
                  <th scope="col" className="px-4 py-2 text-label-md">
                    {t('alerts.col.actions')}
                  </th>
                </tr>
              </thead>
              <tbody className="divide-y divide-outline-subtle">
                {alerts.map((item) => (
                  <AlertRow key={item.alert?.id} item={item} />
                ))}
              </tbody>
            </table>
          </div>
          <Pagination page={page} totalPages={query.data.totalPages ?? 1} onChange={setPage} />
        </>
      )}
    </section>
  )
}

function AlertRow({ item }: { item: ClinicianAlert }) {
  const { t } = useTranslation()
  const format = useFormat()
  const updateAlert = useUpdateAlert()
  const [resolving, setResolving] = useState(false)
  const [note, setNote] = useState('')
  const alert = item.alert ?? {}
  const key = alert.messageKey?.replace(/^alert\./, '') ?? ''
  const label = KNOWN_KEYS.includes(key) ? t(`alert.${key}`) : t('alert.unknown')

  const act = (status: 'ACKNOWLEDGED' | 'RESOLVED') => {
    if (!alert.id) return
    updateAlert.mutate(
      { alertId: alert.id, status, note: status === 'RESOLVED' ? note.trim() : undefined },
      {
        onSuccess: () => {
          setResolving(false)
          setNote('')
        },
      },
    )
  }

  return (
    <tr className="align-top transition-colors hover:bg-surface-hover">
      <td className="whitespace-nowrap px-4 py-2">
        <Link
          to={`/patients/${alert.patientId ?? ''}`}
          className="text-label-lg text-primary hover:underline"
        >
          {item.patientName}
        </Link>
      </td>
      <td className="px-4 py-2">
        <span className="text-body-md text-on-surface">{label}</span>
        {alert.resolutionNote && (
          <div className="text-label-sm text-on-surface-muted">{alert.resolutionNote}</div>
        )}
      </td>
      <td className="px-4 py-2">
        {alert.severity && (
          <Pill className={SEVERITY_STYLE[alert.severity]}>
            {t(`alerts.severityValue.${alert.severity}`)}
          </Pill>
        )}
      </td>
      <td className="px-4 py-2">
        <span
          className={`text-body-md ${
            alert.status === 'OPEN' ? 'text-on-surface' : 'text-on-surface-muted'
          }`}
        >
          {alert.status && t(`alerts.statusValue.${alert.status}`)}
        </span>
      </td>
      <td className="whitespace-nowrap px-4 py-2 text-body-md text-on-surface-muted tabular-nums">
        {format.dateTime(alert.createdAt)}
      </td>
      <td className="px-4 py-2">
        {resolving ? (
          <div className="flex max-w-[240px] flex-col gap-1">
            <label className="flex flex-col gap-1">
              <span className="text-label-sm text-on-surface-muted">{t('alerts.note')}</span>
              <input
                className="rounded-md border border-outline bg-surface px-2 py-1 text-body-md text-on-surface placeholder:text-on-surface-muted focus:border-primary focus:outline-none focus:ring-2 focus:ring-primary/20"
                maxLength={1000}
                value={note}
                onChange={(e) => {
                  setNote(e.target.value)
                }}
              />
            </label>
            <div className="flex items-center gap-2">
              <button
                type="button"
                className={secondaryButtonClass}
                disabled={updateAlert.isPending}
                onClick={() => {
                  act('RESOLVED')
                }}
              >
                {t('alerts.resolve')}
              </button>
              <button
                type="button"
                className="text-label-md text-primary hover:underline"
                onClick={() => {
                  setResolving(false)
                }}
              >
                {t('common.cancel')}
              </button>
            </div>
          </div>
        ) : (
          <div className="flex flex-wrap items-center gap-1">
            {alert.status === 'OPEN' && (
              <button
                type="button"
                className={secondaryButtonClass}
                disabled={updateAlert.isPending}
                onClick={() => {
                  act('ACKNOWLEDGED')
                }}
              >
                {t('alerts.acknowledge')}
              </button>
            )}
            {alert.status !== 'RESOLVED' && (
              <button
                type="button"
                className={secondaryButtonClass}
                disabled={updateAlert.isPending}
                onClick={() => {
                  setResolving(true)
                }}
              >
                {t('alerts.resolve')}…
              </button>
            )}
          </div>
        )}
        {updateAlert.isError && (
          <p role="alert" className="mt-1 text-label-sm text-on-status-high">
            {t('alerts.failed', { message: updateAlert.error.message })}
          </p>
        )}
      </td>
    </tr>
  )
}
