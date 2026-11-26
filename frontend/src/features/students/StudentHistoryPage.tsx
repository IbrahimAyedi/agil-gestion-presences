import { useQuery } from '@tanstack/react-query'
import { Link, useLocation, useParams, useSearchParams } from 'react-router-dom'
import { useAuth } from '@/app/auth'
import { Metrics } from '@/features/statistics/StatPanels'
import { api } from '@/lib/api'
import { formatDate, fullName } from '@/lib/utils'
import { AttendanceBadge, PageHeader } from '@/ui/presentation'
import { Empty, ErrorPanel, Loading } from '@/ui/states'

export function StudentHistoryPage() {
  const { studentId = '' } = useParams()
  const [params] = useSearchParams()
  const classId = params.get('classe') ?? undefined
  const origin = useLocation().state?.fromStatistics as unknown
  const { user } = useAuth()
  const result = useQuery({ queryKey: ['history', studentId, classId], queryFn: ({ signal }) => api.history(studentId, classId, signal) })
  if (result.isPending) return <Loading title="Chargement de l’historique…" />
  if (result.isError) return <ErrorPanel error={result.error} back="/" retry={() => { void result.refetch() }} />
  const { student, entries, totals } = result.data
  const manager = user?.role === 'RESPONSABLE'
  const statsPath = typeof origin === 'string' && (origin === '/statistiques' || origin.startsWith('/statistiques?'))
    ? origin : '/statistiques' + (classId ? '?classe=' + encodeURIComponent(classId) : '')
  const back = manager ? { to: statsPath, label: 'Retour aux statistiques' }
    : user?.role === 'ADMIN' ? { to: '/etudiants', label: 'Retour aux étudiants' }
      : { to: '/classes', label: 'Retour à mes classes' }

  return <>
    <PageHeader title={fullName(student)} subtitle={student.registration + ' · Historique des présences'} back={back} />
    <Metrics totals={totals} />
    <section className="panel">
      <div className="section-bar"><div><h2>Historique des présences</h2>
        <p>{classId ? 'Saisies enregistrées dans la classe sélectionnée.' : 'Saisies enregistrées dans votre périmètre.'}</p></div></div>
      {!entries.length ? <Empty title="Aucune présence enregistrée" detail="Les statuts confirmés apparaîtront ici." /> :
        <div className="table-wrap"><table>
          <thead><tr><th scope="col">Date</th><th scope="col">Séance</th><th scope="col">Classe</th><th scope="col">Statut</th></tr></thead>
          <tbody>{entries.map((row) => <tr key={row.sessionId}>
            <td>{formatDate(row.date)}</td><td>{manager ? row.subject : <Link className="table-link" to={'/seances/' + row.sessionId}>{row.subject}</Link>}</td>
            <td>{row.className}</td><td><AttendanceBadge status={row.status} justified={row.justified} /></td>
          </tr>)}</tbody>
        </table></div>}
    </section>
  </>
}
