import { useState } from 'react'
import { Ban, Download, HandCoins, Pencil, Plus, UserRound } from 'lucide-react'
import { api, ApiMessage } from '../api/client'
import type { CommissionRow, Referrer } from '../api/types'
import { Confirm, Empty, Field, Loading, Modal, PageHead, Stat, Status, Tabs, useLoad, useToast } from '../components/ui'
import { useAuth } from '../lib/auth'
import { date, methodLabel, monthISO, monthName, soles } from '../lib/format'

interface Page { rows: CommissionRow[]; totalPending: number; totalPaid: number }

/** EDU-0005 · IGU-PAG-0005 (registrar), 0006 (historial), 0007/0008 (editar + confirmar), 0009 (anular). */
export default function Commissions() {
  const [tab, setTab] = useState<'list' | 'refs'>('list')
  return (
    <>
      <PageHead eyebrow="Comisiones · EDU-0005" title="Comisiones de derivadores"
        text="Promotores (S/ 25 por paciente) y médicos traumatólogos aliados. Pagar una comisión registra la salida en caja automáticamente." />
      <div style={{ marginBottom: 16 }}>
        <Tabs value={tab} onChange={setTab} items={[{ value: 'list', label: 'Historial', icon: <HandCoins /> }, { value: 'refs', label: 'Derivadores', icon: <UserRound /> }]} />
      </div>
      {tab === 'list' ? <CommissionList /> : <Referrers />}
    </>
  )
}

