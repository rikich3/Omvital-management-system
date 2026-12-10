import { useState } from 'react'
import { Fingerprint, Hand, PiggyBank, Pencil } from 'lucide-react'
import { api, ApiMessage } from '../api/client'
import type { AttendanceRow, EmployeeRow, TodayRow } from '../api/types'
import { Empty, Field, Loading, Modal, PageHead, Stat, Status, Tabs, useLoad, useToast } from '../components/ui'
import { useAuth } from '../lib/auth'
import { addDays, date, minutes, time, todayISO } from '../lib/format'

/** EDU-0009 / EDU-0010 · Asistencia biométrica (ZKTeco), historial, corrección justificada y bolsa de horas. */
export default function Attendance() {
  const [tab, setTab] = useState<'today' | 'history'>('today')
  const [manual, setManual] = useState(false)
  const [key, setKey] = useState(0)
  return (
    <>
      <PageHead eyebrow="Equipo · EDU-0009" title="Asistencia"
        text="Las marcaciones llegan solas desde los biométricos de cada sede. Si alguno falla, aquí puedes registrar a mano con justificación."
        actions={<button className="btn btn-ghost" onClick={() => setManual(true)}><Hand /> Marcación manual</button>} />
      <div style={{ marginBottom: 16 }}>
        <Tabs value={tab} onChange={setTab} items={[{ value: 'today', label: 'Hoy', icon: <Fingerprint /> }, { value: 'history', label: 'Historial', icon: <PiggyBank /> }]} />
      </div>
      {tab === 'today' ? <Today key={key} /> : <History key={key} />}
      {manual && <ManualMark onClose={() => setManual(false)} onSaved={() => setKey((k) => k + 1)} />}
    </>
  )
}

