import { Link } from 'react-router-dom'
import { Area, AreaChart, CartesianGrid, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts'
import {
  AlarmClock, ArrowDownRight, ArrowUpRight, CalendarDays, CheckCircle2, Coins, HandCoins, PackagePlus, ReceiptText, Sparkles,
  TrendingUp, UserPlus, Users, Wallet,
} from 'lucide-react'
import { api } from '../api/client'
import type { ActivityItem, AgendaItem, DailySummary, Dashboard, TodayRow } from '../api/types'
import { Empty, Loading, Stat, Status, useLoad } from '../components/ui'
import { useAuth } from '../lib/auth'
import { dateShort, greeting, methodLabel, soles, time, todayISO } from '../lib/format'

export default function Home() {
  const { profile, can } = useAuth()
  const g = greeting(profile!.displayName)
  const today = new Date().toLocaleDateString('es-PE', { weekday: 'long', day: 'numeric', month: 'long' })
  return (
    <>
      <div className="page-head">
        <div>
          <div className="eyebrow">{today}</div>
          <h1>{g.hello} <span className="hand" style={{ fontSize: 34 }}>☀</span></h1>
          <p>{g.line}</p>
        </div>
        <div className="row wrap">
          {can('VENTAS') && <Link className="btn btn-accent" to="/ventas"><PackagePlus /> Nueva venta</Link>}
          {can('CAJA') && <Link className="btn btn-ghost" to="/caja"><Wallet /> Caja del día</Link>}
        </div>
      </div>
      {can('REPORTES') ? <ManagerHome /> : can('CAJA') ? <CashierHome /> : <ClinicalHome />}
    </>
  )
}

function ManagerHome() {
  const { sede } = useAuth()
  const { data: d } = useLoad(() => api.get<Dashboard>('/reports/dashboard'), [sede])
  const { data: feed } = useLoad(() => api.get<ActivityItem[]>('/reports/activity'), [sede])
  const { data: team } = useLoad(() => api.get<TodayRow[]>('/personal/attendance/today'), [sede])
  if (!d) return <Loading rows={6} />
  const delta = d.incomeLastMonthSamePeriod > 0 ? ((d.incomeMonth - d.incomeLastMonthSamePeriod) / d.incomeLastMonthSamePeriod) * 100 : 0
  const late = team?.filter((t) => t.status === 'TARDE' || t.status === 'SIN_MARCA').length ?? 0
  const present = team?.filter((t) => ['PRESENTE', 'TARDE', 'SALIO'].includes(t.status)).length ?? 0
  return (
    <div className="stack">
      <div className="grid g4">
        <Stat label="Ingresos de hoy" icon={<Coins size={14} />} value={soles(d.incomeToday)} foot={`${d.salesToday} paquete(s) vendidos · egresos ${soles(d.outflowToday)}`} />
        <Stat label="Ingresos del mes" icon={<TrendingUp size={14} />} tone="var(--sol-soft)" value={soles(d.incomeMonth)}
          foot={<span className={delta >= 0 ? 'trend-up' : 'trend-down'}>{delta >= 0 ? <ArrowUpRight size={13} /> : <ArrowDownRight size={13} />} {Math.abs(delta).toFixed(1)}% vs. mismo tramo del mes pasado</span>} />
        <Stat label="Pacientes nuevos (mes)" icon={<UserPlus size={14} />} tone="var(--terracota-soft)" value={d.newPatientsMonth} foot={`${d.salesMonth} paquetes vendidos este mes`} />
        <Stat label="Por cobrar" icon={<HandCoins size={14} />} tone="var(--rojo-soft)" value={soles(d.outstandingDebt)} foot="Saldo vivo de cuotas pendientes" />
      </div>

      <div className="grid g3">
        <div className="card span2">
          <div className="card-head">
            <h2>Últimos 14 días</h2>
            <span className="hand">¿cómo va la semana?</span>
          </div>
          <div style={{ height: 250 }}>
            <ResponsiveContainer>
              <AreaChart data={d.last14} margin={{ left: 0, right: 8, top: 8 }}>
                <defs>
                  <linearGradient id="gIn" x1="0" y1="0" x2="0" y2="1">
                    <stop offset="0%" stopColor="#2b7a73" stopOpacity={0.35} />
                    <stop offset="100%" stopColor="#2b7a73" stopOpacity={0} />
                  </linearGradient>
                </defs>
                <CartesianGrid stroke="#ece4d7" vertical={false} />
                <XAxis dataKey="date" tickFormatter={dateShort} tick={{ fontSize: 12, fill: '#7b8684' }} axisLine={false} tickLine={false} />
                <YAxis tickFormatter={(v) => `S/${Math.round(v / 100) / 10}k`} tick={{ fontSize: 12, fill: '#7b8684' }} axisLine={false} tickLine={false} width={52} />
                <Tooltip formatter={(v: number) => soles(v)} labelFormatter={(l) => dateShort(l as string)} contentStyle={{ borderRadius: 12, border: '1px solid #e4dccf' }} />
                <Area type="monotone" dataKey="income" name="Ingresos" stroke="#1f5e59" strokeWidth={2.5} fill="url(#gIn)" />
              </AreaChart>
            </ResponsiveContainer>
          </div>
        </div>
        <div className="card">
          <div className="card-head"><h2>Sedes este mes</h2></div>
          <div className="stack">
            {d.branchesMonth.map((b) => {
              const max = Math.max(...d.branchesMonth.map((x) => x.inflow), 1)
              return (
                <div key={b.sedeId}>
                  <div className="spread small"><b>{b.sedeName}</b><span className="num">{soles(b.inflow)}</span></div>
                  <div className="progress" style={{ marginTop: 6 }}><div style={{ width: `${(b.inflow / max) * 100}%` }} /></div>
                  <div className="small muted" style={{ marginTop: 4 }}>{b.sales} paquetes · egresos {soles(b.outflow)}</div>
                </div>
              )
            })}
          </div>
        </div>
      </div>

      <div className="grid g2">
        <div className="card">
          <div className="card-head">
            <h2><Users size={18} /> El equipo hoy</h2>
            <span className="small muted">{present} presentes{late ? ` · ${late} por revisar` : ''}</span>
          </div>
          {!team ? <Loading /> : team.length === 0 ? <Empty title="Hoy no hay turnos" /> : (
            <ul className="feed">
              {team.slice(0, 8).map((t) => (
                <li key={t.employeeId}>
                  <div style={{ flex: 1 }}>
                    <div className="cell-title">{t.employeeName}</div>
                    <div className="cell-sub">{t.branchName} · turno {t.shift}{t.clockIn ? ` · entró ${time(t.clockIn)}` : ''}</div>
                  </div>
                  <Status value={t.status} />
                </li>
              ))}
            </ul>
          )}
          <Link to="/asistencia" className="small">Ver asistencia completa →</Link>
        </div>
        <ActivityCard items={feed} />
      </div>
    </div>
  )
}

const feedIcon: Record<string, [JSX.Element, string, string]> = {
  sale: [<PackagePlus />, 'var(--misti-soft)', 'var(--misti)'],
  installment: [<CheckCircle2 />, 'var(--verde-soft)', 'var(--verde)'],
  outflow: [<ReceiptText />, 'var(--terracota-soft)', 'var(--terracota)'],
  tardiness: [<AlarmClock />, 'var(--sol-soft)', '#9a6b13'],
  exception: [<CalendarDays />, 'var(--azul-soft)', 'var(--azul)'],
}

function ActivityCard({ items }: { items: ActivityItem[] | null }) {
  return (
    <div className="card">
      <div className="card-head"><h2><Sparkles size={18} /> Lo último en las sedes</h2><span className="small muted">en vivo</span></div>
      {!items ? <Loading /> : items.length === 0
        ? <Empty title="Todo tranquilo por ahora" text="Aquí aparecerán ventas, cobros, salidas de caja y alertas del equipo apenas ocurran." />
        : (
          <ul className="feed">
            {items.slice(0, 8).map((i, k) => {
              const [ic, bg, fg] = feedIcon[i.kind] ?? feedIcon.sale
              return (
                <li key={k}>
                  <div className="f-ic" style={{ background: bg, color: fg }}>{ic}</div>
                  <div style={{ flex: 1 }}>
                    <div style={{ fontWeight: 600 }}>{i.title}</div>
                    <div className="cell-sub">{i.detail}</div>
                  </div>
                  <span className="small muted">{time(i.at)}</span>
                </li>
              )
            })}
          </ul>
        )}
    </div>
  )
}

function CashierHome() {
  const { sede } = useAuth()
  const { data: s } = useLoad(() => api.get<DailySummary>('/payments/cash/summary'), [sede])
  return (
    <div className="stack">
      {!s ? <Loading /> : (
        <div className="grid g4">
          <Stat label="Entró hoy" icon={<ArrowUpRight size={14} />} value={soles(s.totalInflow)} foot={`${s.movements} movimientos`} />
          <Stat label="Salió hoy" icon={<ArrowDownRight size={14} />} tone="var(--terracota-soft)" value={soles(s.totalOutflow)} />
          <Stat label="Efectivo en caja" icon={<Wallet size={14} />} tone="var(--sol-soft)" value={soles(s.cashInDrawer)} foot="Debe coincidir con el cajón al cerrar" />
          <Stat label="Por Yape / Plin" icon={<Coins size={14} />} tone="var(--azul-soft)"
            value={soles(s.byMethod.filter((m) => m.method === 'YAPE' || m.method === 'PLIN').reduce((a, m) => a + m.net, 0))}
            foot={s.byMethod.filter((m) => m.inflow > 0).map((m) => methodLabel[m.method]).join(' · ') || 'Sin cobros aún'} />
        </div>
      )}
      <TodayAgenda />
    </div>
  )
}

function ClinicalHome() {
  return <TodayAgenda mine />
}

function TodayAgenda({ mine }: { mine?: boolean }) {
  const { profile, sede } = useAuth()
  const t = todayISO()
  const { data } = useLoad(() => api.get<AgendaItem[]>('/clinical/appointments', { from: t, to: t }), [sede])
  const list = (data ?? []).filter((a) => !mine || !profile?.employeeId || a.therapistId === profile.employeeId)
  return (
    <div className="card">
      <div className="card-head">
        <h2><CalendarDays size={18} /> {mine ? 'Tus pacientes de hoy' : 'Agenda de hoy'}</h2>
        <Link to="/agenda" className="small">Abrir agenda →</Link>
      </div>
      {!data ? <Loading /> : list.length === 0 ? <Empty title="Agenda libre" text="No hay citas para hoy. Buen momento para ordenar fichas." /> : (
        <div className="table-wrap">
          <table>
            <thead><tr><th>Hora</th><th>Paciente</th><th>Terapeuta</th><th>Estado</th></tr></thead>
            <tbody>
              {list.map((a) => (
                <tr key={a.id}>
                  <td className="num" style={{ fontWeight: 700 }}>{time(a.startsAt)}</td>
                  <td><div className="cell-title">{a.patientName}</div><div className="cell-sub">DNI {a.patientDni}</div></td>
                  <td>{a.therapistName ?? <span className="muted">Por asignar</span>}</td>
                  <td><Status value={a.status} />{a.blockReason && <div className="cell-sub">{a.blockReason}</div>}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  )
}
