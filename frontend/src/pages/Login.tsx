import { FormEvent, useState } from 'react'
import { ArrowRight, Loader2 } from 'lucide-react'
import { useAuth } from '../lib/auth'
import { ApiError } from '../api/client'
import { MistiLandscape, MistiMark } from '../components/Misti'

const demo = [
  { u: 'gerencia', who: 'Rosa María', role: 'Gerente General' },
  { u: 'cajera.cercado', who: 'Milagros', role: 'Cajera · Cercado' },
  { u: 'fisio.lucia', who: 'Lucía', role: 'Fisioterapeuta' },
  { u: 'coordinacion', who: 'Renzo', role: 'Coordinación clínica' },
]

/** IGU-LOG-0001 */
export default function Login() {
  const { login } = useAuth()
  const [username, setUsername] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  const submit = async (e: FormEvent) => {
    e.preventDefault()
    setBusy(true)
    setError('')
    try { await login(username, password) }
    catch (err) { setError(err instanceof ApiError ? err.message : 'No pudimos conectar con el servidor') }
    finally { setBusy(false) }
  }

  return (
    <div className="login" data-igu="IGU-LOG-0001">
      <section className="login-art">
        <div className="row"><MistiMark size={42} /><div><div className="brand-name" style={{ color: '#fff' }}>OmVital</div><div className="brand-sub">Fisioterapia y rehabilitación</div></div></div>
        <div style={{ position: 'relative', zIndex: 1 }}>
          <span className="hand">bienvenida, bienvenido</span>
          <h1>Todo lo de la clínica, en un solo lugar.</h1>
          <p style={{ maxWidth: 420, opacity: .85, lineHeight: 1.6 }}>
            Caja, paquetes, agenda, personal y reportes de nuestras tres sedes —Cercado, Hunter y Cerro Colorado— trabajando juntos.
          </p>
        </div>
        <div className="small" style={{ position: 'relative', zIndex: 1, opacity: .7 }}>Hecho en Arequipa, a los pies del Misti.</div>
        <MistiLandscape />
      </section>

      <section className="login-form">
        <form className="login-card stack" onSubmit={submit}>
          <div>
            <div className="eyebrow">Iniciar sesión</div>
            <h2 style={{ fontSize: 28 }}>¡Hola de nuevo!</h2>
            <p className="muted" style={{ margin: '6px 0 0' }}>Ingresa con tu usuario del sistema.</p>
          </div>
          <label className="field"><span>Usuario</span>
            <input className="input" autoFocus autoComplete="username" value={username} onChange={(e) => setUsername(e.target.value)} placeholder="p. ej. cajera.cercado" />
          </label>
          <label className="field"><span>Contraseña</span>
            <input className="input" type="password" autoComplete="current-password" value={password} onChange={(e) => setPassword(e.target.value)} />
          </label>
          {error && <div className="note red">{error}</div>}
          <button className="btn btn-primary" style={{ height: 46 }} disabled={busy || !username || !password}>
            {busy ? <Loader2 className="spin" /> : <>Entrar <ArrowRight /></>}
          </button>
          <div>
            <div className="small muted">Cuentas de demostración · clave <b>omvital2026</b></div>
            <div className="demo-users">
              {demo.map((d) => (
                <button type="button" key={d.u} className="demo-user" onClick={() => { setUsername(d.u); setPassword('omvital2026') }}>
                  <div style={{ fontWeight: 600 }}>{d.who}</div>
                  <div className="small muted">{d.role}</div>
                </button>
              ))}
            </div>
          </div>
        </form>
      </section>
    </div>
  )
}
