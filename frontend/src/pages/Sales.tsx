import { FormEvent, useEffect, useMemo, useState } from 'react'
import { Ban, CheckCircle2, CircleDollarSign, FileSignature, History, Loader2, PackagePlus, Search, Stethoscope, UserPlus } from 'lucide-react'
import { api, ApiError, ApiMessage } from '../api/client'
import type { Installment, PatientView, Referrer, Sale } from '../api/types'
import { Confirm, Empty, Field, Modal, PageHead, Status, Tabs, useToast } from '../components/ui'
import { date, methodLabel, soles } from '../lib/format'

interface Quote { patient: PatientView; evaluatedToday: boolean; igvRate: number; sameDayDiscount: number; minInitialPayment: number; currentDebt: number }
interface History { patient: PatientView; totalDebt: number; sales: Sale[] }

const PRESETS = [
  { name: 'Paquete 5 sesiones', sessions: 5, price: 320 },
  { name: 'Paquete 10 sesiones', sessions: 10, price: 600 },
  { name: 'Paquete 15 sesiones', sessions: 15, price: 850 },
  { name: 'Rehabilitación deportiva', sessions: 10, price: 900 },
  { name: 'Terapia neurológica 20 sesiones', sessions: 20, price: 1400 },
]

/** EDU-0002 · ENDPOINT-PAG-0001/0006/0007/0008 */
export default function Sales() {
  const toast = useToast()
  const [dni, setDni] = useState('')
  const [quote, setQuote] = useState<Quote | null>(null)
  const [notFound, setNotFound] = useState(false)
  const [tab, setTab] = useState<'sell' | 'history'>('sell')
  const [searching, setSearching] = useState(false)

  const search = async (e?: FormEvent, value = dni) => {
    e?.preventDefault()
    if (!/^\d{8}$/.test(value)) { toast.err(new ApiError(400, 'VAL-0400', 'El DNI debe tener 8 dígitos')); return }
    setSearching(true)
    setNotFound(false)
    try { setQuote(await api.get<Quote>('/payments/package-sales/quote', { dni: value })) }
    catch (err) {
      setQuote(null)
      if (err instanceof ApiError && err.code === 'MSG-PAG-0001') setNotFound(true); else toast.err(err)
    } finally { setSearching(false) }
  }

  return (
    <>
      <PageHead eyebrow="Ventas · EDU-0002" title="Paquetes y cuotas"
        text="Busca al paciente por DNI. El sistema calcula el IGV, aplica el descuento si se evaluó hoy y exige el abono mínimo." />

      <form className="card" onSubmit={search} style={{ marginBottom: 18 }}>
        <div className="row wrap">
          <div style={{ flex: 1, minWidth: 220 }}>
            <input className="input input-lg num" placeholder="DNI del paciente" maxLength={8} inputMode="numeric" value={dni}
              onChange={(e) => { const v = e.target.value.replace(/\D/g, ''); setDni(v); if (v.length === 8) search(undefined, v) }} autoFocus />
          </div>
          <button className="btn btn-primary" style={{ height: 52 }} disabled={searching}>{searching ? <Loader2 className="spin" /> : <Search />} Buscar</button>
        </div>
        {notFound && <NewPatientInline dni={dni} onCreated={() => search(undefined, dni)} />}
        {quote && (
          <div className="row wrap" style={{ marginTop: 16, gap: 18 }}>
            <div className="avatar" style={{ width: 46, height: 46, fontSize: 16 }}>{quote.patient.fullName.split(' ').map((x) => x[0]).slice(0, 2).join('')}</div>
            <div style={{ flex: 1 }}>
              <div style={{ fontFamily: 'var(--serif)', fontSize: 20, fontWeight: 600 }}>{quote.patient.fullName}</div>
              <div className="row wrap small" style={{ marginTop: 4 }}>
                <span className="muted">DNI {quote.patient.dni}</span>
                {quote.evaluatedToday ? <span className="badge b-green">Evaluado hoy · aplica −S/ 25</span> : <span className="badge b-gray">Sin evaluación hoy</span>}
                {quote.patient.enabled ? <span className="badge b-teal">Habilitado para terapia</span> : <span className="badge b-amber">Sin paquete activo</span>}
                {quote.patient.debtBlock && <span className="badge b-red">Citas bloqueadas por deuda</span>}
              </div>
            </div>
            {quote.currentDebt > 0 && <div className="right"><div className="small muted">Deuda actual</div><div style={{ fontFamily: 'var(--serif)', fontSize: 22, color: 'var(--rojo)' }}>{soles(quote.currentDebt)}</div></div>}
          </div>
        )}
      </form>

      {quote && (
        <>
          <div style={{ marginBottom: 16 }}>
            <Tabs value={tab} onChange={setTab} items={[
              { value: 'sell', label: 'Nueva venta', icon: <PackagePlus /> },
              { value: 'history', label: 'Historial y cuotas', icon: <History /> },
            ]} />
          </div>
          {tab === 'sell'
            ? <SaleForm quote={quote} onEvaluated={() => search()} onSold={() => { search(); setTab('history') }} />
            : <SalesHistory dni={quote.patient.dni} onChanged={() => search()} />}
        </>
      )}
      {!quote && !notFound && <Empty title="Empieza por el DNI" text="Al escribir los 8 dígitos buscamos al paciente automáticamente." icon={<CircleDollarSign size={42} strokeWidth={1.3} />} />}
    </>
  )
}

