import { useEffect, useRef } from 'react'
import { useAuth } from '../context/AuthContext.jsx'
import { useNotifications } from '../context/NotificationContext.jsx'
import { betService, marketService, evidenceService } from '../services/api.js'

const POLL_INTERVAL = 30000 // 30 seconds
const STORAGE_KEY = 'bm_poll_state'

const loadPrevState = () => {
  try {
    const raw = localStorage.getItem(STORAGE_KEY)
    return raw ? JSON.parse(raw) : {}
  } catch {
    return {}
  }
}

const savePrevState = (state) => {
  try {
    localStorage.setItem(STORAGE_KEY, JSON.stringify(state))
  } catch {
    // ignore
  }
}

export default function NotificationPoller() {
  const { user, isAuthenticated } = useAuth()
  const { addNotification } = useNotifications()
  const prevRef = useRef(loadPrevState())
  const intervalRef = useRef(null)

  useEffect(() => {
    if (!isAuthenticated || !user?.id) {
      if (intervalRef.current) {
        clearInterval(intervalRef.current)
        intervalRef.current = null
      }
      return
    }

    const poll = async () => {
      try {
        // Get user's tickets to know which markets they've bet on
        const tickets = await betService.portfolio('active', user.id)
        const resolved = await betService.portfolio('resolved', user.id)
        const allTickets = [...tickets, ...resolved]

        // Check for newly resolved tickets (balance update)
        const prevResolvedIds = new Set(prevState._resolvedTicketIds || [])
        const currentResolvedIds = new Set(resolved.map((t) => t.id))
        const newlyResolved = resolved.filter((t) => !prevResolvedIds.has(t.id))
        if (newlyResolved.length > 0) {
          for (const t of newlyResolved) {
            const won = t.state === 'REDEEMED'
            addNotification({
              type: 'ticket_resolved',
              title: won ? 'Apuesta ganada' : 'Apuesta resuelta',
              message: won
                ? `Tu apuesta en "${t.market}" ha ganado. Premio: ${t.potential} 💔.`
                : `Tu apuesta en "${t.market}" se ha resuelto. Sin premio.`,
            })
          }
          window.dispatchEvent(new CustomEvent('bm-balance-refresh'))
          window.dispatchEvent(new CustomEvent('bm-portfolio-refresh'))
        }

        // Check for newly executed orders
        const prevOrderIds = new Set(prevState._executedOrderIds || [])
        const orders = await orderService.portfolio(user.id).catch(() => [])
        const executedOrders = orders.filter((o) => o.status === 'COMPLETED')
        const newlyExecuted = executedOrders.filter((o) => !prevOrderIds.has(o.id))
        if (newlyExecuted.length > 0) {
          for (const o of newlyExecuted) {
            addNotification({
              type: 'order_executed',
              title: 'Pedido ejecutado',
              message: `Tu pedido programado en "${o.market}" se ha ejecutado. ${o.quantity} posiciones compradas.`,
            })
          }
          window.dispatchEvent(new CustomEvent('bm-balance-refresh'))
          window.dispatchEvent(new CustomEvent('bm-portfolio-refresh'))
          window.dispatchEvent(new CustomEvent('bm-market-resolved'))
        }

        const marketIds = [...new Set(allTickets.map((t) => t.market).filter(Boolean))]

        // We need market UUIDs, not descriptions. Get them from bets list.
        const bets = await marketService.list()
        const betById = new Map(bets.map((b) => [b.id, b]))

        // Collect unique market IDs the user has bet on
        const userMarketIds = new Set()
        for (const ticket of allTickets) {
          // Find the market by description match (best effort)
          const bet = bets.find((b) => b.title === ticket.market)
          if (bet) userMarketIds.add(bet.id)
        }

        const prevState = prevRef.current
        const newState = { ...prevState }

        for (const marketId of userMarketIds) {
          try {
            const market = await marketService.get(marketId)
            if (!market) continue

            const prev = prevState[marketId]

            // Check market state change (closed)
            if (prev && prev.state === 'ACTIVE' && market.status === 'CLOSED') {
              addNotification({
                type: 'market_closed',
                title: 'Mercado cerrado',
                message: `"${market.title}" se ha cerrado. Revisa tus resultados.`,
              })
            }

            // Check odds changes
            if (prev && prev.options) {
              for (const opt of market.options) {
                const prevOpt = prev.options.find((o) => o.id === opt.id)
                if (prevOpt && prevOpt.odds !== opt.odds) {
                  const ticket = allTickets.find((t) => {
                    const bet = bets.find((b) => b.id === marketId)
                    return bet && t.market === bet.title && t.option === opt.label
                  })
                  if (ticket) {
                    addNotification({
                      type: 'odds_change',
                      title: 'Cuota actualizada',
                      message: `La cuota de "${opt.label}" en "${market.title}" ha cambiado de x${prevOpt.odds.toFixed(2)} a x${opt.odds.toFixed(2)}.`,
                    })
                  }
                }
              }
            }

            // Check new evidence
            if (prev) {
              try {
                const evidence = await evidenceService.listForBet(marketId)
                const prevCount = prev.evidenceCount || 0
                if (evidence.length > prevCount) {
                  addNotification({
                    type: 'evidence',
                    title: 'Nueva prueba',
                    message: `Se ha añadido una nueva prueba en "${market.title}".`,
                  })
                }
                newState[marketId] = {
                  state: market.status,
                  options: market.options.map((o) => ({ id: o.id, odds: o.odds, probability: o.probability })),
                  evidenceCount: evidence.length,
                }
                newState._resolvedTicketIds = [...currentResolvedIds]
                newState._executedOrderIds = [...new Set(executedOrders.map((o) => o.id))]
              } catch {
                newState[marketId] = {
                  state: market.status,
                  options: market.options.map((o) => ({ id: o.id, odds: o.odds, probability: o.probability })),
                  evidenceCount: prev?.evidenceCount || 0,
                }
                newState._resolvedTicketIds = [...currentResolvedIds]
                newState._executedOrderIds = [...new Set(executedOrders.map((o) => o.id))]
              }
            } else {
              // First poll, just store state
              try {
                const evidence = await evidenceService.listForBet(marketId)
                newState[marketId] = {
                  state: market.status,
                  options: market.options.map((o) => ({ id: o.id, odds: o.odds, probability: o.probability })),
                  evidenceCount: evidence.length,
                }
                newState._resolvedTicketIds = [...currentResolvedIds]
                newState._executedOrderIds = [...new Set(executedOrders.map((o) => o.id))]
              } catch {
                newState[marketId] = {
                  state: market.status,
                  options: market.options.map((o) => ({ id: o.id, odds: o.odds, probability: o.probability })),
                  evidenceCount: 0,
                }
                newState._resolvedTicketIds = [...currentResolvedIds]
                newState._executedOrderIds = [...new Set(executedOrders.map((o) => o.id))]
              }
            }
          } catch {
            // Skip market on error
          }
        }

        prevRef.current = newState
        savePrevState(newState)
      } catch {
        // Skip poll on error
      }
    }

    // Initial poll after a short delay
    const timeout = setTimeout(poll, 5000)
    intervalRef.current = setInterval(poll, POLL_INTERVAL)

    return () => {
      clearTimeout(timeout)
      if (intervalRef.current) clearInterval(intervalRef.current)
    }
  }, [isAuthenticated, user?.id, addNotification])

  return null
}