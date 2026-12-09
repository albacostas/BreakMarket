import { Search, Bell, LogIn, LogOut, HeartCrack, UserRound, CheckCheck, Trash2, ChevronRight } from 'lucide-react'
import { useAuth } from '../context/AuthContext.jsx'
import { useNotifications } from '../context/NotificationContext.jsx'
import { Link } from 'react-router-dom'
import { useEffect, useRef, useState } from 'react'
import { DesktopNav } from './SideNav.jsx'

const timeAgo = (iso) => {
  if (!iso) return ''
  const diff = Date.now() - new Date(iso).getTime()
  const min = Math.floor(diff / 60000)
  if (min < 1) return 'ahora'
  if (min < 60) return `hace ${min} min`
  const h = Math.floor(min / 60)
  if (h < 24) return `hace ${h} h`
  const d = Math.floor(h / 24)
  return `hace ${d} d`
}

export default function Header({ search, onSearch }) {
  const { user, isAuthenticated, logout, refreshUser } = useAuth()
  const { items, unreadCount, markAllRead, markRead, clearAll } = useNotifications()
  const [localSearch, setLocalSearch] = useState(search || '')
  const [logoutError, setLogoutError] = useState('')
  const [openNotif, setOpenNotif] = useState(false)
  const notifRef = useRef(null)
  useEffect(() => setLocalSearch(search || ''), [search])

  useEffect(() => {
    const refresh = () => refreshUser?.()
    window.addEventListener('bm-balance-refresh', refresh)
    return () => window.removeEventListener('bm-balance-refresh', refresh)
  }, [refreshUser])

  useEffect(() => {
    if (!openNotif) return
    const onDoc = (e) => { if (!notifRef.current?.contains(e.target)) setOpenNotif(false) }
    const onKey = (e) => { if (e.key === 'Escape') setOpenNotif(false) }
    document.addEventListener('mousedown', onDoc)
    document.addEventListener('keydown', onKey)
    return () => { document.removeEventListener('mousedown', onDoc); document.removeEventListener('keydown', onKey) }
  }, [openNotif])

  const updateSearch = (value) => {
    setLocalSearch(value)
    onSearch?.(value)
    window.dispatchEvent(new CustomEvent('bm-search', { detail: value }))
  }

  const signOut = async () => {
    setLogoutError('')
    try {
      await logout()
    } catch {
      setLogoutError('No se pudo cerrar la sesión.')
    }
  }

  const toggleNotifications = () => {
    setOpenNotif((v) => {
      const next = !v
      if (next && unreadCount > 0) markAllRead()
      return next
    })
  }

  return (
    <header className="balatro-rail">
      <div className="rail-head">
        <Link to="/" className="brand" aria-label="Ir al inicio de BreakMarket">
          <span className="brand-mark"><HeartCrack size={23} aria-hidden="true" /></span>
          <span className="brand-copy">
            <strong>Break<span>Market</span></strong>
            <small>El Balatro del salseo</small>
          </span>
        </Link>

        <div className="rail-status" role="status">
          <span className="status-led" aria-hidden="true" />
          <div>
            <strong>Mesa abierta</strong>
            <small>Nº 069 · salseo en vivo</small>
          </div>
        </div>

        <Link to="/portfolio" className="balance-badge" aria-label="Ver cartera y Karma Coins">
          <span>Karma Coins</span>
          <strong>{(user?.balance ?? 0).toLocaleString('es-ES')} <b>💔</b></strong>
        </Link>

        {/* Search removed - not functional */}
      </div>

      <DesktopNav />

      <div className="rail-foot">
        <div className="rail-foot-row">
          <div className="notif-wrap" ref={notifRef}>
            <button
              className={`icon-button notif-button ${unreadCount > 0 ? 'has-unread' : ''}`}
              aria-label={unreadCount > 0 ? `Notificaciones (${unreadCount} sin leer)` : 'Notificaciones'}
              aria-expanded={openNotif}
              aria-haspopup="dialog"
              onClick={toggleNotifications}
            >
              <Bell size={18} aria-hidden="true" />
              {unreadCount > 0 && <i className="notif-dot" aria-hidden="true" />}
            </button>
            {openNotif && (
              <div className="notif-panel" role="dialog" aria-label="Notificaciones">
                <div className="notif-panel-head">
                  <strong>Notificaciones</strong>
                  {items.length > 0 && (
                    <button type="button" className="notif-clear" onClick={clearAll} aria-label="Borrar notificaciones">
                      <Trash2 size={14} />
                    </button>
                  )}
                </div>
                {items.length === 0 ? (
                  <p className="notif-empty">No tienes notificaciones.</p>
                ) : (
                  <ul className="notif-list">
                    {items.map((n) => (
                      <li key={n.id} className={`notif-item ${n.read ? '' : 'unread'}`}>
                        <button type="button" className="notif-item-btn" onClick={() => markRead(n.id)}>
                          <span className="notif-item-title">{n.title}</span>
                          {n.message && <span className="notif-item-msg">{n.message}</span>}
                          <span className="notif-item-time">{timeAgo(n.createdAt)}</span>
                        </button>
                      </li>
                    ))}
                  </ul>
                )}
                {items.length > 0 && (
                  <div className="notif-panel-foot">
                    <span className="notif-foot-note"><CheckCheck size={13} /> {unreadCount > 0 ? `${unreadCount} sin leer` : 'Todo leído'}</span>
                  </div>
                )}
              </div>
            )}
          </div>

          {isAuthenticated && user?.role && (
            <span className={`hud-role ${user.role === 'ADMIN' ? 'is-admin' : ''}`} title={`Rol: ${user.role}`}>
              {user.role === 'ADMIN' ? 'ADMIN' : 'JUGADOR'}
            </span>
          )}

          <Link
            to="/auth"
            className={`account-link ${isAuthenticated ? 'authenticated' : ''}`}
            aria-label={isAuthenticated ? 'Ver cuenta y detalles de sesión' : 'Abrir portal de inicio de sesión'}
            title={isAuthenticated ? 'Cuenta' : 'Iniciar sesión'}
          >
            {user?.avatar_url
              ? <img className="header-avatar" src={user.avatar_url} alt={`Avatar de ${user.username || 'jugador'}`} />
              : <span className="header-avatar header-avatar-empty">{isAuthenticated ? <UserRound size={17} /> : <LogIn size={16} />}</span>}
            <span className="account-copy">
              <strong>{isAuthenticated ? user?.username || 'Jugador' : 'Invitado'}</strong>
              <small>{isAuthenticated ? 'Cuenta conectada' : 'Entrar al club'}</small>
            </span>
            <ChevronRight size={15} className="account-arrow" aria-hidden="true" />
            {isAuthenticated && <span className="account-status-dot" aria-label="Sesión iniciada" />}
          </Link>

          {isAuthenticated && (
            <button className="icon-button header-logout" type="button" aria-label="Cerrar sesión" title="Cerrar sesión" onClick={signOut}>
              <LogOut size={16} />
            </button>
          )}
        </div>
      </div>

      {logoutError && <span className="header-auth-error" role="alert">{logoutError}</span>}
    </header>
  )
}
