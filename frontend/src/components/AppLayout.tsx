import { NavLink, Outlet } from 'react-router'
import { cn } from '@/lib/utils'

const NAV_ITEMS = [
  { to: '/', label: 'Editor' },
  { to: '/dashboard', label: 'Dashboard' },
  { to: '/rules', label: 'Rules' },
  { to: '/reports', label: 'Reports' },
] as const

export function AppLayout() {
  return (
    <div className="flex min-h-screen flex-col">
      <header className="border-b">
        <div className="mx-auto flex max-w-6xl flex-col gap-3 px-4 py-3 sm:flex-row sm:items-center sm:justify-between">
          <span className="flex items-center gap-2 font-semibold">
            <img src="/favicon.svg" alt="" className="size-6" />
            CodeGuard
          </span>
          <nav aria-label="Main" className="flex flex-wrap gap-1">
            {NAV_ITEMS.map(({ to, label }) => (
              <NavLink
                key={to}
                to={to}
                end
                className={({ isActive }) =>
                  cn(
                    'rounded-md px-3 py-1.5 text-sm font-medium transition-colors hover:bg-muted',
                    isActive && 'bg-primary text-primary-foreground hover:bg-primary/90',
                  )
                }
              >
                {label}
              </NavLink>
            ))}
          </nav>
        </div>
      </header>
      <main className="mx-auto w-full max-w-6xl flex-1 px-4 py-6">
        <Outlet />
      </main>
      <footer className="border-t px-4 py-3 text-center text-xs text-muted-foreground">
        Local analysis only. Results are rule-based findings, not a proof of correctness.
      </footer>
    </div>
  )
}
