import { useTranslation } from 'react-i18next'
import { ApiError } from '../api/client'

export function Loading() {
  const { t } = useTranslation()
  return (
    <p role="status" className="py-8 text-center text-slate-500">
      {t('common.loading')}
    </p>
  )
}

interface ErrorStateProps {
  error: unknown
  onRetry?: () => void
  /** Messages for specific HTTP statuses, e.g. 404. */
  messages?: Partial<Record<number, string>>
}

export function ErrorState({ error, onRetry, messages }: ErrorStateProps) {
  const { t } = useTranslation()
  const status = error instanceof ApiError ? error.status : undefined
  const message = (status !== undefined ? messages?.[status] : undefined) ?? t('common.error')
  return (
    <div role="alert" className="rounded-md border border-red-200 bg-red-50 p-4 text-red-800">
      <p>{message}</p>
      {onRetry && (
        <button type="button" onClick={onRetry} className="mt-2 font-medium underline">
          {t('common.retry')}
        </button>
      )}
    </div>
  )
}

export function EmptyState({ message }: { message: string }) {
  return <p className="py-8 text-center text-slate-500">{message}</p>
}
