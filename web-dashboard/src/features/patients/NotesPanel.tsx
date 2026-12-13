import { zodResolver } from '@hookform/resolvers/zod'
import { useState } from 'react'
import { useForm } from 'react-hook-form'
import { useTranslation } from 'react-i18next'
import { z } from 'zod'
import { useAddNote, useNotes } from '../../api/hooks'
import { buttonClass, Field, inputClass } from '../../components/Field'
import { Pagination } from '../../components/Pagination'
import { EmptyState, ErrorState, Loading } from '../../components/QueryStates'
import { useFormat } from '../../i18n/format'

const MAX = 4000
const schema = z.object({
  body: z.string().trim().min(1, 'validation.required').max(MAX, 'validation.tooLong'),
})
type NoteForm = z.infer<typeof schema>

export function NotesPanel({ patientId }: { patientId: string }) {
  const { t } = useTranslation()
  const format = useFormat()
  const [page, setPage] = useState(0)
  const query = useNotes(patientId, page)
  const addNote = useAddNote(patientId)
  const {
    register,
    handleSubmit,
    reset,
    formState: { errors },
  } = useForm<NoteForm>({ resolver: zodResolver(schema) })
  const notes = query.data?.content ?? []

  const onSubmit = async ({ body }: NoteForm) => {
    await addNote.mutateAsync(body)
    reset()
    setPage(0)
  }

  return (
    <section className="flex flex-col gap-4 rounded-lg border border-outline-subtle bg-surface p-6">
      <h2 className="text-title-lg text-on-surface">{t('notes.title')}</h2>
      <form
        noValidate
        onSubmit={(e) => void handleSubmit(onSubmit)(e)}
        className="flex flex-col gap-3"
      >
        <Field
          label={t('notes.label')}
          error={errors.body?.message && t(errors.body.message, { max: MAX })}
        >
          {(p) => <textarea {...p} {...register('body')} rows={3} className={inputClass} />}
        </Field>
        {addNote.isError && <ErrorState error={addNote.error} />}
        <button type="submit" disabled={addNote.isPending} className={`${buttonClass} self-start`}>
          {t('notes.add')}
        </button>
      </form>

      {query.isPending ? (
        <Loading />
      ) : query.isError ? (
        <ErrorState error={query.error} onRetry={() => void query.refetch()} />
      ) : notes.length === 0 ? (
        <EmptyState message={t('notes.empty')} />
      ) : (
        <>
          <div className="flex flex-col gap-4 border-t border-outline-subtle pt-4">
            <ul className="flex flex-col gap-4">
              {notes.map((n) => (
                <li key={n.id} className="flex flex-col gap-1 border-l-2 border-primary pl-4">
                  <p className="whitespace-pre-wrap text-body-md text-on-surface">{n.body}</p>
                  <p className="text-label-sm text-on-surface-muted tabular-nums">
                    {t('notes.by', { name: n.clinicianName, date: format.dateTime(n.createdAt) })}
                  </p>
                </li>
              ))}
            </ul>
            <Pagination
              page={page}
              totalPages={query.data.totalPages ?? 1}
              onChange={setPage}
              className="border-t border-outline-subtle pt-4"
            />
          </div>
        </>
      )}
    </section>
  )
}
