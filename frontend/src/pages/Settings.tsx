import { useState } from 'react'
import { Building2, Pencil, Plus, ShieldCheck, Trash2 } from 'lucide-react'
import { api, ApiMessage } from '../api/client'
import type { Branch, Role } from '../api/types'
import { Confirm, Field, Loading, Modal, PageHead, Tabs, useLoad, useToast } from '../components/ui'
import { useAuth } from '../lib/auth'

/** EDU-0006 · Sedes (IGU-PER-0004..0006) y roles con permisos por módulo (IGU-PER-0001/0002). */
export default function Settings() {
  const [tab, setTab] = useState<'roles' | 'branches'>('roles')
  return (
    <>
      <PageHead eyebrow="Configuración" title="Sedes y roles" text="Quién puede ver qué. Los roles con alcance global (gerencia) ven las tres sedes; el resto solo la suya." />
      <div style={{ marginBottom: 16 }}>
        <Tabs value={tab} onChange={setTab} items={[{ value: 'roles', label: 'Roles y permisos', icon: <ShieldCheck /> }, { value: 'branches', label: 'Sedes', icon: <Building2 /> }]} />
      </div>
      {tab === 'roles' ? <Roles /> : <Branches />}
    </>
  )
}

const short: Record<string, string> = { CAJA: 'Caja', VENTAS: 'Ventas', COMISIONES: 'Comisiones', GASTOS_FIJOS: 'Gastos fijos', REPORTES: 'Reportes', EMPLEADOS: 'Personal', TURNOS: 'Turnos', INCIDENCIAS: 'Incidencias', CONFIGURACION: 'Config.', CLINICO: 'Clínico' }

function Roles() {
  const toast = useToast()
  const roles = useLoad(() => api.get<Role[]>('/personal/roles'), [])
  const perms = useLoad(() => api.get<{ code: string; label: string }[]>('/personal/permissions'), [])
  const [edit, setEdit] = useState<Role | 'new' | null>(null)
  const [del, setDel] = useState<Role | null>(null)
  if (roles.loading || !perms.data) return <Loading />
  return (
    <>
      <div className="card">
        <div className="card-head"><h2>Matriz de permisos</h2><button className="btn btn-primary btn-sm" onClick={() => setEdit('new')}><Plus /> Nuevo rol</button></div>
        <div className="table-wrap">
          <table className="matrix">
            <thead><tr><th>Rol</th>{perms.data.map((p) => <th key={p.code} title={p.label} style={{ textAlign: 'center', fontSize: 10 }}>{short[p.code] ?? p.code}</th>)}<th>Alcance</th><th /></tr></thead>
            <tbody>
              {roles.data?.map((r) => {
                const list = r.permissionsCsv.split(',')
                return (
                  <tr key={r.id} style={{ opacity: r.active ? 1 : .5 }}>
                    <td><div className="cell-title">{r.name}</div>{r.systemRole && <div className="cell-sub">rol del sistema</div>}</td>
                    {perms.data!.map((p) => <td key={p.code} style={{ textAlign: 'center' }}>{list.includes(p.code) ? <span className="dot" style={{ background: 'var(--misti)', width: 10, height: 10 }} /> : <span className="dot" style={{ background: 'var(--line)' }} />}</td>)}
                    <td>{r.allBranches ? <span className="badge b-terra">Todas las sedes</span> : <span className="badge b-gray">Su sede</span>}</td>
                    <td className="right" style={{ whiteSpace: 'nowrap' }}>
                      <button className="icon-btn" onClick={() => setEdit(r)}><Pencil /></button>
                      {!r.systemRole && r.active && <button className="icon-btn danger" onClick={() => setDel(r)}><Trash2 /></button>}
                    </td>
                  </tr>
                )
              })}
            </tbody>
          </table>
        </div>
      </div>
      {edit && <RoleForm role={edit === 'new' ? null : edit} perms={perms.data} onClose={() => setEdit(null)} onSaved={roles.reload} />}
      {del && <Confirm code="IGU-PER-0002" danger title={`¿Inhabilitar el rol ${del.name}?`} message="Los usuarios con este rol perderán acceso hasta que se les asigne otro." onClose={() => setDel(null)}
        onConfirm={async () => { try { const r = await api.del<ApiMessage>(`/personal/roles/${del.id}`); toast.ok(r.message, r.code); roles.reload() } catch (e) { toast.err(e); throw e } }} />}
    </>
  )
}

