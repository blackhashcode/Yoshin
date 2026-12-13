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
    <section className="flex flex-col gap-6">
      <div className="flex flex-wrap items-end justify-between gap-4">
        <h1 className="mr-auto text-headline-md text-on-surface">{t('patients.title')}</h1>
        <div className="flex flex-wrap items-end gap-4">
          <label className="flex min-w-[260px] flex-col gap-1">
            <span className="text-label-sm text-on-surface-muted">{t('patients.searchLabel')}</span>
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
          <label className="flex flex-col gap-1">
            <span className="text-label-sm text-on-surface-muted">{t('patients.risk')}</span>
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
      </div>

      {query.isPending ? (
        <Loading />
      ) : query.isError ? (
        <ErrorState error={query.error} onRetry={() => void query.refetch()} />
      ) : patients.length === 0 ? (
        <EmptyState message={t('patients.empty')} />
      ) : (
        <>
          <div className="overflow-x-auto rounded-lg border border-outline-subtle bg-surface">
            <table className="w-full min-w-[760px] border-collapse text-left">
              <thead className="border-b border-outline-subtle bg-table-header text-on-surface-muted">
                <tr>
                  <th scope="col" className="px-4 py-2 text-label-md">
                    {t('patients.col.name')}
                  </th>
                  <th scope="col" className="px-4 py-2 text-label-md">
                    {t('patients.col.risk')}
                  </th>
                  <th scope="col" className="px-4 py-2 text-label-md">
                    {t('patients.col.lastCheckIn')}
                  </th>
                  <th scope="col" className="px-4 py-2 text-label-md">
                    {t('patients.col.openAlerts')}
                  </th>
                  <th scope="col" className="px-4 py-2 text-label-md">
                    {t('patients.col.surgery')}
                  </th>
                </tr>
              </thead>
              <tbody className="divide-y divide-outline-subtle">
                {patients.map((p) => (
                  <tr key={p.id} className="transition-colors hover:bg-surface-hover">
                    <td className="px-4 py-2">
                      <div className="flex flex-col">
                        <Link
                          to={`/patients/${p.id ?? ''}`}
                          className="w-fit text-label-lg text-primary hover:underline"
                        >
                          {p.displayName}
                        </Link>
                        <span className="text-label-sm text-on-surface-muted tabular-nums">
                          {p.phone}
                        </span>
                      </div>
                    </td>
                    <td className="px-4 py-2">
                      <RiskPill risk={p.riskLevel} />
                    </td>
                    <td className="px-4 py-2 text-body-md tabular-nums">
                      {format.dateTime(p.lastCheckInAt) ?? (
                        <span className="text-on-surface-muted">{t('common.never')}</span>
                      )}
                    </td>
                    <td className="px-4 py-2 text-body-md tabular-nums">
                      {format.number(p.openAlerts ?? 0)}
                    </td>
                    <td className="px-4 py-2">
                      <div className="flex flex-col">
                        <span className="text-body-md text-on-surface">
                          {p.surgeryType ?? t('common.none')}
                        </span>
                        {p.surgeryDate && (
                          <span className="text-label-sm text-on-surface-muted tabular-nums">
                            {format.date(p.surgeryDate)}
                          </span>
                        )}
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          <div className="flex flex-col gap-2">
            <p className="text-label-sm text-on-surface-muted tabular-nums">
              {t('patients.count', { count: query.data.totalElements ?? patients.length })}
            </p>
            <Pagination
              page={page}
              totalPages={query.data.totalPages ?? 1}
              onChange={setPage}
              className=""
            />
          </div>
        </>
      )}
    </section>
  )
}
