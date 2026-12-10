import { useMemo, useState } from 'react'
import { CalendarPlus, ChevronLeft, ChevronRight } from 'lucide-react'
import clsx from 'clsx'
import { api } from '../api/client'
import type { AgendaItem, Patient, StaffView } from '../api/types'
import { Field, Modal, PageHead, Status, useLoad, useToast } from '../components/ui'
import { useAuth } from '../lib/auth'
import { addDays, time, todayISO } from '../lib/format'

const mondayOf = (iso: string) => { const d = new Date(iso + 'T12:00:00'); const w = (d.getDay() + 6) % 7; return addDays(iso, -w) }
const dayLabel = (iso: string) => new Date(iso + 'T12:00:00').toLocaleDateString('es-PE', { weekday: 'short', day: 'numeric' })

/** Agenda semanal (lunes a sábado). Bloqueos por deuda y por incidencias del terapeuta se aplican en backend. */
export default function Agenda() {
  const { sede, profile } = useAuth()
  const [week, setWeek] = useState(mondayOf(todayISO()))
  const [therapist, setTherapist] = useState('')
  const [book, setBook] = useState<string | null>(null)
  const [open, setOpen] = useState<AgendaItem | null>(null)
  const days = useMemo(() => Array.from({ length: 6 }, (_, i) => addDays(week, i)), [week])
  const list = useLoad(() => api.get<AgendaItem[]>('/clinical/appointments', { from: days[0], to: days[5] }), [week, sede])
  const staff = useLoad(() => api.get<StaffView[]>('/clinical/therapists'), [sede])
  const items = (list.data ?? []).filter((a) => !therapist || String(a.therapistId) === therapist)
  const t = todayISO()

  return (
    <>
      <PageHead eyebrow="Agenda clínica" title="Semana de atención"
        text="Las citas de pacientes con cuotas vencidas aparecen bloqueadas en rojo, igual que los días en que el terapeuta tiene permiso o vacaciones."
        actions={<>
          <select className="input" style={{ width: 220 }} value={therapist} onChange={(e) => setTherapist(e.target.value)}>
            <option value="">Todo el equipo</option>
            {staff.data?.map((s) => <option key={s.id} value={s.id}>{s.fullName}</option>)}
          </select>
          <div className="row" style={{ gap: 4 }}>
            <button className="icon-btn" onClick={() => setWeek(addDays(week, -7))}><ChevronLeft /></button>
            <button className="btn btn-ghost btn-sm" onClick={() => setWeek(mondayOf(t))}>Hoy</button>
            <button className="icon-btn" onClick={() => setWeek(addDays(week, 7))}><ChevronRight /></button>
          </div>
          <button className="btn btn-primary" onClick={() => setBook(t)}><CalendarPlus /> Agendar</button>
        </>} />
      <div className="week">
        {days.map((d) => {
          const di = items.filter((a) => a.startsAt.slice(0, 10) === d).sort((a, b) => a.startsAt.localeCompare(b.startsAt))
          return (
            <div key={d} className={clsx('day-col', d === t && 'today')}>
              <div className="day-head">
                <strong style={{ textTransform: 'capitalize' }}>{dayLabel(d)}</strong>
                <button className="icon-btn" title="Agendar este día" onClick={() => setBook(d)}><CalendarPlus /></button>
              </div>
              {di.length === 0 && <div className="hand" style={{ fontSize: 17, color: 'var(--ink-3)', opacity: .7 }}>libre</div>}
              {di.map((a) => (
                <div key={a.id} className={clsx('slot', a.status)} onClick={() => setOpen(a)}>
                  <b>{time(a.startsAt)} · {a.patientName.split(' ').slice(0, 2).join(' ')}</b>
                  <span className="muted">{a.therapistName ?? 'Sin terapeuta'}</span>
                  {profile?.employeeId === a.therapistId && <span className="hand" style={{ fontSize: 15, marginLeft: 6 }}>tuyo</span>}
                </div>
              ))}
            </div>
          )
        })}
      </div>
      {book && <BookForm day={book} staff={staff.data ?? []} onClose={() => setBook(null)} onSaved={list.reload} />}
      {open && <AppointmentModal a={open} onClose={() => setOpen(null)} onSaved={list.reload} />}
    </>
  )
}

