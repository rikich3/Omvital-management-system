import { useState } from 'react'
import { FileUp, Paperclip, Pencil, Plus, UserMinus } from 'lucide-react'
import { api, ApiMessage, tokenStore } from '../api/client'
import type { EmployeeRow, Role } from '../api/types'
import { Confirm, Empty, Field, Loading, Modal, PageHead, useLoad, useToast } from '../components/ui'
import { useAuth } from '../lib/auth'
import { colorFor, contractLabel, initials, typeLabel } from '../lib/format'

interface Spec { id: number; name: string }

/** EDU-0007 · IGU-PER-0001 a IGU-PER-0004. */
export default function Employees() {
  const toast = useToast()
  const [q, setQ] = useState('')
  const [showInactive, setShowInactive] = useState(false)
  const [edit, setEdit] = useState<EmployeeRow | 'new' | null>(null)
  const [off, setOff] = useState<EmployeeRow | null>(null)
  const list = useLoad(() => api.get<EmployeeRow[]>('/personal/employees'), [])
  const rows = (list.data ?? []).filter((e) => (showInactive || e.active) && `${e.fullName} ${e.idNumber} ${e.roleName}`.toLowerCase().includes(q.toLowerCase()))

  const viewCert = async (e: EmployeeRow) => {
    const res = await fetch(`/api/personal/employees/${e.id}/certificate`, { headers: { Authorization: `Bearer ${tokenStore.get()}` } })
    if (!res.ok) { toast.err(new Error('No se pudo abrir el certificado')); return }
    window.open(URL.createObjectURL(await res.blob()), '_blank')
  }

  return (
    <>
      <PageHead eyebrow="Equipo · EDU-0007" title="Personal" text="Fisioterapeutas, técnicos, practicantes y el equipo administrativo de las tres sedes."
        actions={<button className="btn btn-primary" onClick={() => setEdit('new')} data-igu="IGU-PER-0001"><Plus /> Registrar empleado</button>} />
      <div className="card row wrap" style={{ marginBottom: 16 }}>
        <input className="input" style={{ maxWidth: 360 }} placeholder="Buscar por nombre, DNI o rol…" value={q} onChange={(e) => setQ(e.target.value)} />
        <label className="row small" style={{ cursor: 'pointer' }}><input type="checkbox" checked={showInactive} onChange={(e) => setShowInactive(e.target.checked)} /> Mostrar inactivos</label>
      </div>
      {list.loading ? <Loading /> : rows.length === 0 ? <Empty /> : (
        <div className="grid g3">
          {rows.map((e) => (
            <div key={e.id} className="card" style={{ opacity: e.active ? 1 : .55 }}>
              <div className="row" style={{ alignItems: 'flex-start' }}>
                <div className="avatar" style={{ background: colorFor(e.fullName), width: 46, height: 46 }}>{initials(e.fullName)}</div>
                <div style={{ flex: 1, minWidth: 0 }}>
                  <div className="cell-title">{e.fullName}</div>
                  <div className="cell-sub">{typeLabel[e.employeeType] ?? e.employeeType} · {e.branchName}</div>
                  <div className="row wrap" style={{ gap: 4, marginTop: 8 }}>
                    <span className="badge b-teal">{e.roleName}</span>
                    {!e.active && <span className="badge b-gray">Inactivo</span>}
                    {e.specializations.map((s) => <span key={s} className="badge b-terra">{s}</span>)}
                  </div>
                </div>
              </div>
              <hr className="divider" style={{ margin: '14px 0 10px' }} />
              <div className="small muted">{contractLabel[e.contractType] ?? e.contractType} · {({ MANANA: 'Turno mañana', TARDE: 'Turno tarde', COMPLETO: 'Tiempo completo' } as Record<string, string>)[e.scheduleLabel] ?? (e.scheduleLabel || 'Horario por definir')}</div>
              <div className="small muted">{e.phone} {e.email && `· ${e.email}`}</div>
              <div className="spread" style={{ marginTop: 10 }}>
                <span className="small">{e.username ? <>usuario <b>{e.username}</b></> : <span className="muted">sin acceso al sistema</span>}</span>
                <div className="row" style={{ gap: 2 }}>
                  {e.hasCertificate && <button className="icon-btn" title="Ver certificado" onClick={() => viewCert(e)}><Paperclip /></button>}
                  <button className="icon-btn" title="Editar" onClick={() => setEdit(e)} data-igu="IGU-PER-0003"><Pencil /></button>
                  {e.active && <button className="icon-btn danger" title="Dar de baja" onClick={() => setOff(e)}><UserMinus /></button>}
                </div>
              </div>
            </div>
          ))}
        </div>
      )}
      {edit && <EmployeeForm row={edit === 'new' ? null : edit} onClose={() => setEdit(null)} onSaved={list.reload} />}
      {off && <Confirm danger title={`¿Dar de baja a ${off.fullName.split(' ')[0]}?`} confirmText="Dar de baja"
        message="Se desactiva su acceso y sus turnos futuros, y se libera su agenda clínica. Su historial (asistencias, sesiones) se conserva."
        onClose={() => setOff(null)}
        onConfirm={async () => { try { const r = await api.del<ApiMessage>(`/personal/employees/${off.id}`); toast.ok(r.message, r.code); list.reload() } catch (e) { toast.err(e); throw e } }} />}
    </>
  )
}

