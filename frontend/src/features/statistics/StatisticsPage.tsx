import { useQuery } from '@tanstack/react-query'
import { Link, useOutletContext, useSearchParams } from 'react-router-dom'
import type { WorkspaceContext } from '@/app/Layout'
import { api } from '@/lib/api'
import { demoMode } from '@/lib/config'
import { fullName, percent, searchText } from '@/lib/utils'
import { Button } from '@/ui/button'
import { SearchBox, SelectField } from '@/ui/forms'
import { Avatar, Badge, PageHeader } from '@/ui/presentation'
import { Empty, ErrorPanel, Loading, Notice } from '@/ui/states'
import { ClassChart, Metrics } from './StatPanels'

export function StatisticsPage() {
  const [params, setParams] = useSearchParams()
  const group = params.get('classe') ?? ''
  const { statsSearch: search, setStatsSearch } = useOutletContext<WorkspaceContext>()
  const onlyRisk = params.get('risque') === '1'
  const currentPath = '/statistiques' + (params.size ? '?' + params.toString() : '')
  function updateFilter(name: string, value: string) {
    const next = new URLSearchParams(params)
    if (value) next.set(name, value)
    else next.delete(name)
    setParams(next, { replace: true })
  }
  const all = useQuery({ queryKey: ['statistics'], queryFn: ({ signal }) => api.stats(undefined, signal) })
  const selected = useQuery({ queryKey: ['statistics', group], queryFn: ({ signal }) => api.stats(group, signal), enabled: Boolean(group) })
  const result = group ? selected : all
  const data = result.data
  const filtered = data?.students.filter((row) => (!onlyRisk || row.atRisk) &&
    searchText(fullName(row.student) + ' ' + row.student.registration).includes(searchText(search)))
  return <>
    <PageHeader title="Statistiques" subtitle="Consultez les indicateurs de classe et les historiques individuels autorisés." />
    <div className="tool-row"><SelectField label="Classe" value={group} onChange={(event) => updateFilter('classe', event.target.value)}>
      <option value="">Toutes les classes</option>
      {all.data?.availableClasses.map((row) => <option key={row.id} value={row.id}>{row.name}</option>)}
    </SelectField></div>
    {result.isPending ? <Loading title="Chargement des statistiques…" /> :
      result.isError ? <ErrorPanel error={result.error} retry={() => { void result.refetch() }} /> : data && <>
        {data.alertThreshold !== null && <Notice>
          {demoMode
            ? `Le seuil d’alerte de ${percent(data.alertThreshold)} est provisoire. Les absences justifiées sont détaillées et incluses dans le total des absences simulées.`
            : `Seuil d’alerte d’absentéisme : ${percent(data.alertThreshold)}.`}
        </Notice>}
        <Metrics totals={data.totals} />
        <ClassChart classes={data.classes} />
        <section className="panel">
          <div className="section-bar">
            <div><h2>Suivi individuel</h2><p>{data.students.filter((row) => row.atRisk).length} étudiant(s) à risque dans ce périmètre.</p></div>
            <div className="action-row">
              <SearchBox value={search} onChange={setStatsSearch} placeholder="Rechercher un étudiant…" />
              <Button variant={onlyRisk ? 'default' : 'secondary'} aria-pressed={onlyRisk}
                onClick={() => updateFilter('risque', onlyRisk ? '' : '1')}>À risque uniquement</Button>
            </div>
          </div>
          {!filtered?.length ? <Empty title={onlyRisk ? 'Aucun étudiant à risque correspondant' : 'Aucun résultat'}
            detail="Modifiez les filtres ou vérifiez que des séances sont comptabilisées." /> :
            <div className="table-wrap"><table>
              <thead><tr><th scope="col">Étudiant</th><th scope="col">Classe</th><th scope="col">Présence</th><th scope="col">Absence</th><th scope="col">Justifiées</th><th scope="col">Suivi</th></tr></thead>
              <tbody>{filtered.map((row) => <tr key={row.student.id}>
                <td><Link className="person-link" state={{ fromStatistics: currentPath }}
                  to={'/historique/' + row.student.id + (group ? '?classe=' + encodeURIComponent(group) : '')}>
                  <Avatar name={fullName(row.student)} /><span><strong>{fullName(row.student)}</strong><small>{row.student.registration}</small></span>
                </Link></td>
                <td>{row.className}</td><td>{percent(row.attendanceRate)}</td><td>{percent(row.absenceRate)}</td><td>{row.justified}</td>
                <td><Badge tone={row.atRisk ? 'red' : 'green'}>{row.atRisk ? 'À risque' : 'Sous le seuil'}</Badge></td>
              </tr>)}</tbody>
            </table></div>}
        </section>
      </>}
  </>
}
