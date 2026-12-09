import { useTranslation } from 'react-i18next'
import type { RiskLevel } from '../api/types'

const RISK_STYLE: Record<RiskLevel, string> = {
  HIGH: 'bg-risk-high-bg text-risk-high',
  WATCH: 'bg-risk-watch-bg text-risk-watch',
  STABLE: 'bg-risk-stable-bg text-risk-stable',
}

interface PillProps {
  className: string
  children: React.ReactNode
}

export function Pill({ className, children }: PillProps) {
  return (
    <span
      className={`inline-flex items-center rounded-full px-2.5 py-0.5 text-xs font-medium ${className}`}
    >
      {children}
    </span>
  )
}

/** Risk is never shown by colour alone: the text always says the level. */
export function RiskPill({ risk }: { risk: RiskLevel | undefined }) {
  const { t } = useTranslation()
  if (!risk) return null
  return <Pill className={RISK_STYLE[risk]}>{t(`risk.${risk}`)}</Pill>
}
