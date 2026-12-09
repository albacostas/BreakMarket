import { useEffect, useRef } from 'react'
import { useAuth } from '../context/AuthContext.jsx'
import { useNotifications } from '../context/NotificationContext.jsx'
import { betService, getAccessToken, getApiUrl, orderService } from '../services/api.js'

const RECONNECT_DELAY = 1500

const wait = (milliseconds, signal) => new Promise((resolve) => {
  const onAbort = () => {
    clearTimeout(timeout)
    resolve()
  }
  const timeout = setTimeout(() => {
    signal.removeEventListener('abort', onAbort)
    resolve()
  }, milliseconds)
  signal.addEventListener('abort', onAbort, { once: true })
})

const formatOdds = (value) => {
  const odds = Number(value)
  return Number.isFinite(odds) && odds > 0
    ? `x${odds.toLocaleString('es-ES', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`
    : 'sin cuota disponible'
}

const describeNewTicket = ({ bet, options }) => {
  const currentOdds = options
    .map((option) => `${option.description}: ${formatOdds(option.currentRate)}`)
    .join(' · ')

  return {
    type: 'bet_update',
    title: 'Cuotas actualizadas',
    message: `Se ha registrado una nueva apuesta en «${bet.description}». Cuotas actuales: ${currentOdds || 'consulta el mercado.'}`,
  }
}

const describeResolution = async ({ bet, options }, userId) => {
  const winners = options.filter((option) => option.status === 'WINNER')
  const winnerLabels = winners.map((option) => option.description)
  const winnerText = winnerLabels.length ? winnerLabels.join(', ') : 'resultado no disponible'

  try {
    const tickets = await betService.portfolio('resolved', userId)
    const positions = tickets.filter((ticket) => ticket.marketId === bet.uuid)
    const won = positions.filter((ticket) => ticket.state === 'REDEEMED')
    const lost = positions.filter((ticket) => ticket.state === 'LOST')

    if (won.length && lost.length) {
      return {
        type: 'bet_resolved',
        title: 'Apuesta resuelta',
        message: `Tu posición en «${bet.description}»: ganaste ${won.length} ${won.length === 1 ? 'ticket' : 'tickets'} y perdiste ${lost.length}. Resultado ganador: ${winnerText}.`,
      }
    }
    if (won.length) {
      return {
        type: 'bet_resolved',
        title: '¡Posición ganadora!',
        message: `Tu posición en «${bet.description}» ha ganado con la opción «${winnerText}».`,
      }
    }
    if (lost.length) {
      return {
        type: 'bet_resolved',
        title: 'Apuesta resuelta',
        message: `Tu posición en «${bet.description}» no ha ganado. Resultado ganador: ${winnerText}.`,
      }
    }
  } catch (error) {
    console.warn('No se pudo consultar la posición del usuario para personalizar la resolución.', error)
  }

  return {
    type: 'bet_resolved',
    title: 'Mercado resuelto',
    message: `«${bet.description}» se ha resuelto. Opción ganadora: ${winnerText}.`,
  }
}

const readEventStream = async (response, onEvent) => {
  if (!response.body) throw new Error('El navegador no admite la lectura del stream SSE.')

  const reader = response.body.getReader()
  const decoder = new TextDecoder()
  let buffer = ''
  let eventName = ''
  let data = []

  const dispatch = async () => {
    if (eventName && data.length) {
      await onEvent(eventName, data.join('\n'))
    }
    eventName = ''
    data = []
  }

  const processLine = async (line) => {
    if (line.endsWith('\r')) line = line.slice(0, -1)
    if (!line) {
      await dispatch()
      return
    }
    if (line.startsWith(':')) return

    const separator = line.indexOf(':')
    const field = separator < 0 ? line : line.slice(0, separator)
    const value = separator < 0 ? '' : line.slice(separator + 1).replace(/^ /, '')
    if (field === 'event') eventName = value
    if (field === 'data') data.push(value)
  }

  while (true) {
    const { done, value } = await reader.read()
    if (done) break
    buffer += decoder.decode(value, { stream: true })

    let newline = buffer.indexOf('\n')
    while (newline >= 0) {
      await processLine(buffer.slice(0, newline))
      buffer = buffer.slice(newline + 1)
      newline = buffer.indexOf('\n')
    }
  }
}

