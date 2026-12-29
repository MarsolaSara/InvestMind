import {
  useEffect,
  useId,
  useRef,
  type ButtonHTMLAttributes,
  type CSSProperties,
  type ReactNode,
} from 'react'
import { Icon, type IconName } from './Icon'
import { monthName } from '../utils/format'

function classNames(...values: Array<string | undefined | false>) {
  return values.filter(Boolean).join(' ')
}

export function PageHeader({
  eyebrow,
  title,
  description,
  action,
}: {
  eyebrow?: string
  title: string
  description?: string
  action?: ReactNode
}) {
  return (
    <header className="page-heading">
      <div>
        {eyebrow && <p className="page-eyebrow">{eyebrow}</p>}
        <h1>{title}</h1>
        {description && <p>{description}</p>}
      </div>
      {action && <div className="page-heading-actions">{action}</div>}
    </header>
  )
}

export function PrimaryButton({ children, icon = 'plus', className, type = 'button', ...props }: ButtonHTMLAttributes<HTMLButtonElement> & { icon?: IconName | null }) {
  return <button type={type} className={classNames('button button--primary', className)} {...props}>{icon && <Icon name={icon} size={17} />}{children}</button>
}

export function SecondaryButton({ children, icon, className, type = 'button', ...props }: ButtonHTMLAttributes<HTMLButtonElement> & { icon?: IconName }) {
  return <button type={type} className={classNames('button button--secondary', className)} {...props}>{icon && <Icon name={icon} size={17} />}{children}</button>
}

export function IconButton({ label, icon, danger = false, className, type = 'button', ...props }: ButtonHTMLAttributes<HTMLButtonElement> & { label: string; icon: IconName; danger?: boolean }) {
  return <button type={type} className={classNames('icon-button', danger && 'icon-button--danger', className)} aria-label={label} title={label} {...props}><Icon name={icon} size={17} /></button>
}

export function Modal({ title, description, onClose, children, size = 'medium' }: {
  title: string
  description?: string
  onClose: () => void
  children: ReactNode
  size?: 'small' | 'medium' | 'large'
}) {
  const titleId = useId()
  const descriptionId = useId()
  const dialogRef = useRef<HTMLElement>(null)
  const onCloseRef = useRef(onClose)
  const previousFocusRef = useRef<HTMLElement | null>(
    document.activeElement instanceof HTMLElement ? document.activeElement : null,
  )

  useEffect(() => {
    onCloseRef.current = onClose
  }, [onClose])

  useEffect(() => {
    const previousFocus = previousFocusRef.current
    const dialog = dialogRef.current

    const focusableElements = () => Array.from(
      dialog?.querySelectorAll<HTMLElement>(
        'a[href], button:not([disabled]), input:not([disabled]), select:not([disabled]), textarea:not([disabled]), [tabindex]:not([tabindex="-1"])',
      ) ?? [],
    )

    const focusedInsideDialog = document.activeElement instanceof HTMLElement
      && dialog?.contains(document.activeElement)
      ? document.activeElement
      : null
    const initialFocus = focusedInsideDialog
      ?? dialog?.querySelector<HTMLElement>('[autofocus]')
      ?? focusableElements()[0]
      ?? dialog
    initialFocus?.focus()

    const handleKeyDown = (event: KeyboardEvent) => {
      if (event.key === 'Escape') {
        event.preventDefault()
        onCloseRef.current()
        return
      }

      if (event.key !== 'Tab') return
      const focusable = focusableElements()
      if (focusable.length === 0) {
        event.preventDefault()
        dialog?.focus()
        return
      }

      const first = focusable[0]
      const last = focusable[focusable.length - 1]
      if (event.shiftKey && (document.activeElement === first || document.activeElement === dialog)) {
        event.preventDefault()
        last.focus()
      } else if (!event.shiftKey && document.activeElement === last) {
        event.preventDefault()
        first.focus()
      }
    }

    document.addEventListener('keydown', handleKeyDown)
    document.body.classList.add('modal-open')
    return () => {
      document.removeEventListener('keydown', handleKeyDown)
      document.body.classList.remove('modal-open')
      previousFocus?.focus()
    }
  }, [])

  return (
    <div className="modal-backdrop" role="presentation" onMouseDown={(event) => event.target === event.currentTarget && onClose()}>
      <section
        ref={dialogRef}
        className={`modal modal--${size}`}
        role="dialog"
        aria-modal="true"
        aria-labelledby={titleId}
        aria-describedby={description ? descriptionId : undefined}
        tabIndex={-1}
      >
        <header className="modal-header">
          <div><h2 id={titleId}>{title}</h2>{description && <p id={descriptionId}>{description}</p>}</div>
          <IconButton label="Fechar" icon="close" onClick={onClose} />
        </header>
        <div className="modal-content">{children}</div>
      </section>
    </div>
  )
}

