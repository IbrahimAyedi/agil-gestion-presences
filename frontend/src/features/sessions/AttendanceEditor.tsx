import { useCallback, useEffect, useRef, useState } from 'react'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { Check, Clock3, CircleCheck, LoaderCircle, LockKeyhole, Minus, Save, X } from 'lucide-react'
import { useBeforeUnload, useBlocker, useOutletContext, type BlockerFunction } from 'react-router-dom'
import type { WorkspaceContext } from '@/app/Layout'
import { useAuth } from '@/app/auth'
import { ApiError, api } from '@/lib/api'
import { demoMode } from '@/lib/config'
import { draftKey, persistDraft, readDraft, type AttendanceDraft } from '@/lib/demo-draft'
import { refreshData } from '@/lib/queries'
import { attendanceLabels, type AttendanceStatus, type Session } from '@/lib/types'
import { fullName } from '@/lib/utils'
import { Button } from '@/ui/button'
import { ConfirmAction } from '@/ui/confirm'
import { DialogShell } from '@/ui/dialog'
import { AttendanceBadge, Avatar } from '@/ui/presentation'
import { Empty, ErrorPanel, Loading, Notice } from '@/ui/states'

const attendanceControls = [
  { status: 'PRESENT', Icon: Check, label: 'Présent', tone: 'present' },
  { status: 'RETARD', Icon: Clock3, label: 'Retard', tone: 'late' },
  { status: 'ABSENT', Icon: X, label: 'Absent', tone: 'absent' },
] as const

