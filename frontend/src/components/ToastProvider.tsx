import {
  useCallback,
  useEffect,
  useMemo,
  useRef,
  useState,
  type ReactNode,
} from 'react'
import { Icon, type IconName } from './Icon'
import {
  ToastContext,
  type ToastInput,
  type ToastMessage,
  type ToastTone,
} from './toast-context'

const toneIcons: Record<ToastTone, IconName> = {
  success: 'check',
  danger: 'warning',
  warning: 'warning',
  info: 'sparkles',
}

let nextToastId = 0

export function ToastProvider({ children }: { children: ReactNode }) {
  const [toasts, setToasts] = useState<ToastMessage[]>([])
  const timers = useRef(new Map<string, number>())

  const dismissToast = useCallback((id: string) => {
    const timer = timers.current.get(id)
    if (timer !== undefined) window.clearTimeout(timer)
    timers.current.delete(id)
    setToasts((current) => current.filter((toast) => toast.id !== id))
  }, [])

  const pushToast = useCallback((input: ToastInput) => {
    const id = `toast-${++nextToastId}`
    const toast: ToastMessage = {
      ...input,
      id,
      tone: input.tone ?? 'info',
    }

    setToasts((current) => [...current, toast].slice(-4))

    const duration = input.duration ?? 5000
    if (duration > 0) {
      const timer = window.setTimeout(() => dismissToast(id), duration)
      timers.current.set(id, timer)
    }

    return id
  }, [dismissToast])

  useEffect(() => () => {
    timers.current.forEach((timer) => window.clearTimeout(timer))
    timers.current.clear()
  }, [])

  const value = useMemo(
    () => ({ pushToast, dismissToast }),
    [dismissToast, pushToast],
  )

  return (
    <ToastContext.Provider value={value}>
      {children}
      <div className="toast-viewport">
        {toasts.map((toast) => (
          <article
            className={`toast toast--${toast.tone}`}
            key={toast.id}
            role={toast.tone === 'danger' ? 'alert' : 'status'}
          >
            <span className="toast-icon"><Icon name={toneIcons[toast.tone]} size={18} /></span>
            <div>
              <strong>{toast.title}</strong>
              {toast.description && <p>{toast.description}</p>}
            </div>
            <button type="button" onClick={() => dismissToast(toast.id)} aria-label="Fechar notificação">
              <Icon name="close" size={16} />
            </button>
          </article>
        ))}
      </div>
    </ToastContext.Provider>
  )
}
