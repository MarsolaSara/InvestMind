import { Icon } from './Icon'
import { useTheme } from '../theme/useTheme'

export function ThemeToggle({ compact = false }: { compact?: boolean }) {
  const { theme, toggleTheme } = useTheme()
  const dark = theme === 'dark'
  const label = dark ? 'Ativar tema claro' : 'Ativar tema escuro'

  return (
    <button
      type="button"
      className={`theme-toggle${compact ? ' theme-toggle--compact' : ''}`}
      onClick={toggleTheme}
      aria-label={label}
      aria-pressed={dark}
      title={label}
    >
      <Icon name={dark ? 'sun' : 'moon'} size={18} />
      {!compact && <span>{dark ? 'Tema claro' : 'Tema escuro'}</span>}
    </button>
  )
}
