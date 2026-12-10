import { Navigate, Route, Routes } from 'react-router-dom'
import { useAuth } from './lib/auth'
import Layout from './components/Layout'
import Login from './pages/Login'
import Home from './pages/Home'
import Cash from './pages/Cash'
import Sales from './pages/Sales'
import Commissions from './pages/Commissions'
import FixedExpenses from './pages/FixedExpenses'
import Patients from './pages/Patients'
import Agenda from './pages/Agenda'
import Employees from './pages/Employees'
import Shifts from './pages/Shifts'
import Attendance from './pages/Attendance'
import Incidents from './pages/Incidents'
import Settings from './pages/Settings'
import MonthlyReports from './pages/MonthlyReports'
import Statistics from './pages/Statistics'
import CustomReport from './pages/CustomReport'
import { Empty } from './components/ui'
import { ReactNode } from 'react'

function Guard({ perms, children }: { perms: string[]; children: ReactNode }) {
  const { can } = useAuth()
  if (!can(...perms)) return <Empty title="Esta sección no es para tu rol" text="Si crees que deberías tener acceso, consúltalo con gerencia." />
  return <>{children}</>
}

export default function App() {
  const { profile, ready } = useAuth()
  if (!ready) return null
  if (!profile) return <Login />
  return (
    <Layout>
      <Routes>
        <Route path="/" element={<Home />} />
        <Route path="/caja" element={<Guard perms={['CAJA']}><Cash /></Guard>} />
        <Route path="/ventas" element={<Guard perms={['VENTAS']}><Sales /></Guard>} />
        <Route path="/comisiones" element={<Guard perms={['COMISIONES']}><Commissions /></Guard>} />
        <Route path="/gastos-fijos" element={<Guard perms={['GASTOS_FIJOS']}><FixedExpenses /></Guard>} />
        <Route path="/pacientes" element={<Guard perms={['CLINICO', 'VENTAS']}><Patients /></Guard>} />
        <Route path="/agenda" element={<Guard perms={['CLINICO', 'VENTAS']}><Agenda /></Guard>} />
        <Route path="/personal" element={<Guard perms={['EMPLEADOS']}><Employees /></Guard>} />
        <Route path="/turnos" element={<Guard perms={['TURNOS']}><Shifts /></Guard>} />
        <Route path="/asistencia" element={<Guard perms={['TURNOS']}><Attendance /></Guard>} />
        <Route path="/incidencias" element={<Guard perms={['INCIDENCIAS']}><Incidents /></Guard>} />
        <Route path="/configuracion" element={<Guard perms={['CONFIGURACION']}><Settings /></Guard>} />
        <Route path="/reportes" element={<Guard perms={['REPORTES']}><MonthlyReports /></Guard>} />
        <Route path="/estadisticas" element={<Guard perms={['REPORTES']}><Statistics /></Guard>} />
        <Route path="/consulta" element={<Guard perms={['REPORTES']}><CustomReport /></Guard>} />
        <Route path="*" element={<Navigate to="/" replace />} />
      </Routes>
    </Layout>
  )
}
