import { useQueryClient } from '@tanstack/react-query'
import { useTranslation } from 'react-i18next'
import { NavLink, Outlet } from 'react-router'
import { session, useSession } from '../api/session'
import { LANGUAGES } from '../i18n'

const navClass = ({ isActive }: { isActive: boolean }) =>
  `rounded-md px-3 py-2 text-sm font-medium ${isActive ? 'bg-brand-600 text-white' : 'text-slate-700 hover:bg-slate-100'}`

export function Layout() {
  const { t, i18n } = useTranslation()
  const current = useSession()
  const queryClient = useQueryClient()

  return (
    <div className="min-h-screen">
      <header className="border-b bg-white">
        <div className="mx-auto flex max-w-6xl flex-wrap items-center gap-4 px-4 py-3">
          <span className="text-lg font-semibold text-brand-700">{t('app.name')}</span>
          <nav aria-label={t('nav.main')} className="flex gap-1">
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
          <div className="ml-auto flex items-center gap-3 text-sm">
            <label className="flex items-center gap-1">
              <span className="sr-only">{t('nav.language')}</span>
              <select
                className="rounded border border-slate-300 px-2 py-1"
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
            <span className="text-slate-600">{current?.user.displayName}</span>
            <button
              type="button"
              className="font-medium text-brand-700 hover:underline"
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
      <main className="mx-auto max-w-6xl px-4 py-6">
        <Outlet />
      </main>
    </div>
  )
}
