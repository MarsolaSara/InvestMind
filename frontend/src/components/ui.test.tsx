import { useState } from 'react'
import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it } from 'vitest'
import { ToastProvider } from './ToastProvider'
import { Modal, SegmentedControl } from './ui'
import { useToast } from './useToast'

function ModalHarness() {
  const [open, setOpen] = useState(false)
  return (
    <>
      <button type="button" onClick={() => setOpen(true)}>Abrir modal</button>
      {open && (
        <Modal title="Editar informação" description="Revise os dados." onClose={() => setOpen(false)}>
          <label>
            Nome
            <input aria-label="Nome" autoFocus />
          </label>
          <button type="button">Salvar</button>
        </Modal>
      )}
    </>
  )
}

function ToastHarness() {
  const { pushToast } = useToast()
  return (
    <button type="button" onClick={() => pushToast({ title: 'Conta salva', description: 'Alterações concluídas.', tone: 'success', duration: 0 })}>
      Notificar
    </button>
  )
}

describe('componentes compartilhados', () => {
  it('mantém o foco no modal, fecha com Escape e restaura o acionador', async () => {
    const user = userEvent.setup()
    render(<ModalHarness />)

    const opener = screen.getByRole('button', { name: 'Abrir modal' })
    await user.click(opener)

    const dialog = screen.getByRole('dialog', { name: 'Editar informação' })
    expect(dialog).toHaveAttribute('aria-describedby')
    expect(screen.getByRole('textbox', { name: 'Nome' })).toHaveFocus()

    const close = within(dialog).getByRole('button', { name: 'Fechar' })
    close.focus()
    await user.tab({ shift: true })
    expect(within(dialog).getByRole('button', { name: 'Salvar' })).toHaveFocus()

    await user.keyboard('{Escape}')
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
    expect(opener).toHaveFocus()
  })

  it('expõe o estado dos controles segmentados', async () => {
    const user = userEvent.setup()

    function Harness() {
      const [value, setValue] = useState<'all' | 'unread'>('all')
      return (
        <SegmentedControl
          label="Filtrar notificações"
          value={value}
          onChange={setValue}
          options={[
            { value: 'all', label: 'Todas', count: 4 },
            { value: 'unread', label: 'Não lidas', count: 2 },
          ]}
        />
      )
    }

    render(<Harness />)
    const group = screen.getByRole('group', { name: 'Filtrar notificações' })
    expect(within(group).getByRole('button', { name: /Todas/ })).toHaveAttribute('aria-pressed', 'true')

    await user.click(within(group).getByRole('button', { name: /Não lidas/ }))

    expect(within(group).getByRole('button', { name: /Não lidas/ })).toHaveAttribute('aria-pressed', 'true')
    expect(within(group).getByRole('button', { name: /Todas/ })).toHaveAttribute('aria-pressed', 'false')
  })

  it('publica e permite dispensar um toast acessível', async () => {
    const user = userEvent.setup()
    render(<ToastProvider><ToastHarness /></ToastProvider>)

    await user.click(screen.getByRole('button', { name: 'Notificar' }))

    const toast = screen.getByRole('status')
    expect(toast).toHaveTextContent('Conta salva')
    expect(toast).toHaveTextContent('Alterações concluídas.')

    await user.click(within(toast).getByRole('button', { name: 'Fechar notificação' }))
    expect(screen.queryByText('Conta salva')).not.toBeInTheDocument()
  })
})
