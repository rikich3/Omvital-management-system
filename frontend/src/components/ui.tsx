import { createContext, ReactNode, useCallback, useContext, useEffect, useRef, useState } from 'react'
import { AlertTriangle, Check, Inbox, Loader2, X } from 'lucide-react'
import clsx from 'clsx'
import { ApiError } from '../api/client'

/* ---------------------------------------------------------------- Toasts */
type Toast = { id: number; kind: 'ok' | 'err'; message: string; code?: string }
const ToastCtx = createContext<{ ok: (m: string, code?: string) => void; err: (e: unknown) => void }>(null!)
export const useToast = () => useContext(ToastCtx)

export function ToastProvider({ children }: { children: ReactNode }) {
  const [items, setItems] = useState<Toast[]>([])
  const seq = useRef(0)
  const push = useCallback((t: Omit<Toast, 'id'>) => {
    const id = ++seq.current
    setItems((x) => [...x, { ...t, id }])
    setTimeout(() => setItems((x) => x.filter((i) => i.id !== id)), t.kind === 'err' ? 6000 : 3800)
  }, [])
  const ok = useCallback((message: string, code?: string) => push({ kind: 'ok', message, code }), [push])
  const err = useCallback((e: unknown) => {
    if (e instanceof ApiError) push({ kind: 'err', message: e.message, code: e.code })
    else push({ kind: 'err', message: 'No pudimos conectar con el servidor. Revisa tu conexión.' })
  }, [push])
  return (
    <ToastCtx.Provider value={{ ok, err }}>
      {children}
      <div className="toasts" role="status" aria-live="polite">
        {items.map((t) => (
          <div key={t.id} className={clsx('toast', t.kind)}>
            <div className="t-icon">{t.kind === 'ok' ? <Check size={16} /> : <AlertTriangle size={16} />}</div>
            <div>
              <div>{t.message}</div>
              {t.code && <div className="t-code">{t.code}</div>}
            </div>
          </div>
        ))}
      </div>
    </ToastCtx.Provider>
  )
}

/* ---------------------------------------------------------------- Modal */
export function Modal({ title, subtitle, onClose, children, footer, wide, code }: {
  title: ReactNode; subtitle?: ReactNode; onClose: () => void; children: ReactNode; footer?: ReactNode; wide?: boolean; code?: string
}) {
  useEffect(() => {
    const h = (e: KeyboardEvent) => e.key === 'Escape' && onClose()
    window.addEventListener('keydown', h)
    return () => window.removeEventListener('keydown', h)
  }, [onClose])
  return (
    <div className="backdrop" onMouseDown={(e) => e.target === e.currentTarget && onClose()}>
      <div className={clsx('modal', wide && 'wide')} role="dialog" aria-modal="true" data-igu={code}>
        <div className="modal-head">
          <div>
            <h2>{title}</h2>
            {subtitle && <p>{subtitle}</p>}
          </div>
          <button className="icon-btn" onClick={onClose} aria-label="Cerrar"><X /></button>
        </div>
        <div className="modal-body">{children}</div>
        {footer && <div className="modal-foot">{footer}</div>}
      </div>
    </div>
  )
}

/** Ventana de confirmación obligatoria antes de editar/anular (gestión de riesgos de la especificación). */
export function Confirm({ title, message, confirmText = 'Sí, confirmar', danger, onConfirm, onClose, code }: {
  title: string; message: ReactNode; confirmText?: string; danger?: boolean; onConfirm: () => Promise<unknown> | void; onClose: () => void; code?: string
}) {
  const [busy, setBusy] = useState(false)
  return (
    <Modal title={title} onClose={onClose} code={code}
      footer={<>
        <button className="btn btn-ghost" onClick={onClose} disabled={busy}>Cancelar</button>
        <button className={clsx('btn', danger ? 'btn-danger' : 'btn-primary')} disabled={busy}
          onClick={async () => { setBusy(true); try { await onConfirm(); onClose() } catch { /* el llamador notifica */ } finally { setBusy(false) } }}>
          {busy && <Loader2 className="spin" />}{confirmText}
        </button>
      </>}>
      <div className="confirm-icon"><AlertTriangle /></div>
      <div style={{ color: 'var(--ink-2)', lineHeight: 1.55 }}>{message}</div>
    </Modal>
  )
}

/* ---------------------------------------------------------------- Bits */
export function Field({ label, hint, children, className }: { label: string; hint?: string; children: ReactNode; className?: string }) {
  return (
    <label className={clsx('field', className)}>
      <span>{label} {hint && <em className="hint">· {hint}</em>}</span>
      {children}
    </label>
  )
}

