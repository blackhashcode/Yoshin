import { useTranslation } from 'react-i18next'
import type { RiskLevel } from '../api/types'

const RISK_STYLE: Record<RiskLevel, string> = {
  HIGH: 'bg-status-high text-on-status-high',
  WATCH: 'bg-status-watch text-on-status-watch',
  STABLE: 'bg-status-stable text-on-status-stable',
}

interface PillProps {
  className: string
  children: React.ReactNode
}

export function Pill({ className, children }: PillProps) {
  return (
    <span
      className={`inline-flex items-center whitespace-nowrap rounded-full px-2 py-0.5 text-label-sm ${className}`}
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
