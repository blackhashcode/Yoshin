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
  HIGH: 'bg-risk-high-bg text-risk-high',
  WATCH: 'bg-risk-watch-bg text-risk-watch',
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
    <section>
      <div className="mb-4 flex flex-wrap items-end gap-3">
        <h1 className="mr-auto text-2xl font-semibold">{t('alerts.title')}</h1>
        <label className="flex flex-col text-sm">
          <span className="font-medium text-slate-700">{t('alerts.status')}</span>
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
        <label className="flex flex-col text-sm">
          <span className="font-medium text-slate-700">{t('alerts.severity')}</span>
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

      {query.isPending ? (
        <Loading />
      ) : query.isError ? (
        <ErrorState error={query.error} onRetry={() => void query.refetch()} />
      ) : alerts.length === 0 ? (
        <EmptyState message={t('alerts.empty')} />
      ) : (
        <>
          <div className="overflow-x-auto rounded-lg border bg-white">
            <table className="w-full text-left text-sm">
              <thead className="border-b bg-slate-50 text-slate-600">
                <tr>
                  <th className="px-4 py-2 font-medium">{t('alerts.col.patient')}</th>
                  <th className="px-4 py-2 font-medium">{t('alerts.col.alert')}</th>
                  <th className="px-4 py-2 font-medium">{t('alerts.col.severity')}</th>
                  <th className="px-4 py-2 font-medium">{t('alerts.col.status')}</th>
                  <th className="px-4 py-2 font-medium">{t('alerts.col.raised')}</th>
                  <th className="px-4 py-2 font-medium">{t('alerts.col.actions')}</th>
                </tr>
              </thead>
              <tbody>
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
    <tr className="border-b align-top last:border-0">
      <td className="px-4 py-2">
        <Link
          to={`/patients/${alert.patientId ?? ''}`}
          className="font-medium text-brand-700 hover:underline"
        >
          {item.patientName}
        </Link>
      </td>
      <td className="px-4 py-2">
        {label}
        {alert.resolutionNote && (
          <div className="text-xs text-slate-500">{alert.resolutionNote}</div>
        )}
      </td>
      <td className="px-4 py-2">
        {alert.severity && (
          <Pill className={SEVERITY_STYLE[alert.severity]}>
            {t(`alerts.severityValue.${alert.severity}`)}
          </Pill>
        )}
      </td>
      <td className="px-4 py-2">{alert.status && t(`alerts.statusValue.${alert.status}`)}</td>
      <td className="px-4 py-2">{format.dateTime(alert.createdAt)}</td>
      <td className="px-4 py-2">
        {resolving ? (
          <div className="flex flex-col gap-2">
            <label className="flex flex-col text-xs">
              <span className="text-slate-600">{t('alerts.note')}</span>
              <input
                className={inputClass}
                maxLength={1000}
                value={note}
                onChange={(e) => {
                  setNote(e.target.value)
                }}
              />
            </label>
            <div className="flex gap-2">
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
                className="text-sm text-slate-600 hover:underline"
                onClick={() => {
                  setResolving(false)
                }}
              >
                {t('common.cancel')}
              </button>
            </div>
          </div>
        ) : (
          <div className="flex flex-wrap gap-2">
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
          <p role="alert" className="mt-1 text-xs text-red-700">
            {t('alerts.failed', { message: updateAlert.error.message })}
          </p>
        )}
      </td>
    </tr>
  )
}
