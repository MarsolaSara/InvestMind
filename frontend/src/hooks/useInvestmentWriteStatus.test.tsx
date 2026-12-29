import { act, renderHook } from '@testing-library/react'
import { expect, it } from 'vitest'
import { useInvestmentWriteStatus } from './useInvestmentWriteStatus'

it('não armazena corpo nem chave; aviso de envio pendente sobrevive à remontagem na mesma aba', () => {
  const first = renderHook(() => useInvestmentWriteStatus(42))
  act(() => first.result.current.start())
  expect(first.result.current.status).toBe('pending')
  expect(window.sessionStorage.getItem('investmind.investments.write-status.42')).toBe('pending')
  first.unmount()

  const again = renderHook(() => useInvestmentWriteStatus(42))
  expect(again.result.current.status).toBe('pending')
  act(() => again.result.current.uncertain())
  expect(again.result.current.status).toBe('uncertain')
  act(() => again.result.current.rejected())
  expect(again.result.current.status).toBe('uncertain')
  act(() => again.result.current.confirmed())
  expect(again.result.current.status).toBeNull()
  expect(window.sessionStorage.getItem('investmind.investments.write-status.42')).toBeNull()
})

it('rejeição explícita limpa apenas tentativa pendente, e avisos não vazam para outro titular', () => {
  const owner = renderHook(() => useInvestmentWriteStatus(42))
  const another = renderHook(() => useInvestmentWriteStatus(43))
  act(() => owner.result.current.start())
  expect(another.result.current.status).toBeNull()
  act(() => owner.result.current.rejected())
  expect(owner.result.current.status).toBeNull()
  act(() => owner.result.current.uncertain())
  expect(renderHook(() => useInvestmentWriteStatus(43)).result.current.status).toBeNull()
  expect(window.sessionStorage.getItem('investmind.investments.write-status.42')).toBe('uncertain')
})

it('componentes simultâneos da mesma sessão observam confirmação e incerteza', () => {
  const first = renderHook(() => useInvestmentWriteStatus(42))
  const second = renderHook(() => useInvestmentWriteStatus(42))
  act(() => first.result.current.start())
  expect(second.result.current.status).toBe('pending')
  act(() => second.result.current.uncertain())
  expect(first.result.current.status).toBe('uncertain')
  act(() => first.result.current.confirmed())
  expect(second.result.current.status).toBeNull()
})
