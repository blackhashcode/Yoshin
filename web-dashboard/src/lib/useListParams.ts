import { useSearchParams } from 'react-router'

/** Reads list state (page, filters) from the URL so it survives reloads and can be shared as a link. */
export function useListParams() {
  const [params, setParams] = useSearchParams()
  const page = Math.max(0, Number(params.get('page') ?? 0) || 0)

  /** Sets or (with undefined / empty) removes query parameters, without adding history entries. */
  const update = (changes: Record<string, string | undefined>) => {
    setParams(
      (prev) => {
        const next = new URLSearchParams(prev)
        for (const [key, value] of Object.entries(changes)) {
          if (value) next.set(key, value)
          else next.delete(key)
        }
        return next
      },
      { replace: true },
    )
  }

  const setPage = (next: number) => {
    update({ page: next > 0 ? String(next) : undefined })
  }

  return { params, page, update, setPage }
}
