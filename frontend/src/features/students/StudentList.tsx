import { useState } from 'react'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { Plus, SquarePen } from 'lucide-react'
import { Link } from 'react-router-dom'
import { api } from '@/lib/api'
import { refreshData } from '@/lib/queries'
import type { Student } from '@/lib/types'
import { fullName, searchText } from '@/lib/utils'
import { Button } from '@/ui/button'
import { ConfirmAction } from '@/ui/confirm'
import { SearchBox, SelectField } from '@/ui/forms'
import { Avatar, Badge, PageHeader } from '@/ui/presentation'
import { Empty, ErrorPanel, Loading, Notice } from '@/ui/states'
import { StudentEditor } from './StudentEditor'

export function StudentList() {
  const cache = useQueryClient()
  const students = useQuery({ queryKey: ['students'], queryFn: ({ signal }) => api.students(signal) })
  const [search, setSearch] = useState('')
  const [filter, setFilter] = useState('all')
  const [editor, setEditor] = useState<Student | 'new' | null>(null)
  const [selection, setSelection] = useState<Student | null>(null)
  const [notice, setNotice] = useState('')
  const filtered = students.data?.filter((student) => (filter === 'all' || student.active === (filter === 'active')) &&
    searchText(fullName(student) + ' ' + student.registration).includes(searchText(search)))
  const saved = async (notice: string) => { await refreshData(cache); setNotice(notice) }

  return <>
    <PageHeader title="Étudiants" subtitle="Consultez le référentiel et gérez les informations des étudiants."
      action={<Button onClick={() => setEditor('new')}><Plus size={17} /> Nouvel étudiant</Button>} />
    {notice && <Notice tone="success">{notice}</Notice>}
    <div className="tool-row">
      <SearchBox value={search} onChange={setSearch} placeholder="Rechercher un étudiant…" />
      <SelectField label="Statut" value={filter} onChange={(event) => setFilter(event.target.value)}>
        <option value="all">Tous les étudiants</option><option value="active">Actifs</option><option value="inactive">Inactifs</option>
      </SelectField>
    </div>
    {students.isPending ? <Loading title="Chargement des étudiants…" /> :
      students.isError ? <ErrorPanel error={students.error} retry={() => { void students.refetch() }} /> :
      !filtered?.length ? <Empty title="Aucun étudiant correspondant" detail="Modifiez votre recherche ou créez un étudiant." /> :
      <section className="panel table-wrap" aria-label="Référentiel étudiant">
        <table>
          <thead><tr><th scope="col">Étudiant</th><th scope="col">N° d’inscription</th><th scope="col">Courriel</th><th scope="col">Statut</th><th scope="col">Actions</th></tr></thead>
          <tbody>{filtered.map((student) => <tr key={student.id}>
            <td><Link className="person-link" to={'/historique/' + student.id}>
              <Avatar name={fullName(student)} /><strong>{fullName(student)}</strong>
            </Link></td>
            <td className="mono">{student.registration}</td><td>{student.email || '—'}</td>
            <td><Badge tone={student.active ? 'green' : 'neutral'}>{student.active ? 'Actif' : 'Inactif'}</Badge></td>
            <td><div className="action-row">
              <Button variant="ghost" size="icon" aria-label={'Modifier ' + fullName(student)}
                onClick={() => setEditor(student)}><SquarePen size={17} /></Button>
              <Button variant="ghost" size="small" onClick={() => setSelection(student)}>
                {student.active ? 'Désactiver' : 'Réactiver'}
              </Button>
            </div></td>
          </tr>)}</tbody>
        </table>
      </section>}
    {editor && <StudentEditor student={editor === 'new' ? undefined : editor} close={() => setEditor(null)}
      saved={() => saved(editor === 'new' ? 'Étudiant ajouté.' : 'Étudiant mis à jour.')} />}
    {selection && <ConfirmAction title={selection.active ? 'Désactiver l’étudiant' : 'Réactiver l’étudiant'}
      description={fullName(selection) + (selection.active ? ' ne pourra plus être ajouté à une nouvelle inscription. Son historique est conservé.' : ' sera de nouveau disponible pour les inscriptions.')}
      action={selection.active ? 'Désactiver' : 'Réactiver'} danger={selection.active} close={() => setSelection(null)}
      run={async () => { await api.updateStudent(selection.id, { active: !selection.active }); await saved(selection.active ? 'Étudiant désactivé.' : 'Étudiant réactivé.') }} />}
  </>
}
