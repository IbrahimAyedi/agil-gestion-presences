import { useState } from 'react'
import { useQueryClient } from '@tanstack/react-query'
import { zodResolver } from '@hookform/resolvers/zod'
import { CalendarPlus, ChevronRight } from 'lucide-react'
import { useForm } from 'react-hook-form'
import { Link, useNavigate } from 'react-router-dom'
import { useAuth } from '@/app/auth'
import { api } from '@/lib/api'
import { refreshData } from '@/lib/queries'
import { sessionSchema } from '@/lib/schemas'
import type { ClassGroup, Session } from '@/lib/types'
import { formatDate, today } from '@/lib/utils'
import { Button } from '@/ui/button'
import { DialogShell } from '@/ui/dialog'
import { FormActions, FormError, SelectField, TextField, setFormError } from '@/ui/forms'
import { SessionBadge } from '@/ui/presentation'
import { Empty } from '@/ui/states'

function CreateSession({ group, close }: { group: ClassGroup; close: () => void }) {
  const { user } = useAuth()
  const navigate = useNavigate()
  const cache = useQueryClient()
  const form = useForm({ resolver: zodResolver(sessionSchema),
    defaultValues: { subject: '', date: today(), startsAt: '09:00', endsAt: '10:30' },
  })
  const { errors, isSubmitting } = form.formState
  const submit = form.handleSubmit(async (values) => {
    try {
      const session = await api.createSession(group.id, values)
      await refreshData(cache)
      close()
      void navigate('/seances/' + session.id)
    } catch (error) {
      setFormError(error, form.setError, ['subject', 'date', 'startsAt', 'endsAt'])
    }
  })
  return <DialogShell title="Planifier une séance" description={group.name + ' · ' + (user?.name ?? '')}
    open pending={isSubmitting} onOpenChange={(open) => { if (!open) close() }}>
    <form className="form-stack" noValidate onSubmit={submit}>
      <TextField label="Matière" error={errors.subject?.message} {...form.register('subject')} />
      <TextField label="Date" type="date" error={errors.date?.message} {...form.register('date')} />
      <div className="paired-fields">
        <TextField label="Début" type="time" error={errors.startsAt?.message} {...form.register('startsAt')} />
        <TextField label="Fin" type="time" error={errors.endsAt?.message} {...form.register('endsAt')} />
      </div>
      <FormError>{errors.root?.message}</FormError>
      <FormActions cancel={close} pending={isSubmitting} action="Créer la séance" />
    </form>
  </DialogShell>
}

export function SessionList({ group, rows }: { group: ClassGroup; rows: Session[] }) {
  const { user } = useAuth()
  const [creating, setCreating] = useState(false)
  const [filter, setFilter] = useState('all')
  const filtered = rows.filter((row) => filter === 'all' || row.status === filter)
  return <section className="panel">
    <div className="section-bar">
      <div><h2>Séances</h2><p>Planifiez une séance ou retrouvez une feuille existante.</p></div>
      <div className="action-row">
        <SelectField label="État" value={filter} onChange={(event) => setFilter(event.target.value)}>
          <option value="all">Tous les états</option><option value="PLANIFIEE">Planifiées</option>
          <option value="OUVERTE">Ouvertes</option><option value="CLOTUREE">Clôturées</option>
        </SelectField>
        {user?.role === 'ENSEIGNANT' && !group.archived && <Button onClick={() => setCreating(true)}><CalendarPlus size={17} /> Nouvelle séance</Button>}
      </div>
    </div>
    {!filtered.length ? <Empty title={filter === 'all' ? 'Aucune séance' : 'Aucune séance dans cet état'}
      detail="Les séances de la classe apparaîtront ici." /> :
      <div className="table-wrap"><table>
        <thead><tr><th scope="col">Matière</th><th scope="col">Date</th><th scope="col">Horaires</th><th scope="col">Enseignant</th><th scope="col">État</th><th scope="col">Détail</th></tr></thead>
        <tbody>{filtered.map((row) => <tr key={row.id}>
          <td><Link className="table-link" to={'/seances/' + row.id}>{row.subject}</Link></td>
          <td>{formatDate(row.date)}</td><td>{row.startsAt}–{row.endsAt}</td><td>{row.teacherName}</td>
          <td><SessionBadge status={row.status} /></td>
          <td><Button asChild variant={row.status === 'OUVERTE' && row.teacherId === user?.id ? 'default' : 'secondary'} size="small">
            <Link to={'/seances/' + row.id} aria-label={(row.status === 'OUVERTE' && row.teacherId === user?.id ? 'Faire l’appel' : 'Consulter') + ' · ' + row.subject}>
              {row.status === 'OUVERTE' && row.teacherId === user?.id ? 'Faire l’appel' : 'Consulter'} <ChevronRight size={16} aria-hidden="true" />
            </Link>
          </Button></td>
        </tr>)}</tbody>
      </table></div>}
    {creating && <CreateSession group={group} close={() => setCreating(false)} />}
  </section>
}