function CommissionList() {
  const toast = useToast()
  const { sede } = useAuth()
  const [month, setMonth] = useState(monthISO())
  const [refId, setRefId] = useState('')
  const [create, setCreate] = useState(false)
  const [edit, setEdit] = useState<CommissionRow | null>(null)
  const [annul, setAnnul] = useState<CommissionRow | null>(null)
  const refs = useLoad(() => api.get<Referrer[]>('/payments/referrers'), [])
  const page = useLoad(() => api.get<Page>('/payments/commissions', { month, referrerId: refId || undefined }), [month, refId, sede])

  const exportXlsx = async () => {
    try { await api.download('/payments/commissions/export', `comisiones-${month}.xlsx`, { month, referrerId: refId || undefined }); toast.ok('Reporte exportado correctamente', 'IGU-PAG-0006-MSG-0002') }
    catch (e) { toast.err(e) }
  }

  return (
    <div className="stack">
      <div className="card row wrap">
        <Field label="Mes"><input type="month" className="input" value={month} onChange={(e) => setMonth(e.target.value)} data-igu="IGU-PAG-0006-SEL-0001" /></Field>
        <Field label="Derivador / médico tratante">
          <select className="input" style={{ minWidth: 240 }} value={refId} onChange={(e) => setRefId(e.target.value)} data-igu="IGU-PAG-0006-SEL-0002">
            <option value="">Todos</option>
            {refs.data?.map((r) => <option key={r.id} value={r.id}>{r.name}</option>)}
          </select>
        </Field>
        <div style={{ flex: 1 }} />
        <button className="btn btn-ghost" onClick={exportXlsx} data-igu="IGU-PAG-0006-BTN-0002"><Download /> Exportar Excel</button>
        <button className="btn btn-primary" onClick={() => setCreate(true)}><Plus /> Registrar comisión</button>
      </div>

      {page.data && (
        <div className="grid g3">
          <Stat label={`Pendiente de pago · ${monthName(month)}`} tone="var(--sol-soft)" value={soles(page.data.totalPending)} />
          <Stat label="Pagado" tone="var(--verde-soft)" value={soles(page.data.totalPaid)} />
          <Stat label="Registros" value={page.data.rows.length} foot={`${page.data.rows.filter((r) => r.status === 'ANNULLED').length} anulados`} />
        </div>
      )}

      <div className="card">
        {page.loading ? <Loading /> : !page.data?.rows.length ? <Empty title="No se encontraron comisiones en el periodo seleccionado" /> : (
          <div className="table-wrap" data-igu="IGU-PAG-0006-TBL-0001">
            <table>
              <thead><tr><th>Fecha</th><th>Derivador</th><th>Paciente</th><th className="right">Monto</th><th>Estado</th><th /></tr></thead>
              <tbody>
                {page.data.rows.map((c) => (
                  <tr key={c.id} className={c.status === 'ANNULLED' ? 'annulled' : ''}>
                    <td>{date(c.date)}</td>
                    <td><div className="cell-title">{c.referrerName}</div><div className="cell-sub">{c.referrerType === 'MEDICO' ? 'Médico' : 'Promotor'} · {c.paymentInfo}</div></td>
                    <td>{c.patientName ?? <span className="muted">—</span>}</td>
                    <td className="right num" style={{ fontWeight: 700 }}>{soles(c.amount)}</td>
                    <td><Status value={c.status} /></td>
                    <td className="right">
                      {c.status !== 'ANNULLED' && <>
                        <button className="icon-btn" title="Editar" onClick={() => setEdit(c)} data-igu="IGU-PAG-0006-BTN-0003"><Pencil /></button>
                        <button className="icon-btn danger" title="Anular" onClick={() => setAnnul(c)} data-igu="IGU-PAG-0006-BTN-0004"><Ban /></button>
                      </>}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>

      {create && <CreateCommission refs={(refs.data ?? []).filter((r) => r.active)} onClose={() => setCreate(false)} onSaved={page.reload} />}
      {edit && <EditCommission row={edit} onClose={() => setEdit(null)} onSaved={page.reload} />}
      {annul && (
        <Confirm code="IGU-PAG-0009" danger title="¿Anular esta comisión?" confirmText="Confirmar"
          message={<>Comisión de <b>{annul.referrerName}</b> por {soles(annul.amount)}. {annul.status === 'PAID' && 'Como ya se pagó, también se anulará su salida de caja.'} Es un borrado lógico: el historial se conserva.</>}
          onClose={() => setAnnul(null)}
          onConfirm={async () => {
            try { const r = await api.patch<ApiMessage>(`/payments/commissions/${annul.id}/annul`); toast.ok(r.message, r.code); page.reload() }
            catch (e) { toast.err(e); throw e }
          }} />
      )}
    </div>
  )
}

function CreateCommission({ refs, onClose, onSaved }: { refs: Referrer[]; onClose: () => void; onSaved: () => void }) {
  const toast = useToast()
  const [refId, setRefId] = useState('')
  const ref = refs.find((r) => r.id === Number(refId))
  const [amount, setAmount] = useState('')
  const [status, setStatus] = useState('PENDING')
  const [method, setMethod] = useState('YAPE')
  const save = async () => {
    try {
      const r = await api.post<ApiMessage>('/payments/commissions', { referrerId: Number(refId), amount: Number(amount), status, paymentMethod: method })
      toast.ok(r.message, r.code); onSaved(); onClose()
    } catch (e) { toast.err(e) }
  }
  return (
    <Modal code="IGU-PAG-0005" title="Registrar comisión" onClose={onClose}
      footer={<><button className="btn btn-ghost" onClick={onClose}>Cancelar</button><button className="btn btn-primary" disabled={!refId || !amount} onClick={save} data-igu="IGU-PAG-0005-BTN-0001">Registrar comisión</button></>}>
      <div className="stack">
        <Field label="Derivador">
          <select className="input" value={refId} onChange={(e) => { setRefId(e.target.value); const r = refs.find((x) => x.id === Number(e.target.value)); if (r) setAmount(String(r.defaultCommissionAmount)) }} data-igu="IGU-PAG-0005-SEL-0001">
            <option value="">Selecciona…</option>
            {refs.map((r) => <option key={r.id} value={r.id}>{r.name}</option>)}
          </select>
        </Field>
        <Field label="Datos de pago"><input className="input" readOnly value={ref?.paymentInfo ?? ''} data-igu="IGU-PAG-0005-TXT-0001" /></Field>
        <div className="grid g3">
          <Field label="Monto (S/)"><input className="input num" value={amount} onChange={(e) => setAmount(e.target.value)} data-igu="IGU-PAG-0005-TXT-0002" /></Field>
          <Field label="Estado">
            <select className="input" value={status} onChange={(e) => setStatus(e.target.value)} data-igu="IGU-PAG-0005-SEL-0002">
              <option value="PENDING">Pendiente</option><option value="PAID">Pagado ahora</option>
            </select>
          </Field>
          {status === 'PAID' && <Field label="Pagado con"><select className="input" value={method} onChange={(e) => setMethod(e.target.value)}>{Object.entries(methodLabel).map(([k, v]) => <option key={k} value={k}>{v}</option>)}</select></Field>}
        </div>
      </div>
    </Modal>
  )
}

function EditCommission({ row, onClose, onSaved }: { row: CommissionRow; onClose: () => void; onSaved: () => void }) {
  const toast = useToast()
  const [amount, setAmount] = useState(String(row.amount))
  const [status, setStatus] = useState(row.status)
  const [method, setMethod] = useState('YAPE')
  const [confirm, setConfirm] = useState(false)
  return (
    <>
      <Modal code="IGU-PAG-0007" title="Editar comisión" subtitle={row.referrerName} onClose={onClose}
        footer={<><button className="btn btn-ghost" onClick={onClose}>Cancelar</button><button className="btn btn-primary" onClick={() => setConfirm(true)} data-igu="IGU-PAG-0007-BTN-0001">Actualizar</button></>}>
        <div className="grid g3">
          <Field label="Monto (S/)"><input className="input num" value={amount} onChange={(e) => setAmount(e.target.value)} data-igu="IGU-PAG-0007-TXT-0001" /></Field>
          <Field label="Estado"><select className="input" value={status} onChange={(e) => setStatus(e.target.value)} data-igu="IGU-PAG-0007-SEL-0001"><option value="PENDING">Pendiente</option><option value="PAID">Pagado</option></select></Field>
          {status === 'PAID' && row.status !== 'PAID' && <Field label="Pagado con"><select className="input" value={method} onChange={(e) => setMethod(e.target.value)}>{Object.entries(methodLabel).map(([k, v]) => <option key={k} value={k}>{v}</option>)}</select></Field>}
        </div>
      </Modal>
      {confirm && (
        <Confirm code="IGU-PAG-0008" title="¿Confirmas el cambio?" confirmText="Confirmar"
          message={<>Estás por modificar el estado financiero de un pago a un derivador externo. {status === 'PAID' && row.status !== 'PAID' && 'Se registrará la salida en caja.'}</>}
          onClose={() => setConfirm(false)}
          onConfirm={async () => {
            try { const r = await api.put<ApiMessage>(`/payments/commissions/${row.id}`, { amount: Number(amount), status, paymentMethod: method }); toast.ok(r.message, r.code); onSaved(); onClose() }
            catch (e) { toast.err(e); throw e }
          }} />
      )}
    </>
  )
}

function Referrers() {
  const toast = useToast()
  const list = useLoad(() => api.get<Referrer[]>('/payments/referrers'), [])
  const [edit, setEdit] = useState<Partial<Referrer> | null>(null)
  const save = async () => {
    if (!edit) return
    try {
      const body = { name: edit.name, type: edit.type, paymentInfo: edit.paymentInfo, defaultCommissionAmount: Number(edit.defaultCommissionAmount), active: edit.active ?? true }
      const r = edit.id ? await api.put<ApiMessage>(`/payments/referrers/${edit.id}`, body) : await api.post<ApiMessage>('/payments/referrers', body)
      toast.ok(r.message); setEdit(null); list.reload()
    } catch (e) { toast.err(e) }
  }
  return (
    <div className="card">
      <div className="card-head"><h2>Derivadores</h2><button className="btn btn-primary btn-sm" onClick={() => setEdit({ type: 'PROMOTOR', defaultCommissionAmount: 25, active: true })}><Plus /> Nuevo</button></div>
      {list.loading ? <Loading /> : (
        <div className="table-wrap">
          <table>
            <thead><tr><th>Nombre</th><th>Tipo</th><th>Datos de pago</th><th className="right">Comisión base</th><th>Estado</th><th /></tr></thead>
            <tbody>
              {list.data?.map((r) => (
                <tr key={r.id}>
                  <td className="cell-title">{r.name}</td>
                  <td>{r.type === 'MEDICO' ? 'Médico aliado (mensual)' : 'Promotor (por paciente)'}</td>
                  <td>{r.paymentInfo}</td>
                  <td className="right num">{soles(r.defaultCommissionAmount)}</td>
                  <td>{r.active ? <span className="badge b-green">Activo</span> : <span className="badge b-gray">Inactivo</span>}</td>
                  <td className="right"><button className="icon-btn" onClick={() => setEdit(r)}><Pencil /></button></td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      {edit && (
        <Modal title={edit.id ? 'Editar derivador' : 'Nuevo derivador'} onClose={() => setEdit(null)}
          footer={<><button className="btn btn-ghost" onClick={() => setEdit(null)}>Cancelar</button><button className="btn btn-primary" onClick={save}>Guardar</button></>}>
          <div className="grid g2">
            <Field label="Nombre" className="span2"><input className="input" value={edit.name ?? ''} onChange={(e) => setEdit({ ...edit, name: e.target.value })} /></Field>
            <Field label="Tipo"><select className="input" value={edit.type} onChange={(e) => setEdit({ ...edit, type: e.target.value as Referrer['type'] })}><option value="PROMOTOR">Promotor</option><option value="MEDICO">Médico traumatólogo</option></select></Field>
            <Field label="Comisión base (S/)"><input className="input num" value={edit.defaultCommissionAmount ?? ''} onChange={(e) => setEdit({ ...edit, defaultCommissionAmount: e.target.value as unknown as number })} /></Field>
            <Field label="Yape / CCI" className="span2"><input className="input" value={edit.paymentInfo ?? ''} onChange={(e) => setEdit({ ...edit, paymentInfo: e.target.value })} /></Field>
            <label className={`check span2 ${edit.active ? 'on' : ''}`}><input type="checkbox" checked={edit.active ?? true} onChange={(e) => setEdit({ ...edit, active: e.target.checked })} /><b>Activo</b></label>
          </div>
        </Modal>
      )}
    </div>
  )
}
