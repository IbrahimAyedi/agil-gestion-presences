import type { ReactNode } from 'react'
import { ArrowLeft, CircleCheck, Clock3, CircleX, Minus } from 'lucide-react'
import { Link } from 'react-router-dom'
import { attendanceLabels, sessionLabels, type AttendanceStatus, type SessionState } from '@/lib/types'
import { initials } from '@/lib/utils'

export function PageHeader({ title, subtitle, action, back }: {
  title: string; subtitle?: string; action?: ReactNode; back?: { to: string; label: string }
}) {
  return <header className="page-header">
    <div>
      {back && <Link to={back.to} className="back-link"><ArrowLeft size={15} aria-hidden="true" />{back.label}</Link>}
      <h1>{title}</h1>{subtitle && <p>{subtitle}</p>}
    </div>
    {action && <div className="page-actions">{action}</div>}
  </header>
}

export function Avatar({ name }: { name: string }) {
  return <span className="avatar" aria-hidden="true">{initials(name)}</span>
}

export function Badge({ tone = 'neutral', children }: {
  tone?: 'neutral' | 'green' | 'amber' | 'red' | 'violet' | 'blue'; children: ReactNode
}) {
  return <span className={'badge badge-' + tone}>{children}</span>
}

export function SessionBadge({ status }: { status: SessionState }) {
  const tone = status === 'OUVERTE' ? 'blue' : status === 'CLOTUREE' ? 'green' : 'neutral'
  return <Badge tone={tone}><span className="badge-dot" />{sessionLabels[status]}</Badge>
}

export function AttendanceBadge({ status, justified }: { status: AttendanceStatus | null; justified?: boolean }) {
  if (!status) return <Badge><Minus aria-hidden="true" size={13} />À renseigner</Badge>
  const Icon = status === 'PRESENT' ? CircleCheck : status === 'RETARD' ? Clock3 : CircleX
  const tone = status === 'PRESENT' ? 'green' : status === 'RETARD' ? 'amber' : 'red'
  return <Badge tone={tone}><Icon aria-hidden="true" size={13} />
    {status === 'ABSENT' && justified ? 'Absence justifiée' : attendanceLabels[status]}
  </Badge>
}
