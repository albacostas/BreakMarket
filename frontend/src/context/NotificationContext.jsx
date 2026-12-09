import { createContext, useContext, useEffect, useMemo, useState } from 'react'

const NotificationContext = createContext(null)
const STORAGE_KEY = 'bm_notifications'
const MAX_ITEMS = 30

const load = () => {
  try {
    const raw = localStorage.getItem(STORAGE_KEY)
    const parsed = raw ? JSON.parse(raw) : []
    return Array.isArray(parsed) ? parsed : []
  } catch {
    return []
  }
}

export function NotificationProvider({ children }) {
  const [items, setItems] = useState(() => {
    // Only load notifications if user is authenticated (checked via localStorage flag)
    const authFlag = localStorage.getItem('bm_auth_flag')
    if (!authFlag) return []
    return load()
  })

  useEffect(() => {
    localStorage.setItem(STORAGE_KEY, JSON.stringify(items.slice(0, MAX_ITEMS)))
  }, [items])

  useEffect(() => {
    const onLogout = () => {
      setItems([])
      localStorage.removeItem(STORAGE_KEY)
    }
    window.addEventListener('bm-logout', onLogout)
    return () => window.removeEventListener('bm-logout', onLogout)
  }, [])

  useEffect(() => {
    const onBetPlaced = (event) => {
      const detail = event.detail || {}
      addNotification({
        type: 'bet',
        title: 'Apuesta registrada',
        message: detail.message || 'Tu jugada se ha sellado correctamente.',
      })
    }
    const onAppNotification = (event) => {
      const detail = event.detail || {}
      if (!detail.title && !detail.message) return
      addNotification({
        type: detail.type || 'info',
        title: detail.title || 'Notificación',
        message: detail.message || '',
      })
    }
    window.addEventListener('bm-bet-placed', onBetPlaced)
    window.addEventListener('bm-notification', onAppNotification)
    return () => {
      window.removeEventListener('bm-bet-placed', onBetPlaced)
      window.removeEventListener('bm-notification', onAppNotification)
    }
  }, [])

  const addNotification = ({ type = 'info', title, message }) => {
    const entry = {
      id: `${Date.now()}-${Math.random().toString(36).slice(2, 8)}`,
      type,
      title,
      message,
      read: false,
      createdAt: new Date().toISOString(),
    }
    setItems((prev) => [entry, ...prev].slice(0, MAX_ITEMS))
  }

  const markAllRead = () => setItems((prev) => prev.map((n) => ({ ...n, read: true })))
  const clearAll = () => setItems([])
  const markRead = (id) => setItems((prev) => prev.map((n) => (n.id === id ? { ...n, read: true } : n)))

  const unreadCount = useMemo(() => items.filter((n) => !n.read).length, [items])

  return (
    <NotificationContext.Provider value={{ items, unreadCount, addNotification, markAllRead, markRead, clearAll }}>
      {children}
    </NotificationContext.Provider>
  )
}

export const useNotifications = () => useContext(NotificationContext)
