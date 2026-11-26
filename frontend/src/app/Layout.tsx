import { useEffect, useRef, useState } from 'react'
import {
  BarChart3, ChevronDown, ChevronRight, FlaskConical, LayoutDashboard,
  Layers3, LogOut, Menu, PanelLeftClose, PanelLeftOpen, ShieldCheck, UsersRound, X, type LucideIcon,
} from 'lucide-react'
import { Link, NavLink, Outlet, useLocation } from 'react-router-dom'
import { ProfileDialog } from '@/features/account/ProfileDialog'
import { demoMode } from '@/lib/config'
import { roleLabels, type User } from '@/lib/types'
import { Button } from '@/ui/button'
import { BrandLogo } from '@/ui/BrandLogo'
import { ConfirmAction } from '@/ui/confirm'
import { Avatar } from '@/ui/presentation'
import { Notice } from '@/ui/states'
import { useAuth } from './auth'

interface NavItem { to: string; text: string; Icon: LucideIcon }

export interface WorkspaceContext {
  setAttendanceDraft: (value: 'clean' | 'dirty' | 'saving') => void
  statsSearch: string
  setStatsSearch: (value: string) => void
}

function navigation(user: User): NavItem[] {
  const items: NavItem[] = [{ to: '/', text: 'Tableau de bord', Icon: LayoutDashboard }]
  if (user.role === 'ADMIN') {
    items.push({ to: '/classes', text: 'Classes', Icon: Layers3 }, { to: '/etudiants', text: 'Étudiants', Icon: UsersRound })
    if (demoMode) items.push({ to: '/utilisateurs', text: 'Utilisateurs', Icon: ShieldCheck })
  }
  if (user.role === 'ENSEIGNANT') items.push({ to: '/classes', text: 'Mes classes', Icon: Layers3 })
  if (user.role === 'RESPONSABLE') items.push({ to: '/statistiques', text: 'Statistiques', Icon: BarChart3 })
  return items
}

