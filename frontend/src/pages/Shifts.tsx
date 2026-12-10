import { useState } from 'react'
import { Pencil, Plus, Trash2 } from 'lucide-react'
import { api, ApiMessage } from '../api/client'
import type { EmployeeRow, ShiftRow } from '../api/types'
import { Confirm, Empty, Field, Loading, Modal, PageHead, useLoad, useToast } from '../components/ui'
import { useAuth } from '../lib/auth'
import { colorFor, weekdayEs } from '../lib/format'

const DAYS = ['MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY']

/** EDU-0008 · Asignación de turnos con validación de cruces (margen de 45 min entre sedes). */
export default function Shifts() {
  const toast = useToast()
  const { sede } = useAuth()
  const list = useLoad(() => api.get<ShiftRow[]>('/personal/shifts'), [sede])
  const [edit, setEdit] = useState<ShiftRow | 'new' | null>(null)
  const [del, setDel] = useState<ShiftRow | null>(null)
  return (
    <>
      <PageHead eyebrow="Equipo · EDU-0008" title="Turnos de la semana"
        text="El sistema no deja cruzar turnos y exige 45 minutos entre sedes distintas: nadie se teletransporta de Hunter a Cerro Colorado."
        actions={<button className="btn btn-primary" onClick={() => setEdit('new')}><Plus /> Asignar turno</button>} />
      {list.loading ? <Loading /> : !list.data?.length ? <Empty title="Aún no hay turnos asignados" /> : (
        <>
          <div className="week" style={{ marginBottom: 20 }}>
            {DAYS.map((d) => {
              const ds = list.data!.filter((s) => s.days.includes(d)).sort((a, b) => a.startTime.localeCompare(b.startTime))
              return (
                <div key={d} className="day-col">
                  <div className="day-head"><strong>{weekdayEs[d]}</strong><span className="small muted">{ds.length}</span></div>
                  {ds.map((s) => (
                    <div key={s.id} className="slot" style={{ borderColor: colorFor(s.employeeName), background: '#fff' }} onClick={() => setEdit(s)}>
                      <b>{s.employeeName.split(' ').slice(0, 2).join(' ')}</b>
                      <span className="muted">{s.startTime.slice(0, 5)}–{s.endTime.slice(0, 5)} · {s.branchName}</span>
                    </div>
                  ))}
                </div>
              )
            })}
          </div>
          <div className="card">
            <div className="table-wrap">
              <table>
                <thead><tr><th>Colaborador</th><th>Sede</th><th>Días</th><th>Horario</th><th /></tr></thead>
                <tbody>
                  {list.data.map((s) => (
                    <tr key={s.id}>
                      <td className="cell-title">{s.employeeName}</td>
                      <td>{s.branchName}</td>
                      <td className="small">{s.days.map((d) => weekdayEs[d]?.slice(0, 3)).join(' · ')}</td>
                      <td className="num">{s.startTime.slice(0, 5)} – {s.endTime.slice(0, 5)}</td>
                      <td className="right">
                        <button className="icon-btn" onClick={() => setEdit(s)}><Pencil /></button>
                        <button className="icon-btn danger" onClick={() => setDel(s)}><Trash2 /></button>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </div>
        </>
      )}
      {edit && <ShiftForm row={edit === 'new' ? null : edit} onClose={() => setEdit(null)} onSaved={list.reload} />}
      {del && <Confirm danger title="¿Quitar este turno?" message={`${del.employeeName} · ${del.startTime.slice(0, 5)}–${del.endTime.slice(0, 5)} en ${del.branchName}.`} onClose={() => setDel(null)}
        onConfirm={async () => { try { const r = await api.del<ApiMessage>(`/personal/shifts/${del.id}`); toast.ok(r.message, r.code); list.reload() } catch (e) { toast.err(e); throw e } }} />}
    </>
  )
}

function ShiftForm({ row, onClose, onSaved }: { row: ShiftRow | null; onClose: () => void; onSaved: () => void }) {
  const toast = useToast()
  const { branches, sede } = useAuth()
  const emps = useLoad(() => api.get<EmployeeRow[]>('/personal/employees'), [])
  const [employeeId, setEmployeeId] = useState(row ? String(row.employeeId) : '')
  const [branchId, setBranchId] = useState(String(row?.branchId ?? sede ?? branches[0]?.id))
  const [days, setDays] = useState<string[]>(row?.days ?? ['MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY'])
  const [start, setStart] = useState(row?.startTime.slice(0, 5) ?? '08:00')
  const [end, setEnd] = useState(row?.endTime.slice(0, 5) ?? '14:00')
  const save = async () => {
    try {
      const body = { employeeId: Number(employeeId), branchId: Number(branchId), daysOfWeek: days, startTime: start, endTime: end }
      const r = row ? await api.put<ApiMessage>(`/personal/shifts/${row.id}`, body) : await api.post<ApiMessage>('/personal/shifts', body)
      toast.ok(r.message, r.code); onSaved(); onClose()
    } catch (e) { toast.err(e) }
  }
  return (
    <Modal title={row ? 'Editar turno' : 'Asignar turno'} onClose={onClose}
      footer={<><button className="btn btn-ghost" onClick={onClose}>Cancelar</button><button className="btn btn-primary" disabled={!employeeId || !days.length} onClick={save}>Guardar turno</button></>}>
      <div className="stack">
        <div className="grid g2">
          <Field label="Colaborador"><select className="input" value={employeeId} onChange={(e) => setEmployeeId(e.target.value)} disabled={!!row}><option value="">Selecciona…</option>{emps.data?.filter((e) => e.active).map((e) => <option key={e.id} value={e.id}>{e.fullName}</option>)}</select></Field>
          <Field label="Sede"><select className="input" value={branchId} onChange={(e) => setBranchId(e.target.value)}>{branches.filter((b) => b.active).map((b) => <option key={b.id} value={b.id}>{b.name}</option>)}</select></Field>
          <Field label="Entrada"><input type="time" className="input" value={start} onChange={(e) => setStart(e.target.value)} /></Field>
          <Field label="Salida"><input type="time" className="input" value={end} onChange={(e) => setEnd(e.target.value)} /></Field>
        </div>
        <Field label="Días">
          <div className="chips">{[...DAYS, 'SUNDAY'].map((d) => <button type="button" key={d} className={`chip ${days.includes(d) ? 'on' : ''}`} onClick={() => setDays(days.includes(d) ? days.filter((x) => x !== d) : [...days, d])}>{weekdayEs[d]}</button>)}</div>
        </Field>
      </div>
    </Modal>
  )
}
