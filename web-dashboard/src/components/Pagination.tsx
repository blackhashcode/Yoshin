import { useTranslation } from 'react-i18next'

interface PaginationProps {
  page: number
  totalPages: number
  onChange: (page: number) => void
}

/** Zero-based page controls; hidden when everything fits on one page. */
export function Pagination({ page, totalPages, onChange }: PaginationProps) {
  const { t } = useTranslation()
  if (totalPages <= 1) return null
  return (
    <nav aria-label="pagination" className="mt-4 flex items-center justify-end gap-3 text-sm">
      <button
        type="button"
        className="rounded border px-3 py-1 disabled:opacity-40"
        disabled={page <= 0}
        onClick={() => {
          onChange(page - 1)
        }}
      >
        {t('common.previous')}
      </button>
      <span>{t('common.pageOf', { page: page + 1, total: totalPages })}</span>
      <button
        type="button"
        className="rounded border px-3 py-1 disabled:opacity-40"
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
