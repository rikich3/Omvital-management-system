import { Fragment, useState } from 'react'
import { ArrowDownRight, ArrowUpRight, Ban, Banknote, Plus, Search, Smartphone, Wallet } from 'lucide-react'
import { api, ApiMessage } from '../api/client'
import type { CashTx, DailySummary } from '../api/types'
import { Confirm, Empty, ErrorNote, Field, Loading, Modal, PageHead, Stat, Status, Tabs, useLoad, useToast } from '../components/ui'
import { useAuth } from '../lib/auth'
import { categoryLabel, date, methodLabel, soles, time, todayISO } from '../lib/format'

const OUT_CATS = ['INSUMOS', 'LIMPIEZA', 'MOVILIDAD', 'MANTENIMIENTO', 'REFRIGERIO', 'UTILES', 'OTROS']
const IN_CATS = ['EVALUACION', 'VENTA_PRODUCTO', 'OTROS_INGRESOS']
const METHODS = ['CASH', 'YAPE', 'PLIN', 'TRANSFER']

/** IGU-PAG-0001 (registrar salida), IGU-PAG-0002 (historial por fecha), IGU-PAG-0004 (anular). */
export default function Cash() {
  const { sede, branchName, profile } = useAuth()
  const toast = useToast()
  const [day, setDay] = useState(todayISO())
  const [filter, setFilter] = useState<'ALL' | 'INFLOW' | 'OUTFLOW'>('ALL')
  const [form, setForm] = useState<'INFLOW' | 'OUTFLOW' | null>(null)
  const [annul, setAnnul] = useState<CashTx | null>(null)
  const list = useLoad(() => api.get<CashTx[]>('/payments/cash', { date: day }), [day, sede])
  const sum = useLoad(() => api.get<DailySummary>('/payments/cash/summary', { date: day }), [day, sede])
  const reload = () => { list.reload(); sum.reload() }
  const rows = (list.data ?? []).filter((t) => filter === 'ALL' || t.type === filter)
  const isToday = day === todayISO()

  return (
    <>
      <PageHead eyebrow="Caja diaria · EDU-0001" title="Caja del día"
        text={isToday ? 'Todo lo que entra y sale por mostrador. Las anulaciones nunca borran: el registro queda para auditoría.' : `Mostrando el ${date(day)}.`}
        actions={<>
          <input type="date" className="input" style={{ width: 170 }} value={day} max={todayISO()} onChange={(e) => setDay(e.target.value)} data-igu="IGU-PAG-0002-DAT-0001" aria-label="Fecha" />
          <button className="btn btn-ghost" onClick={() => setForm('INFLOW')}><Plus /> Ingreso</button>
          <button className="btn btn-accent" onClick={() => setForm('OUTFLOW')} data-igu="IGU-PAG-0001"><ArrowDownRight /> Registrar salida</button>
        </>} />

      {sum.data && (
        <div className="grid g4" style={{ marginBottom: 18 }}>
          <Stat label="Entradas" icon={<ArrowUpRight size={14} />} value={soles(sum.data.totalInflow)} />
          <Stat label="Salidas" icon={<ArrowDownRight size={14} />} tone="var(--terracota-soft)" value={soles(sum.data.totalOutflow)} />
          <Stat label="Efectivo en cajón" icon={<Banknote size={14} />} tone="var(--sol-soft)" value={soles(sum.data.cashInDrawer)} foot={<span className="hand" style={{ fontSize: 18 }}>cuéntalo antes de cerrar</span>} />
          <div className="card">
            <div className="small muted" style={{ fontWeight: 500, marginBottom: 8 }}><Smartphone size={13} /> Arqueo por medio</div>
            <dl className="kv small" style={{ margin: 0 }}>
              {sum.data.byMethod.map((m) => <Fragment key={m.method}><dt>{methodLabel[m.method]}</dt><dd>{soles(m.net)}</dd></Fragment>)}
            </dl>
          </div>
        </div>
      )}

      <div className="card">
        <div className="card-head">
          <Tabs value={filter} onChange={setFilter} items={[
            { value: 'ALL', label: 'Todo' }, { value: 'INFLOW', label: 'Ingresos' }, { value: 'OUTFLOW', label: 'Egresos' },
          ]} />
          <span className="small muted">{rows.length} movimiento(s){profile?.allBranches && !sede ? ' · todas las sedes' : ''}</span>
        </div>
        <ErrorNote error={list.error} />
        {list.loading ? <Loading /> : rows.length === 0 ? (
          <Empty icon={<Search size={40} strokeWidth={1.4} />} title={filter === 'OUTFLOW' ? 'No hay salidas de dinero registradas en esta fecha' : 'Sin movimientos en esta fecha'} />
        ) : (
          <div className="table-wrap" data-igu="IGU-PAG-0002-SEL-0001">
            <table>
              <thead><tr><th>Hora</th><th>Concepto</th><th>Medio</th><th className="right">Monto</th><th>Estado</th><th /></tr></thead>
              <tbody>
                {rows.map((t) => (
                  <tr key={t.id} className={t.status === 'ANNULLED' ? 'annulled' : ''}>
                    <td className="num">{time(t.createdAt)}</td>
                    <td>
                      <div className="cell-title">{categoryLabel[t.category] ?? t.category}</div>
                      <div className="cell-sub">{t.description || '—'} · {t.createdBy}{profile?.allBranches && !sede ? ` · ${branchName(t.sedeId)}` : ''}</div>
                    </td>
                    <td>{methodLabel[t.paymentMethod]}</td>
                    <td className="right num" style={{ fontWeight: 700, color: t.type === 'INFLOW' ? 'var(--verde)' : 'var(--terracota)' }}>
                      {t.type === 'INFLOW' ? '+' : '−'} {soles(t.amount)}
                    </td>
                    <td><Status value={t.status === 'ANNULLED' ? 'ANNULLED' : t.type} /></td>
                    <td className="right">
                      {t.status === 'ACTIVE' && !['ABONO_INICIAL', 'CUOTA', 'COMISION', 'GASTO_FIJO'].includes(t.category) && (
                        <button className="icon-btn danger" title="Anular" onClick={() => setAnnul(t)} data-igu="IGU-PAG-0002-BTN-0002"><Ban /></button>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>

      {form && <MovementForm type={form} onClose={() => setForm(null)} onSaved={reload} />}
      {annul && (
        <Confirm code="IGU-PAG-0004-MOD-0001" danger title="¿Anular este movimiento?" confirmText="Confirmar anulación"
          message={<>Vas a anular <b>{categoryLabel[annul.category]} · {soles(annul.amount)}</b>. El registro no se elimina: queda marcado como <i>anulado</i> para auditoría.</>}
          onClose={() => setAnnul(null)}
          onConfirm={async () => {
            try { const r = await api.patch<ApiMessage>(`/payments/cash/${annul.id}/annul`); toast.ok(r.message, r.code); reload() }
            catch (e) { toast.err(e); throw e }
          }} />
      )}
    </>
  )
}

function MovementForm({ type, onClose, onSaved }: { type: 'INFLOW' | 'OUTFLOW'; onClose: () => void; onSaved: () => void }) {
  const toast = useToast()
  const cats = type === 'OUTFLOW' ? OUT_CATS : IN_CATS
  const [category, setCategory] = useState(cats[0])
  const [method, setMethod] = useState('CASH')
  const [amount, setAmount] = useState('')
  const [description, setDescription] = useState(type === 'INFLOW' ? 'Evaluación fisioterapéutica' : '')
  const [busy, setBusy] = useState(false)
  const out = type === 'OUTFLOW'
  const save = async () => {
    setBusy(true)
    try {
      const r = await api.post<ApiMessage>(out ? '/payments/cash/outflows' : '/payments/cash/inflows', { category, paymentMethod: method, amount: Number(amount), description })
      toast.ok(r.message, r.code)
      onSaved()
      onClose()
    } catch (e) { toast.err(e) } finally { setBusy(false) }
  }
  return (
    <Modal code={out ? 'IGU-PAG-0001' : undefined} title={out ? 'Registrar salida de dinero' : 'Registrar ingreso'}
      subtitle={out ? 'Para gastos operativos del mostrador: insumos, limpieza, movilidad…' : 'Evaluaciones u otros cobros que no son paquetes.'}
      onClose={onClose}
      footer={<>
        <button className="btn btn-ghost" onClick={onClose}>Cancelar</button>
        <button className={out ? 'btn btn-accent' : 'btn btn-primary'} disabled={busy || !amount} onClick={save} data-igu="IGU-PAG-0001-BTN-0001">
          <Wallet /> {out ? 'Registrar salida' : 'Registrar ingreso'}
        </button>
      </>}>
      <div className="stack">
        <Field label="Categoría">
          <div className="chips" data-igu="IGU-PAG-0001-SEL-0001">
            {cats.map((c) => <button type="button" key={c} className={`chip ${c === category ? 'on' : ''}`} onClick={() => setCategory(c)}>{categoryLabel[c]}</button>)}
          </div>
        </Field>
        <div className="grid g2">
          <Field label="Monto (S/)"><input className="input input-lg num" inputMode="decimal" placeholder="0.00" value={amount} onChange={(e) => setAmount(e.target.value)} data-igu="IGU-PAG-0001-TXT-0001" autoFocus /></Field>
          <Field label="Método de pago">
            <select className="input input-lg" value={method} onChange={(e) => setMethod(e.target.value)} data-igu="IGU-PAG-0001-SEL-0002">
              {METHODS.map((m) => <option key={m} value={m}>{methodLabel[m]}</option>)}
            </select>
          </Field>
        </div>
        <Field label="Descripción / justificación"><input className="input" value={description} onChange={(e) => setDescription(e.target.value)} placeholder="p. ej. gel conductor y electrodos" data-igu="IGU-PAG-0001-TXT-0002" /></Field>
      </div>
    </Modal>
  )
}