function NewPatientInline({ dni, onCreated }: { dni: string; onCreated: () => void }) {
  const toast = useToast()
  const [f, setF] = useState({ firstName: '', lastName: '', phone: '', diagnosis: '' })
  const save = async () => {
    try { await api.post('/clinical/patients', { dni, ...f }); toast.ok('Paciente registrado. ¡Bienvenido a OmVital!'); onCreated() }
    catch (e) { toast.err(e) }
  }
  return (
    <div className="note" style={{ marginTop: 14 }}>
      <div style={{ fontWeight: 600, marginBottom: 10 }}><UserPlus size={15} /> El DNI {dni} no pertenece a un paciente registrado. Regístralo en un minuto:</div>
      <div className="grid g4">
        <input className="input" placeholder="Nombres" value={f.firstName} onChange={(e) => setF({ ...f, firstName: e.target.value })} />
        <input className="input" placeholder="Apellidos" value={f.lastName} onChange={(e) => setF({ ...f, lastName: e.target.value })} />
        <input className="input" placeholder="Celular" value={f.phone} maxLength={9} onChange={(e) => setF({ ...f, phone: e.target.value })} />
        <button type="button" className="btn btn-primary" onClick={save} disabled={!f.firstName || !f.lastName}>Registrar paciente</button>
      </div>
    </div>
  )
}

