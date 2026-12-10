const money = new Intl.NumberFormat('es-PE', { style: 'currency', currency: 'PEN', minimumFractionDigits: 2 })
export const soles = (v: number | string | null | undefined) => money.format(Number(v ?? 0)).replace('PEN', 'S/')
export const num = (v: number) => new Intl.NumberFormat('es-PE').format(v)

export const todayISO = () => {
  const d = new Date()
  return new Date(d.getTime() - d.getTimezoneOffset() * 60000).toISOString().slice(0, 10)
}
export const monthISO = (offset = 0) => {
  const d = new Date()
  d.setDate(1)
  d.setMonth(d.getMonth() + offset)
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}`
}
export const addDays = (iso: string, n: number) => {
  const d = new Date(iso + 'T12:00:00')
  d.setDate(d.getDate() + n)
  return d.toISOString().slice(0, 10)
}

const dfmt = new Intl.DateTimeFormat('es-PE', { day: '2-digit', month: 'short', year: 'numeric' })
const dshort = new Intl.DateTimeFormat('es-PE', { day: 'numeric', month: 'short' })
const tfmt = new Intl.DateTimeFormat('es-PE', { hour: '2-digit', minute: '2-digit', hour12: false })
const parse = (s: string) => new Date(s.length === 10 ? s + 'T12:00:00' : s)
export const date = (s?: string | null) => (s ? dfmt.format(parse(s)).replace('.', '') : '—')
export const dateShort = (s?: string | null) => (s ? dshort.format(parse(s)).replace('.', '') : '—')
export const time = (s?: string | null) => (s ? tfmt.format(parse(s)) : '—')
export const monthName = (ym: string) => {
  const [y, m] = ym.split('-').map(Number)
  const n = new Date(y, m - 1, 1).toLocaleDateString('es-PE', { month: 'long', year: 'numeric' })
  return n.charAt(0).toUpperCase() + n.slice(1)
}
export const weekdayEs: Record<string, string> = {
  MONDAY: 'Lunes', TUESDAY: 'Martes', WEDNESDAY: 'Miércoles', THURSDAY: 'Jueves', FRIDAY: 'Viernes', SATURDAY: 'Sábado', SUNDAY: 'Domingo',
}
export const minutes = (m: number) => (m >= 60 ? `${Math.floor(m / 60)} h ${m % 60 ? (m % 60) + ' min' : ''}`.trim() : `${m} min`)
export const initials = (name?: string) =>
  (name ?? '?').split(' ').filter(Boolean).slice(0, 2).map((p) => p[0]).join('').toUpperCase()

const palette = ['#c8643b', '#1f5e59', '#3f6e9e', '#9a6b13', '#7a4e8a', '#3f8a55', '#b4412f']
export const colorFor = (s: string) => palette[[...s].reduce((a, c) => a + c.charCodeAt(0), 0) % palette.length]

export const methodLabel: Record<string, string> = { CASH: 'Efectivo', YAPE: 'Yape', PLIN: 'Plin', TRANSFER: 'Transferencia' }
export const categoryLabel: Record<string, string> = {
  INSUMOS: 'Insumos', LIMPIEZA: 'Limpieza', MOVILIDAD: 'Movilidad', MANTENIMIENTO: 'Mantenimiento', REFRIGERIO: 'Refrigerio',
  UTILES: 'Útiles de oficina', OTROS: 'Otros', EVALUACION: 'Evaluación', VENTA_PRODUCTO: 'Venta de producto', OTROS_INGRESOS: 'Otros ingresos',
  ABONO_INICIAL: 'Abono inicial', CUOTA: 'Cuota', COMISION: 'Comisión', GASTO_FIJO: 'Gasto fijo',
  ALQUILER: 'Alquiler', SUELDOS: 'Sueldos', HONORARIOS: 'Honorarios', SERVICIOS: 'Servicios',
}
export const typeLabel: Record<string, string> = {
  FISIOTERAPEUTA: 'Fisioterapeuta', TECNICO: 'Técnico', PRACTICANTE: 'Practicante', COORDINADOR: 'Coordinador(a)',
  RECEPCIONISTA: 'Recepcionista', ADMINISTRATIVO: 'Administrativo',
}
export const contractLabel: Record<string, string> = { PLANILLA: 'Planilla', RECIBO_HONORARIOS: 'Recibo por honorarios', PRACTICAS: 'Prácticas' }

export function greeting(name: string) {
  const h = new Date().getHours()
  const first = name.split(' ')[0]
  if (h < 12) return { hello: `Buenos días, ${first}`, line: 'Que la mañana fluya tranquila en la sede.' }
  if (h < 19) return { hello: `Buenas tardes, ${first}`, line: 'Ya pasó lo más movido del día. ¡Vamos que se puede!' }
  return { hello: `Buenas noches, ${first}`, line: 'Último empujón: revisa la caja antes de cerrar.' }
}
