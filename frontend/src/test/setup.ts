import '@testing-library/jest-dom/vitest'
import { cleanup } from '@testing-library/react'
import { afterEach } from 'vitest'

afterEach(() => {
  cleanup()
  window.sessionStorage.clear()
  window.localStorage.clear()
  window.history.replaceState(null, '', '/')
  document.title = 'InvestMind'
  delete document.documentElement.dataset.theme
  document.documentElement.style.removeProperty('color-scheme')
})
