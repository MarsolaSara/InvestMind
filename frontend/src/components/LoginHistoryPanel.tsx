import { useCallback } from 'react'
import { authApi, type LoginHistoryEvent } from '../api/auth'
import { useAuth } from '../auth/useAuth'
import { useApiResource } from '../hooks/useApiResource'
import { dateTime } from '../utils/format'
import { ErrorState, LoadingState } from './ui'
import '../login-history.css'

const resultLabels: Record<LoginHistoryEvent['resultado'], string> = {
  SUCESSO: 'Acesso confirmado',
  SENHA_INCORRETA: 'Senha incorreta',
  CODIGO_INCORRETO: 'Código incorreto',
  BLOQUEADO: 'Acesso bloqueado',
}

export function LoginHistoryPanel() {
  const { session } = useAuth()
  const loader = useCallback(() => {
    if (!session) throw new Error('Sessão indisponível')
    return authApi.loginHistory(session.token)
  }, [session])
  const { data, loading, error, refresh } = useApiResource(loader)

  return (
    <section className="login-history" aria-labelledby="login-history-title">
      <h3 id="login-history-title">Histórico de acesso</h3>
      <p>Últimos 20 eventos de autenticação associados à sua conta. O endereço e o navegador são os informados na requisição.</p>
      {loading && !data && <LoadingState label="Carregando histórico de acesso…" />}
      {error && <ErrorState message={error} onRetry={refresh} />}
      {data?.length === 0 && <p>Nenhum evento de acesso registrado.</p>}
      {data && data.length > 0 && (
        <ol>
          {data.map((evento, index) => (
            <li key={`${evento.data}-${index}`}>
              <div>
                <strong>{resultLabels[evento.resultado] ?? 'Evento de autenticação'}</strong>
                <time dateTime={evento.data}>{dateTime(evento.data)}</time>
              </div>
              <span>Endereço: {evento.ip || 'não informado'}</span>
              <span>Navegador: {evento.userAgent || 'não informado'}</span>
            </li>
          ))}
        </ol>
      )}
    </section>
  )
}