export function AttendanceEditor({ session, canEdit, closed }: { session: Session; canEdit: boolean; closed: () => void }) {
  const cache = useQueryClient()
  const { user } = useAuth()
  const queryKey = ['attendance', session.id]
  const storageKey = demoMode && user && session.status === 'OUVERTE' ? draftKey(user.id, session.id) : null
  const result = useQuery({ queryKey, queryFn: ({ signal }) => api.attendance(session.id, signal) })
  const [restored] = useState(() => readDraft(storageKey))
  const [draft, setDraft] = useState(restored)
  const [saving, setSaving] = useState(false)
  const [checking, setChecking] = useState(false)
  const [decision, setDecision] = useState<'close' | 'reload' | 'bulk' | null>(null)
  const [message, setMessage] = useState('')
  const [error, setError] = useState<ApiError | null>(null)
  const activeWrite = useRef(false)
  const { setAttendanceDraft } = useOutletContext<WorkspaceContext>()
  const edits = draft?.edits ?? {}
  const revision = draft?.revision ?? null
  const dirty = Boolean(draft)
  useEffect(() => {
    setAttendanceDraft(saving ? 'saving' : dirty ? 'dirty' : 'clean')
    return () => setAttendanceDraft('clean')
  }, [dirty, saving, setAttendanceDraft])
  const blocker = useBlocker(useCallback<BlockerFunction>(({ currentLocation, nextLocation }) =>
    dirty && currentLocation.key !== nextLocation.key, [dirty]))
  useBeforeUnload(useCallback((event) => {
    if (dirty && !demoMode) {
      event.preventDefault()
      event.returnValue = ''
    }
  }, [dirty]))

  if (result.isPending) return <Loading title="Chargement de la feuille…" />
  if (result.isError && !result.data) return <ErrorPanel error={result.error} retry={() => { void result.refetch() }} />
  const sheet = result.data
  const complete = sheet.rows.length > 0 && sheet.rows.every((row) => row.status !== null)
  const frozen = !canEdit || saving || checking || result.isFetching || result.isError
  const counts = { PRESENT: 0, RETARD: 0, ABSENT: 0 }
  for (const row of sheet.rows) {
    const status = (canEdit ? edits[row.student.id] : undefined) ?? row.status
    if (status) counts[status]++
  }
  const total = sheet.rows.length
  const marked = counts.PRESENT + counts.RETARD + counts.ABSENT
  const saveState = saving ? 'Enregistrement en cours' : error ? 'Échec de l’enregistrement'
    : dirty ? 'Modifications non enregistrées' : message ? 'Feuille à jour' : 'Aucune modification en attente'

  function updateDraft(value: AttendanceDraft | null) {
    setDraft(value)
    persistDraft(storageKey, value)
  }

  function change(studentId: string, status: AttendanceStatus, original: AttendanceStatus | null) {
    const next = { ...edits }
    if (status === original) delete next[studentId]
    else next[studentId] = status
    updateDraft(Object.keys(next).length ? { revision: revision ?? sheet.revision, edits: next } : null)
    setMessage('')
  }

  function allPresent() {
    const next = Object.fromEntries(sheet.rows.filter((row) => row.status !== 'PRESENT')
      .map((row) => [row.student.id, 'PRESENT' as const]))
    updateDraft(Object.keys(next).length ? { revision: revision ?? sheet.revision, edits: next } : null)
    setMessage('')
  }

  async function save() {
    if (activeWrite.current || !dirty || revision === null || !canEdit) return
    activeWrite.current = true
    setSaving(true)
    setMessage('')
    setError(null)
    try {
      const updated = await api.saveAttendance(session.id, {
        revision, rows: Object.entries(edits).map(([studentId, status]) => ({ studentId, status })),
      })
      cache.setQueryData(queryKey, updated)
      updateDraft(null)
      setMessage('Présences enregistrées.')
      await refreshData(cache)
    } catch (caught) {
      setError(caught instanceof ApiError ? caught : new ApiError(0, 'Enregistrement impossible.'))
    } finally {
      setSaving(false)
      activeWrite.current = false
    }
  }

  async function inspectSaved() {
    setChecking(true)
    const latest = await result.refetch()
    if (!latest.isError && latest.data && Object.entries(edits).every(([id, status]) =>
      latest.data?.rows.some((row) => row.student.id === id && row.status === status))) {
      updateDraft(null)
      setError(null)
      setMessage('Les présences ont été retrouvées dans la feuille enregistrée.')
    } else if (!latest.isError && latest.data?.revision === revision) {
      setError(null)
      setMessage('Version enregistrée vérifiée. Vous pouvez renvoyer les modifications locales.')
    } else if (!latest.isError && latest.data) {
      setError(new ApiError(409, 'La version enregistrée a changé. Vos modifications locales sont conservées.'))
    } else {
      setError(new ApiError(0, 'Le résultat n’a pas été confirmé. Vos modifications locales sont conservées.'))
    }
    setChecking(false)
  }

  return <section className="panel attendance-panel">
    <div className="section-bar">
      <div><h2>Feuille de présence</h2>{canEdit && <p role="status">{saveState}</p>}</div>
      {canEdit && total > 0 && <Button variant="secondary" onClick={() => {
        if (counts.RETARD + counts.ABSENT > 0) setDecision('bulk')
        else allPresent()
      }} disabled={frozen}><CircleCheck size={17} /> Tous présents</Button>}
    </div>
    {total > 0 && <div className="attendance-progress">
      <label htmlFor="attendance-progress"><strong className="mono">{marked} / {total}</strong> statuts renseignés</label>
      <progress id="attendance-progress" max={total} value={marked} />
      <ul aria-label="Répartition des statuts">
        {attendanceControls.map(({ status, tone, Icon }) => <li className={'attendance-count tone-' + tone} key={status}>
          <Icon size={15} aria-hidden="true" /><strong>{counts[status]}</strong> {attendanceLabels[status]}
        </li>)}
        <li className="attendance-count tone-unmarked"><Minus size={15} aria-hidden="true" /><strong>{total - marked}</strong> À renseigner</li>
      </ul>
    </div>}
    {message && <Notice tone="success">{message}</Notice>}
    {restored && dirty && <Notice>Brouillon de démonstration récupéré dans cet onglet.</Notice>}
    {result.isError && <Notice tone="error">Impossible de relire la feuille. Les saisies locales sont conservées.
      <Button variant="secondary" size="small" onClick={() => { void result.refetch() }}>Réessayer</Button>
    </Notice>}
    {error && <Notice tone="error">
      <p>{error.message}</p>
      <div className="action-row">
        {error.status === 0 && <Button variant="secondary" size="small" disabled={checking} onClick={() => { void inspectSaved() }}>Vérifier la sauvegarde</Button>}
        <Button variant="secondary" size="small" disabled={checking} onClick={() => setDecision('reload')}>Recharger la feuille</Button>
      </div>
    </Notice>}
    {!sheet.rows.length ? <Empty title="Aucun étudiant admissible"
      detail="Vérifiez les inscriptions de la classe et la date de la séance." /> :
      <div className="table-wrap"><table className="attendance-table" role="table" aria-label="Statuts de présence des étudiants">
        <thead role="rowgroup"><tr role="row"><th role="columnheader" scope="col">Étudiant</th><th role="columnheader" scope="col">Statut</th><th role="columnheader" scope="col">Enregistrement</th></tr></thead>
        <tbody role="rowgroup">{sheet.rows.map((row) => {
          const name = fullName(row.student)
          const draft = canEdit ? edits[row.student.id] : undefined
          const selected = draft ?? row.status
          return <tr key={row.student.id} role="row">
            <td role="cell"><span className="person-link"><Avatar name={name} /><span><strong>{name}</strong><small className="mono">{row.student.registration}</small></span></span></td>
            <td role="cell">{canEdit ? <>
              <div className="attendance-controls" role="group" aria-label={'Statut de ' + name}>
                {attendanceControls.map(({ status, Icon, label, tone }) => <button key={status} type="button"
                  className={'attendance-choice tone-' + tone} disabled={frozen} aria-pressed={selected === status}
                  onClick={() => change(row.student.id, status, row.status)}><Icon size={16} aria-hidden="true" />{label}</button>)}
              </div>
              {!selected && <span className="attendance-unmarked"><Minus size={14} aria-hidden="true" /> À renseigner</span>}
            </> : <AttendanceBadge status={row.status} justified={row.justified} />}</td>
            <td role="cell">{draft ? <span className="muted">Non enregistré</span> : row.recordedAt
              ? new Date(row.recordedAt).toLocaleString('fr-FR', { dateStyle: 'short', timeStyle: 'short' })
              : <span className="muted">—</span>}</td>
          </tr>
        })}</tbody>
      </table></div>}
    {canEdit && <footer className="attendance-footer">
      <p className="muted" role="status">{dirty ? 'Des modifications restent à enregistrer.' :
        complete ? 'La feuille complète peut être clôturée.' : 'Enregistrez tous les statuts avant la clôture.'}</p>
      <div className="action-row">
        <Button onClick={() => { void save() }} disabled={!dirty || frozen || Boolean(error && [0, 409].includes(error.status))}>
          {saving ? <LoaderCircle size={17} className="spinner button-spinner" aria-hidden="true" /> : <Save size={17} aria-hidden="true" />}
          {saving ? 'Enregistrement…' : 'Enregistrer les présences'}
        </Button>
        <Button variant="secondary" onClick={() => setDecision('close')} disabled={!complete || dirty || frozen}>
          <LockKeyhole size={16} /> Clôturer la séance
        </Button>
      </div>
    </footer>}
    {decision === 'close' && <ConfirmAction title="Clôturer la séance"
      description={`${total} statuts enregistrés · ${counts.PRESENT} présent(s), ${counts.RETARD} retard(s), ${counts.ABSENT} absent(s). La feuille passera en lecture seule.`}
      action="Clôturer" close={() => setDecision(null)} run={async () => {
        const updated = await api.transition(session.id, 'close')
        cache.setQueryData(['session-detail', session.id], updated)
        await refreshData(cache)
        closed()
      }} />}
    {decision === 'bulk' && <ConfirmAction title="Marquer tout le groupe présent"
      description={`${counts.RETARD} retard(s) et ${counts.ABSENT} absence(s) seront remplacés dans la saisie. Vous devrez ensuite enregistrer la feuille.`}
      action="Confirmer" close={() => setDecision(null)} run={async () => {
        if (frozen) throw new ApiError(409, 'La feuille est en cours de vérification. Réessayez lorsqu’elle est disponible.')
        allPresent()
      }} />}
    {decision === 'reload' && <ConfirmAction title="Recharger la version enregistrée"
      description="Le rechargement abandonnera les modifications non enregistrées."
      action="Recharger" close={() => setDecision(null)} run={async () => {
        const latest = await result.refetch()
        if (latest.isError) throw latest.error
        updateDraft(null)
        setError(null)
        setMessage('Feuille enregistrée rechargée.')
      }} />}
    {blocker.state === 'blocked' && <DialogShell open title={dirty ? 'Modifications non enregistrées' : 'Quitter la feuille'}
      description={saving ? 'Un enregistrement est en cours. Attendez sa confirmation avant de quitter.' :
        dirty ? 'Si vous quittez cette feuille, vos modifications locales seront perdues.' : 'Les présences enregistrées seront conservées.'}
      onOpenChange={(open) => { if (!open) blocker.reset() }}>
      <footer className="dialog-actions">
        <Button variant="secondary" onClick={() => blocker.reset()}>Continuer la saisie</Button>
        <Button variant="danger" disabled={saving} onClick={() => { updateDraft(null); blocker.proceed() }}>
          {dirty ? 'Quitter sans enregistrer' : 'Quitter la feuille'}
        </Button>
      </footer>
    </DialogShell>}
  </section>
}