export function LoadingState({ label = 'Carregando seus dados…' }: { label?: string }) {
  return (
    <div className="loading-state" role="status" aria-live="polite" aria-label={label}>
      <span className="sr-only">{label}</span>
      <div className="loading-skeleton" aria-hidden="true">
        <div className="loading-skeleton-heading"><Skeleton width="28%" height="0.7rem" /><Skeleton width="58%" height="2.2rem" /></div>
        <div className="loading-skeleton-grid">
          <Skeleton height="8rem" />
          <Skeleton height="8rem" />
          <Skeleton height="8rem" />
        </div>
        <Skeleton height="11rem" />
      </div>
    </div>
  )
}

export function Skeleton({ width = '100%', height = '1rem', className }: {
  width?: CSSProperties['width']
  height?: CSSProperties['height']
  className?: string
}) {
  return <span className={classNames('skeleton', className)} style={{ width, height }} aria-hidden="true" />
}

export function ErrorState({ message, onRetry }: { message: string; onRetry?: () => void }) {
  return <div className="error-state" role="alert"><span><Icon name="warning" /></span><div><strong>Algo não saiu como esperado</strong><p>{message}</p>{onRetry && <button type="button" onClick={onRetry}>Tentar novamente</button>}</div></div>
}

export function EmptyState({ icon = 'sparkles', title, description, action }: {
  icon?: IconName
  title: string
  description: string
  action?: ReactNode
}) {
  return <div className="empty-state"><span><Icon name={icon} size={24} /></span><h3>{title}</h3><p>{description}</p>{action}</div>
}

export function Badge({ children, tone = 'neutral' }: { children: ReactNode; tone?: 'success' | 'warning' | 'danger' | 'info' | 'neutral' }) {
  return <span className={`badge badge--${tone}`}>{children}</span>
}

export function MonthPicker({ year, month, onChange }: { year: number; month: number; onChange: (year: number, month: number) => void }) {
  const move = (offset: number) => {
    const next = new Date(year, month - 1 + offset, 1)
    onChange(next.getFullYear(), next.getMonth() + 1)
  }
  return (
    <div className="month-picker" role="group" aria-label="Selecionar competência">
      <IconButton label="Mês anterior" icon="chevron-left" onClick={() => move(-1)} />
      <span><Icon name="calendar" size={16} />{monthName(year, month)}</span>
      <IconButton label="Próximo mês" icon="chevron-right" onClick={() => move(1)} />
    </div>
  )
}

export function PageNavigation({ label, page, hasNext, onPageChange, className }: {
  label: string
  page: number
  hasNext: boolean
  onPageChange: (page: number) => void
  className?: string
}) {
  return (
    <nav className={classNames('page-pagination', className)} aria-label={label}>
      <SecondaryButton icon="chevron-left" disabled={page === 0} onClick={() => onPageChange(page - 1)}>Anterior</SecondaryButton>
      <span aria-live="polite">Página {page + 1}</span>
      <SecondaryButton disabled={!hasNext} onClick={() => onPageChange(page + 1)}>Próxima</SecondaryButton>
    </nav>
  )
}

export interface SegmentedOption<Value extends string> {
  value: Value
  label: ReactNode
  count?: number
  className?: string
}

export function SegmentedControl<Value extends string>({ label, value, options, onChange, className }: {
  label: string
  value: Value
  options: Array<SegmentedOption<Value>>
  onChange: (value: Value) => void
  className?: string
}) {
  return (
    <div className={classNames('segmented-control', className)} role="group" aria-label={label}>
      {options.map((option) => (
        <button
          type="button"
          key={option.value}
          className={classNames(value === option.value && 'active', option.className)}
          aria-pressed={value === option.value}
          onClick={() => onChange(option.value)}
        >
          {option.label}
          {option.count !== undefined && <span>{option.count}</span>}
        </button>
      ))}
    </div>
  )
}

export function FormError({ message }: { message: string | null }) {
  if (!message) return null
  return <div className="inline-error" role="alert"><Icon name="warning" size={16} />{message}</div>
}
