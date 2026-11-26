import { CalendarCheck2, ChartNoAxesCombined, CircleX, Clock3, type LucideIcon } from 'lucide-react'
import type { Counts, Statistics } from '@/lib/types'
import { percent } from '@/lib/utils'
import { Empty } from '@/ui/states'
import { Bar, BarChart, CartesianGrid, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts'

export function Metric({ Icon, label, value, note, tone }: { Icon: LucideIcon; label: string; value: string | number; note: string; tone: string }) {
  return <article className="panel metric">
    <span className={'tile-icon tile-' + tone}><Icon size={19} aria-hidden="true" /></span>
    <p>{label}</p><strong>{typeof value === 'number' ? value.toLocaleString('fr-FR') : value}</strong><small>{note}</small>
  </article>
}

export function Metrics({ totals }: { totals: Counts }) {
  return <div className="metric-grid" aria-label="Indicateurs de présence">
    <Metric Icon={CalendarCheck2} label="Séances comptabilisées" value={totals.sessions}
      note="Séances clôturées dans ce périmètre" tone="ink" />
    <Metric Icon={ChartNoAxesCombined} label="Taux de présence" value={percent(totals.attendanceRate)}
      note={totals.observations ? totals.present + ' présences sur ' + totals.observations + ' observations' : 'Aucune observation comptabilisée'} tone="green" />
    <Metric Icon={CircleX} label="Absences" value={totals.absent}
      note={totals.absenceRate === null ? 'Aucun taux calculable'
        : percent(totals.absenceRate) + ' · ' + totals.justified + (totals.justified === 1 ? ' justifiée' : ' justifiées')} tone="red" />
    <Metric Icon={Clock3} label="Retards" value={totals.late} note="Statut distinct des présences" tone="amber" />
  </div>
}

const series = [
  { name: 'Présents', key: 'present', color: 'var(--chart-present)' },
  { name: 'Absents', key: 'absent', color: 'var(--chart-absent)' },
  { name: 'En retard', key: 'late', color: 'var(--chart-late)' },
] as const

export function ClassChart({ classes }: { classes: Statistics['classes'] }) {
  const rows = classes.filter((group) => group.observations > 0)
  return <section className="panel chart-panel" aria-labelledby="chart-title">
    <div className="section-bar"><div><h2 id="chart-title">Présences par classe</h2><p>Répartition des statuts dans les séances clôturées.</p></div></div>
    {!rows.length ? <Empty title="Aucune observation comptabilisée" detail="Les indicateurs apparaîtront après la clôture de séances admissibles." /> : <>
      <ul className="chart-legend">
        {series.map((item) => <li key={item.key}><span aria-hidden="true" style={{ backgroundColor: item.color }} />{item.name}</li>)}
      </ul>
      <div className="chart-content" aria-hidden="true">
        <ResponsiveContainer width="100%" height={Math.max(160, rows.length * 48 + 40)} minWidth={0}>
          <BarChart data={rows} layout="vertical" accessibilityLayer={false} margin={{ top: 4, right: 12, left: 0, bottom: 4 }}>
            <CartesianGrid horizontal={false} stroke="var(--border)" strokeDasharray="4 4" />
            <XAxis type="number" allowDecimals={false} tickLine={false} axisLine={false} tick={{ fill: 'var(--muted-foreground)', fontSize: 12 }} />
            <YAxis type="category" dataKey="name" width={102} tickLine={false} axisLine={false} tick={{ fill: 'var(--muted-foreground)', fontSize: 12 }} />
            <Tooltip cursor={{ fill: 'var(--surface)' }} contentStyle={{ border: '1px solid var(--border)', borderRadius: 'var(--radius-control)' }} />
            {series.map((item) => <Bar key={item.key} dataKey={item.key} stackId="total" maxBarSize={54}
              name={item.name} fill={item.color} isAnimationActive={false} />)}
          </BarChart>
        </ResponsiveContainer>
      </div>
      <details className="chart-data">
        <summary>Consulter les données du graphique</summary>
        <div className="table-wrap"><table>
          <thead><tr><th scope="col">Classe</th><th scope="col">Présents</th><th scope="col">Absents</th><th scope="col">Retards</th></tr></thead>
          <tbody>{rows.map((group) => <tr key={group.id}><td>{group.name}</td><td>{group.present}</td><td>{group.absent}</td><td>{group.late}</td></tr>)}</tbody>
        </table></div>
      </details>
    </>}
  </section>
}
