import { useState } from 'react'
import { Activity, ClipboardPlus, HeartPulse, Plus, Search, Stethoscope } from 'lucide-react'
import { api } from '../api/client'
import type { AgendaItem, Patient } from '../api/types'
import { Empty, Field, Loading, Modal, PageHead, Status, useLoad, useToast } from '../components/ui'
import { useAuth } from '../lib/auth'
import { colorFor, date, initials, time } from '../lib/format'

interface Evaluation { id: number; evalDate: string; notes: string | null; therapistId: number | null }
interface Session { id: number; sessionDate: string; painLevel: number | null; evolution: string | null; therapistId: number | null }
interface PatientFile { patient: Patient; evaluations: Evaluation[]; sessions: Session[]; appointments: AgendaItem[] }

/** Módulo clínico: búsqueda, ficha, evaluación y sesiones. */
export default function Patients() {
  const { sede, can } = useAuth()
  const [q, setQ] = useState('')
  const [term, setTerm] = useState('')
  const [open, setOpen] = useState<number | null>(null)
  const [create, setCreate] = useState(false)
  const list = useLoad(() => api.get<Patient[]>('/clinical/patients', { q: term }), [term, sede])

  return (
    <>
      <PageHead eyebrow="Módulo clínico" title="Pacientes"
        text="Fichas, evaluaciones y evolución de cada sesión. Detrás de cada DNI hay una historia de recuperación."
        actions={can('CLINICO', 'VENTAS') && <button className="btn btn-primary" onClick={() => setCreate(true)}><Plus /> Nuevo paciente</button>} />
      <form className="card row" style={{ marginBottom: 16 }} onSubmit={(e) => { e.preventDefault(); setTerm(q) }}>
        <Search size={18} className="muted" />
        <input className="input" style={{ border: 0, boxShadow: 'none' }} placeholder="Busca por DNI, nombre o apellido…" value={q} onChange={(e) => setQ(e.target.value)} />
        <button className="btn btn-ghost">Buscar</button>
      </form>
      <div className="card">
        {list.loading ? <Loading /> : !list.data?.length ? <Empty title="No encontramos pacientes" text="Prueba con otro DNI o registra uno nuevo." /> : (
          <div className="table-wrap">
            <table>
              <thead><tr><th>Paciente</th><th>DNI</th><th>Diagnóstico</th><th>Estado</th><th>Registrado</th></tr></thead>
              <tbody>
                {list.data.map((p) => {
                  const name = `${p.firstName} ${p.lastName}`
                  return (
                    <tr key={p.id} style={{ cursor: 'pointer' }} onClick={() => setOpen(p.id)}>
                      <td><div className="row"><div className="avatar sm" style={{ background: colorFor(name) }}>{initials(name)}</div><span className="cell-title">{name}</span></div></td>
                      <td className="num">{p.dni}</td>
                      <td className="small">{p.diagnosis || <span className="muted">Sin diagnóstico aún</span>}</td>
                      <td>
                        {p.hasDebtBlock ? <span className="badge b-red">Bloqueado por deuda</span>
                          : p.enabledForTreatment ? <span className="badge b-green">En tratamiento</span> : <span className="badge b-gray">Sin paquete</span>}
                      </td>
                      <td className="small muted">{date(p.createdAt)}</td>
                    </tr>
                  )
                })}
              </tbody>
            </table>
          </div>
        )}
      </div>
      {open && <PatientDrawer id={open} onClose={() => setOpen(null)} onChanged={list.reload} />}
      {create && <PatientForm onClose={() => setCreate(false)} onSaved={list.reload} />}
    </>
  )
}

