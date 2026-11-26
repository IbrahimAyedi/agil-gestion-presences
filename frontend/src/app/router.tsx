import type { ReactNode } from 'react'
import { createBrowserRouter, Navigate, useLocation, useRouteError } from 'react-router-dom'
import { UsersPage } from '@/features/account/UsersPage'
import { Login } from '@/features/auth/Login'
import { ClassDetailPage } from '@/features/classes/ClassDetailPage'
import { ClassList } from '@/features/classes/ClassList'
import { SessionPage } from '@/features/sessions/SessionPage'
import { Dashboard } from '@/features/statistics/Dashboard'
import { StatisticsPage } from '@/features/statistics/StatisticsPage'
import { StudentHistoryPage } from '@/features/students/StudentHistoryPage'
import { StudentList } from '@/features/students/StudentList'
import { ApiError } from '@/lib/api'
import { demoMode } from '@/lib/config'
import type { Role } from '@/lib/types'
import { ErrorPanel, Loading, StartupState } from '@/ui/states'
import { useAuth } from './auth'
import { Layout } from './Layout'

function ProtectedLayout() {
  const auth = useAuth()
  const location = useLocation()
  if (auth.isPending) return <StartupState><Loading title="Vérification de la session…" /></StartupState>
  if (auth.error) return <StartupState><ErrorPanel error={auth.error} retry={auth.refresh} /></StartupState>
  if (!auth.user) return <Navigate to="/connexion" state={{ from: location.pathname + location.search }} replace />
  return <Layout key={auth.user.id + ':' + auth.user.role} user={auth.user} />
}

function Permit({ roles, demo = false, children }: { roles: Role[]; demo?: boolean; children: ReactNode }) {
  const { user } = useAuth()
  if (!user || !roles.includes(user.role) || (demo && !demoMode)) {
    return <ErrorPanel error={new ApiError(403, 'Cette page n’est pas disponible dans votre espace.')} back="/" />
  }
  return children
}

function RouteError() {
  const error = useRouteError()
  return <StartupState><ErrorPanel
    error={error instanceof ApiError ? error : new Error('Cette page n’a pas pu être affichée.')}
    retry={() => window.location.reload()} back="/" /></StartupState>
}

const staff: Role[] = ['ADMIN', 'ENSEIGNANT']

export function makeRouter() {
  return createBrowserRouter([
    { path: '/connexion', element: <Login />, errorElement: <RouteError /> },
    {
      element: <ProtectedLayout />, errorElement: <RouteError />,
      children: [
        { index: true, element: <Dashboard /> },
        { path: 'classes', element: <Permit roles={staff}><ClassList /></Permit> },
        { path: 'classes/:classId', element: <Permit roles={staff}><ClassDetailPage /></Permit> },
        { path: 'etudiants', element: <Permit roles={['ADMIN']}><StudentList /></Permit> },
        { path: 'seances/:sessionId', element: <Permit roles={staff}><SessionPage /></Permit> },
        { path: 'statistiques', element: <Permit roles={['RESPONSABLE']}><StatisticsPage /></Permit> },
        { path: 'historique/:studentId', element: <StudentHistoryPage /> },
        { path: 'utilisateurs', element: <Permit roles={['ADMIN']} demo><UsersPage /></Permit> },
        { path: '*', element: <ErrorPanel error={new ApiError(404, 'Vérifiez l’adresse ou revenez à l’accueil.')} back="/" /> },
      ],
    },
  ])
}
