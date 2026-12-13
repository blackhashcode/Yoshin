import { useTranslation } from 'react-i18next'

const pageButtonClass =
  'inline-flex items-center justify-center rounded-md border border-outline bg-surface px-4 py-2 text-label-lg text-on-surface transition-colors hover:bg-surface-hover focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary focus-visible:ring-offset-2 disabled:cursor-not-allowed disabled:border-outline-subtle disabled:text-on-surface-muted disabled:opacity-60'

interface PaginationProps {
  page: number
  totalPages: number
  onChange: (page: number) => void
  className?: string
}

/** Zero-based page controls; hidden when everything fits on one page. */
export function Pagination({ page, totalPages, onChange, className = 'mt-6' }: PaginationProps) {
  const { t } = useTranslation()
  if (totalPages <= 1) return null
  return (
    <nav aria-label="pagination" className={`flex items-center justify-between gap-4 ${className}`}>
      <button
        type="button"
        className={pageButtonClass}
        disabled={page <= 0}
        onClick={() => {
          onChange(page - 1)
        }}
      >
        {t('common.previous')}
      </button>
      <span className="text-body-md text-on-surface-muted tabular-nums">
        {t('common.pageOf', { page: page + 1, total: totalPages })}
      </span>
      <button
        type="button"
        className={pageButtonClass}
        disabled={page >= totalPages - 1}
        onClick={() => {
          onChange(page + 1)
        }}
      >
        {t('common.next')}
      </button>
    </nav>
  )
}
