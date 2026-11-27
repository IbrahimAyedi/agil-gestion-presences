import { createRoot } from 'react-dom/client'
import { StrictMode } from 'react'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { RouterProvider } from 'react-router-dom'
import { AuthProvider } from '@/app/auth'
import { makeRouter } from '@/app/router'
import { ApiError } from '@/lib/api'
import { demoMode } from '@/lib/config'
import { ErrorPanel, Loading, StartupState } from '@/ui/states'
import './styles.css'

const root = createRoot(document.getElementById('root')!)
const cache = new QueryClient({
  defaultOptions: {
    queries: {
      staleTime: 20_000,
      refetchOnWindowFocus: false,
      retry: (failures, error) => failures < 1 && (!(error instanceof ApiError) || error.status >= 500),
    },
    mutations: { retry: false },
  },
})

async function bootstrap() {
  if (demoMode) {
    const { ensureMocking } = await import('@/mocks/browser')
    await ensureMocking()
  } else if ('serviceWorker' in navigator) {
    const registrations = await navigator.serviceWorker.getRegistrations()
    await Promise.all(
      registrations
        .filter((reg) => reg.active?.scriptURL.includes('mockServiceWorker.js'))
        .map((reg) => reg.unregister()),
    )
  }
  const router = makeRouter()
  root.render(<StrictMode><QueryClientProvider client={cache}>
    <AuthProvider><RouterProvider router={router} /></AuthProvider>
  </QueryClientProvider></StrictMode>)
}

root.render(<StartupState><Loading title="Chargement de CampusPrésence…" /></StartupState>)
void bootstrap().catch(() => {
  root.render(<StartupState><ErrorPanel
    error={new Error('Impossible de démarrer la démonstration. Vérifiez que les service workers sont autorisés.')}
    retry={() => window.location.reload()} /></StartupState>)
})