function RoleForm({ role, perms, onClose, onSaved }: { role: Role | null; perms: { code: string; label: string }[]; onClose: () => void; onSaved: () => void }) {
  const toast = useToast()
  const [name, setName] = useState(role?.name ?? '')
  const [sel, setSel] = useState<string[]>(role?.permissionsCsv.split(',').filter(Boolean) ?? [])
  const [all, setAll] = useState(role?.allBranches ?? false)
  const save = async () => {
    try {
      const body = { name, permissions: sel, allBranches: all }
      const r = role ? await api.put<ApiMessage>(`/personal/roles/${role.id}`, body) : await api.post<ApiMessage>('/personal/roles', body)
      toast.ok(r.message, r.code); onSaved(); onClose()
    } catch (e) { toast.err(e) }
  }
  return (
    <Modal wide code="IGU-PER-0001" title={role ? 'Editar rol' : 'Nuevo rol'} onClose={onClose}
      footer={<><button className="btn btn-ghost" onClick={onClose}>Cancelar</button><button className="btn btn-primary" disabled={!name || !sel.length} onClick={save}>Guardar rol</button></>}>
      <div className="stack">
        <Field label="Nombre del rol"><input className="input" value={name} onChange={(e) => setName(e.target.value)} /></Field>
        <div className="grid g2">
          {perms.map((p) => {
            const on = sel.includes(p.code)
            return (
              <label key={p.code} className={`check ${on ? 'on' : ''}`}>
                <input type="checkbox" checked={on} onChange={() => setSel(on ? sel.filter((x) => x !== p.code) : [...sel, p.code])} />
                <div><b>{p.label}</b><div className="small muted">{p.code}</div></div>
              </label>
            )
          })}
        </div>
        <label className={`check ${all ? 'on' : ''}`}><input type="checkbox" checked={all} onChange={(e) => setAll(e.target.checked)} />
          <div><b>Ve todas las sedes</b><div className="small muted">Solo para gerencia o coordinación general.</div></div></label>
      </div>
    </Modal>
  )
}

function Branches() {
  const toast = useToast()
  const { branches } = useAuth()
  const list = useLoad(() => api.get<Branch[]>('/personal/branches'), [])
  const [edit, setEdit] = useState<Branch | 'new' | null>(null)
  const [del, setDel] = useState<Branch | null>(null)
  const data = list.data ?? branches
  return (
    <>
      <div className="grid g3">
        {data.map((b) => (
          <div key={b.id} className="card" style={{ opacity: b.active ? 1 : .55 }}>
            <div className="spread"><h2>{b.name}</h2>{b.active ? <span className="badge b-green">Operativa</span> : <span className="badge b-gray">De baja</span>}</div>
            <p className="muted" style={{ margin: '8px 0 4px' }}>{b.address}</p>
            <div className="small">{b.hoursOfOperation}</div>
            <div className="row" style={{ marginTop: 12 }}>
              <button className="btn btn-sm btn-ghost" onClick={() => setEdit(b)}><Pencil /> Editar</button>
              {b.active && <button className="btn btn-sm btn-ghost" onClick={() => setDel(b)}>Dar de baja</button>}
            </div>
          </div>
        ))}
        <button className="card" style={{ border: '2px dashed var(--line-2)', background: 'transparent', cursor: 'pointer', minHeight: 150 }} onClick={() => setEdit('new')}>
          <Plus /><div className="hand" style={{ fontSize: 22 }}>¿una nueva sede?</div>
        </button>
      </div>
      {edit && <BranchForm row={edit === 'new' ? null : edit} onClose={() => setEdit(null)} onSaved={list.reload} />}
      {del && <Confirm code="IGU-PER-0004" danger title={`¿Dar de baja la sede ${del.name}?`} message="Sus registros históricos se mantienen. No podrá recibir nuevos turnos ni ventas." onClose={() => setDel(null)}
        onConfirm={async () => { try { const r = await api.del<ApiMessage>(`/personal/branches/${del.id}`); toast.ok(r.message, r.code); list.reload() } catch (e) { toast.err(e); throw e } }} />}
    </>
  )
}

function BranchForm({ row, onClose, onSaved }: { row: Branch | null; onClose: () => void; onSaved: () => void }) {
  const toast = useToast()
  const [f, setF] = useState({ name: row?.name ?? '', address: row?.address ?? '', hoursOfOperation: row?.hoursOfOperation ?? 'L-V 7:00-21:00 · S 8:00-14:00' })
  const save = async () => {
    try { const r = row ? await api.put<ApiMessage>(`/personal/branches/${row.id}`, f) : await api.post<ApiMessage>('/personal/branches', f); toast.ok(r.message, r.code); onSaved(); onClose() }
    catch (e) { toast.err(e) }
  }
  return (
    <Modal code={row ? 'IGU-PER-0006' : 'IGU-PER-0005'} title={row ? 'Editar sede' : 'Nueva sede'} onClose={onClose}
      footer={<><button className="btn btn-ghost" onClick={onClose}>Cancelar</button><button className="btn btn-primary" disabled={!f.name} onClick={save}>Guardar</button></>}>
      <div className="stack">
        <Field label="Nombre"><input className="input" value={f.name} onChange={(e) => setF({ ...f, name: e.target.value })} /></Field>
        <Field label="Dirección"><input className="input" value={f.address} onChange={(e) => setF({ ...f, address: e.target.value })} /></Field>
        <Field label="Horario de atención"><input className="input" value={f.hoursOfOperation} onChange={(e) => setF({ ...f, hoursOfOperation: e.target.value })} /></Field>
      </div>
    </Modal>
  )
}
