import { useEffect, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Link } from 'react-router'
import { usePatients } from '../../api/hooks'
import type { RiskLevel } from '../../api/types'
import { inputClass } from '../../components/Field'
import { Pagination } from '../../components/Pagination'
import { RiskPill } from '../../components/Pill'
import { EmptyState, ErrorState, Loading } from '../../components/QueryStates'
import { useFormat } from '../../i18n/format'
import { useListParams } from '../../lib/useListParams'

const RISKS: RiskLevel[] = ['HIGH', 'WATCH', 'STABLE']
const SEARCH_DELAY_MS = 300

function parseRisk(value: string | null): RiskLevel | undefined {
  return RISKS.find((r) => r === value)
}

export function PatientListPage() {
  const { t } = useTranslation()
  const format = useFormat()
  const { params, page, update, setPage } = useListParams()
  const risk = parseRisk(params.get('risk'))
  const q = params.get('q') ?? ''
  const [search, setSearch] = useState(q)

  // Search as the user types, after a short pause; a new search starts at the first page.
  useEffect(() => {
    if (search.trim() === q) return
    const timer = setTimeout(() => {
      update({ q: search.trim() || undefined, page: undefined })
    }, SEARCH_DELAY_MS)
    return () => {
      clearTimeout(timer)
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps -- update is recreated every render
  }, [search, q])

  const query = usePatients({ page, risk, q })
  const patients = query.data?.content ?? []

  return (
    <section>
      <div className="mb-4 flex flex-wrap items-end gap-3">
        <h1 className="mr-auto text-2xl font-semibold">{t('patients.title')}</h1>
        <label className="flex flex-col text-sm">
          <span className="sr-only">{t('patients.search')}</span>
          <input
            type="search"
            className={inputClass}
            placeholder={t('patients.search')}
            value={search}
            onChange={(e) => {
              setSearch(e.target.value)
            }}
          />
        </label>
        <label className="flex flex-col text-sm">
          <span className="font-medium text-slate-700">{t('patients.risk')}</span>
          <select
            className={inputClass}
            value={risk ?? ''}
            onChange={(e) => {
              update({ risk: e.target.value || undefined, page: undefined })
            }}
          >
            <option value="">{t('common.all')}</option>
            {RISKS.map((r) => (
              <option key={r} value={r}>
                {t(`risk.${r}`)}
              </option>
            ))}
          </select>
        </label>
      </div>

      {query.isPending ? (
        <Loading />
      ) : query.isError ? (
        <ErrorState error={query.error} onRetry={() => void query.refetch()} />
      ) : patients.length === 0 ? (
        <EmptyState message={t('patients.empty')} />
      ) : (
        <>
          <div className="overflow-x-auto rounded-lg border bg-white">
            <table className="w-full text-left text-sm">
              <thead className="border-b bg-slate-50 text-slate-600">
                <tr>
                  <th className="px-4 py-2 font-medium">{t('patients.col.name')}</th>
                  <th className="px-4 py-2 font-medium">{t('patients.col.risk')}</th>
                  <th className="px-4 py-2 font-medium">{t('patients.col.lastCheckIn')}</th>
                  <th className="px-4 py-2 font-medium">{t('patients.col.openAlerts')}</th>
                  <th className="px-4 py-2 font-medium">{t('patients.col.surgery')}</th>
                </tr>
              </thead>
              <tbody>
                {patients.map((p) => (
                  <tr key={p.id} className="border-b last:border-0 hover:bg-slate-50">
                    <td className="px-4 py-2">
                      <Link
                        to={`/patients/${p.id ?? ''}`}
                        className="font-medium text-brand-700 hover:underline"
                      >
                        {p.displayName}
                      </Link>
                      <div className="text-xs text-slate-500">{p.phone}</div>
                    </td>
                    <td className="px-4 py-2">
                      <RiskPill risk={p.riskLevel} />
                    </td>
                    <td className="px-4 py-2">
                      {format.dateTime(p.lastCheckInAt) ?? t('common.never')}
                    </td>
                    <td className="px-4 py-2">{p.openAlerts ?? 0}</td>
                    <td className="px-4 py-2">
                      {p.surgeryType ?? t('common.none')}
                      {p.surgeryDate && (
                        <div className="text-xs text-slate-500">{format.date(p.surgeryDate)}</div>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          <p className="mt-2 text-sm text-slate-500">
            {t('patients.count', { count: query.data.totalElements ?? patients.length })}
          </p>
          <Pagination page={page} totalPages={query.data.totalPages ?? 1} onChange={setPage} />
        </>
      )}
    </section>
  )
}