const parseEvent = (rawEvent) => {
  try {
    return JSON.parse(rawEvent)
  } catch (error) {
    console.warn('Se ignoró una notificación SSE con formato JSON inválido.', error)
    return null
  }
}

const describeOrderUpdate = async (order) => {
  const details = await orderService.notificationDetails(order)
  if (order.status === 'FAILED') {
    return {
      type: 'order',
      title: 'Pedido no ejecutado',
      message: `Tu pedido de ${order.quantity} ${order.quantity === 1 ? 'posición' : 'posiciones'} para «${details.option}» en «${details.market}» no se pudo ejecutar: ${order.errorMessage || 'se produjo un error.'}`,
    }
  }

  const direction = order.orderType === 'BUY_HIGHER' ? 'superó' : 'bajó de'
  return {
    type: 'order',
    title: 'Pedido ejecutado',
    message: `Tu pedido de ${order.quantity} ${order.quantity === 1 ? 'posición' : 'posiciones'} para «${details.option}» en «${details.market}» se ejecutó cuando la cuota ${direction} ${formatOdds(order.targetRate)}.`,
  }
}

export default function BetUpdateStream() {
  const { isAuthenticated, user } = useAuth()
  const { addNotification } = useNotifications()
  const addNotificationRef = useRef(addNotification)
  addNotificationRef.current = addNotification

  useEffect(() => {
    if (!isAuthenticated || !user?.id) return undefined

    const controller = new AbortController()
    const connect = async (path, handler) => {
      let reconnectDelay = RECONNECT_DELAY
      while (!controller.signal.aborted) {
        try {
          const token = await getAccessToken()
          if (!token) throw new Error('No hay un token de acceso disponible para SSE.')

          const response = await fetch(getApiUrl(path), {
            headers: {
              Accept: 'text/event-stream',
              Authorization: `Bearer ${token}`,
            },
            signal: controller.signal,
          })
          if (!response.ok) throw new Error(`La conexión SSE respondió HTTP ${response.status}.`)

          await readEventStream(response, handler)
          reconnectDelay = RECONNECT_DELAY
        } catch (error) {
          if (controller.signal.aborted) break
          console.warn('Se perdió la conexión con las notificaciones de apuestas.', error)
        }

        if (!controller.signal.aborted) {
          await wait(reconnectDelay, controller.signal)
          reconnectDelay = Math.min(reconnectDelay * 2, 30000)
        }
      }
    }

    const handleBetEvent = async (eventName, rawEvent) => {
      if (eventName !== 'bet-update') return
      const event = parseEvent(rawEvent)
      if (!event?.bet?.uuid || !Array.isArray(event.options)) return

      let notification
      if (event.type === 'NEW_TICKET') {
        notification = describeNewTicket(event)
      } else if (event.type === 'RESOLVED') {
        notification = await describeResolution(event, user.id)
      } else {
        return
      }
      addNotificationRef.current(notification)
    }

    const handleOrderEvent = async (eventName, rawEvent) => {
      if (eventName !== 'order-update') return
      const order = parseEvent(rawEvent)
      if (!order?.orderUUID || !['COMPLETED', 'FAILED'].includes(order.status)) return

      try {
        addNotificationRef.current(await describeOrderUpdate(order))
      } catch (error) {
        console.warn('No se pudieron cargar los datos del pedido ejecutado.', error)
        addNotificationRef.current({
          type: 'order',
          title: order.status === 'FAILED' ? 'Pedido no ejecutado' : 'Pedido ejecutado',
          message: order.status === 'FAILED'
            ? `Tu pedido no se pudo ejecutar: ${order.errorMessage || 'se produjo un error.'}`
            : `Tu pedido de ${order.quantity} ${order.quantity === 1 ? 'posición' : 'posiciones'} se ha ejecutado.`,
        })
      }
    }

    void Promise.all([
      connect('/bets/notifications', handleBetEvent),
      connect('/orders/notifications', handleOrderEvent),
    ])
    return () => controller.abort()
  }, [isAuthenticated, user?.id])

  return null
}
