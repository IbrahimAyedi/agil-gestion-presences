import { useQuery } from '@tanstack/react-query'
import { ArrowRight, CalendarDays, ClipboardList, GraduationCap, Layers3, ShieldCheck, UsersRound } from 'lucide-react'
import { Link } from 'react-router-dom'
import { useAuth } from '@/app/auth'
import { api } from '@/lib/api'
import { demoMode } from '@/lib/config'
import type { Session, User } from '@/lib/types'
import { formatDate, percent } from '@/lib/utils'
import { Button } from '@/ui/button'
import { PageHeader, SessionBadge } from '@/ui/presentation'
import { Empty, ErrorPanel, Loading, Notice } from '@/ui/states'
import { ClassChart, Metric, Metrics } from './StatPanels'

const actions = {
  ADMIN: { path: '/classes', label: 'Gérer les classes', copy: 'Retrouvez vos classes, les inscriptions et les indicateurs de suivi.' },
  ENSEIGNANT: { path: '/classes', label: 'Voir mes classes', copy: 'Accédez aux séances de vos classes et renseignez les feuilles de présence.' },
  RESPONSABLE: { path: '/statistiques', label: 'Voir les statistiques', copy: 'Consultez les indicateurs par classe et repérez les absences élevées.' },
}

// Dashboard reads must not prefill management queries that verify access on entry.
const dashboardClasses = ['dashboard', 'classes'] as const

export function Dashboard() {
  const { user } = useAuth()
  const result = useQuery({ queryKey: ['statistics'], queryFn: ({ signal }) => api.stats(undefined, signal) })
  if (!user) return null
  const { role } = user
  const action = actions[role]
  const sessions = result.data?.recentSessions ?? []
  const openSession = role === 'ENSEIGNANT' && sessions.find((session) => session.teacherId === user.id && session.status === 'OUVERTE')

  return <>
    <PageHeader title="Tableau de bord" />
    <section className="dashboard-hero">
      <div className="hero-content">
        <h2>Bonjour, {user.name.split(' ')[0]}</h2>
        <p>{action.copy}</p>
        <Button asChild><Link to={openSession ? '/seances/' + openSession.id : action.path}>
          {openSession ? 'Faire l’appel' : action.label} <ArrowRight size={17} aria-hidden="true" />
        </Link></Button>
        {openSession && <p className="hero-session">{openSession.subject} · {openSession.className} · {openSession.startsAt}–{openSession.endsAt}</p>}
      </div>
      <div className="hero-decor" aria-hidden="true" />
    </section>
    {role === 'ADMIN' && <AdminMetrics />}
    {result.isPending ? <Loading title="Chargement des indicateurs…" /> :
      result.isError ? <ErrorPanel error={result.error} retry={() => { void result.refetch() }} /> : <>
        {role === 'RESPONSABLE' && <>
          <Metrics totals={result.data.totals} />
          {demoMode && result.data.alertThreshold !== null && <Notice>Seuil d’alerte provisoire de {percent(result.data.alertThreshold)}.</Notice>}
        </>}
        <div className="dashboard-panels">
          {role === 'RESPONSABLE' ? <ClassChart classes={result.data.classes} /> :
            <DashboardClasses teacher={role === 'ENSEIGNANT'} />}
          <RecentSessions sessions={sessions} user={user} />
        </div>
        {role === 'RESPONSABLE' && <section className="panel section-bar">
          <div><h2>Étudiants à risque</h2><p>{result.data.students.filter((row) => row.atRisk).length.toLocaleString('fr-FR')} étudiant(s) atteint le seuil dans ce périmètre.</p></div>
          <Button asChild variant="secondary"><Link to="/statistiques?risque=1">Consulter le suivi individuel <ArrowRight size={16} /></Link></Button>
        </section>}
        {role !== 'RESPONSABLE' && <details className="panel dashboard-summary">
          <summary>Indicateurs de présence</summary>
          <div><Metrics totals={result.data.totals} /><ClassChart classes={result.data.classes} /></div>
        </details>}
      </>}
  </>
}

