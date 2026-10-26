interface NavigationState {
  from?: unknown
  notice?: unknown
}

function asNavigationState(value: unknown): NavigationState {
  return typeof value === 'object' && value !== null
    ? (value as NavigationState)
    : {}
}

export function readDestination(value: unknown) {
  const { from } = asNavigationState(value)
  return typeof from === 'string' && from.startsWith('/') && !from.startsWith('//')
    ? from
    : '/app'
}

export function readNotice(value: unknown) {
  const { notice } = asNavigationState(value)
  return typeof notice === 'string' ? notice : null
}
