import { createContext, useCallback, useContext, useEffect, useState, type ReactNode } from 'react'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { ApiError, api, sessionExpiredEvent } from '@/lib/api'
import { demoMode } from '@/lib/config'
import { clearDemoDrafts } from '@/lib/demo-draft'
import type { User } from '@/lib/types'

const key = ['auth', 'session'] as const

interface Auth {
  user: User | null | undefined
  isPending: boolean
  expired: boolean
  error: Error | null
  refresh: () => void
  signIn: (email: string, password: string) => Promise<User>
  signOut: () => Promise<void>
}

const AuthContext = createContext<Auth | null>(null)

export function AuthProvider({ children }: { children: ReactNode }) {
  const cache = useQueryClient()
  const [expired, setExpired] = useState(false)
  const session = useQuery({
    queryKey: key, retry: false, staleTime: Infinity,
    queryFn: async ({ signal }) => {
      try {
        return await api.session(signal)
      } catch (error) {
        if (error instanceof ApiError && error.status === 401) return null
        throw error
      }
    },
  })

  const clearProtected = useCallback(() => {
    const filter = { predicate: (query: { queryKey: readonly unknown[] }) => query.queryKey[0] !== 'auth' }
    void cache.cancelQueries(filter)
    cache.removeQueries(filter)
    cache.getMutationCache().clear()
  }, [cache])

  useEffect(() => {
    function expire() {
      if (!cache.getQueryData(key)) return
      if (demoMode) clearDemoDrafts()
      setExpired(true)
      cache.setQueryData(key, null)
      clearProtected()
    }
    window.addEventListener(sessionExpiredEvent, expire)
    return () => window.removeEventListener(sessionExpiredEvent, expire)
  }, [cache, clearProtected])

  async function signIn(email: string, password: string) {
    const user = await api.signIn({ email, password })
    clearProtected()
    setExpired(false)
    cache.setQueryData(key, user)
    return user
  }

  async function signOut() {
    try {
      await api.signOut()
    } catch (error) {
      if (!(error instanceof ApiError) || error.status !== 401) throw error
    }
    if (demoMode) clearDemoDrafts()
    setExpired(false)
    cache.setQueryData(key, null)
    clearProtected()
  }

  return <AuthContext.Provider value={{
    user: session.data,
    isPending: session.isPending,
    error: session.error,
    expired,
    refresh: () => { void session.refetch() },
    signIn, signOut,
  }}>{children}</AuthContext.Provider>
}

export function useAuth() {
  const value = useContext(AuthContext)
  if (!value) throw new Error('La session est indisponible.')
  return value
}
