import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import {
  CartesianGrid,
  Legend,
  Line,
  LineChart,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts'
import { useTrends } from '../../api/hooks'
import type { TrendMetric } from '../../api/types'
import { inputClass } from '../../components/Field'
import { EmptyState, ErrorState, Loading } from '../../components/QueryStates'
import { useFormat } from '../../i18n/format'
import { chartColors } from '../../styles/chartColors'

const METRICS: { metric: TrendMetric; series: string[]; domain?: [number, number] }[] = [
  { metric: 'PAIN', series: ['pain'], domain: [0, 10] },
  { metric: 'BREATHLESSNESS', series: ['breathlessness'], domain: [0, 2] },
  { metric: 'FATIGUE', series: ['fatigue'], domain: [0, 2] },
  { metric: 'HEART_RATE', series: ['heartRate'] },
  { metric: 'BLOOD_PRESSURE', series: ['systolic', 'diastolic'] },
]
const PERIODS = [7, 30, 90]

export function TrendsPanel({ patientId }: { patientId: string }) {
  const { t } = useTranslation()
  const format = useFormat()
  const [metric, setMetric] = useState<TrendMetric>('PAIN')
  const [days, setDays] = useState(30)
  const colors = chartColors()
  const query = useTrends(patientId, metric, days)
  const config = METRICS.find((m) => m.metric === metric) ?? METRICS[0]
  const points = (query.data?.points ?? []).map((p) => ({ at: p.at ?? '', ...p.values }))

  return (
    <section className="flex flex-col gap-4 rounded-lg border border-outline-subtle bg-surface p-6">
      <div className="flex flex-wrap items-end justify-between gap-4">
        <h2 className="mr-auto text-title-lg text-on-surface">{t('trends.title')}</h2>
        <div className="flex flex-wrap items-end gap-4">
          <label className="flex flex-col gap-1">
            <span className="text-label-sm text-on-surface-muted">{t('trends.metric')}</span>
            <select
              className={inputClass}
              value={metric}
              onChange={(e) => {
                setMetric(e.target.value as TrendMetric)
              }}
            >
              {METRICS.map((m) => (
                <option key={m.metric} value={m.metric}>
                  {t(`trends.${m.metric}`)}
                </option>
              ))}
            </select>
          </label>
          <label className="flex flex-col gap-1">
            <span className="text-label-sm text-on-surface-muted">{t('trends.period')}</span>
            <select
              className={inputClass}
              value={days}
              onChange={(e) => {
                setDays(Number(e.target.value))
              }}
            >
              {PERIODS.map((d) => (
                <option key={d} value={d}>
                  {t('trends.days', { count: d })}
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
      ) : points.length === 0 ? (
        <EmptyState message={t('trends.empty')} />
      ) : (
        <figure aria-label={t(`trends.${metric}`)} className="flex flex-col gap-2">
          <div className="h-[260px]">
            <ResponsiveContainer width="100%" height="100%">
              <LineChart data={points} margin={{ top: 8, right: 16, bottom: 0, left: 0 }}>
                <CartesianGrid strokeDasharray="4 4" stroke={colors.grid} vertical={false} />
                <XAxis
                  dataKey="at"
                  tickFormatter={(v: string) => format.shortDate(v)}
                  tick={{ fill: colors.axis, fontSize: 12 }}
                  stroke={colors.grid}
                />
                <YAxis
                  domain={config?.domain ?? ['auto', 'auto']}
                  allowDecimals={false}
                  tickFormatter={(v: number) => format.number(v)}
                  tick={{ fill: colors.axis, fontSize: 12 }}
                  stroke={colors.grid}
                />
                <Tooltip
                  labelFormatter={(v) => (typeof v === 'string' ? (format.dateTime(v) ?? v) : '')}
                />
                <Legend />
                {config?.series.map((key, i) => (
                  <Line
                    key={key}
                    type="monotone"
                    dataKey={key}
                    name={t(`trends.series.${key}`)}
                    stroke={colors.series[i % colors.series.length]}
                    strokeWidth={2}
                    dot={{ r: 4 }}
                    connectNulls
                  />
                ))}
              </LineChart>
            </ResponsiveContainer>
          </div>
          {(metric === 'BREATHLESSNESS' || metric === 'FATIGUE') && (
            <figcaption className="text-label-sm text-on-surface-muted">
              {t('trends.scale')}
            </figcaption>
          )}
        </figure>
      )}
    </section>
  )
}