function PatientForm({ patient, onClose, onSaved }: { patient?: Patient; onClose: () => void; onSaved: () => void }) {
  const toast = useToast()
  const [f, setF] = useState({
    dni: patient?.dni ?? '', firstName: patient?.firstName ?? '', lastName: patient?.lastName ?? '', phone: patient?.phone ?? '',
    birthDate: patient?.birthDate ?? '', diagnosis: patient?.diagnosis ?? '',
  })
  const save = async () => {
    try {
      const body = { ...f, birthDate: f.birthDate || null }
      if (patient) await api.put(`/clinical/patients/${patient.id}`, body); else await api.post('/clinical/patients', body)
      toast.ok(patient ? 'Ficha actualizada' : 'Paciente registrado. ¡Bienvenido a OmVital!'); onSaved(); onClose()
    } catch (e) { toast.err(e) }
  }
  return (
    <Modal title={patient ? 'Editar ficha' : 'Nuevo paciente'} onClose={onClose}
      footer={<><button className="btn btn-ghost" onClick={onClose}>Cancelar</button><button className="btn btn-primary" onClick={save} disabled={!/^\d{8}$/.test(f.dni) || !f.firstName || !f.lastName}>Guardar</button></>}>
      <div className="grid g2">
        <Field label="DNI"><input className="input num" maxLength={8} value={f.dni} disabled={!!patient} onChange={(e) => setF({ ...f, dni: e.target.value.replace(/\D/g, '') })} /></Field>
        <Field label="Celular"><input className="input" maxLength={9} value={f.phone} onChange={(e) => setF({ ...f, phone: e.target.value })} /></Field>
        <Field label="Nombres"><input className="input" value={f.firstName} onChange={(e) => setF({ ...f, firstName: e.target.value })} /></Field>
        <Field label="Apellidos"><input className="input" value={f.lastName} onChange={(e) => setF({ ...f, lastName: e.target.value })} /></Field>
        <Field label="Fecha de nacimiento"><input className="input" type="date" value={f.birthDate} onChange={(e) => setF({ ...f, birthDate: e.target.value })} /></Field>
        <Field label="Diagnóstico" className="span2"><textarea className="input" value={f.diagnosis} onChange={(e) => setF({ ...f, diagnosis: e.target.value })} placeholder="p. ej. lumbalgia mecánica, post-operatorio LCA…" /></Field>
      </div>
    </Modal>
  )
}

function PatientDrawer({ id, onClose, onChanged }: { id: number; onClose: () => void; onChanged: () => void }) {
  const toast = useToast()
  const { can } = useAuth()
  const file = useLoad(() => api.get<PatientFile>(`/clinical/patients/${id}`), [id])
  const [edit, setEdit] = useState(false)
  const [evalNote, setEvalNote] = useState('')
  const [session, setSession] = useState(false)
  const p = file.data?.patient
  const refresh = () => { file.reload(); onChanged() }

  const evaluate = async () => {
    try { await api.post(`/clinical/patients/${id}/evaluations`, { notes: evalNote }); setEvalNote(''); toast.ok('Evaluación registrada'); refresh() }
    catch (e) { toast.err(e) }
  }

  return (
    <Modal wide title={p ? `${p.firstName} ${p.lastName}` : 'Ficha del paciente'} subtitle={p && `DNI ${p.dni}${p.phone ? ' · ' + p.phone : ''}`} onClose={onClose}
      footer={p && <>
        {can('CLINICO') && <button className="btn btn-ghost" onClick={() => setEdit(true)}>Editar ficha</button>}
        {can('CLINICO') && <button className="btn btn-primary" onClick={() => setSession(true)} disabled={!p.enabledForTreatment || p.hasDebtBlock}><HeartPulse /> Registrar sesión</button>}
      </>}>
      {!file.data ? <Loading /> : (
        <div className="stack">
          {p!.hasDebtBlock && <div className="note red">Tiene cuotas vencidas: sus citas están bloqueadas hasta que regularice en caja.</div>}
          {!p!.enabledForTreatment && !p!.hasDebtBlock && <div className="note">Aún no tiene un paquete pagado. Puede evaluarse, pero no iniciar sesiones.</div>}
          <div className="grid g3">
            <div className="card flat"><div className="small muted">Diagnóstico</div><div style={{ marginTop: 6 }}>{p!.diagnosis || '—'}</div></div>
            <div className="card flat"><div className="small muted">Sesiones realizadas</div><div className="stat"><div className="value">{file.data.sessions.length}</div></div></div>
            <div className="card flat"><div className="small muted">Próxima cita</div><div style={{ marginTop: 6, fontWeight: 600 }}>
              {(() => { const n = file.data.appointments.find((a) => a.status === 'PROGRAMADA' && new Date(a.startsAt) > new Date()); return n ? `${date(n.startsAt)} · ${time(n.startsAt)}` : 'Sin agendar' })()}
            </div></div>
          </div>

          <div className="grid g2">
            <div>
              <h3 style={{ marginBottom: 10 }}><Stethoscope size={16} /> Evaluaciones</h3>
              {can('CLINICO', 'VENTAS') && (
                <div className="row" style={{ marginBottom: 10 }}>
                  <input className="input" placeholder="Hallazgos de la evaluación de hoy…" value={evalNote} onChange={(e) => setEvalNote(e.target.value)} />
                  <button className="btn btn-ghost" onClick={evaluate}><ClipboardPlus /> Evaluar</button>
                </div>
              )}
              {file.data.evaluations.length === 0 ? <div className="small muted">Sin evaluaciones registradas.</div> : (
                <ul className="feed">{file.data.evaluations.map((e) => <li key={e.id}><div><b>{date(e.evalDate)}</b><div className="cell-sub">{e.notes || 'Sin notas'}</div></div></li>)}</ul>
              )}
            </div>
            <div>
              <h3 style={{ marginBottom: 10 }}><Activity size={16} /> Evolución</h3>
              {file.data.sessions.length === 0 ? <div className="small muted">Todavía no hay sesiones. ¡El primer paso es el más importante!</div> : (
                <ul className="feed">
                  {file.data.sessions.map((s, i) => (
                    <li key={s.id}>
                      <div className="f-ic" style={{ background: painColor(s.painLevel), color: '#fff', fontWeight: 700, fontSize: 13 }}>{s.painLevel ?? '–'}</div>
                      <div><b>Sesión {file.data!.sessions.length - i} · {date(s.sessionDate)}</b><div className="cell-sub">{s.evolution || 'Sin notas'}</div></div>
                    </li>
                  ))}
                </ul>
              )}
            </div>
          </div>
          {file.data.appointments.length > 0 && (
            <div>
              <h3 style={{ marginBottom: 10 }}>Citas</h3>
              <div className="chips">{file.data.appointments.slice(0, 12).map((a) => <span key={a.id} className="chip" style={{ cursor: 'default' }}>{date(a.startsAt)} {time(a.startsAt)} · <Status value={a.status} /></span>)}</div>
            </div>
          )}
        </div>
      )}
      {edit && p && <PatientForm patient={p} onClose={() => setEdit(false)} onSaved={refresh} />}
      {session && p && <SessionForm patientId={p.id} appointments={file.data!.appointments} onClose={() => setSession(false)} onSaved={refresh} />}
    </Modal>
  )
}

