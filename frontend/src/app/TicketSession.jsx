import { createContext, useContext, useState } from 'react'

const TicketSession = createContext(null)

export function TicketSessionProvider({ children }) {
  const [ticket, setTicket] = useState(null)
  return (
    <TicketSession.Provider value={{ ticket, setTicket }}>
      {children}
    </TicketSession.Provider>
  )
}

export function useTicket() {
  return useContext(TicketSession)
}