function EmployeeForm({ row, onClose, onSaved }: { row: EmployeeRow | null; onClose: () => void; onSaved: () => void }) {
  const toast = useToast()
  const { branches } = useAuth()
  const roles = useLoad(() => api.get<Role[]>('/personal/roles'), [])
  const specs = useLoad(() => api.get<Spec[]>('/personal/employees/specializations'), [])
  const [f, setF] = useState({
    idNumber: row?.idNumber ?? '', firstName: row?.firstName ?? '', lastName: row?.lastName ?? '', phone: row?.phone ?? '', email: row?.email ?? '',
    address: row?.address ?? '', contractType: row?.contractType ?? 'PLANILLA', employeeType: row?.employeeType ?? 'FISIOTERAPEUTA',
    scheduleLabel: row?.scheduleLabel ?? '', roleId: row?.roleId ? String(row.roleId) : '', branchId: String(row?.branchId ?? branches[0]?.id ?? ''),
    specializationIds: row?.specializationIds ?? [] as number[], username: row?.username ?? '', password: '',
  })
  const [file, setFile] = useState<File | null>(null)
  const [busy, setBusy] = useState(false)
  const set = (k: string, v: unknown) => setF({ ...f, [k]: v })
  const save = async () => {
    setBusy(true)
    try {
      const body = { ...f, roleId: Number(f.roleId), branchId: Number(f.branchId), username: f.username || null, password: f.password || null }
      const r = row ? await api.put<ApiMessage>(`/personal/employees/${row.id}`, body) : await api.post<ApiMessage<number>>('/personal/employees', body)
      if (file) {
        const fd = new FormData(); fd.append('file', file)
        await api.post(`/personal/employees/${row ? row.id : Number(r.data)}/certificate`, fd)
      }
      toast.ok(r.message, r.code); onSaved(); onClose()
    } catch (e) { toast.err(e) } finally { setBusy(false) }
  }
  return (
    <Modal wide code={row ? 'IGU-PER-0003' : 'IGU-PER-0001'} title={row ? 'Editar empleado' : 'Registrar empleado'} onClose={onClose}
      footer={<><button className="btn btn-ghost" onClick={onClose}>Cancelar</button><button className="btn btn-primary" disabled={busy || !f.firstName || !f.roleId} onClick={save}>Guardar</button></>}>
      <div className="grid g3">
        <Field label="DNI / CE"><input className="input" value={f.idNumber} onChange={(e) => set('idNumber', e.target.value)} /></Field>
        <Field label="Nombres"><input className="input" value={f.firstName} onChange={(e) => set('firstName', e.target.value)} /></Field>
        <Field label="Apellidos"><input className="input" value={f.lastName} onChange={(e) => set('lastName', e.target.value)} /></Field>
        <Field label="Celular"><input className="input" value={f.phone} onChange={(e) => set('phone', e.target.value)} /></Field>
        <Field label="Correo"><input className="input" type="email" value={f.email} onChange={(e) => set('email', e.target.value)} /></Field>
        <Field label="Dirección"><input className="input" value={f.address} onChange={(e) => set('address', e.target.value)} /></Field>
        <Field label="Tipo de personal"><select className="input" value={f.employeeType} onChange={(e) => set('employeeType', e.target.value)}>{Object.entries(typeLabel).map(([k, v]) => <option key={k} value={k}>{v}</option>)}</select></Field>
        <Field label="Contrato"><select className="input" value={f.contractType} onChange={(e) => set('contractType', e.target.value)}>{Object.entries(contractLabel).map(([k, v]) => <option key={k} value={k}>{v}</option>)}</select></Field>
        <Field label="Horario referencial"><input className="input" value={f.scheduleLabel} placeholder="L-V 8:00-14:00" onChange={(e) => set('scheduleLabel', e.target.value)} /></Field>
        <Field label="Rol"><select className="input" value={f.roleId} onChange={(e) => set('roleId', e.target.value)}><option value="">Selecciona…</option>{roles.data?.filter((r) => r.active).map((r) => <option key={r.id} value={r.id}>{r.name}</option>)}</select></Field>
        <Field label="Sede principal"><select className="input" value={f.branchId} onChange={(e) => set('branchId', e.target.value)}>{branches.map((b) => <option key={b.id} value={b.id}>{b.name}</option>)}</select></Field>
        <Field label="Certificado (PDF)" hint="opcional">
          <label className="btn btn-ghost" style={{ justifyContent: 'flex-start' }}><FileUp /> {file ? file.name.slice(0, 22) : row?.hasCertificate ? 'Reemplazar' : 'Adjuntar'}
            <input type="file" accept="application/pdf" hidden onChange={(e) => setFile(e.target.files?.[0] ?? null)} /></label>
        </Field>
        <Field label="Especializaciones" className="span2" >
          <div className="chips">{specs.data?.map((s) => {
            const on = f.specializationIds.includes(s.id)
            return <button type="button" key={s.id} className={`chip ${on ? 'on' : ''}`} onClick={() => set('specializationIds', on ? f.specializationIds.filter((x) => x !== s.id) : [...f.specializationIds, s.id])}>{s.name}</button>
          })}</div>
        </Field>
        <div />
        <Field label="Usuario del sistema" hint="opcional"><input className="input" value={f.username} onChange={(e) => set('username', e.target.value)} placeholder="nombre.apellido" /></Field>
        <Field label={row?.username ? 'Nueva contraseña' : 'Contraseña'} hint={row?.username ? 'deja vacío para mantener' : 'mín. 8 caracteres'}><input className="input" type="password" value={f.password} onChange={(e) => set('password', e.target.value)} /></Field>
      </div>
    </Modal>
  )
}