const painColor = (n: number | null) => n == null ? 'var(--line-2)' : n >= 7 ? 'var(--rojo)' : n >= 4 ? 'var(--sol)' : 'var(--verde)'

function SessionForm({ patientId, appointments, onClose, onSaved }: { patientId: number; appointments: AgendaItem[]; onClose: () => void; onSaved: () => void }) {
  const toast = useToast()
  const today = appointments.filter((a) => a.status === 'PROGRAMADA' && new Date(a.startsAt).toDateString() === new Date().toDateString())
  const [citaId, setCitaId] = useState(today[0]?.id ? String(today[0].id) : '')
  const [pain, setPain] = useState(5)
  const [evolution, setEvolution] = useState('')
  const save = async () => {
    try { await api.post(`/clinical/patients/${patientId}/sessions`, { citaId: citaId ? Number(citaId) : null, painLevel: pain, evolution }); toast.ok('Sesión registrada. ¡Un pasito más!'); onSaved(); onClose() }
    catch (e) { toast.err(e) }
  }
  return (
    <Modal title="Registrar sesión" onClose={onClose} footer={<><button className="btn btn-ghost" onClick={onClose}>Cancelar</button><button className="btn btn-primary" onClick={save}>Guardar sesión</button></>}>
      <div className="stack">
        {today.length > 0 && <Field label="Cita de hoy"><select className="input" value={citaId} onChange={(e) => setCitaId(e.target.value)}><option value="">Sin cita asociada</option>{today.map((a) => <option key={a.id} value={a.id}>{time(a.startsAt)} · {a.therapistName ?? 'sin terapeuta'}</option>)}</select></Field>}
        <Field label={`Dolor percibido (EVA): ${pain}/10`}>
          <input type="range" min={0} max={10} value={pain} onChange={(e) => setPain(Number(e.target.value))} style={{ accentColor: 'var(--misti)' }} />
        </Field>
        <Field label="Evolución"><textarea className="input" value={evolution} onChange={(e) => setEvolution(e.target.value)} placeholder="Qué se trabajó, cómo respondió, indicaciones para casa…" /></Field>
      </div>
    </Modal>
  )
}
