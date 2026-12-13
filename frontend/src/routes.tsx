import { Navigate, type RouteObject } from 'react-router'
import { AppLayout } from '@/components/AppLayout'
import { DashboardPage } from '@/pages/DashboardPage'
import { EditorPage } from '@/pages/EditorPage'
import { ReportsPage } from '@/pages/ReportsPage'
import { RulesPage } from '@/pages/RulesPage'

// The four D-043 pages; unknown paths go back to the editor.
export const routes: RouteObject[] = [
  {
    element: <AppLayout />,
    children: [
      { path: '/', element: <EditorPage /> },
      { path: '/dashboard', element: <DashboardPage /> },
      { path: '/rules', element: <RulesPage /> },
      { path: '/reports', element: <ReportsPage /> },
      { path: '*', element: <Navigate to="/" replace /> },
    ],
  },
]
