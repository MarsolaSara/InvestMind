import { createContext } from 'react'

export type ToastTone = 'success' | 'danger' | 'warning' | 'info'

export interface ToastInput {
  title: string
  description?: string
  tone?: ToastTone
  duration?: number
}

export interface ToastMessage extends ToastInput {
  id: string
  tone: ToastTone
}

export interface ToastContextValue {
  pushToast: (toast: ToastInput) => string
  dismissToast: (id: string) => void
}

export const ToastContext = createContext<ToastContextValue | null>(null)
