import { useCallback, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { authApi, type AccessSession } from '../api/auth'
import { useAuth } from '../auth/useAuth'
import { storeAuthNotice } from '../auth/flow-state'
import { readableError, useApiResource } from '../hooks/useApiResource'
import { dateTime } from '../utils/format'
import { ErrorState, LoadingState, Modal } from './ui'
import '../session-management.css'

export function SessionManagementPanel() {
  const { session, signOut } = useAuth()
  const navigate = useNavigate()
  const [pagina, setPagina] = useState(0)
  const [confirmarTodas, setConfirmarTodas] = useState(false)
  const [actionError, setActionError] = useState<string | null>(null)
  const [submitting, setSubmitting] = useState(false)
  const loader = useCallback(() => {
    if (!session) throw new Error('Sessão indisponível')
    return authApi.sessions(session.token, pagina)
  }, [pagina, session])
  const { data, error, loading, refresh } = useApiResource(loader)

  async function encerrar(sessao: AccessSession) {
    if (!session || submitting) return
    setSubmitting(true)
    setActionError(null)
    try {
      await authApi.revokeSession(session.token, sessao.id)
      if (sessao.atual) {
        storeAuthNotice('Esta sessão foi encerrada no servidor.')
        signOut()
        navigate('/entrar', { replace: true })
      } else {
        refresh()
      }
    } catch (reason) {
      setActionError(readableError(reason))
    } finally {
      setSubmitting(false)
    }
  }

  async function encerrarTodas() {
    if (!session || submitting) return
    setSubmitting(true)
    setActionError(null)
    try {
      await authApi.revokeAllSessions(session.token)
      storeAuthNotice('Todas as sessões foram encerradas no servidor.')
      signOut()
      navigate('/entrar', { replace: true })
    } catch (reason) {
      setConfirmarTodas(false)
      setActionError(readableError(reason))
    } finally {
      setSubmitting(false)
    }
  }

  const paginaAtual = data?.pagina === pagina ? data : null

  return (
    <section className="session-management" aria-labelledby="sessions-title">
      <div className="session-management-heading">
        <div>
          <h3 id="sessions-title">Sessões ativas</h3>
          <p>Veja e encerre seus acessos. Você precisará de um novo código de segurança para entrar novamente.</p>
        </div>
        <button type="button" className="button button--secondary" onClick={() => setConfirmarTodas(true)} disabled={submitting}>
          Encerrar todas
        </button>
      </div>
      {actionError && <p role="alert" className="session-management-error">{actionError}</p>}
      {error && <ErrorState message={error} onRetry={refresh} />}
      {!error && (!paginaAtual || loading) && <LoadingState label="Carregando sessões…" />}
      {!error && paginaAtual && !loading && (
        <>
          {paginaAtual.sessoes.length === 0 && <p>Nenhuma sessão ativa nesta página.</p>}
          <ul>
            {paginaAtual.sessoes.map((sessao) => (
              <li key={sessao.id}>
                <div>
                  <strong>{sessao.atual ? 'Esta sessão' : 'Outro acesso'}</strong>
                  <span>Início: {dateTime(sessao.criadaEm)} · Expira: {dateTime(sessao.expiraEm)}</span>
                  <span>Endereço: {sessao.ip || 'não informado'} · Navegador: {sessao.userAgent || 'não informado'}</span>
                </div>
                <button type="button" className="button button--secondary" onClick={() => void encerrar(sessao)} disabled={submitting}>
                  Encerrar
                </button>
              </li>
            ))}
          </ul>
          <nav aria-label="Páginas das sessões" className="session-management-pages">
            <button type="button" disabled={pagina === 0 || submitting} onClick={() => setPagina(pagina - 1)}>Anterior</button>
            <span>Página {pagina + 1}</span>
            <button type="button" disabled={!paginaAtual.temProxima || submitting} onClick={() => setPagina(pagina + 1)}>Próxima</button>
          </nav>
        </>
      )}

      {confirmarTodas && (
        <Modal title="Encerrar todas as sessões?" description="O acesso nesta aba e nos demais dispositivos será encerrado. Você precisará fazer login e confirmar o 2FA novamente." onClose={() => setConfirmarTodas(false)} size="small">
          <div className="form-actions">
            <button type="button" className="button button--secondary" onClick={() => setConfirmarTodas(false)} disabled={submitting}>Cancelar</button>
            <button type="button" className="button button--danger" onClick={() => void encerrarTodas()} disabled={submitting}>
              {submitting ? 'Encerrando…' : 'Confirmar encerramento'}
            </button>
          </div>
        </Modal>
      )}
    </section>
  )
}