function AdminMetrics() {
  const classes = useQuery({ queryKey: dashboardClasses, queryFn: ({ signal }) => api.classes(signal) })
  const students = useQuery({ queryKey: ['dashboard', 'students'], queryFn: ({ signal }) => api.students(signal) })
  const users = useQuery({ queryKey: ['dashboard', 'users'], queryFn: ({ signal }) => api.users(signal), enabled: demoMode })
  const failed = [classes, students, ...(demoMode ? [users] : [])].filter((query) => query.isError)
  return <>
    <div className="metric-grid admin-metrics" aria-label="Indicateurs administratifs">
      <Metric Icon={Layers3} label="Classes" value={classes.data?.length ?? '—'} note="Classes du référentiel" tone="ink" />
      <Metric Icon={GraduationCap} label="Étudiants" value={students.data?.length ?? '—'} note="Étudiants du référentiel" tone="ink" />
      <Metric Icon={ClipboardList} label="Inscriptions actives" value={classes.data?.reduce((sum, group) => sum + group.studentCount, 0) ?? '—'}
        note="Effectifs cumulés par classe" tone="ink" />
      {demoMode && <Metric Icon={ShieldCheck} label="Comptes" value={users.data?.length ?? '—'} note="Comptes de démonstration" tone="ink" />}
    </div>
    {failed.length > 0 && <Notice tone="error">Certains indicateurs administratifs n’ont pas pu être chargés.
      <Button variant="secondary" size="small" onClick={() => failed.forEach((query) => { void query.refetch() })}>Réessayer</Button>
    </Notice>}
  </>
}

function DashboardClasses({ teacher }: { teacher: boolean }) {
  const classes = useQuery({ queryKey: dashboardClasses, queryFn: ({ signal }) => api.classes(signal) })
  return <section className="panel">
    <div className="section-bar">
      <h2>{teacher ? 'Classes affectées' : 'Référentiels'}</h2>
      {!teacher && <Button asChild variant="ghost" size="small"><Link to="/etudiants">Gérer les étudiants</Link></Button>}
    </div>
    {classes.isPending ? <Loading title="Chargement des classes…" /> : classes.isError ?
      <ErrorPanel error={classes.error} retry={() => { void classes.refetch() }} /> :
      classes.data.length === 0 ? <Empty title="Aucune classe" /> :
        <ul className="session-feed">{classes.data.map((group) => <li key={group.id}>
          <span className="tile-icon tile-ink"><UsersRound size={17} aria-hidden="true" /></span>
          <div className="feed-text"><Link className="table-link" to={'/classes/' + group.id}>{group.name}</Link>
            <small>{group.program} · {group.studentCount.toLocaleString('fr-FR')} étudiant(s)</small></div>
        </li>)}</ul>}
  </section>
}

function RecentSessions({ sessions, user }: { sessions: Session[]; user: User }) {
  const teacher = user.role === 'ENSEIGNANT'
  const rows = teacher ? [...sessions].sort((a, b) => Number(b.status === 'OUVERTE') - Number(a.status === 'OUVERTE')) : sessions
  return <section className={'panel recent-panel' + (teacher ? ' teacher-sessions' : '')}>
    <div className="section-bar"><div>
      <h2>{teacher ? 'Séances et feuilles de présence' : 'Séances récentes'}</h2>
      <p>{teacher ? 'Séances récentes, avec les feuilles ouvertes en premier.' : 'Les dernières séances de votre périmètre.'}</p>
    </div></div>
    {rows.length === 0 ? <Empty title="Aucune séance" /> :
      <ul className="session-feed">{rows.map((session) => <li key={session.id}>
        <span className="tile-icon tile-ink"><CalendarDays size={17} aria-hidden="true" /></span>
        <div className="feed-text">
          {user.role === 'RESPONSABLE' ? <strong>{session.subject}</strong> :
            <Link className="table-link" to={'/seances/' + session.id}>{session.subject}</Link>}
          <small>{session.className} · {formatDate(session.date)} · {session.startsAt}–{session.endsAt}</small>
        </div>
        <SessionBadge status={session.status} />
      </li>)}</ul>}
  </section>
}
