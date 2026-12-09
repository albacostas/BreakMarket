import { NavLink } from 'react-router-dom'
import { Flame, PlusCircle, WalletCards, Trophy, LogIn, ClipboardCheck } from 'lucide-react'
import { useAuth } from '../context/AuthContext.jsx'

const items = [
  { to: '/', label: 'Portada', icon: Flame },
  { to: '/create', label: 'Publicar', icon: PlusCircle },
  { to: '/portfolio', label: 'Apuestas', icon: WalletCards },
  { to: '/leaderboard', label: 'Ranking', icon: Trophy },
]

export function DesktopNav() {
  const { user } = useAuth()
  return (
    <nav className="desktop-nav" aria-label="Navegación principal">
      <span className="nav-caption">Menú de mesa</span>
      {items.map(({ to, label, icon: Icon }) => (
        <NavLink key={to} to={to} className={({ isActive }) => `nav-item ${isActive ? 'active' : ''}`}>
          <Icon size={19} aria-hidden="true" /><span>{label}</span>
        </NavLink>
      ))}
      {user?.role === 'ADMIN' && (
        <NavLink to="/evidence-review" className={({ isActive }) => `nav-item ${isActive ? 'active' : ''}`}>
          <ClipboardCheck size={19} aria-hidden="true" /><span>Revisar pruebas</span>
        </NavLink>
      )}
    </nav>
  )
}

export function BottomNav() {
  const { user } = useAuth()
  return (
    <nav className={`bottom-nav ${user?.role === 'ADMIN' ? 'has-review-link' : ''}`} aria-label="Navegación móvil">
      {items.map(({ to, label, icon: Icon }) => (
        <NavLink key={to} to={to} className={({ isActive }) => `bottom-item ${isActive ? 'active' : ''}`}>
          <Icon size={22} aria-hidden="true" /><span>{label}</span>
        </NavLink>
      ))}
      {user?.role === 'ADMIN' && (
        <NavLink to="/evidence-review" className={({ isActive }) => `bottom-item ${isActive ? 'active' : ''}`}>
          <ClipboardCheck size={22} aria-hidden="true" /><span>Pruebas</span>
        </NavLink>
      )}
      {!user && (
        <NavLink to="/auth" className={({ isActive }) => `bottom-item ${isActive ? 'active' : ''}`}>
          <LogIn size={22} aria-hidden="true" /><span>Entrar</span>
        </NavLink>
      )}
    </nav>
  )
}
