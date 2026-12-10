import { ReactNode, useState } from 'react'
import { NavLink, useLocation } from 'react-router-dom'
import clsx from 'clsx'
import {
  BarChart3, Building2, CalendarClock, CalendarDays, FileSpreadsheet, Fingerprint, HandCoins, Home,
  Landmark, LogOut, Menu, PackagePlus, PieChart, Plane, ShieldCheck, Stethoscope, Users, Wallet,
} from 'lucide-react'
import { useAuth } from '../lib/auth'
import { colorFor, initials } from '../lib/format'
import { MistiMark } from './Misti'

type Item = { to: string; label: string; icon: ReactNode; perms: string[] }
const groups: { title: string; items: Item[] }[] = [
  { title: 'Día a día', items: [
    { to: '/', label: 'Inicio', icon: <Home />, perms: [] },
    { to: '/caja', label: 'Caja del día', icon: <Wallet />, perms: ['CAJA'] },
    { to: '/ventas', label: 'Paquetes y cuotas', icon: <PackagePlus />, perms: ['VENTAS'] },
    { to: '/agenda', label: 'Agenda', icon: <CalendarDays />, perms: ['CLINICO', 'VENTAS'] },
    { to: '/pacientes', label: 'Pacientes', icon: <Stethoscope />, perms: ['CLINICO', 'VENTAS'] },
  ] },
  { title: 'Finanzas', items: [
    { to: '/comisiones', label: 'Comisiones', icon: <HandCoins />, perms: ['COMISIONES'] },
    { to: '/gastos-fijos', label: 'Gastos fijos', icon: <Landmark />, perms: ['GASTOS_FIJOS'] },
  ] },
  { title: 'Equipo', items: [
    { to: '/personal', label: 'Personal', icon: <Users />, perms: ['EMPLEADOS'] },
    { to: '/turnos', label: 'Turnos', icon: <CalendarClock />, perms: ['TURNOS'] },
    { to: '/asistencia', label: 'Asistencia', icon: <Fingerprint />, perms: ['TURNOS'] },
    { to: '/incidencias', label: 'Permisos y vacaciones', icon: <Plane />, perms: ['INCIDENCIAS'] },
  ] },
  { title: 'Gerencia', items: [
    { to: '/reportes', label: 'Reportes mensuales', icon: <FileSpreadsheet />, perms: ['REPORTES'] },
    { to: '/estadisticas', label: 'Estadísticas', icon: <BarChart3 />, perms: ['REPORTES'] },
    { to: '/consulta', label: 'Consulta personalizada', icon: <PieChart />, perms: ['REPORTES'] },
    { to: '/configuracion', label: 'Sedes y roles', icon: <ShieldCheck />, perms: ['CONFIGURACION'] },
  ] },
]

const quotes = [
  'Cada sesión cuenta. Gracias por cuidar a nuestros pacientes.',
  'Un paciente que vuelve a caminar es la mejor métrica.',
  'Pequeños avances, todos los días.',
  'Detrás de cada cifra hay una persona recuperándose.',
]

export default function Layout({ children }: { children: ReactNode }) {
  const { profile, logout, can, branches, sede, setSede, branchName } = useAuth()
  const [open, setOpen] = useState(false)
  const loc = useLocation()
  const quote = quotes[new Date().getDate() % quotes.length]
  if (!profile) return null

  return (
    <div className="shell">
      <aside className={clsx('sidebar', open && 'open')} onClick={() => setOpen(false)}>
        <a className="brand" href="/">
          <MistiMark />
          <div>
            <div className="brand-name">OmVital</div>
            <div className="brand-sub">Fisioterapia · Arequipa</div>
          </div>
        </a>
        {groups.map((g) => {
          const visible = g.items.filter((i) => i.perms.length === 0 || can(...i.perms))
          if (!visible.length) return null
          return (
            <nav className="nav-group" key={g.title}>
              <div className="nav-title">{g.title}</div>
              {visible.map((i) => (
                <NavLink key={i.to} to={i.to} end={i.to === '/'} className={({ isActive }) => clsx('nav-link', isActive && 'active')}>
                  {i.icon}{i.label}
                </NavLink>
              ))}
            </nav>
          )
        })}
        <div className="sidebar-foot">
          <div className="hand">nota del día</div>
          {quote}
        </div>
      </aside>

      <div className="main">
        <header className="topbar">
          <div className="row">
            <button className="icon-btn menu-btn" onClick={() => setOpen(true)} aria-label="Menú"><Menu /></button>
            {profile.allBranches ? (
              <div className="row">
                <Building2 size={17} className="muted" />
                <select className="input sede-select" value={sede ?? ''} onChange={(e) => setSede(e.target.value ? Number(e.target.value) : null)}
                  aria-label="Sede activa">
                  <option value="">Todas las sedes</option>
                  {branches.filter((b) => b.active).map((b) => <option key={b.id} value={b.id}>{b.name}</option>)}
                </select>
              </div>
            ) : (
              <span className="badge b-teal"><Building2 size={12} /> Sede {branchName(profile.sedeId)}</span>
            )}
          </div>
          <div className="row">
            <div className="right" style={{ lineHeight: 1.2 }}>
              <div style={{ fontWeight: 600 }}>{profile.displayName}</div>
              <div className="small muted">{profile.role}</div>
            </div>
            <div className="avatar" style={{ background: colorFor(profile.displayName) }}>{initials(profile.displayName)}</div>
            <button className="icon-btn" title="Cerrar sesión" onClick={logout}><LogOut /></button>
          </div>
        </header>
        <main className="content" key={loc.pathname}>{children}</main>
      </div>
    </div>
  )
}