export function PageHead({ eyebrow, title, text, actions }: { eyebrow?: string; title: ReactNode; text?: ReactNode; actions?: ReactNode }) {
  return (
    <div className="page-head">
      <div>
        {eyebrow && <div className="eyebrow">{eyebrow}</div>}
        <h1>{title}</h1>
        {text && <p>{text}</p>}
      </div>
      {actions && <div className="row wrap">{actions}</div>}
    </div>
  )
}

export function Empty({ title = 'Nada por aquí todavía', text, icon }: { title?: string; text?: ReactNode; icon?: ReactNode }) {
  return (
    <div className="empty">
      {icon ?? <Inbox size={40} strokeWidth={1.4} />}
      <span className="hand">{title}</span>
      {text && <div className="small">{text}</div>}
    </div>
  )
}

export function Stat({ label, value, foot, icon, tone = 'var(--misti-soft)' }: { label: string; value: ReactNode; foot?: ReactNode; icon?: ReactNode; tone?: string }) {
  return (
    <div className="card stat">
      <div className="blob" style={{ background: tone }} />
      <div className="label">{icon}{label}</div>
      <div className="value">{value}</div>
      {foot && <div className="foot">{foot}</div>}
    </div>
  )
}

export function Tabs<T extends string>({ value, onChange, items }: { value: T; onChange: (v: T) => void; items: { value: T; label: string; icon?: ReactNode }[] }) {
  return (
    <div className="tabs" role="tablist">
      {items.map((i) => (
        <button key={i.value} role="tab" aria-selected={value === i.value} className={clsx('tab', value === i.value && 'on')} onClick={() => onChange(i.value)}>
          {i.icon}{i.label}
        </button>
      ))}
    </div>
  )
}

export function Loading({ rows = 4 }: { rows?: number }) {
  return <div className="stack">{Array.from({ length: rows }).map((_, i) => <div key={i} className="skeleton" style={{ height: 22, width: `${90 - i * 12}%` }} />)}</div>
}

const statusMap: Record<string, [string, string]> = {
  ACTIVE: ['Vigente', 'b-green'], ANNULLED: ['Anulado', 'b-gray'], PENDING: ['Pendiente', 'b-amber'], PAID: ['Pagado', 'b-green'],
  PENDIENTE: ['Pendiente', 'b-amber'], APROBADO: ['Aprobado', 'b-green'], RECHAZADO: ['Rechazado', 'b-red'], FINALIZADO: ['Finalizado', 'b-gray'],
  PROGRAMADA: ['Programada', 'b-teal'], BLOQUEADA: ['Bloqueada', 'b-red'], ATENDIDA: ['Atendida', 'b-green'], CANCELADA: ['Cancelada', 'b-gray'],
  PRESENTE: ['Presente', 'b-green'], TARDE: ['Llegó tarde', 'b-amber'], SALIO: ['Ya salió', 'b-gray'], SIN_MARCA: ['Sin marcar', 'b-red'],
  POR_LLEGAR: ['Por llegar', 'b-blue'], PERMISO: ['Con permiso', 'b-terra'], FALTA: ['Falta', 'b-red'], VACACIONES: ['De vacaciones', 'b-teal'],
  INFLOW: ['Ingreso', 'b-green'], OUTFLOW: ['Egreso', 'b-terra'],
}
export function Status({ value, overdue }: { value: string; overdue?: boolean }) {
  if (overdue) return <span className="badge b-red">Vencida</span>
  const [label, cls] = statusMap[value] ?? [value, 'b-gray']
  return <span className={clsx('badge', cls)}>{label}</span>
}

/* ---------------------------------------------------------------- Hooks */
export function useLoad<T>(fn: () => Promise<T>, deps: unknown[]) {
  const [data, setData] = useState<T | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState<unknown>(null)
  const [tick, setTick] = useState(0)
  useEffect(() => {
    let alive = true
    setLoading(true)
    fn().then((d) => { if (alive) { setData(d); setError(null) } }).catch((e) => alive && setError(e)).finally(() => alive && setLoading(false))
    return () => { alive = false }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [...deps, tick])
  return { data, loading, error, reload: () => setTick((t) => t + 1), setData }
}

export function ErrorNote({ error }: { error: unknown }) {
  if (!error) return null
  return <div className="note red">{error instanceof ApiError ? error.message : 'No pudimos cargar esta información.'}</div>
}