function BookForm({ day, staff, onClose, onSaved }: { day: string; staff: StaffView[]; onClose: () => void; onSaved: () => void }) {
  const toast = useToast()
  const [q, setQ] = useState('')
  const [results, setResults] = useState<Patient[]>([])
  const [patient, setPatient] = useState<Patient | null>(null)
  const [therapistId, setTherapistId] = useState('')
  const [d, setD] = useState(day)
  const [hour, setHour] = useState('09:00')
  const [duration, setDuration] = useState(45)
  const [notes, setNotes] = useState('')
  const search = async () => { try { setResults(await api.get<Patient[]>('/clinical/patients', { q })) } catch (e) { toast.err(e) } }
  const save = async () => {
    try {
      const r = await api.post<AgendaItem>('/clinical/appointments', { patientId: patient!.id, therapistId: therapistId ? Number(therapistId) : null, startsAt: `${d}T${hour}:00`, durationMin: duration, notes })
      if (r.status === 'BLOQUEADA') toast.err(new Error(r.blockReason ?? 'Cita bloqueada'))
      else toast.ok('Cita agendada. Recuérdale llegar 10 minutos antes 🙂')
      onSaved(); onClose()
    } catch (e) { toast.err(e) }
  }
  return (
    <Modal title="Agendar cita" onClose={onClose} footer={<><button className="btn btn-ghost" onClick={onClose}>Cancelar</button><button className="btn btn-primary" disabled={!patient} onClick={save}>Agendar</button></>}>
      <div className="stack">
        {!patient ? (
          <>
            <div className="row"><input className="input" placeholder="DNI o nombre del paciente" value={q} onChange={(e) => setQ(e.target.value)} onKeyDown={(e) => e.key === 'Enter' && search()} autoFocus /><button className="btn btn-ghost" onClick={search}>Buscar</button></div>
            {results.map((p) => (
              <button key={p.id} className="demo-user" onClick={() => setPatient(p)}>
                <b>{p.firstName} {p.lastName}</b> <span className="small muted">DNI {p.dni}</span>
                {!p.enabledForTreatment && <span className="badge b-amber" style={{ marginLeft: 8 }}>sin paquete</span>}
                {p.hasDebtBlock && <span className="badge b-red" style={{ marginLeft: 8 }}>deuda vencida</span>}
              </button>
            ))}
          </>
        ) : (
          <div className="note teal spread"><span><b>{patient.firstName} {patient.lastName}</b> · DNI {patient.dni}</span><button className="btn btn-sm btn-ghost" onClick={() => setPatient(null)}>Cambiar</button></div>
        )}
        <div className="grid g3">
          <Field label="Fecha"><input type="date" className="input" value={d} onChange={(e) => setD(e.target.value)} /></Field>
          <Field label="Hora"><input type="time" className="input" step={900} value={hour} onChange={(e) => setHour(e.target.value)} /></Field>
          <Field label="Duración"><select className="input" value={duration} onChange={(e) => setDuration(Number(e.target.value))}>{[30, 45, 60, 90].map((m) => <option key={m} value={m}>{m} min</option>)}</select></Field>
        </div>
        <Field label="Terapeuta"><select className="input" value={therapistId} onChange={(e) => setTherapistId(e.target.value)}><option value="">Asignar después</option>{staff.map((s) => <option key={s.id} value={s.id}>{s.fullName}</option>)}</select></Field>
        <Field label="Notas" hint="opcional"><input className="input" value={notes} onChange={(e) => setNotes(e.target.value)} /></Field>
      </div>
    </Modal>
  )
}

function AppointmentModal({ a, onClose, onSaved }: { a: AgendaItem; onClose: () => void; onSaved: () => void }) {
  const toast = useToast()
  const set = async (status: string) => {
    try { await api.patch(`/clinical/appointments/${a.id}/status`, { status }); toast.ok('Cita actualizada'); onSaved(); onClose() } catch (e) { toast.err(e) }
  }
  return (
    <Modal title={a.patientName} subtitle={`${new Date(a.startsAt).toLocaleString('es-PE', { dateStyle: 'full', timeStyle: 'short' })} · ${a.durationMin} min`} onClose={onClose}
      footer={a.status !== 'BLOQUEADA' && <>
        {a.status !== 'CANCELADA' && <button className="btn btn-ghost" onClick={() => set('CANCELADA')}>Cancelar cita</button>}
        {a.status !== 'PROGRAMADA' && <button className="btn btn-ghost" onClick={() => set('PROGRAMADA')}>Reprogramar como pendiente</button>}
        {a.status === 'PROGRAMADA' && <button className="btn btn-primary" onClick={() => set('ATENDIDA')}>Marcar atendida</button>}
      </>}>
      <dl className="kv">
        <dt>DNI</dt><dd>{a.patientDni}</dd>
        <dt>Terapeuta</dt><dd>{a.therapistName ?? '—'}</dd>
        <dt>Estado</dt><dd><Status value={a.status} /></dd>
        {a.notes && <><dt>Notas</dt><dd>{a.notes}</dd></>}
      </dl>
      {a.blockReason && <div className="note red" style={{ marginTop: 14 }}>{a.blockReason}</div>}
    </Modal>
  )
}
