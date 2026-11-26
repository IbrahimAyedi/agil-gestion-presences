import { useState } from 'react'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { CalendarDays, Clock3, Play, UserRound } from 'lucide-react'
import { useParams } from 'react-router-dom'
import { useAuth } from '@/app/auth'
import { ApiError, api } from '@/lib/api'
import { formatDate } from '@/lib/utils'
import { Button } from '@/ui/button'
import { ConfirmAction } from '@/ui/confirm'
import { PageHeader, SessionBadge } from '@/ui/presentation'
import { ErrorPanel, Loading, Notice } from '@/ui/states'
import { AttendanceEditor } from './AttendanceEditor'

export function SessionPage() {
  const { sessionId = '' } = useParams()
  const { user } = useAuth()
  const cache = useQueryClient()
  const result = useQuery({ queryKey: ['session-detail', sessionId], queryFn: ({ signal }) => api.sessionDetail(sessionId, signal) })
  const [opening, setOpening] = useState(false)
  const [notice, setNotice] = useState('')

  if (result.isPending) return <Loading title="Chargement de la séance…" />
  if (result.isError && (!result.data || (result.error instanceof ApiError && [403, 404].includes(result.error.status)))) {
    return <ErrorPanel error={result.error} back="/" retry={() => { void result.refetch() }} />
  }
  const session = result.data
  const ownSession = user?.role === 'ENSEIGNANT' && user.id === session.teacherId

  return <>
    <PageHeader title={session.subject} subtitle={session.className}
      back={{ to: '/classes/' + session.classId + '?vue=seances', label: 'Retour aux séances' }}
      action={ownSession && session.status === 'PLANIFIEE' && <Button onClick={() => setOpening(true)}><Play size={17} /> Ouvrir la séance</Button>} />
    {notice && <Notice tone="success">{notice}</Notice>}
    {result.isError && <Notice tone="error">Impossible de vérifier l’état actuel. Les saisies locales restent préservées.
      <Button variant="secondary" size="small" onClick={() => { void result.refetch() }}>Réessayer</Button>
    </Notice>}
    <div className="panel session-meta">
      <span><CalendarDays size={17} /> {formatDate(session.date)}</span>
      <span><Clock3 size={17} /> {session.startsAt}–{session.endsAt}</span>
      <span><UserRound size={17} /> {session.teacherName}</span>
      <SessionBadge status={session.status} />
    </div>
    {session.status === 'CLOTUREE' && <Notice><strong>Séance clôturée — Lecture seule</strong><p>La feuille reste disponible en lecture seule.</p></Notice>}
    {session.status === 'PLANIFIEE' && <Notice>La saisie devient disponible après l’ouverture de la séance.</Notice>}
    <AttendanceEditor key={session.id} session={session} canEdit={!result.isError && ownSession && session.status === 'OUVERTE'}
      closed={() => setNotice('Séance clôturée. La feuille est conservée.')} />
    {opening && <ConfirmAction title="Ouvrir la séance" description="La liste des étudiants admissibles sera figée pour cette séance."
      action="Ouvrir" close={() => setOpening(false)} run={async () => {
        const updated = await api.transition(session.id, 'open')
        await cache.invalidateQueries({ queryKey: ['attendance', session.id] })
        cache.setQueryData(['session-detail', session.id], updated)
        void cache.invalidateQueries({ queryKey: ['classes'] })
        void cache.invalidateQueries({ queryKey: ['statistics'] })
        setNotice('Séance ouverte. Vous pouvez renseigner la feuille.')
      }} />}
  </>
}
