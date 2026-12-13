import { useQueryClient } from '@tanstack/react-query'
import { useTranslation } from 'react-i18next'
import { NavLink, Outlet } from 'react-router'
import { session, useSession } from '../api/session'
import { LANGUAGES } from '../i18n'

const navClass = ({ isActive }: { isActive: boolean }) =>
  `whitespace-nowrap rounded-full px-4 py-1 text-label-lg transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary focus-visible:ring-offset-2 ${
    isActive
      ? 'bg-primary text-on-primary'
      : 'text-on-surface-muted hover:bg-surface-hover hover:text-on-surface'
  }`

export function Layout() {
  const { t, i18n } = useTranslation()
  const current = useSession()
  const queryClient = useQueryClient()

  return (
    <div className="flex min-h-screen flex-col">
      <header className="border-b border-outline-subtle bg-surface">
        <div className="mx-auto flex w-full max-w-6xl flex-wrap items-center justify-between gap-4 px-6 py-2">
          <div className="flex items-center gap-6">
            <span className="whitespace-nowrap text-title-lg text-primary">{t('app.name')}</span>
            <nav aria-label={t('nav.main')} className="flex items-center gap-2">
              <NavLink to="/patients" className={navClass}>
                {t('nav.patients')}
              </NavLink>
              <NavLink to="/alerts" className={navClass}>
                {t('nav.alerts')}
              </NavLink>
              <NavLink to="/tasks" className={navClass}>
                {t('nav.tasks')}
              </NavLink>
            </nav>
          </div>
          <div className="flex items-center gap-4 text-body-md">
            <label className="flex items-center gap-1">
              <span className="sr-only">{t('nav.language')}</span>
              <select
                className="rounded border border-outline bg-surface px-2 py-1 text-body-md text-on-surface focus:border-primary focus:outline-none focus:ring-2 focus:ring-primary/20"
                value={i18n.resolvedLanguage}
                onChange={(e) => void i18n.changeLanguage(e.target.value)}
              >
                {LANGUAGES.map((l) => (
                  <option key={l.code} value={l.code}>
                    {l.label}
                  </option>
                ))}
              </select>
            </label>
            <span className="whitespace-nowrap text-on-surface">{current?.user.displayName}</span>
            <button
              type="button"
              className="whitespace-nowrap rounded px-2 py-1 text-label-lg text-primary transition-colors hover:bg-primary-subtle focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary focus-visible:ring-offset-2"
              onClick={() => {
                queryClient.clear()
                session.set(null)
              }}
            >
              {t('nav.signOut')}
            </button>
          </div>
        </div>
      </header>
      <main className="mx-auto w-full max-w-6xl flex-1 px-6 py-6">
        <Outlet />
      </main>
    </div>
  )
}
