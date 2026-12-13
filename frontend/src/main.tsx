import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { createBrowserRouter, RouterProvider } from 'react-router'
import { AnalysisProvider } from '@/hooks/AnalysisProvider'
import { routes } from '@/routes'
import './index.css'

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <AnalysisProvider>
      <RouterProvider router={createBrowserRouter(routes)} />
    </AnalysisProvider>
  </StrictMode>,
)
