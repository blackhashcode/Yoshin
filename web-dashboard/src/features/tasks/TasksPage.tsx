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
    <section className="flex flex-col gap-6">
      <div className="flex flex-wrap items-end justify-between gap-4">
        <h1 className="mr-auto text-headline-md text-on-surface">{t('tasks.title')}</h1>
        <label className="flex flex-col gap-1">
          <span className="text-label-sm text-on-surface-muted">{t('tasks.status')}</span>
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
          <div className="overflow-x-auto rounded-lg border border-outline-subtle bg-surface">
            <table className="w-full min-w-[780px] border-collapse text-left">
              <thead className="border-b border-outline-subtle bg-table-header text-on-surface-muted">
                <tr>
                  <th scope="col" className="px-4 py-2 text-label-md">
                    {t('tasks.col.task')}
                  </th>
                  <th scope="col" className="px-4 py-2 text-label-md">
                    {t('tasks.col.patient')}
                  </th>
                  <th scope="col" className="px-4 py-2 text-label-md">
                    {t('tasks.col.due')}
                  </th>
                  <th scope="col" className="px-4 py-2 text-label-md">
                    {t('tasks.col.status')}
                  </th>
                  <th scope="col" className="px-4 py-2 text-label-md">
                    {t('tasks.col.actions')}
                  </th>
                </tr>
              </thead>
              <tbody className="divide-y divide-outline-subtle">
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
    <tr className="transition-colors hover:bg-surface-hover">
      <td className="px-4 py-2 text-body-md text-on-surface">{task.title}</td>
      <td className="whitespace-nowrap px-4 py-2">
        <Link
          to={`/patients/${task.patientId ?? ''}`}
          className="text-label-lg text-primary hover:underline"
        >
          {task.patientName}
        </Link>
      </td>
      <td className="whitespace-nowrap px-4 py-2 tabular-nums">
        <div className="inline-flex items-center gap-2">
          <span className="text-body-md text-on-surface-muted">{format.date(task.dueDate)}</span>
          {task.overdue && (
            <Pill className="bg-status-high text-on-status-high">{t('tasks.overdue')}</Pill>
          )}
        </div>
      </td>
      <td className="px-4 py-2">
        <span
          className={`text-body-md ${
            task.status === 'DONE' ? 'text-on-surface-muted' : 'text-on-surface'
          }`}
        >
          {task.status && t(`tasks.statusValue.${task.status}`)}
        </span>
      </td>
      <td className="whitespace-nowrap px-4 py-2">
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
          <p role="alert" className="mt-1 text-label-sm text-on-status-high">
            {updateTask.error.message}
          </p>
        )}
      </td>
    </tr>
  )
}