export function Layout({ user }: { user: User }) {
  const [mobile, setMobile] = useState(false)
  const [collapsed, setCollapsed] = useState(false)
  const [profile, setProfile] = useState(false)
  const [signingOut, setSigningOut] = useState(false)
  const [confirmLogout, setConfirmLogout] = useState(false)
  const [attendanceDraft, setAttendanceDraft] = useState<'clean' | 'dirty' | 'saving'>('clean')
  const [statsSearch, setStatsSearch] = useState('')
  const [logoutError, setLogoutError] = useState('')
  const menuTrigger = useRef<HTMLButtonElement>(null)
  const menuClose = useRef<HTMLButtonElement>(null)
  const desktopToggle = useRef<HTMLButtonElement>(null)
  const sidebar = useRef<HTMLElement>(null)
  const location = useLocation()
  const auth = useAuth()
  const nav = navigation(user)
  const [, area, detail] = location.pathname.split('/')
  const section = nav.find((item) => item.to === '/' + area)?.text
    ?? (area === 'seances' ? 'Détail de la séance' : area === 'historique' ? 'Historique des présences'
      : area ? 'Page' : 'Tableau de bord')

  useEffect(() => {
    if (!mobile) return
    menuClose.current?.focus()
    function restoreMenuFocus() {
      setMobile(false)
      requestAnimationFrame(() => menuTrigger.current?.focus())
    }
    function handleMenuKeys(event: KeyboardEvent) {
      if (event.key === 'Escape') restoreMenuFocus()
      if (event.key !== 'Tab') return
      const items = sidebar.current?.querySelectorAll<HTMLElement>('a[href], button:not(:disabled)')
      const visible = Array.from(items ?? []).filter((item) => item.getClientRects().length)
      const first = visible[0]
      const last = visible.at(-1)
      if (event.shiftKey && document.activeElement === first && last) {
        event.preventDefault()
        last.focus()
      } else if (!event.shiftKey && document.activeElement === last && first) {
        event.preventDefault()
        first.focus()
      }
    }
    const desktop = window.matchMedia('(min-width: 791px)')
    function closeOnResize() {
      if (!desktop.matches) return
      setMobile(false)
      requestAnimationFrame(() => desktopToggle.current?.focus())
    }
    window.addEventListener('keydown', handleMenuKeys)
    desktop.addEventListener('change', closeOnResize)
    return () => {
      window.removeEventListener('keydown', handleMenuKeys)
      desktop.removeEventListener('change', closeOnResize)
    }
  }, [mobile])

  function closeMenu(restoreFocus = true) {
    setMobile(false)
    if (mobile && restoreFocus) requestAnimationFrame(() => menuTrigger.current?.focus())
  }

  async function logout() {
    setSigningOut(true)
    setLogoutError('')
    try {
      await auth.signOut()
    } catch {
      setLogoutError('La déconnexion n’a pas été confirmée. Réessayez.')
      setSigningOut(false)
    }
  }

  function requestLogout() {
    closeMenu()
    setProfile(false)
    if (attendanceDraft === 'saving') setLogoutError('Un enregistrement de présences est en cours. Attendez sa confirmation.')
    else if (attendanceDraft === 'dirty') setConfirmLogout(true)
    else void logout()
  }

  return <div className={'app-shell' + (collapsed ? ' sidebar-collapsed' : '')}>
    <a className="skip-link" href="#contenu" tabIndex={mobile ? -1 : undefined}>Aller au contenu</a>
    {mobile && <button type="button" className="mobile-overlay" onClick={() => closeMenu()} tabIndex={-1} aria-label="Fermer la navigation" />}
    <aside ref={sidebar} className={'sidebar' + (mobile ? ' sidebar-open' : '')} id="navigation-laterale"
      role={mobile ? 'dialog' : undefined} aria-modal={mobile || undefined} aria-label="Navigation CampusPrésence">
      <div className="sidebar-brand">
        <Link className="brand-link" to="/" aria-label="CampusPrésence · Tableau de bord" title="CampusPrésence"
          onClick={() => closeMenu()}>
          <BrandLogo variant="light" /><BrandLogo variant="icon" />
        </Link>
        <Button ref={menuClose} className="mobile-close" variant="ghost" size="icon" aria-label="Fermer le menu"
          onClick={() => closeMenu()}><X size={20} /></Button>
      </div>
      <div className="nav-group">
        <p className="nav-label">{roleLabels[user.role]}</p>
        <nav aria-label="Navigation principale">
          {nav.map(({ to, text, Icon }) => <NavLink key={to} to={to} end={to === '/'}
            onClick={() => closeMenu()} title={collapsed ? text : undefined}
            className={({ isActive }) => 'nav-link' + (isActive ? ' nav-active' : '')}>
            <Icon size={19} aria-hidden="true" /><span className="nav-text">{text}</span>
          </NavLink>)}
        </nav>
      </div>
      <div className="sidebar-footer">
        <div className="sidebar-user"><Avatar name={user.name} /><span><strong>{user.name}</strong><small>{roleLabels[user.role]}</small></span></div>
        <button type="button" className="nav-link logout" onClick={requestLogout} disabled={signingOut}
          title={collapsed ? 'Se déconnecter' : undefined}>
          <LogOut size={18} aria-hidden="true" /><span className="nav-text">{signingOut ? 'Déconnexion…' : 'Se déconnecter'}</span>
        </button>
      </div>
    </aside>
    <div className="workspace" inert={mobile}>
      <header className="topbar">
        <div className="topbar-section">
          <Button ref={menuTrigger} variant="ghost" size="icon" className="mobile-toggle" aria-label="Ouvrir le menu"
            aria-expanded={mobile} aria-controls="navigation-laterale" onClick={() => setMobile(!mobile)}>
            <Menu size={21} />
          </Button>
          <Link className="header-mark" to="/" aria-label="CampusPrésence · Accueil"><BrandLogo variant="icon" /></Link>
          <Button ref={desktopToggle} variant="ghost" size="icon" className="desktop-toggle" aria-controls="navigation-laterale"
            aria-expanded={!collapsed} aria-label={collapsed ? 'Déployer la navigation' : 'Réduire la navigation'}
            onClick={() => setCollapsed(!collapsed)}>{collapsed ? <PanelLeftOpen size={19} /> : <PanelLeftClose size={19} />}</Button>
          <nav className="breadcrumbs" aria-label="Fil d’Ariane">
            <ol>
              {area && <li><Link to="/">Accueil</Link><ChevronRight size={14} aria-hidden="true" /></li>}
              {detail && area === 'classes' && <li><Link to="/classes">{section}</Link><ChevronRight size={14} aria-hidden="true" /></li>}
              <li aria-current="page">{detail && area === 'classes' ? 'Détail de la classe' : section}</li>
            </ol>
          </nav>
        </div>
        <div className="topbar-tools">
          {demoMode ? <span className="mode-chip"><FlaskConical size={15} aria-hidden="true" /> Démonstration</span> :
            <span className="mode-chip mode-remote">API réelle</span>}
          <Button variant="ghost" aria-label="Mon profil" className="profile-trigger" onClick={() => setProfile(true)}>
            <Avatar name={user.name} /><span className="profile-name">{user.name}</span><ChevronDown size={15} />
          </Button>
        </div>
      </header>
      <main id="contenu" tabIndex={-1} className="page-content">
        {logoutError && <Notice tone="error">{logoutError}</Notice>}
        <Outlet context={{ setAttendanceDraft, statsSearch, setStatsSearch } satisfies WorkspaceContext} />
      </main>
    </div>
    {profile && <ProfileDialog user={user} close={() => setProfile(false)} logout={requestLogout} />}
    {confirmLogout && <ConfirmAction title="Se déconnecter avec une saisie non enregistrée"
      description="La déconnexion effacera la saisie locale. Vous pouvez annuler pour la sauvegarder."
      action="Se déconnecter" danger close={() => setConfirmLogout(false)} run={auth.signOut} />}
  </div>
}
