import { useState } from 'react'
import { Ban, Lock, Pencil, Plus, Send } from 'lucide-react'
import { api, ApiMessage } from '../api/client'
import type { FixedExpense } from '../api/types'
import { Confirm, Empty, Field, Loading, Modal, PageHead, Stat, Status, useLoad, useToast } from '../components/ui'
import { useAuth } from '../lib/auth'
import { categoryLabel, date, methodLabel, monthISO, monthName, soles } from '../lib/format'

interface Page { rows: FixedExpense[]; total: number; paid: number; pending: number }
const CATS = ['ALQUILER', 'SUELDOS', 'HONORARIOS', 'SERVICIOS', 'OTROS']

/** EDU-0021 (exclusivo Gerencia) · IGU-PAG-0010 a IGU-PAG-0014. */
export default function FixedExpenses() {
  const toast = useToast()
  const { sede, branchName } = useAuth()
  const [month, setMonth] = useState(monthISO())
  const [create, setCreate] = useState(false)
  const [edit, setEdit] = useState<FixedExpense | null>(null)
  const [annul, setAnnul] = useState<FixedExpense | null>(null)
  const [pay, setPay] = useState<FixedExpense | null>(null)
  const page = useLoad(() => api.get<Page>('/payments/fixed-expenses', { month }), [month, sede])

  return (
    <>
      <PageHead eyebrow="Confidencial · solo gerencia" title={<>Gastos fijos <Lock size={20} style={{ verticalAlign: 'middle', color: 'var(--ink-3)' }} /></>}
        text="Alquileres, planilla, honorarios y servicios. Solo impactan la caja cuando los desembolsas."
        actions={<>
          <input type="month" className="input" style={{ width: 170 }} value={month} onChange={(e) => setMonth(e.target.value)} data-igu="IGU-PAG-0011-SEL-0001" />
          <button className="btn btn-primary" onClick={() => setCreate(true)} data-igu="IGU-PAG-0010"><Plus /> Nuevo egreso fijo</button>
        </>} />

      {page.data && (
        <div className="grid g3" style={{ marginBottom: 18 }}>
          <Stat label={`Total ${monthName(month)}`} value={soles(page.data.total)} foot="Sumatoria de egresos vigentes" />
          <Stat label="Ya desembolsado" tone="var(--verde-soft)" value={soles(page.data.paid)} />
          <Stat label="Por pagar" tone="var(--sol-soft)" value={soles(page.data.pending)} />
        </div>
      )}

      <div className="card">
        {page.loading ? <Loading /> : !page.data?.rows.length ? <Empty title="No se encontraron egresos registrados en el periodo seleccionado" /> : (
          <div className="table-wrap" data-igu="IGU-PAG-0011-TBL-0001">
            <table>
              <thead><tr><th>Categoría</th><th>Concepto</th><th>Sede</th><th className="right">Monto</th><th>Pago</th><th /></tr></thead>
              <tbody>
                {page.data.rows.map((f) => (
                  <tr key={f.id} className={f.status === 'ANNULLED' ? 'annulled' : ''}>
                    <td className="cell-title">{categoryLabel[f.category]}</td>
                    <td>{f.description || '—'}</td>
                    <td>{branchName(f.sedeId)}</td>
                    <td className="right num" style={{ fontWeight: 700 }}>{soles(f.amount)}</td>
                    <td>{f.status === 'ANNULLED' ? <Status value="ANNULLED" /> : f.paid ? <span className="badge b-green">Pagado {date(f.paidAt)}</span> : <span className="badge b-amber">Pendiente</span>}</td>
                    <td className="right">
                      {f.status === 'ACTIVE' && <>
                        {!f.paid && <button className="btn btn-sm btn-ghost" onClick={() => setPay(f)}><Send /> Desembolsar</button>}
                        <button className="icon-btn" title="Editar" onClick={() => setEdit(f)} data-igu="IGU-PAG-0011-BTN-0002"><Pencil /></button>
                        <button className="icon-btn danger" title="Anular" onClick={() => setAnnul(f)} data-igu="IGU-PAG-0011-BTN-0003"><Ban /></button>
                      </>}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>

      {create && <CreateForm month={month} onClose={() => setCreate(false)} onSaved={page.reload} />}
      {edit && <EditForm row={edit} onClose={() => setEdit(null)} onSaved={page.reload} />}
      {pay && <PayForm row={pay} onClose={() => setPay(null)} onSaved={page.reload} />}
      {annul && (
        <Confirm code="IGU-PAG-0014" danger title="¿Anular este egreso fijo?" confirmText="Confirmar anulación"
          message={<>{categoryLabel[annul.category]} · {soles(annul.amount)}. {annul.paid && 'Su desembolso en caja también quedará anulado. '}Es un borrado lógico para proteger el historial financiero.</>}
          onClose={() => setAnnul(null)}
          onConfirm={async () => {
            try { const r = await api.patch<ApiMessage>(`/payments/fixed-expenses/${annul.id}/annul`); toast.ok(r.message, r.code); page.reload() }
            catch (e) { toast.err(e); throw e }
          }} />
      )}
    </>
  )
}

function CreateForm({ month, onClose, onSaved }: { month: string; onClose: () => void; onSaved: () => void }) {
  const toast = useToast()
  const { branches, sede } = useAuth()
  const [f, setF] = useState({ category: 'ALQUILER', description: '', amount: '', period: month, sedeId: String(sede ?? branches[0]?.id ?? '') })
  const save = async () => {
    try {
      const r = await api.post<ApiMessage>('/payments/fixed-expenses', { category: f.category, description: f.description, amount: Number(f.amount), period: f.period }, { sedeId: f.sedeId })
      toast.ok(r.message, r.code); onSaved(); onClose()
    } catch (e) { toast.err(e) }
  }
  return (
    <Modal code="IGU-PAG-0010" title="Registrar egreso fijo" onClose={onClose}
      footer={<><button className="btn btn-ghost" onClick={onClose}>Cancelar</button><button className="btn btn-primary" onClick={save} disabled={!f.amount} data-igu="IGU-PAG-0010-BTN-0001">Guardar egreso</button></>}>
      <div className="grid g2">
        <Field label="Categoría"><select className="input" value={f.category} onChange={(e) => setF({ ...f, category: e.target.value })} data-igu="IGU-PAG-0010-SEL-0001">{CATS.map((c) => <option key={c} value={c}>{categoryLabel[c]}</option>)}</select></Field>
        <Field label="Sede"><select className="input" value={f.sedeId} onChange={(e) => setF({ ...f, sedeId: e.target.value })}>{branches.filter((b) => b.active).map((b) => <option key={b.id} value={b.id}>{b.name}</option>)}</select></Field>
        <Field label="Concepto" className="span2"><input className="input" value={f.description} onChange={(e) => setF({ ...f, description: e.target.value })} placeholder="p. ej. alquiler local Hunter" data-igu="IGU-PAG-0010-TXT-0001" /></Field>
        <Field label="Monto (S/)"><input className="input num" value={f.amount} onChange={(e) => setF({ ...f, amount: e.target.value })} data-igu="IGU-PAG-0010-TXT-0002" /></Field>
        <Field label="Mes"><input type="month" className="input" value={f.period} onChange={(e) => setF({ ...f, period: e.target.value })} /></Field>
      </div>
    </Modal>
  )
}

function EditForm({ row, onClose, onSaved }: { row: FixedExpense; onClose: () => void; onSaved: () => void }) {
  const toast = useToast()
  const [description, setDescription] = useState(row.description ?? '')
  const [amount, setAmount] = useState(String(row.amount))
  const [confirm, setConfirm] = useState(false)
  return (
    <>
      <Modal code="IGU-PAG-0012" title="Editar egreso fijo" subtitle={categoryLabel[row.category]} onClose={onClose}
        footer={<><button className="btn btn-ghost" onClick={onClose}>Cancelar</button><button className="btn btn-primary" onClick={() => setConfirm(true)}>Actualizar egreso</button></>}>
        <div className="grid g2">
          <Field label="Concepto"><input className="input" value={description} onChange={(e) => setDescription(e.target.value)} data-igu="IGU-PAG-0012-TXT-0001" /></Field>
          <Field label="Monto (S/)"><input className="input num" value={amount} onChange={(e) => setAmount(e.target.value)} data-igu="IGU-PAG-0012-TXT-0002" /></Field>
        </div>
        {row.paid && <div className="note" style={{ marginTop: 12 }}>Ya fue desembolsado: si cambias el monto se reemplazará el movimiento de caja.</div>}
      </Modal>
      {confirm && <Confirm code="IGU-PAG-0013" title="¿Guardar los cambios?" message="Evitemos dedazos: revisa el monto antes de confirmar." onClose={() => setConfirm(false)}
        onConfirm={async () => {
          try { const r = await api.put<ApiMessage>(`/payments/fixed-expenses/${row.id}`, { description, amount: Number(amount) }); toast.ok(r.message, r.code); onSaved(); onClose() }
          catch (e) { toast.err(e); throw e }
        }} />}
    </>
  )
}

function PayForm({ row, onClose, onSaved }: { row: FixedExpense; onClose: () => void; onSaved: () => void }) {
  const toast = useToast()
  const [method, setMethod] = useState('TRANSFER')
  return (
    <Modal title="Desembolsar gasto" subtitle={`${categoryLabel[row.category]} · ${soles(row.amount)}`} onClose={onClose}
      footer={<><button className="btn btn-ghost" onClick={onClose}>Cancelar</button><button className="btn btn-accent" onClick={async () => {
        try { const r = await api.post<ApiMessage>(`/payments/fixed-expenses/${row.id}/disburse`, { paymentMethod: method }); toast.ok(r.message, r.code); onSaved(); onClose() } catch (e) { toast.err(e) }
      }}><Send /> Registrar salida</button></>}>
      <Field label="Medio de pago"><select className="input" value={method} onChange={(e) => setMethod(e.target.value)}>{Object.entries(methodLabel).map(([k, v]) => <option key={k} value={k}>{v}</option>)}</select></Field>
      <p className="small muted">Se registrará como salida de caja con fecha de hoy.</p>
    </Modal>
  )
}
