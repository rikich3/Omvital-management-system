import { useState } from 'react'
import { Area, AreaChart, Bar, BarChart, CartesianGrid, Line, LineChart, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts'
import { BarChart3, LineChart as LineIcon, AreaChart as AreaIcon, TrendingDown, TrendingUp, X } from 'lucide-react'
import { api } from '../api/client'
import type { Analytics } from '../api/types'
import { Empty, Field, Loading, PageHead, Stat, Tabs, useLoad } from '../components/ui'
import { useAuth } from '../lib/auth'
import { addDays, dateShort, date, soles, todayISO, weekdayEs } from '../lib/format'

type Kind = 'line' | 'bar' | 'area'
type Metric = 'income' | 'sales' | 'newPatients'
const metricLabel: Record<Metric, string> = { income: 'Ingresos', sales: 'Paquetes vendidos', newPatients: 'Pacientes nuevos' }

/** EDU-0016 / EDU-0017 · Estadísticas efímeras: se calculan al vuelo, no se guardan. */
export default function Statistics() {
  const { sede } = useAuth()
  const [from, setFrom] = useState(addDays(todayISO(), -60))
  const [to, setTo] = useState(todayISO())
  const [charts, setCharts] = useState<{ id: number; kind: Kind; metric: Metric }[]>([{ id: 1, kind: 'area', metric: 'income' }, { id: 2, kind: 'bar', metric: 'sales' }])
  const a = useLoad(() => api.get<Analytics>('/reports/analytics', { from, to }), [from, to, sede])
  const add = (kind: Kind) => setCharts([...charts, { id: Date.now(), kind, metric: 'income' }])

  return (
    <>
      <PageHead eyebrow="Gerencia · EDU-0016" title="Estadísticas de producción"
        text="Picos y valles de la clínica. Estos gráficos se calculan en el momento y no se guardan: ciérralos sin miedo."
        actions={<>
          <Field label="Desde"><input type="date" className="input" value={from} onChange={(e) => setFrom(e.target.value)} /></Field>
          <Field label="Hasta"><input type="date" className="input" value={to} max={todayISO()} onChange={(e) => setTo(e.target.value)} /></Field>
        </>} />
      {a.loading || !a.data ? <Loading rows={6} /> : (
        <div className="stack">
          <div className="grid g4">
            <Stat label="Ingresos del periodo" value={soles(a.data.totalIncome)} />
            <Stat label="Promedio diario" tone="var(--sol-soft)" value={soles(a.data.avgDailyIncome)} />
            <Stat label="Paquetes vendidos" tone="var(--terracota-soft)" value={a.data.totalSales} />
            <Stat label="Pacientes nuevos" tone="var(--azul-soft)" value={a.data.totalNewPatients} />
          </div>
          <div className="grid g2">
            <PeakList title="Días pico" icon={<TrendingUp size={17} />} items={a.data.peaks} tone="var(--verde)" />
            <PeakList title="Días más flojos" icon={<TrendingDown size={17} />} items={a.data.lows} tone="var(--terracota)" />
          </div>
          <div className="card">
            <div className="card-head"><h2>Promedio por día de la semana</h2><span className="hand">¿qué día conviene reforzar el equipo?</span></div>
            <div style={{ height: 220 }}>
              <ResponsiveContainer>
                <BarChart data={a.data.byWeekday.map((w) => ({ ...w, label: weekdayEs[w.day] }))}>
                  <CartesianGrid stroke="#ece4d7" vertical={false} />
                  <XAxis dataKey="label" tick={{ fontSize: 12, fill: '#7b8684' }} axisLine={false} tickLine={false} />
                  <YAxis tick={{ fontSize: 12, fill: '#7b8684' }} axisLine={false} tickLine={false} width={60} />
                  <Tooltip formatter={(v: number) => soles(v)} contentStyle={{ borderRadius: 12 }} />
                  <Bar dataKey="avgIncome" name="Ingreso promedio" fill="#c8643b" radius={[8, 8, 0, 0]} />
                </BarChart>
              </ResponsiveContainer>
            </div>
          </div>
          <div className="spread">
            <h2>Tus gráficos</h2>
            <div className="row">
              <span className="small muted">Añadir:</span>
              <button className="btn btn-sm btn-ghost" onClick={() => add('line')}><LineIcon /> Líneas</button>
              <button className="btn btn-sm btn-ghost" onClick={() => add('bar')}><BarChart3 /> Barras</button>
              <button className="btn btn-sm btn-ghost" onClick={() => add('area')}><AreaIcon /> Área</button>
            </div>
          </div>
          {charts.length === 0 && <Empty title="Sin gráficos" text="Añade uno con los botones de arriba." />}
          <div className="grid g2">
            {charts.map((c) => (
              <div key={c.id} className="card">
                <div className="card-head">
                  <Tabs value={c.metric} onChange={(m) => setCharts(charts.map((x) => (x.id === c.id ? { ...x, metric: m } : x)))}
                    items={(Object.keys(metricLabel) as Metric[]).map((m) => ({ value: m, label: metricLabel[m] }))} />
                  <button className="icon-btn danger" title="Eliminar gráfico" onClick={() => setCharts(charts.filter((x) => x.id !== c.id))}><X /></button>
                </div>
                <div style={{ height: 230 }}><Chart kind={c.kind} metric={c.metric} data={a.data!.series} /></div>
              </div>
            ))}
          </div>
        </div>
      )}
    </>
  )
}

function Chart({ kind, metric, data }: { kind: Kind; metric: Metric; data: Analytics['series'] }) {
  const common = { data, margin: { left: 0, right: 8, top: 8 } }
  const axes = <>
    <CartesianGrid stroke="#ece4d7" vertical={false} />
    <XAxis dataKey="date" tickFormatter={dateShort} tick={{ fontSize: 11, fill: '#7b8684' }} axisLine={false} tickLine={false} minTickGap={24} />
    <YAxis tick={{ fontSize: 11, fill: '#7b8684' }} axisLine={false} tickLine={false} width={50} />
    <Tooltip formatter={(v: number) => (metric === 'income' ? soles(v) : v)} labelFormatter={(l) => date(l as string)} contentStyle={{ borderRadius: 12 }} />
  </>
  return (
    <ResponsiveContainer>
      {kind === 'line' ? <LineChart {...common}>{axes}<Line type="monotone" dataKey={metric} name={metricLabel[metric]} stroke="#1f5e59" strokeWidth={2} dot={false} /></LineChart>
        : kind === 'bar' ? <BarChart {...common}>{axes}<Bar dataKey={metric} name={metricLabel[metric]} fill="#2b7a73" radius={[4, 4, 0, 0]} /></BarChart>
          : <AreaChart {...common}>{axes}<Area type="monotone" dataKey={metric} name={metricLabel[metric]} stroke="#c8643b" fill="#f8e7de" strokeWidth={2} /></AreaChart>}
    </ResponsiveContainer>
  )
}

function PeakList({ title, icon, items, tone }: { title: string; icon: JSX.Element; items: Analytics['peaks']; tone: string }) {
  return (
    <div className="card">
      <div className="card-head"><h2 style={{ color: tone }}>{icon} {title}</h2></div>
      <ul className="feed">
        {items.map((p) => (
          <li key={p.date}>
            <div style={{ flex: 1 }}><b style={{ textTransform: 'capitalize' }}>{new Date(p.date + 'T12:00').toLocaleDateString('es-PE', { weekday: 'long', day: 'numeric', month: 'short' })}</b>
              <div className="cell-sub">{p.sales} paquetes · {p.newPatients} pacientes nuevos</div></div>
            <b className="num">{soles(p.income)}</b>
          </li>
        ))}
      </ul>
    </div>
  )
}