function SaleForm({ quote, onSold, onEvaluated }: { quote: Quote; onSold: () => void; onEvaluated: () => void }) {
  const toast = useToast()
  const [preset, setPreset] = useState(1)
  const [packageName, setPackageName] = useState(PRESETS[1].name)
  const [sessions, setSessions] = useState(PRESETS[1].sessions)
  const [base, setBase] = useState(String(PRESETS[1].price))
  const [igv, setIgv] = useState(true)
  const [discount, setDiscount] = useState(quote.evaluatedToday)
  const [consent, setConsent] = useState(false)
  const [initial, setInitial] = useState('100')
  const [method, setMethod] = useState('CASH')
  const [installments, setInstallments] = useState(2)
  const [firstDue, setFirstDue] = useState('')
  const [referrerId, setReferrerId] = useState('')
  const [referrers, setReferrers] = useState<Referrer[]>([])
  const [busy, setBusy] = useState(false)

  useEffect(() => { api.get<Referrer[]>('/payments/referrers').then((r) => setReferrers(r.filter((x) => x.active))).catch(() => {}) }, [])
  useEffect(() => setDiscount(quote.evaluatedToday), [quote.evaluatedToday])

  const calc = useMemo(() => {
    const b = Number(base) || 0
    const i = igv ? Math.round(b * quote.igvRate * 100) / 100 : 0
    const d = discount ? quote.sameDayDiscount : 0
    const total = Math.max(0, Math.round((b + i - d) * 100) / 100)
    const init = Number(initial) || 0
    const rest = Math.max(0, total - init)
    return { b, i, d, total, init, rest, cuota: installments ? rest / installments : rest }
  }, [base, igv, discount, initial, installments, quote])

  const initialOk = calc.init >= quote.minInitialPayment && calc.init <= calc.total
  const ready = consent && initialOk && calc.b > 0

  const evaluateNow = async () => {
    try { await api.post(`/clinical/patients/${quote.patient.id}/evaluations`, { notes: 'Evaluación registrada desde caja' }); toast.ok('Evaluación de hoy registrada: ya puedes aplicar el descuento'); onEvaluated() }
    catch (e) { toast.err(e) }
  }

  const submit = async () => {
    setBusy(true)
    try {
      const r = await api.post<ApiMessage<Sale>>('/payments/package-sales', {
        patientDni: quote.patient.dni, packageName, sessions, basePrice: calc.b, initialPayment: calc.init, paymentMethod: method,
        applyIgv: igv, applyDiscount: discount, informedConsentSigned: consent, referrerId: referrerId ? Number(referrerId) : null,
        remainingInstallments: installments, firstDueDate: firstDue || null,
      })
      toast.ok(r.message, r.code)
      onSold()
    } catch (e) { toast.err(e) } finally { setBusy(false) }
  }

  return (
    <div className="grid g3">
      <div className="card span2 stack">
        <h2>Detalle del paquete</h2>
        <div className="chips">
          {PRESETS.map((p, i) => (
            <button key={p.name} type="button" className={`chip ${preset === i ? 'on' : ''}`}
              onClick={() => { setPreset(i); setPackageName(p.name); setSessions(p.sessions); setBase(String(p.price)) }}>{p.name}</button>
          ))}
        </div>
        <div className="grid g3">
          <Field label="Nombre del paquete" className="span2"><input className="input" value={packageName} onChange={(e) => setPackageName(e.target.value)} /></Field>
          <Field label="Sesiones"><input className="input num" type="number" min={1} value={sessions} onChange={(e) => setSessions(Number(e.target.value))} /></Field>
          <Field label="Precio base (S/)"><input className="input num" inputMode="decimal" value={base} onChange={(e) => setBase(e.target.value)} /></Field>
          <Field label="Derivado por" hint="opcional">
            <select className="input" value={referrerId} onChange={(e) => setReferrerId(e.target.value)}>
              <option value="">Nadie · llegó solo(a)</option>
              {referrers.map((r) => <option key={r.id} value={r.id}>{r.name}</option>)}
            </select>
          </Field>
        </div>
        <div className="grid g2">
          <label className={`check ${igv ? 'on' : ''}`}><input type="checkbox" checked={igv} onChange={(e) => setIgv(e.target.checked)} />
            <div><b>Aplicar IGV 18%</b><div className="small muted">Se suma al precio base</div></div></label>
          <label className={`check ${discount ? 'on' : ''}`} style={{ opacity: quote.evaluatedToday ? 1 : .7 }}>
            <input type="checkbox" checked={discount} disabled={!quote.evaluatedToday} onChange={(e) => setDiscount(e.target.checked)} />
            <div><b>Descuento por evaluación hoy (−S/ 25)</b>
              {quote.evaluatedToday ? <div className="small muted">El paciente se evaluó hoy</div>
                : <div className="small">Solo si se evaluó hoy. <a href="#" onClick={(e) => { e.preventDefault(); evaluateNow() }}><Stethoscope size={12} /> Registrar evaluación</a></div>}
            </div>
          </label>
        </div>
        <hr className="divider" />
        <h2>Abono y cuotas</h2>
        <div className="grid g4">
          <Field label="Abono inicial (S/)" hint={`mín. ${soles(quote.minInitialPayment)}`}>
            <input className="input num" inputMode="decimal" value={initial} onChange={(e) => setInitial(e.target.value)} style={{ borderColor: initialOk ? undefined : 'var(--rojo)' }} />
          </Field>
          <Field label="Pagado con">
            <select className="input" value={method} onChange={(e) => setMethod(e.target.value)}>
              {Object.entries(methodLabel).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
            </select>
          </Field>
          <Field label="Cuotas del saldo">
            <select className="input" value={installments} onChange={(e) => setInstallments(Number(e.target.value))} disabled={calc.rest <= 0}>
              {[1, 2, 3, 4, 5, 6].map((n) => <option key={n} value={n}>{n} cuota{n > 1 ? 's' : ''} mensual{n > 1 ? 'es' : ''}</option>)}
            </select>
          </Field>
          <Field label="1er vencimiento" hint="por defecto 30 días">
            <input className="input" type="date" value={firstDue} onChange={(e) => setFirstDue(e.target.value)} disabled={calc.rest <= 0} />
          </Field>
        </div>
        <label className={`check ${consent ? 'on' : ''}`}>
          <input type="checkbox" checked={consent} onChange={(e) => setConsent(e.target.checked)} />
          <div><b><FileSignature size={14} /> El paciente firmó el consentimiento informado</b>
            <div className="small muted">Obligatorio. Sin la firma no se puede vender el paquete.</div></div>
        </label>
      </div>

      <aside className="price-board">
        <span className="hand">resumen para el paciente</span>
        <h2 style={{ color: '#fff', margin: '6px 0 16px' }}>{packageName}</h2>
        <dl className="kv">
          <dt>Precio base</dt><dd>{soles(calc.b)}</dd>
          <dt>IGV 18%</dt><dd>{igv ? '+ ' + soles(calc.i) : '—'}</dd>
          <dt>Descuento evaluación</dt><dd>{discount ? '− ' + soles(calc.d) : '—'}</dd>
        </dl>
        <div className="total-line"><span>Total</span><strong className="num">{soles(calc.total)}</strong></div>
        <dl className="kv" style={{ marginTop: 16 }}>
          <dt>Abono hoy ({methodLabel[method]})</dt><dd style={{ color: initialOk ? '#9fe0b3' : '#ffb4a6' }}>{soles(calc.init)}</dd>
          <dt>Saldo</dt><dd>{soles(calc.rest)}</dd>
          {calc.rest > 0 && <><dt>{installments} cuota(s) de</dt><dd>≈ {soles(calc.cuota)}</dd></>}
        </dl>
        {!initialOk && <div className="small" style={{ color: '#ffb4a6', marginTop: 10 }}>El abono debe ser al menos {soles(quote.minInitialPayment)} y no superar el total.</div>}
        <button className="btn btn-accent" style={{ width: '100%', marginTop: 18, height: 46 }} disabled={!ready || busy} onClick={submit}>
          {busy ? <Loader2 className="spin" /> : <CheckCircle2 />} Confirmar venta y cobrar abono
        </button>
        {!consent && <div className="small" style={{ opacity: .6, marginTop: 8, textAlign: 'center' }}>Falta marcar el consentimiento firmado</div>}
      </aside>
    </div>
  )
}

function SalesHistory({ dni, onChanged }: { dni: string; onChanged: () => void }) {
  const toast = useToast()
  const [h, setH] = useState<History | null>(null)
  const [pay, setPay] = useState<{ sale: Sale; inst: Installment } | null>(null)
  const [annul, setAnnul] = useState<Sale | null>(null)
  const load = () => api.get<ApiMessage<History>>('/payments/package-sales/history', { dni }).then((r) => setH(r.data)).catch(toast.err)
  // eslint-disable-next-line react-hooks/exhaustive-deps
  useEffect(() => { load() }, [dni])
  if (!h) return null
  if (h.sales.length === 0) return <Empty title="Aún no compró paquetes" text="Cuando registres su primera venta, aquí verás sus cuotas y pagos." />
  return (
    <div className="stack">
      {h.totalDebt > 0 && <div className="note red">Deuda total del paciente: <b>{soles(h.totalDebt)}</b> (calculada al momento: total − pagos).</div>}
      {h.sales.map((s) => {
        const pending = s.installments.filter((i) => i.status === 'PENDING')
        const pct = s.total > 0 ? Math.min(100, (s.paid / s.total) * 100) : 0
        return (
          <div className="card" key={s.id}>
            <div className="spread" style={{ marginBottom: 12 }}>
              <div>
                <div className="row"><h3>{s.packageName}</h3><Status value={s.status} /></div>
                <div className="small muted">Vendido el {date(s.saleDate)} por {s.createdBy} · {s.sessions} sesiones · base {soles(s.basePrice)} + IGV {soles(s.igvAmount)}{s.discountAmount > 0 ? ` − desc. ${soles(s.discountAmount)}` : ''}</div>
              </div>
              <div className="row">
                <div className="right"><div className="small muted">Pagado {soles(s.paid)} de</div><div style={{ fontFamily: 'var(--serif)', fontSize: 22 }}>{soles(s.total)}</div></div>
                {s.status !== 'ANNULLED' && <button className="icon-btn danger" title="Anular venta" onClick={() => setAnnul(s)}><Ban /></button>}
              </div>
            </div>
            {s.status !== 'ANNULLED' && <div className="progress" style={{ marginBottom: 14 }}><div style={{ width: `${pct}%` }} /></div>}
            <div className="table-wrap">
              <table>
                <thead><tr><th>Cuota</th><th>Vence</th><th className="right">Monto</th><th className="right">Pagado</th><th>Pagos</th><th>Estado</th><th /></tr></thead>
                <tbody>
                  {s.installments.map((i) => (
                    <tr key={i.id} className={i.status === 'ANNULLED' ? 'annulled' : ''}>
                      <td>{i.initialPayment ? 'Abono inicial' : `Cuota ${i.number - 1}`}</td>
                      <td>{date(i.dueDate)}</td>
                      <td className="right num">{soles(i.amount)}</td>
                      <td className="right num">{soles(i.paidAmount)}</td>
                      <td className="small">{i.payments.map((p) => `${date(p.date)} · ${methodLabel[p.method]} ${soles(p.amount)}`).join(' / ') || '—'}</td>
                      <td><Status value={i.status} overdue={i.overdue} /></td>
                      <td className="right">{i.status === 'PENDING' && s.status === 'PENDING' && i.id === pending[0]?.id &&
                        <button className="btn btn-sm btn-primary" onClick={() => setPay({ sale: s, inst: i })}>Cobrar</button>}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </div>
        )
      })}
      {pay && <PayModal sale={pay.sale} inst={pay.inst} onClose={() => setPay(null)} onPaid={() => { load(); onChanged() }} />}
      {annul && (
        <Confirm danger title="¿Anular esta venta?" confirmText="Sí, anular venta"
          message={<>Se anulará <b>{annul.packageName}</b>, sus cuotas y los cobros registrados en caja ({soles(annul.paid)}). Nada se borra: todo queda para auditoría.</>}
          onClose={() => setAnnul(null)}
          onConfirm={async () => {
            try { const r = await api.del<ApiMessage>(`/payments/package-sales/${annul.id}`); toast.ok(r.message, r.code); load(); onChanged() }
            catch (e) { toast.err(e); throw e }
          }} />
      )}
    </div>
  )
}

function PayModal({ sale, inst, onClose, onPaid }: { sale: Sale; inst: Installment; onClose: () => void; onPaid: () => void }) {
  const toast = useToast()
  const [amount, setAmount] = useState(String(inst.remaining))
  const [method, setMethod] = useState('CASH')
  const [busy, setBusy] = useState(false)
  const save = async () => {
    setBusy(true)
    try {
      const r = await api.post<ApiMessage<Sale>>(`/payments/installments/${inst.id}/payments`, { amount: Number(amount), paymentMethod: method })
      toast.ok(r.data.balance === 0 ? '¡Paquete cancelado por completo! 🎉' : `${r.message} · saldo ${soles(r.data.balance)}`, r.code)
      onPaid()
      onClose()
    } catch (e) { toast.err(e) } finally { setBusy(false) }
  }
  return (
    <Modal title="Cobrar cuota" subtitle={`${sale.packageName} · saldo total ${soles(sale.balance)}`} onClose={onClose}
      footer={<><button className="btn btn-ghost" onClick={onClose}>Cancelar</button>
        <button className="btn btn-primary" onClick={save} disabled={busy || !(Number(amount) > 0)}>{busy ? <Loader2 className="spin" /> : <CheckCircle2 />} Registrar cobro</button></>}>
      <div className="grid g2">
        <Field label="Monto a cobrar (S/)" hint="si paga de más, cubre la siguiente cuota">
          <input className="input input-lg num" value={amount} onChange={(e) => setAmount(e.target.value)} autoFocus />
        </Field>
        <Field label="Método">
          <select className="input input-lg" value={method} onChange={(e) => setMethod(e.target.value)}>
            {Object.entries(methodLabel).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
          </select>
        </Field>
      </div>
      {inst.overdue && <div className="note red" style={{ marginTop: 14 }}>Esta cuota está vencida. Al regularizarla se desbloquean sus citas en la agenda.</div>}
    </Modal>
  )
}
