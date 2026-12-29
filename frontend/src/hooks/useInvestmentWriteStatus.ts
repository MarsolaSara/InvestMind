import { useEffect, useState } from 'react'

type WriteStatus = 'pending' | 'uncertain' | null

interface StatusEvent {
  userId: number
  status: WriteStatus
}

const storagePrefix = 'investmind.investments.write-status.'
const statusEvent = 'investmind:investment-write-status'

function readStatus(userId: number | null): WriteStatus {
  if (userId === null) return null
  try {
    const value = window.sessionStorage.getItem(`${storagePrefix}${userId}`)
    return value === 'pending' || value === 'uncertain' ? value : null
  } catch {
    return null
  }
}

export function useInvestmentWriteStatus(userId: number | undefined) {
  const ownerId = userId != null && Number.isSafeInteger(userId) && userId > 0 ? userId : null
  const [state, setState] = useState(() => ({ ownerId, status: readStatus(ownerId) }))
  const status = state.ownerId === ownerId ? state.status : readStatus(ownerId)

  useEffect(() => {
    const receive = (event: Event) => {
      const change = (event as CustomEvent<StatusEvent>).detail
      if (change?.userId === ownerId) setState({ ownerId, status: change.status })
    }
    window.addEventListener(statusEvent, receive)
    return () => window.removeEventListener(statusEvent, receive)
  }, [ownerId])

  function changeStatus(next: WriteStatus) {
    if (ownerId === null) return
    try {
      if (next === null) window.sessionStorage.removeItem(`${storagePrefix}${ownerId}`)
      else window.sessionStorage.setItem(`${storagePrefix}${ownerId}`, next)
    } catch {
      // O aviso continua no componente atual; sem storage não sobrevive à navegação.
    }
    setState({ ownerId, status: next })
    window.dispatchEvent(new CustomEvent<StatusEvent>(statusEvent, {
      detail: { userId: ownerId, status: next },
    }))
  }

  return {
    status,
    start: () => { if (status === null && readStatus(ownerId) === null) changeStatus('pending') },
    uncertain: () => changeStatus('uncertain'),
    confirmed: () => changeStatus(null),
    rejected: () => {
      // Uma rejeição posterior não apaga uma tentativa anteriormente incerta.
      if (readStatus(ownerId) !== 'uncertain' && status !== 'uncertain') changeStatus(null)
    },
  }
}
