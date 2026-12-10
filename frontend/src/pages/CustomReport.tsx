import { Fragment, useState } from 'react'
import { Pie, PieChart, Cell, ResponsiveContainer, Tooltip } from 'recharts'
import { Play, RotateCcw, Printer, Search } from 'lucide-react'
import { api } from '../api/client'
import { Empty, Field, PageHead, Stat, useToast } from '../components/ui'
import { addDays, categoryLabel, date, methodLabel, soles, todayISO } from '../lib/format'

interface Custom {
  from: string; to: string; totalIncome: number; totalOutflow: number; net: number; salesCount: number; patients: number
  byMethod: { method: string; inflow: number; outflow: number }[]
  byBranch: { sedeId: number; sedeName: string; inflow: number; outflow: number; sales: number }[]
  byCategory: { type: string; category: string; amount: number }[]
  generatedOn: string; temporary: boolean
}
const COLORS = ['#1f5e59', '#c8643b', '#e9b45a', '#3f6e9e', '#7a4e8a']

/** EDU-0018 / EDU-0019 · Reporte temporal: se arma en memoria y desaparece al terminar la consulta. */
export default function CustomReport() {
  const toast = useToast()
  const [from, setFrom] = useState(addDays(todayISO(), -30))
  const [to, setTo] = useState(todayISO())
  const [r, setR] = useState<Custom | null>(null)
  const [busy, setBusy] = useState(false)
  const run = async () => { setBusy(true); try { setR(await api.get<Custom>('/reports/custom', { from, to })) } catch (e) { toast.err(e) } finally { setBusy(false) } }

  return (
    <>
      <PageHead eyebrow="Gerencia · EDU-0018" title="Consulta personalizada"
        text="Arma un reporte del rango que quieras. Es temporal: no se guarda en el sistema y desaparece al terminar la consulta." />
      <div className="card row wrap" style={{ marginBottom: 18 }}>
        <Field label="Desde"><input type="date" className="input" value={from} onChange={(e) => setFrom(e.target.value)} disabled={!!r} /></Field>
        <Field label="Hasta"><input type="date" className="input" value={to} onChange={(e) => setTo(e.target.value)} disabled={!!r} /></Field>
        {!r ? <button className="btn btn-primary" onClick={run} disabled={busy}><Play /> Generar reporte</button> : <>
          <button className="btn btn-ghost" onClick={() => window.print()}><Printer /> Imprimir</button>
          <button className="btn btn-ghost" onClick={() => setR(null)}><RotateCcw /> Nueva consulta</button>
          <button className="btn btn-accent" onClick={() => { setR(null); toast.ok('Consulta finalizada. El reporte temporal fue descartado.') }}>Finalizar consulta</button>
        </>}
      </div>
      {!r ? <Empty icon={<Search size={42} strokeWidth={1.3} />} title="Elige un rango y genera" text="Ideal para responder preguntas puntuales: «¿cuánto entró por Yape en Hunter la quincena pasada?»" /> : (
        <div className="stack">
          <div className="note teal">Reporte temporal del {date(r.from)} al {date(r.to)} · generado {date(r.generatedOn)}. No queda almacenado.</div>
          <div className="grid g4">
            <Stat label="Ingresos" value={soles(r.totalIncome)} />
            <Stat label="Egresos" tone="var(--terracota-soft)" value={soles(r.totalOutflow)} />
            <Stat label="Neto" tone="var(--sol-soft)" value={soles(r.net)} />
            <Stat label="Paquetes · pacientes nuevos" tone="var(--azul-soft)" value={`${r.salesCount} · ${r.patients}`} />
          </div>
          <div className="grid g3">
            <div className="card">
              <div className="card-head"><h2>Por medio de pago</h2></div>
              <div style={{ height: 200 }}>
                <ResponsiveContainer>
                  <PieChart>
                    <Pie data={r.byMethod.map((m) => ({ name: methodLabel[m.method], value: Number(m.inflow) }))} dataKey="value" innerRadius={50} outerRadius={80} paddingAngle={3}>
                      {r.byMethod.map((_, i) => <Cell key={i} fill={COLORS[i % COLORS.length]} />)}
                    </Pie>
                    <Tooltip formatter={(v: number) => soles(v)} />
                  </PieChart>
                </ResponsiveContainer>
              </div>
              <dl className="kv small">{r.byMethod.map((m) => <Fragment key={m.method}><dt>{methodLabel[m.method]}</dt><dd>{soles(m.inflow)}</dd></Fragment>)}</dl>
            </div>
            <div className="card">
              <div className="card-head"><h2>Por sede</h2></div>
              <div className="table-wrap"><table><thead><tr><th>Sede</th><th className="right">Ingresos</th><th className="right">Egresos</th></tr></thead>
                <tbody>{r.byBranch.map((b) => <tr key={b.sedeId}><td><b>{b.sedeName}</b><div className="cell-sub">{b.sales} paquetes</div></td><td className="right num">{soles(b.inflow)}</td><td className="right num">{soles(b.outflow)}</td></tr>)}</tbody></table></div>
            </div>
            <div className="card">
              <div className="card-head"><h2>Por categoría</h2></div>
              <div className="table-wrap"><table><tbody>{r.byCategory.map((c, i) => <tr key={i}><td>{categoryLabel[c.category] ?? c.category}<div className="cell-sub">{c.type === 'INFLOW' ? 'Ingreso' : 'Egreso'}</div></td><td className="right num" style={{ color: c.type === 'INFLOW' ? 'var(--verde)' : 'var(--terracota)' }}>{soles(c.amount)}</td></tr>)}</tbody></table></div>
            </div>
          </div>
        </div>
      )}
    </>
  )
}
