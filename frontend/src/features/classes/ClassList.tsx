import { useState } from 'react'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { ArrowUpRight, Layers3, Plus, UsersRound } from 'lucide-react'
import { Link } from 'react-router-dom'
import { useAuth } from '@/app/auth'
import { api } from '@/lib/api'
import { refreshData } from '@/lib/queries'
import { searchText } from '@/lib/utils'
import { Button } from '@/ui/button'
import { SearchBox, SelectField } from '@/ui/forms'
import { Badge, PageHeader } from '@/ui/presentation'
import { Empty, ErrorPanel, Loading, Notice } from '@/ui/states'
import { ClassEditor } from './ClassEditor'

export function ClassList() {
  const { user } = useAuth()
  const admin = user?.role === 'ADMIN'
  const cache = useQueryClient()
  const list = useQuery({ queryKey: ['classes'], queryFn: ({ signal }) => api.classes(signal) })
  const [search, setSearch] = useState('')
  const [filter, setFilter] = useState('all')
  const [create, setCreate] = useState(false)
  const [notice, setNotice] = useState('')
  const filtered = list.data?.filter((group) =>
    (filter === 'all' || group.archived === (filter === 'archived')) &&
    searchText([group.name, group.level, group.program].join(' ')).includes(searchText(search)),
  )
  const action = admin && <Button onClick={() => setCreate(true)}><Plus size={17} /> Nouvelle classe</Button>

  return <>
    <PageHeader title={admin ? 'Classes' : 'Mes classes'} subtitle={admin
      ? 'Gérez les groupes pédagogiques et retrouvez leurs inscriptions.'
      : 'Accédez aux groupes qui vous sont affectés et à leurs séances.'} action={action} />
    {notice && <Notice tone="success">{notice}</Notice>}
    <div className="tool-row">
      <SearchBox value={search} onChange={setSearch} placeholder="Rechercher une classe…" />
      <SelectField label="Statut" value={filter} onChange={(event) => setFilter(event.target.value)}>
        <option value="all">Toutes les classes</option><option value="active">Actives</option><option value="archived">Archivées</option>
      </SelectField>
    </div>
    {list.isPending ? <Loading title="Chargement des classes…" /> :
      list.isError ? <ErrorPanel error={list.error} retry={() => { void list.refetch() }} /> :
      !filtered?.length ? <Empty title={search || filter !== 'all' ? 'Aucune classe correspondante' : 'Aucune classe disponible'}
        detail="Modifiez votre recherche ou vérifiez vos affectations." /> :
      <div className="class-grid">
        {filtered.map((group) => <article className="panel class-card" key={group.id}>
          <div className="card-top"><span className="tile-icon tile-violet"><Layers3 size={20} /></span>
            <Badge tone={group.archived ? 'neutral' : 'green'}><span className="badge-dot" />{group.archived ? 'Archivée' : 'Active'}</Badge>
          </div>
          <div><h2><Link to={'/classes/' + group.id}>{group.name}</Link></h2><p>{group.level} · {group.program}</p></div>
          <div className="class-card-footer"><span><UsersRound size={16} /> {group.studentCount} étudiant{group.studentCount === 1 ? '' : 's'}</span>
            <Button asChild variant="ghost" size="small"><Link to={'/classes/' + group.id} aria-label={'Ouvrir ' + group.name}>Ouvrir <ArrowUpRight size={15} /></Link></Button>
          </div>
        </article>)}
      </div>}
    {create && <ClassEditor close={() => setCreate(false)} saved={async (group) => {
      await refreshData(cache)
      setNotice('Classe créée : ' + group.name + '.')
    }} />}
  </>
}
