import { useState } from 'react'
import { Eye, FileDown, FileSpreadsheet, Lock, Sparkles } from 'lucide-react'
import { api, ApiMessage } from '../api/client'
import type { MonthlyStats } from '../api/types'
import { Empty, Field, Loading, Modal, PageHead, useLoad, useToast } from '../components/ui'
import { monthISO, monthName, num, soles, date } from '../lib/format'

interface Preview { patients: number; packages: number; income: number; igv: number; discounts: number; commissionsPaid: number; fixedExpenses: number; peakDay: number | null }

/** EDU-0014 / EDU-0015 · Reportes mensuales inmutables, exportables a PDF y Excel. */
export default function MonthlyReports() {
  const toast = useToast()
  const list = useLoad(() => api.get<MonthlyStats[]>('/reports/monthly'), [])
  const [month, setMonth] = useState(monthISO(-1))
  const [preview, setPreview] = useState<Preview | null>(null)
  const [open, setOpen] = useState<MonthlyStats | null>(null)
  const [y, m] = month.split('-').map(Number)

  const doPreview = async () => { try { setPreview(await api.get<Preview>('/reports/monthly/preview', { year: y, month: m })) } catch (e) { toast.err(e) } }
  const generate = async () => {
    try { const r = await api.post<ApiMessage>('/reports/monthly', { year: y, month: m }); toast.ok(r.message, r.code); setPreview(null); list.reload() } catch (e) { toast.err(e) }
  }
  const exp = async (r: MonthlyStats, f: 'pdf' | 'xlsx') => {
    try { await api.download(`/reports/monthly/${r.id}/export`, `reporte-omvital-${r.year}-${String(r.month).padStart(2, '0')}.${f}`, { format: f }); toast.ok('Reporte descargado') } catch (e) { toast.err(e) }
  }

  return (
    <>
      <PageHead eyebrow="Gerencia · EDU-0014" title="Reportes mensuales"
        text="Al cerrar un mes se genera una foto fija de los números: queda sellada y no se puede modificar, ni siquiera desde la base de datos." />
      <div className="card row wrap" style={{ marginBottom: 18 }}>
        <Field label="Mes a cerrar"><input type="month" className="input" value={month} max={monthISO(-1)} onChange={(e) => { setMonth(e.target.value); setPreview(null) }} /></Field>
        <button className="btn btn-ghost" onClick={doPreview}><Eye /> Vista previa</button>
        <button className="btn btn-primary" onClick={generate}><Lock /> Generar y sellar</button>
        <span className="hand" style={{ marginLeft: 'auto' }}>solo meses ya cerrados</span>
      </div>
      {preview && (
        <div className="card" style={{ marginBottom: 18, borderStyle: 'dashed' }}>
          <div className="card-head"><h2><Sparkles size={18} /> Vista previa · {monthName(month)}</h2><span className="badge b-amber">Borrador</span></div>
          <Figures p={preview} />
        </div>
      )}
      <div className="card">
        <div className="card-head"><h2>Meses sellados</h2></div>
        {list.loading ? <Loading /> : !list.data?.length ? <Empty title="Aún no se generó ningún reporte" text="Elige un mes cerrado y presiona «Generar y sellar»." /> : (
          <div className="table-wrap">
            <table>
              <thead><tr><th>Mes</th><th className="right">Pacientes</th><th className="right">Paquetes</th><th className="right">Ingresos</th><th className="right">Utilidad neta</th><th>Generado</th><th /></tr></thead>
              <tbody>
                {list.data.map((r) => (
                  <tr key={r.id}>
                    <td className="cell-title"><Lock size={12} className="muted" /> {monthName(`${r.year}-${String(r.month).padStart(2, '0')}`)}</td>
                    <td className="right num">{num(r.totalPatients)}</td>
                    <td className="right num">{num(r.totalPackagesSold)}</td>
                    <td className="right num">{soles(r.totalIncome)}</td>
                    <td className="right num" style={{ fontWeight: 700, color: r.netIncome >= 0 ? 'var(--verde)' : 'var(--rojo)' }}>{soles(r.netIncome)}</td>
                    <td className="small muted">{date(r.generatedAt)} · {r.generatedBy}</td>
                    <td className="right" style={{ whiteSpace: 'nowrap' }}>
                      <button className="icon-btn" title="Ver" onClick={() => setOpen(r)}><Eye /></button>
                      <button className="icon-btn" title="PDF" onClick={() => exp(r, 'pdf')}><FileDown /></button>
                      <button className="icon-btn" title="Excel" onClick={() => exp(r, 'xlsx')}><FileSpreadsheet /></button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
      {open && (
        <Modal wide title={monthName(`${open.year}-${String(open.month).padStart(2, '0')}`)} subtitle={`Sellado el ${date(open.generatedAt)} por ${open.generatedBy}`} onClose={() => setOpen(null)}
          footer={<><button className="btn btn-ghost" onClick={() => exp(open, 'xlsx')}><FileSpreadsheet /> Excel</button><button className="btn btn-primary" onClick={() => exp(open, 'pdf')}><FileDown /> PDF</button></>}>
          <Figures p={{ patients: open.totalPatients, packages: open.totalPackagesSold, income: open.totalIncome, igv: open.totalIgv, discounts: open.totalDiscounts, commissionsPaid: open.totalCommissionsPaid, fixedExpenses: open.totalFixedExpenses, peakDay: open.peakDay }} />
        </Modal>
      )}
    </>
  )
}

function Figures({ p }: { p: Preview }) {
  const net = Number(p.income) - Number(p.commissionsPaid) - Number(p.fixedExpenses)
  return (
    <div className="grid g2">
      <dl className="kv">
        <dt>Pacientes nuevos</dt><dd>{num(p.patients)}</dd>
        <dt>Paquetes vendidos</dt><dd>{num(p.packages)}</dd>
        <dt>Día pico</dt><dd>{p.peakDay ? `día ${p.peakDay}` : '—'}</dd>
        <dt>IGV recaudado</dt><dd>{soles(p.igv)}</dd>
        <dt>Descuentos otorgados</dt><dd>{soles(p.discounts)}</dd>
      </dl>
      <div>
        <dl className="kv">
          <dt>Ingresos cobrados</dt><dd>{soles(p.income)}</dd>
          <dt>Comisiones pagadas</dt><dd>− {soles(p.commissionsPaid)}</dd>
          <dt>Gastos fijos</dt><dd>− {soles(p.fixedExpenses)}</dd>
        </dl>
        <div className="total-line"><span>Utilidad neta</span><strong className="num" style={{ color: net >= 0 ? 'var(--verde)' : 'var(--rojo)' }}>{soles(net)}</strong></div>
      </div>
    </div>
  )
}
