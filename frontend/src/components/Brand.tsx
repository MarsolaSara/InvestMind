import { Link } from 'react-router-dom'

interface BrandProps {
  compact?: boolean
}

export function Brand({ compact = false }: BrandProps) {
  return (
    <Link className="brand" to="/" aria-label={compact ? 'InvestMind — início' : undefined}>
      <span className="brand-mark">IM</span>
      {!compact && <span>InvestMind</span>}
    </Link>
  )
}
