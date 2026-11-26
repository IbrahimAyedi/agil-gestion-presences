import { useState } from 'react'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { Archive, CalendarDays, Plus, SquarePen, UsersRound } from 'lucide-react'
import { Link, useParams, useSearchParams } from 'react-router-dom'
import { useAuth } from '@/app/auth'
import { SessionList } from '@/features/sessions/SessionList'
import { api } from '@/lib/api'
import { refreshData } from '@/lib/queries'
import type { Enrollment } from '@/lib/types'
import { enrollmentStatus, formatDate, fullName, searchText, today } from '@/lib/utils'
import { Button } from '@/ui/button'
import { ConfirmAction } from '@/ui/confirm'
import { SearchBox } from '@/ui/forms'
import { Avatar, Badge, PageHeader } from '@/ui/presentation'
import { Empty, ErrorPanel, Loading, Notice } from '@/ui/states'
import { ClassEditor } from './ClassEditor'
import { EndEnrollment, EnrollStudent } from './EnrollmentForms'

export function ClassDetailPage() {
  const { classId = '' } = useParams()
  const [params, setParams] = useSearchParams()
  const sessions = params.get('vue') === 'seances'
  const { user } = useAuth()
  const admin = user?.role === 'ADMIN'
  const cache = useQueryClient()
  const result = useQuery({ queryKey: ['classes', classId], queryFn: ({ signal }) => api.classDetail(classId, signal) })
  const [dialog, setDialog] = useState<'edit' | 'archive' | 'enroll' | null>(null)
  const [selected, setSelected] = useState<Enrollment | null>(null)
  const [search, setSearch] = useState('')
  const [notice, setNotice] = useState('')
  const back = { to: '/classes', label: 'Retour aux classes' }
  if (result.isPending) return <Loading title="Chargement de la classe…" />
  if (result.isError) return <ErrorPanel error={result.error} back="/" retry={() => { void result.refetch() }} />
  const { group, enrollments, sessions: classSessions } = result.data
  const date = today()
  const visible = enrollments.filter((row) => searchText(fullName(row.student) + ' ' + row.student.registration).includes(searchText(search)))
  const saved = async (message: string) => { await refreshData(cache); setNotice(message) }
  return <>
    <PageHeader title={group.name} subtitle={group.level + ' · ' + group.program} back={back}
      action={admin && <>
        <Button variant="secondary" onClick={() => setDialog('edit')}><SquarePen size={16} /> Modifier</Button>
        <Button variant="secondary" onClick={() => setDialog('archive')}><Archive size={16} />{group.archived ? 'Réactiver' : 'Archiver'}</Button>
      </>} />
    {notice && <Notice tone="success">{notice}</Notice>}
    {group.archived && <Notice>Classe archivée. Les inscriptions et séances précédentes restent consultables.</Notice>}
    <nav className="context-nav" aria-label="Détail de la classe">
      <Button variant={!sessions ? 'default' : 'ghost'} aria-current={!sessions ? 'page' : undefined}
        onClick={() => setParams({})}><UsersRound size={17} /> Inscriptions</Button>
      <Button variant={sessions ? 'default' : 'ghost'} aria-current={sessions ? 'page' : undefined}
        onClick={() => setParams({ vue: 'seances' })}><CalendarDays size={17} /> Séances</Button>
    </nav>
    {sessions ? <SessionList group={group} rows={classSessions} /> :
      <section className="panel">
        <div className="section-bar">
          <div><h2>Étudiants et inscriptions</h2><p>{group.studentCount} étudiant(s) actif(s) inscrit(s)</p></div>
          <div className="action-row">
            <SearchBox value={search} onChange={setSearch} placeholder="Rechercher un inscrit…" />
            {admin && !group.archived && <Button onClick={() => setDialog('enroll')}><Plus size={17} /> Inscrire un étudiant</Button>}
          </div>
        </div>
        {!visible.length ? <Empty title={search ? 'Aucun résultat' : 'Aucune inscription'}
          detail={search ? 'Essayez un autre nom ou numéro.' : 'Cette classe n’a pas encore d’étudiant inscrit.'} /> :
          <div className="table-wrap"><table>
            <thead><tr><th scope="col">Étudiant</th><th scope="col">Inscription</th><th scope="col">Fin</th><th scope="col">État</th>{admin && <th scope="col">Actions</th>}</tr></thead>
            <tbody>{visible.map((row) => <tr key={row.id}>
              <td><Link className="person-link" to={'/historique/' + row.student.id}>
                <Avatar name={fullName(row.student)} /><span><strong>{fullName(row.student)}</strong><small>{row.student.registration}</small></span>
              </Link></td>
              <td>{formatDate(row.enrolledOn)}</td><td>{row.endedOn ? formatDate(row.endedOn) : '—'}</td>
              <td><Badge tone={enrollmentStatus(row, date) === 'Active' ? 'green' : 'neutral'}>{enrollmentStatus(row, date)}</Badge></td>
              {admin && <td>{!row.endedOn && <Button variant="ghost" size="small" onClick={() => setSelected(row)}
                aria-label={'Terminer l’inscription de ' + fullName(row.student)}>Terminer</Button>}</td>}
            </tr>)}</tbody>
          </table></div>}
      </section>}
    {dialog === 'edit' && <ClassEditor group={group} close={() => setDialog(null)} saved={() => saved('Classe mise à jour.')} />}
    {dialog === 'archive' && <ConfirmAction title={group.archived ? 'Réactiver la classe' : 'Archiver la classe'}
      description={group.archived ? 'La classe pourra à nouveau recevoir des inscriptions.' : 'Les inscriptions et séances historiques sont conservées.'}
      action={group.archived ? 'Réactiver' : 'Archiver'} danger={!group.archived} close={() => setDialog(null)}
      run={async () => { await api.updateClass(group.id, { archived: !group.archived }); await saved(group.archived ? 'Classe réactivée.' : 'Classe archivée.') }} />}
    {dialog === 'enroll' && <EnrollStudent classId={classId} close={() => setDialog(null)} saved={() => saved('Inscription enregistrée.')} />}
    {selected && <EndEnrollment row={selected} close={() => setSelected(null)} saved={() => saved('Fin d’inscription enregistrée.')} />}
  </>
}
