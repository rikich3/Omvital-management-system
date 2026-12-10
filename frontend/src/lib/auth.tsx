import { createContext, ReactNode, useCallback, useContext, useEffect, useState } from 'react'
import { api, setSedeParam, setUnauthorizedHandler, tokenStore } from '../api/client'
import type { Branch, Profile } from '../api/types'

interface AuthState {
  profile: Profile | null
  branches: Branch[]
  sede: number | null           // sede activa (null = todas, solo gerencia)
  setSede: (id: number | null) => void
  login: (u: string, p: string) => Promise<void>
  logout: () => void
  can: (...perms: string[]) => boolean
  branchName: (id?: number | null) => string
  ready: boolean
}
const Ctx = createContext<AuthState>(null!)
export const useAuth = () => useContext(Ctx)

export function AuthProvider({ children }: { children: ReactNode }) {
  const [profile, setProfile] = useState<Profile | null>(null)
  const [branches, setBranches] = useState<Branch[]>([])
  const [sede, setSedeState] = useState<number | null>(null)
  const [ready, setReady] = useState(false)

  const logout = useCallback(() => {
    tokenStore.clear()
    setProfile(null)
    setSedeParam(null)
  }, [])

  const boot = useCallback(async () => {
    const p = await api.get<Profile>('/auth/me')
    const b = await api.get<Branch[]>('/personal/branches')
    const saved = localStorage.getItem('oms.sede')
    const initial = p.allBranches ? (saved === 'all' ? null : saved ? Number(saved) : null) : p.sedeId
    setSedeParam(p.allBranches ? initial : null)
    setSedeState(initial)
    setBranches(b)
    setProfile(p)
  }, [])

  useEffect(() => {
    setUnauthorizedHandler(logout)
    if (!tokenStore.get()) { setReady(true); return }
    boot().catch(logout).finally(() => setReady(true))
  }, [boot, logout])

  const login = async (username: string, password: string) => {
    const r = await api.post<{ token: string }>('/auth/login', { username, password })
    tokenStore.set(r.token)
    await boot()
  }

  const setSede = (id: number | null) => {
    setSedeParam(id)
    setSedeState(id)
    localStorage.setItem('oms.sede', id == null ? 'all' : String(id))
  }

  const can = (...perms: string[]) => !!profile && perms.some((p) => profile.permissions.includes(p))
  const branchName = (id?: number | null) => branches.find((b) => b.id === id)?.name ?? '—'

  return <Ctx.Provider value={{ profile, branches, sede, setSede, login, logout, can, branchName, ready }}>{children}</Ctx.Provider>
}
