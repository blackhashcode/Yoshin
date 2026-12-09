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
    <section className="rounded-lg border bg-white p-4">
      <h2 className="mb-3 text-lg font-semibold">{t('notes.title')}</h2>
      <form
        noValidate
        onSubmit={(e) => void handleSubmit(onSubmit)(e)}
        className="mb-4 flex flex-col gap-2"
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
          <ul className="flex flex-col gap-3">
            {notes.map((n) => (
              <li key={n.id} className="border-l-4 border-brand-600 pl-3">
                <p className="whitespace-pre-wrap">{n.body}</p>
                <p className="text-xs text-slate-500">
                  {t('notes.by', { name: n.clinicianName, date: format.dateTime(n.createdAt) })}
                </p>
              </li>
            ))}
          </ul>
          <Pagination page={page} totalPages={query.data.totalPages ?? 1} onChange={setPage} />
        </>
      )}
    </section>
  )
}
