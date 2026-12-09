import { Navigate, Outlet, useLocation } from 'react-router'
import { useSession } from '../../api/session'

/** Sends signed-out users to the login page and back here afterwards. */
export function RequireAuth() {
  const current = useSession()
  const location = useLocation()
  if (!current) {
    return <Navigate to="/login" replace state={{ from: location.pathname + location.search }} />
  }
  return <Outlet />
}
