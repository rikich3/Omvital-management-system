import { useState } from 'react'
import { Check, Pencil, Plane, Plus, ShieldAlert, Trash2, X, FileClock } from 'lucide-react'
import { api, ApiMessage } from '../api/client'
import type { EmployeeRow, ExceptionRow } from '../api/types'
import { Confirm, Empty, Field, Loading, Modal, PageHead, Status, Tabs, useLoad, useToast } from '../components/ui'
import { date } from '../lib/format'

type Kind = 'PERMISO' | 'FALTA' | 'VACACIONES'
const meta: Record<Kind, { label: string; one: string; hint: string }> = {
  PERMISO: { label: 'Permisos', one: 'permiso', hint: 'Citas médicas, trámites, temas familiares. Puede comprometer horas a recuperar.' },
  FALTA: { label: 'Faltas', one: 'falta', hint: 'Ausencias registradas. Si se justifican, se aprueban con observación.' },
  VACACIONES: { label: 'Vacaciones', one: 'vacación', hint: '¡Todos merecen descansar! Al aprobarlas se bloquea la agenda clínica del terapeuta.' },
}

/** EDU-0011 a EDU-0013 · IGU-PER-0013 a IGU-PER-0024. */
export default function Incidents() {
  const toast = useToast()
  const [kind, setKind] = useState<Kind>('PERMISO')
  const [edit, setEdit] = useState<ExceptionRow | 'new' | null>(null)
  const [del, setDel] = useState<ExceptionRow | null>(null)
  const list = useLoad(() => api.get<ExceptionRow[]>('/personal/exceptions', { kind }), [kind])
  const decide = async (r: ExceptionRow, ok: boolean) => {
    try { const res = await api.patch<ApiMessage>(`/personal/exceptions/${r.id}/${ok ? 'approve' : 'reject'}`); toast.ok(res.message, res.code); list.reload() } catch (e) { toast.err(e) }
  }
  const pending = list.data?.filter((r) => r.approvalStatus === 'PENDIENTE').length ?? 0
  return (
    <>
      <PageHead eyebrow="Equipo · incidencias" title="Permisos, faltas y vacaciones" text={meta[kind].hint}
        actions={<button className="btn btn-primary" onClick={() => setEdit('new')}><Plus /> Registrar {meta[kind].one}</button>} />
      <div className="spread" style={{ marginBottom: 16 }}>
        <Tabs value={kind} onChange={setKind} items={[
          { value: 'PERMISO', label: 'Permisos', icon: <FileClock /> }, { value: 'FALTA', label: 'Faltas', icon: <ShieldAlert /> }, { value: 'VACACIONES', label: 'Vacaciones', icon: <Plane /> },
        ]} />
        {pending > 0 && <span className="hand">{pending} por revisar</span>}
      </div>
      <div className="card">
        {list.loading ? <Loading /> : !list.data?.length ? <Empty title={`No hay ${meta[kind].label.toLowerCase()} registrados`} /> : (
          <div className="table-wrap">
            <table>
              <thead><tr><th>Colaborador</th><th>Motivo</th><th>Fechas</th><th>Días</th>{kind === 'PERMISO' && <th>Horas a recuperar</th>}<th>Estado</th><th /></tr></thead>
              <tbody>
                {list.data.map((r) => (
                  <tr key={r.id}>
                    <td><div className="cell-title">{r.employeeName}</div><div className="cell-sub">{r.employeeType}</div></td>
                    <td><div>{r.reason}</div>{r.observations && <div className="cell-sub">{r.observations}</div>}</td>
                    <td className="small">{date(r.startDate)}{r.endDate !== r.startDate && <> → {date(r.endDate)}</>}</td>
                    <td className="num">{r.days}</td>
                    {kind === 'PERMISO' && <td className="num">{r.committedHours ?? '—'}</td>}
                    <td><Status value={r.effectiveStatus} /></td>
                    <td className="right" style={{ whiteSpace: 'nowrap' }}>
                      {r.approvalStatus === 'PENDIENTE' && <>
                        <button className="icon-btn" title="Aprobar" style={{ color: 'var(--verde)' }} onClick={() => decide(r, true)}><Check /></button>
                        <button className="icon-btn danger" title="Rechazar" onClick={() => decide(r, false)}><X /></button>
                      </>}
                      <button className="icon-btn" title="Editar" onClick={() => setEdit(r)}><Pencil /></button>
                      <button className="icon-btn danger" title="Eliminar" onClick={() => setDel(r)}><Trash2 /></button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
      {edit && <ExceptionForm kind={kind} row={edit === 'new' ? null : edit} onClose={() => setEdit(null)} onSaved={list.reload} />}
      {del && <Confirm danger title="¿Eliminar este registro?" message={<>Se eliminará el registro de <b>{del.employeeName}</b> ({del.reason}). Si estaba aprobado, se libera su agenda clínica.</>}
        onClose={() => setDel(null)} onConfirm={async () => { try { const r = await api.del<ApiMessage>(`/personal/exceptions/${del.id}`); toast.ok(r.message, r.code); list.reload() } catch (e) { toast.err(e); throw e } }} />}
    </>
  )
}

function ExceptionForm({ kind, row, onClose, onSaved }: { kind: Kind; row: ExceptionRow | null; onClose: () => void; onSaved: () => void }) {
  const toast = useToast()
  const emps = useLoad(() => api.get<EmployeeRow[]>('/personal/employees'), [])
  const [f, setF] = useState({
    employeeId: row ? String(row.employeeId) : '', reason: row?.reason ?? '', startDate: row?.startDate ?? '', endDate: row?.endDate ?? '',
    committedHours: row?.committedHours != null ? String(row.committedHours) : '', observations: row?.observations ?? '', approvalStatus: row?.approvalStatus ?? 'PENDIENTE',
  })
  const save = async () => {
    try {
      const body = { ...f, employeeId: Number(f.employeeId), endDate: f.endDate || f.startDate, committedHours: f.committedHours ? Number(f.committedHours) : null }
      const r = row ? await api.put<ApiMessage>(`/personal/exceptions/${row.id}`, body) : await api.post<ApiMessage>('/personal/exceptions', body, { kind })
      toast.ok(r.message, r.code); onSaved(); onClose()
    } catch (e) { toast.err(e) }
  }
  return (
    <Modal title={`${row ? 'Editar' : 'Registrar'} ${meta[kind].one}`} onClose={onClose}
      footer={<><button className="btn btn-ghost" onClick={onClose}>Cancelar</button><button className="btn btn-primary" disabled={!f.employeeId || !f.reason || !f.startDate} onClick={save}>Guardar</button></>}>
      <div className="grid g2">
        <Field label="Colaborador" className="span2"><select className="input" value={f.employeeId} disabled={!!row} onChange={(e) => setF({ ...f, employeeId: e.target.value })}><option value="">Selecciona…</option>{emps.data?.filter((e) => e.active).map((e) => <option key={e.id} value={e.id}>{e.fullName}</option>)}</select></Field>
        <Field label="Motivo" className="span2"><input className="input" value={f.reason} onChange={(e) => setF({ ...f, reason: e.target.value })} placeholder={kind === 'VACACIONES' ? 'Vacaciones programadas' : 'p. ej. cita médica en EsSalud'} /></Field>
        <Field label="Desde"><input type="date" className="input" value={f.startDate} onChange={(e) => setF({ ...f, startDate: e.target.value })} /></Field>
        <Field label="Hasta"><input type="date" className="input" value={f.endDate} min={f.startDate} onChange={(e) => setF({ ...f, endDate: e.target.value })} /></Field>
        {kind === 'PERMISO' && <Field label="Horas comprometidas" hint="a recuperar"><input type="number" className="input" value={f.committedHours} onChange={(e) => setF({ ...f, committedHours: e.target.value })} /></Field>}
        <Field label="Estado"><select className="input" value={f.approvalStatus} onChange={(e) => setF({ ...f, approvalStatus: e.target.value })}><option value="PENDIENTE">Pendiente</option><option value="APROBADO">Aprobado</option><option value="RECHAZADO">Rechazado</option></select></Field>
        <Field label="Observaciones" className="span2"><textarea className="input" value={f.observations} onChange={(e) => setF({ ...f, observations: e.target.value })} /></Field>
      </div>
    </Modal>
  )
}
