import { useTranslation } from 'react-i18next'

/** Locale-aware date and number formatting for the current UI language (Bangla uses Bangla digits). */
export function useFormat() {
  const { i18n } = useTranslation()
  const locale = i18n.language
  return {
    dateTime: (iso: string | null | undefined) =>
      iso
        ? new Intl.DateTimeFormat(locale, { dateStyle: 'medium', timeStyle: 'short' }).format(
            new Date(iso),
          )
        : undefined,
    // Calendar dates (yyyy-MM-dd) are shown as they are, without shifting by timezone.
    date: (isoDate: string | null | undefined) =>
      isoDate
        ? new Intl.DateTimeFormat(locale, { dateStyle: 'medium', timeZone: 'UTC' }).format(
            new Date(`${isoDate}T00:00:00Z`),
          )
        : undefined,
    shortDate: (iso: string) =>
      new Intl.DateTimeFormat(locale, { month: 'short', day: 'numeric' }).format(new Date(iso)),
    number: (value: number) => new Intl.NumberFormat(locale).format(value),
    percent: (value: number) =>
      new Intl.NumberFormat(locale, { style: 'percent', maximumFractionDigits: 0 }).format(value),
  }
}
