import type { ReactNode } from 'react'
import { AlertCircle, CheckCircle2, FileQuestion, Inbox, LoaderCircle, ShieldAlert } from 'lucide-react'
import { Link } from 'react-router-dom'
import { ApiError } from '@/lib/api'
import { Button } from './button'
import { BrandLogo } from './BrandLogo'

export function StartupState({ children }: { children: ReactNode }) {
  return <main className="startup-state"><div className="startup-brand"><BrandLogo />{children}</div></main>
}

export function Notice({ tone = 'info', children }: { tone?: 'info' | 'error' | 'success'; children: ReactNode }) {
  const Icon = tone === 'success' ? CheckCircle2 : AlertCircle
  return <div className={'notice notice-' + tone} role={tone === 'error' ? 'alert' : 'status'}>
    <Icon aria-hidden="true" size={17} /><div>{children}</div>
  </div>
}

export function Loading({ title = 'Chargement…' }: { title?: string }) {
  return <div className="state-panel" role="status"><LoaderCircle aria-hidden="true" className="spinner" size={25} /><p>{title}</p></div>
}

export function Empty({ title, detail, action }: { title: string; detail?: string; action?: ReactNode }) {
  return <div className="state-panel">
    <div className="state-icon"><Inbox aria-hidden="true" size={22} /></div>
    <h2>{title}</h2>{detail && <p>{detail}</p>}{action}
  </div>
}

export function ErrorPanel({ error, retry, back }: { error: unknown; retry?: () => void; back?: string }) {
  const status = error instanceof ApiError ? error.status : undefined
  const denied = status === 403
  const missing = status === 404
  const Icon = denied ? ShieldAlert : missing ? FileQuestion : AlertCircle
  return <div className="state-panel state-error" role="alert">
    <div className="state-icon"><Icon aria-hidden="true" size={24} /></div>
    <h2>{denied ? '403 · Accès refusé' : missing ? '404 · Page introuvable' : 'Chargement impossible'}</h2>
    <p>{error instanceof Error ? error.message : 'Une erreur inattendue est survenue.'}</p>
    <div className="action-row">
      {!denied && !missing && retry && <Button variant="secondary" onClick={retry}>Réessayer</Button>}
      {back && <Button asChild variant="secondary"><Link to={back}>Retour au tableau de bord</Link></Button>}
    </div>
  </div>
}
