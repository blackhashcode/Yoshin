import { useTranslation } from 'react-i18next'
import { Link } from 'react-router'
import { useTasks, useUpdateTask } from '../../api/hooks'
import type { Task, TaskStatus } from '../../api/types'
import { inputClass, secondaryButtonClass } from '../../components/Field'
import { Pagination } from '../../components/Pagination'
import { Pill } from '../../components/Pill'
import { EmptyState, ErrorState, Loading } from '../../components/QueryStates'
import { useFormat } from '../../i18n/format'
import { useListParams } from '../../lib/useListParams'

const STATUSES: TaskStatus[] = ['OPEN', 'DONE']

export function TasksPage() {
  const { t } = useTranslation()
  const { params, page, update, setPage } = useListParams()
  const statusParam = params.get('status')
  const status =
    statusParam === 'ALL' ? undefined : (STATUSES.find((s) => s === statusParam) ?? 'OPEN')
  const query = useTasks({ page, status })
  const tasks = query.data?.content ?? []

  return (
    <section>
      <div className="mb-4 flex flex-wrap items-end gap-3">
        <h1 className="mr-auto text-2xl font-semibold">{t('tasks.title')}</h1>
        <label className="flex flex-col text-sm">
          <span className="font-medium text-slate-700">{t('tasks.status')}</span>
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
                {t(`tasks.statusValue.${s}`)}
              </option>
            ))}
            <option value="ALL">{t('common.all')}</option>
          </select>
        </label>
      </div>

      {query.isPending ? (
        <Loading />
      ) : query.isError ? (
        <ErrorState error={query.error} onRetry={() => void query.refetch()} />
      ) : tasks.length === 0 ? (
        <EmptyState message={t('tasks.empty')} />
      ) : (
        <>
          <div className="overflow-x-auto rounded-lg border bg-white">
            <table className="w-full text-left text-sm">
              <thead className="border-b bg-slate-50 text-slate-600">
                <tr>
                  <th className="px-4 py-2 font-medium">{t('tasks.col.task')}</th>
                  <th className="px-4 py-2 font-medium">{t('tasks.col.patient')}</th>
                  <th className="px-4 py-2 font-medium">{t('tasks.col.due')}</th>
                  <th className="px-4 py-2 font-medium">{t('tasks.col.status')}</th>
                  <th className="px-4 py-2 font-medium">{t('tasks.col.actions')}</th>
                </tr>
              </thead>
              <tbody>
                {tasks.map((task) => (
                  <TaskRow key={task.id} task={task} />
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

function TaskRow({ task }: { task: Task }) {
  const { t } = useTranslation()
  const format = useFormat()
  const updateTask = useUpdateTask()
  const next: TaskStatus = task.status === 'DONE' ? 'OPEN' : 'DONE'

  return (
    <tr className="border-b last:border-0">
      <td className="px-4 py-2">{task.title}</td>
      <td className="px-4 py-2">
        <Link to={`/patients/${task.patientId ?? ''}`} className="text-brand-700 hover:underline">
          {task.patientName}
        </Link>
      </td>
      <td className="px-4 py-2">
        {format.date(task.dueDate)}{' '}
        {task.overdue && (
          <Pill className="bg-risk-high-bg text-risk-high">{t('tasks.overdue')}</Pill>
        )}
      </td>
      <td className="px-4 py-2">{task.status && t(`tasks.statusValue.${task.status}`)}</td>
      <td className="px-4 py-2">
        <button
          type="button"
          className={secondaryButtonClass}
          disabled={updateTask.isPending || !task.id}
          onClick={() => {
            if (task.id) updateTask.mutate({ taskId: task.id, status: next })
          }}
        >
          {next === 'DONE' ? t('tasks.markDone') : t('tasks.reopen')}
        </button>
        {updateTask.isError && (
          <p role="alert" className="mt-1 text-xs text-red-700">
            {updateTask.error.message}
          </p>
        )}
      </td>
    </tr>
  )
}
