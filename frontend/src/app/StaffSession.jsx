import { createContext, useCallback, useContext, useState } from 'react'
import { api } from '../lib/api'

const StaffSession = createContext(null)

export function StaffSessionProvider({ children }) {
  const [session, setSession] = useState(null)
  const signOut = useCallback(() => setSession(null), [])
  const staffRequest = useCallback(async (path, options) => {
    try {
      return await api(path, { ...options, token: session?.token })
    } catch (error) {
      if (error.status === 401) signOut()
      throw error
    }
  }, [session, signOut])

  async function signIn(credentials) {
    const nextSession = await api('/staff/auth/login', { data: credentials })
    setSession(nextSession)
  }

  return (
    <StaffSession.Provider value={{ staff: session?.staff, signIn, signOut, staffRequest }}>
      {children}
    </StaffSession.Provider>
  )
}

export function useStaff() {
  return useContext(StaffSession)
}