function Today() {
  const { sede } = useAuth()
  const list = useLoad(() => api.get<TodayRow[]>('/personal/attendance/today'), [sede])
  if (list.loading) return <Loading />
  const rows = list.data ?? []
  const count = (s: string[]) => rows.filter((r) => s.includes(r.status)).length
  return (
    <div className="stack">
      <div className="grid g4">
        <Stat label="Presentes" tone="var(--verde-soft)" value={count(['PRESENTE', 'SALIO'])} />
        <Stat label="Llegaron tarde" tone="var(--sol-soft)" value={count(['TARDE'])} foot="Tolerancia de 10 minutos" />
        <Stat label="Sin marcar" tone="var(--rojo-soft)" value={count(['SIN_MARCA'])} />
        <Stat label="Con permiso / vacaciones" tone="var(--azul-soft)" value={count(['PERMISO', 'VACACIONES', 'FALTA'])} />
      </div>
      <div className="card">
        {rows.length === 0 ? <Empty title="Hoy nadie tiene turno" text="¿Domingo, quizás? Descansa tú también." /> : (
          <div className="table-wrap">
            <table>
              <thead><tr><th>Colaborador</th><th>Sede</th><th>Turno</th><th>Entrada</th><th>Salida</th><th>Estado</th></tr></thead>
              <tbody>
                {rows.map((r) => (
                  <tr key={r.employeeId}>
                    <td><div className="cell-title">{r.employeeName}</div><div className="cell-sub">{r.employeeType}</div></td>
                    <td>{r.branchName}</td>
                    <td className="num">{r.shift}</td>
                    <td className="num">{time(r.clockIn)}{r.tardinessMinutes > 0 && <span className="small trend-down"> +{r.tardinessMinutes}′</span>}</td>
                    <td className="num">{time(r.clockOut)}</td>
                    <td><Status value={r.status} /></td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </div>
  )
}

function History() {
  const { sede } = useAuth()
  const [from, setFrom] = useState(addDays(todayISO(), -14))
  const [to, setTo] = useState(todayISO())
  const [emp, setEmp] = useState('')
  const [edit, setEdit] = useState<AttendanceRow | null>(null)
  const [comp, setComp] = useState<AttendanceRow | null>(null)
  const emps = useLoad(() => api.get<EmployeeRow[]>('/personal/employees'), [])
  const list = useLoad(() => api.get<AttendanceRow[]>('/personal/attendance', { from, to, employeeId: emp || undefined }), [from, to, emp, sede])
  const late = (list.data ?? []).reduce((a, r) => a + r.tardinessMinutes, 0)
  return (
    <div className="stack">
      <div className="card row wrap">
        <Field label="Desde"><input type="date" className="input" value={from} onChange={(e) => setFrom(e.target.value)} /></Field>
        <Field label="Hasta"><input type="date" className="input" value={to} onChange={(e) => setTo(e.target.value)} /></Field>
        <Field label="Colaborador"><select className="input" style={{ minWidth: 240 }} value={emp} onChange={(e) => setEmp(e.target.value)}><option value="">Todos</option>{emps.data?.map((e) => <option key={e.id} value={e.id}>{e.fullName}</option>)}</select></Field>
        <div style={{ flex: 1 }} />
        <div className="right"><div className="small muted">Tardanza acumulada</div><div style={{ fontFamily: 'var(--serif)', fontSize: 22 }}>{minutes(late)}</div></div>
      </div>
      <div className="card">
        {list.loading ? <Loading /> : !list.data?.length ? <Empty title="Sin registros en este rango" /> : (
          <div className="table-wrap" data-igu="IGU-PER-0011">
            <table>
              <thead><tr><th>Fecha</th><th>Colaborador</th><th>Entrada</th><th>Salida</th><th>Trabajado</th><th>Tardanza</th><th>Origen</th><th /></tr></thead>
              <tbody>
                {list.data.map((r) => (
                  <tr key={r.id}>
                    <td>{date(r.workDate)}</td>
                    <td><div className="cell-title">{r.employeeName}</div><div className="cell-sub">{r.branchName}</div></td>
                    <td className="num">{time(r.clockIn)}</td>
                    <td className="num">{time(r.clockOut)}</td>
                    <td className="num">{r.workedMinutes ? minutes(r.workedMinutes) : '—'}</td>
                    <td>{r.tardinessMinutes > 0 ? <span className="badge b-amber">{r.tardinessMinutes} min</span> : <span className="muted">—</span>}
                      {r.compensationMinutes > 0 && <div className="cell-sub">compensó {minutes(r.compensationMinutes)}</div>}</td>
                    <td><span className={`badge ${r.registrationMethod === 'BIOMETRICO' ? 'b-teal' : 'b-terra'}`}>{r.registrationMethod === 'BIOMETRICO' ? 'Biométrico' : 'Manual'}</span>
                      {r.justification && <div className="cell-sub" title={r.justification}>{r.justification.slice(0, 28)}…</div>}</td>
                    <td className="right">
                      {r.employeeType === 'PRACTICANTE' && r.tardinessMinutes > 0 && <button className="icon-btn" title="Compensar horas (sábado)" onClick={() => setComp(r)}><PiggyBank /></button>}
                      <button className="icon-btn" title="Corregir" onClick={() => setEdit(r)} data-igu="IGU-PER-0012"><Pencil /></button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
      {edit && <EditMark row={edit} onClose={() => setEdit(null)} onSaved={list.reload} />}
      {comp && <Compensate row={comp} onClose={() => setComp(null)} onSaved={list.reload} />}
    </div>
  )
}

const hhmm = (s: string | null) => (s ? s.slice(11, 16) : '')

function EditMark({ row, onClose, onSaved }: { row: AttendanceRow; onClose: () => void; onSaved: () => void }) {
  const toast = useToast()
  const { branches } = useAuth()
  const [f, setF] = useState({ branchId: String(row.branchId), workDate: row.workDate, clockIn: hhmm(row.clockIn), clockOut: hhmm(row.clockOut), registrationMethod: 'MANUAL', justification: '' })
  const ok = f.justification.trim().length >= 15
  const save = async () => {
    try {
      const r = await api.put<ApiMessage>(`/personal/attendance/${row.id}`, { ...f, branchId: Number(f.branchId), clockIn: f.clockIn || null, clockOut: f.clockOut || null })
      toast.ok(r.message, r.code); onSaved(); onClose()
    } catch (e) { toast.err(e) }
  }
  return (
    <Modal code="IGU-PER-0012" title="Corregir marcación" subtitle={`${row.employeeName} · ${date(row.workDate)}`} onClose={onClose}
      footer={<><button className="btn btn-ghost" onClick={onClose}>Cancelar</button><button className="btn btn-primary" disabled={!ok} onClick={save}>Guardar corrección</button></>}>
      <div className="grid g2">
        <Field label="Sede"><select className="input" value={f.branchId} onChange={(e) => setF({ ...f, branchId: e.target.value })}>{branches.map((b) => <option key={b.id} value={b.id}>{b.name}</option>)}</select></Field>
        <Field label="Fecha"><input type="date" className="input" value={f.workDate} onChange={(e) => setF({ ...f, workDate: e.target.value })} /></Field>
        <Field label="Entrada"><input type="time" className="input" value={f.clockIn} onChange={(e) => setF({ ...f, clockIn: e.target.value })} /></Field>
        <Field label="Salida"><input type="time" className="input" value={f.clockOut} onChange={(e) => setF({ ...f, clockOut: e.target.value })} /></Field>
        <Field label="Justificación" hint={`${f.justification.trim().length}/15 caracteres mínimo`} className="span2">
          <textarea className="input" value={f.justification} onChange={(e) => setF({ ...f, justification: e.target.value })} placeholder="p. ej. el biométrico de Hunter se quedó sin energía de 8 a 9 am" />
        </Field>
      </div>
    </Modal>
  )
}

function Compensate({ row, onClose, onSaved }: { row: AttendanceRow; onClose: () => void; onSaved: () => void }) {
  const toast = useToast()
  const [hours, setHours] = useState('1')
  return (
    <Modal title="Compensar en bolsa de horas" subtitle={`${row.employeeName} · saldo actual ${minutes(row.hourBankBalance ?? 0)} por recuperar`} onClose={onClose}
      footer={<><button className="btn btn-ghost" onClick={onClose}>Cancelar</button><button className="btn btn-primary" onClick={async () => {
        try { const r = await api.post<ApiMessage>(`/personal/attendance/${row.id}/compensate`, { hours: Number(hours) }); toast.ok(r.message, r.code); onSaved(); onClose() } catch (e) { toast.err(e) }
      }}>Registrar compensación</button></>}>
      <Field label="Horas recuperadas (sábado)"><input className="input input-lg num" type="number" step={0.5} min={0.5} value={hours} onChange={(e) => setHours(e.target.value)} /></Field>
      <p className="small muted">Los practicantes recuperan los minutos de tardanza trabajando los sábados.</p>
    </Modal>
  )
}

function ManualMark({ onClose, onSaved }: { onClose: () => void; onSaved: () => void }) {
  const toast = useToast()
  const { branches, sede } = useAuth()
  const emps = useLoad(() => api.get<EmployeeRow[]>('/personal/employees'), [])
  const now = new Date()
  const [employeeId, setEmployeeId] = useState('')
  const [branchId, setBranchId] = useState(String(sede ?? branches[0]?.id))
  const [day, setDay] = useState(todayISO())
  const [hour, setHour] = useState(`${String(now.getHours()).padStart(2, '0')}:${String(now.getMinutes()).padStart(2, '0')}`)
  return (
    <Modal title="Marcación manual" subtitle="Solo cuando el biométrico no funcionó. Queda registrada como MANUAL." onClose={onClose}
      footer={<><button className="btn btn-ghost" onClick={onClose}>Cancelar</button><button className="btn btn-primary" disabled={!employeeId} onClick={async () => {
        try { const r = await api.post<ApiMessage>('/personal/attendance/manual', { employeeId: Number(employeeId), branchId: Number(branchId), markedAt: `${day}T${hour}:00` }); toast.ok(r.message, r.code); onSaved(); onClose() } catch (e) { toast.err(e) }
      }}><Fingerprint /> Registrar marca</button></>}>
      <div className="grid g2">
        <Field label="Colaborador" className="span2"><select className="input" value={employeeId} onChange={(e) => setEmployeeId(e.target.value)}><option value="">Selecciona…</option>{emps.data?.filter((e) => e.active).map((e) => <option key={e.id} value={e.id}>{e.fullName}</option>)}</select></Field>
        <Field label="Sede"><select className="input" value={branchId} onChange={(e) => setBranchId(e.target.value)}>{branches.map((b) => <option key={b.id} value={b.id}>{b.name}</option>)}</select></Field>
        <Field label="Fecha"><input type="date" className="input" value={day} onChange={(e) => setDay(e.target.value)} /></Field>
        <Field label="Hora"><input type="time" className="input" value={hour} onChange={(e) => setHour(e.target.value)} /></Field>
      </div>
    </Modal>
  )
}
