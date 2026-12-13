import { zodResolver } from '@hookform/resolvers/zod'
import { useState } from 'react'
import { useForm } from 'react-hook-form'
import { useTranslation } from 'react-i18next'
import { Navigate, useLocation, useNavigate } from 'react-router'
import { z } from 'zod'
import { api, ApiError, call } from '../../api/client'
import { session, useSession } from '../../api/session'
import type { TokenResponse } from '../../api/types'
import { buttonClass, Field, inputClass } from '../../components/Field'

const schema = z.object({
  email: z.email('validation.email'),
  password: z.string().min(1, 'validation.required'),
})
type LoginForm = z.infer<typeof schema>

export function LoginPage() {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const location = useLocation()
  const current = useSession()
  const [formError, setFormError] = useState<string | null>(null)
  const {
    register,
    handleSubmit,
    formState: { errors, isSubmitting },
  } = useForm<LoginForm>({ resolver: zodResolver(schema) })

  const from = (location.state as { from?: string } | null)?.from ?? '/patients'
  if (current) return <Navigate to={from} replace />

  const onSubmit = async (values: LoginForm) => {
    setFormError(null)
    try {
      const tokens = await call<TokenResponse>(
        api.POST('/api/v1/auth/staff/login', { body: values }),
      )
      if (!tokens.accessToken || !tokens.refreshToken || !tokens.user) {
        setFormError(t('common.error'))
        return
      }
      if (tokens.user.role !== 'CLINICIAN') {
        setFormError(t('login.notClinician'))
        return
      }
      session.set({
        accessToken: tokens.accessToken,
        refreshToken: tokens.refreshToken,
        user: tokens.user,
      })
      void navigate(from, { replace: true })
    } catch (e) {
      const status = e instanceof ApiError ? e.status : 0
      setFormError(
        status === 401
          ? t('login.invalid')
          : status === 429
            ? t('login.tooMany')
            : t('common.error'),
      )
    }
  }

  return (
    <main className="flex min-h-screen items-center justify-center bg-surface-muted p-6">
      <form
        noValidate
        onSubmit={(e) => void handleSubmit(onSubmit)(e)}
        className="flex w-full max-w-[380px] flex-col gap-6 rounded-lg border border-outline-subtle bg-surface p-8"
      >
        <div className="flex flex-col gap-1">
          <p className="text-body-md text-on-surface-muted">
            {t('app.name')} · {t('app.tagline')}
          </p>
          <h1 className="text-headline-md text-on-surface">{t('login.title')}</h1>
        </div>
        <div className="flex flex-col gap-4">
          <Field label={t('login.email')} error={errors.email?.message && t(errors.email.message)}>
            {(p) => (
              <input
                {...p}
                {...register('email')}
                type="email"
                autoComplete="username"
                className={inputClass}
              />
            )}
          </Field>
          <Field
            label={t('login.password')}
            error={errors.password?.message && t(errors.password.message)}
          >
            {(p) => (
              <input
                {...p}
                {...register('password')}
                type="password"
                autoComplete="current-password"
                className={inputClass}
              />
            )}
          </Field>
          {formError && (
            <div
              role="alert"
              className="rounded-md bg-status-high px-4 py-2 text-body-md text-on-status-high"
            >
              {formError}
            </div>
          )}
          <button type="submit" disabled={isSubmitting} className={`${buttonClass} w-full`}>
            {isSubmitting ? t('login.submitting') : t('login.submit')}
          </button>
        </div>
      </form>
    </main>
  )
}
