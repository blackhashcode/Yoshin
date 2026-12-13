import { useTranslation } from 'react-i18next'
import { ApiError } from '../api/client'

export function Loading() {
  const { t } = useTranslation()
  return (
    <p role="status" className="py-8 text-center text-body-md text-on-surface-muted">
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
    <div
      role="alert"
      className="flex flex-col items-start gap-2 rounded-md bg-status-high px-4 py-2 text-body-md text-on-status-high"
    >
      <p>{message}</p>
      {onRetry && (
        <button type="button" onClick={onRetry} className="font-medium underline">
          {t('common.retry')}
        </button>
      )}
    </div>
  )
}

export function EmptyState({ message }: { message: string }) {
  return <p className="py-8 text-center text-body-md text-on-surface-muted">{message}</p>
}
