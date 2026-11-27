import { useEffect, useRef } from 'react'
import { Link, NavLink, Navigate, Outlet, Route, Routes, useLocation } from 'react-router-dom'
import { EventDetails, Events, Register } from '../pages/Events'
import { FindTicket, Ticket } from '../pages/Tickets'
import { Attendees, CheckIn, StaffLogin } from '../pages/Staff'
import { EditEvent, ManageEvents, StaffDashboard } from '../pages/StaffEvents'
import { Icon } from '../components/Controls'
import { StaffSessionProvider, useStaff } from './StaffSession'
import { TicketSessionProvider } from './TicketSession'

function Layout() {
  const { pathname } = useLocation()
  const { staff, signOut } = useStaff()
  const main = useRef(null)
  const previousPath = useRef(pathname)

  useEffect(() => {
    if (previousPath.current !== pathname) {
      previousPath.current = pathname
      window.scrollTo(0, 0)
      main.current?.focus({ preventScroll: true })
    }
  }, [pathname])

  return (
    <>
      <a className="skip-link" href="#content">Skip to content</a>
      <header className="site-header">
        <div className="wrap header-inner">
          <Link className="brand" to="/">
            <span className="brand-mark"><Icon name="ticket" /></span>
            <span>Event Registration</span>
          </Link>
          <nav aria-label="Main navigation">
            <NavLink to="/" end>Events</NavLink>
            <NavLink to="/tickets/lookup">Find my ticket</NavLink>
            <NavLink to="/staff/check-in">Staff check-in</NavLink>
            {staff && <NavLink to="/staff/dashboard">Dashboard</NavLink>}
            {staff && <NavLink to="/staff/events">Manage events</NavLink>}
            {staff && <button type="button" onClick={signOut}>Sign out</button>}
          </nav>
        </div>
      </header>
      <main className="wrap page" id="content" ref={main} tabIndex={-1}><Outlet /></main>
      <footer className="site-footer">
        <div className="wrap footer-inner">
          <span>Event Registration</span>
          <span>Event times shown in Philippine time</span>
        </div>
      </footer>
    </>
  )
}

function StaffOnly() {
  const { staff } = useStaff()
  const location = useLocation()
  return staff ? <Outlet /> : <Navigate to="/staff/login" replace state={{ from: location.pathname }} />
}

function NotFound() {
  return <div className="page-heading"><h1>Page not found</h1><Link className="text-link" to="/">Browse events</Link></div>
}

export function App() {
  return (
    <StaffSessionProvider>
      <TicketSessionProvider>
        <Routes>
          <Route element={<Layout />}>
            <Route index element={<Events />} />
            <Route path="events/:id" element={<EventDetails />} />
            <Route path="events/:id/register" element={<Register />} />
            <Route path="tickets/lookup" element={<FindTicket />} />
            <Route path="tickets/view" element={<Ticket />} />
            <Route path="staff/login" element={<StaffLogin />} />
            <Route element={<StaffOnly />}>
              <Route path="staff/check-in" element={<CheckIn />} />
              <Route path="staff/dashboard" element={<StaffDashboard />} />
              <Route path="staff/events" element={<ManageEvents />} />
              <Route path="staff/events/new" element={<EditEvent />} />
              <Route path="staff/events/:id/edit" element={<EditEvent />} />
              <Route path="staff/events/:id/attendees" element={<Attendees />} />
            </Route>
            <Route path="*" element={<NotFound />} />
          </Route>
        </Routes>
      </TicketSessionProvider>
    </StaffSessionProvider>
  )
}
