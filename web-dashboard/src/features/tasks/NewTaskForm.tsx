import { zodResolver } from '@hookform/resolvers/zod'
import { useForm } from 'react-hook-form'
import { useTranslation } from 'react-i18next'
import { z } from 'zod'
import { useCreateTask } from '../../api/hooks'
import { buttonClass, Field, inputClass } from '../../components/Field'
import { ErrorState } from '../../components/QueryStates'

const MAX = 200
const schema = z.object({
  title: z.string().trim().min(1, 'validation.required').max(MAX, 'validation.tooLong'),
  dueDate: z.iso.date('validation.required'),
})
type TaskForm = z.infer<typeof schema>

/** Adds a follow-up task for one patient (shown on the patient's page). */
export function NewTaskForm({ patientId }: { patientId: string }) {
  const { t } = useTranslation()
  const createTask = useCreateTask()
  const {
    register,
    handleSubmit,
    reset,
    formState: { errors },
  } = useForm<TaskForm>({ resolver: zodResolver(schema) })

  const onSubmit = async (values: TaskForm) => {
    await createTask.mutateAsync({ patientId, ...values })
    reset()
  }

  return (
    <section className="flex flex-col gap-4 rounded-lg border border-outline-subtle bg-surface p-6">
      <h2 className="text-title-lg text-on-surface">{t('tasks.new')}</h2>
      <form
        noValidate
        onSubmit={(e) => void handleSubmit(onSubmit)(e)}
        className="flex flex-col gap-4"
      >
        <Field
          label={t('tasks.taskTitle')}
          error={errors.title?.message && t(errors.title.message, { max: MAX })}
        >
          {(p) => <input {...p} {...register('title')} className={inputClass} />}
        </Field>
        <Field
          label={t('tasks.dueDate')}
          error={errors.dueDate?.message && t(errors.dueDate.message)}
        >
          {(p) => <input {...p} {...register('dueDate')} type="date" className={inputClass} />}
        </Field>
        {createTask.isError && <ErrorState error={createTask.error} />}
        {createTask.isSuccess && (
          <p role="status" className="text-label-md text-on-status-stable">
            {t('tasks.created')}
          </p>
        )}
        <button
          type="submit"
          disabled={createTask.isPending}
          className={`${buttonClass} self-start`}
        >
          {t('tasks.create')}
        </button>
      </form>
    </section>
  )
}
