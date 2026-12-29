import { useCallback, useEffect, useState } from 'react'
import { useOutletContext } from 'react-router-dom'
import { financeApi } from '../api/finance'
import { useAuth } from '../auth/useAuth'
import { Icon, type IconName } from '../components/Icon'
import { Badge, EmptyState, ErrorState, IconButton, LoadingState, PageHeader, PageNavigation, SecondaryButton, SegmentedControl } from '../components/ui'
import { readableError, useApiResource } from '../hooks/useApiResource'
import { useDocumentTitle } from '../hooks/useDocumentTitle'
import { dateTime, label } from '../utils/format'

const PAGE_SIZE = 25
type NotificationFilter = 'all' | 'unread'

const typeIcon: Record<string, IconName> = {
  INFORMACAO: 'bell', ALERTA: 'warning', RISCO: 'shield', META: 'target', SISTEMA: 'sparkles',
}

function NotificationList({ token, filter, page, onPageChange, onRead, onRemove }: {
  token: string
  filter: NotificationFilter
  page: number
  onPageChange: (page: number) => void
  onRead: (id: number) => void
  onRemove: (id: number) => void
}) {
  const loader = useCallback(() => filter === 'all'
    ? financeApi.notificacoesPaginadas(token, page, PAGE_SIZE)
    : financeApi.notificacoesNaoLidasPaginadas(token, page, PAGE_SIZE), [filter, page, token])
  const { data, loading, error, refresh } = useApiResource(loader)

  useEffect(() => {
    if (!loading && !error && data?.items.length === 0 && page > 0) onPageChange(page - 1)
  }, [data, error, loading, onPageChange, page])

  if (loading) return <LoadingState label="Carregando notificações…" />
  if (error || !data) return <ErrorState message={error ?? 'Notificações indisponíveis.'} onRetry={refresh} />
  if (data.items.length === 0 && page > 0) return <LoadingState label="Voltando à página anterior…" />

  return (
    <section className="panel notification-panel">
      {data.items.length === 0 ? <EmptyState icon="bell" title={filter === 'unread' ? 'Tudo em dia por aqui' : 'Nenhuma notificação'} description={filter === 'unread' ? 'Você já conferiu todos os alertas.' : 'Avisaremos quando algo importante precisar da sua atenção.'} /> : <div className="notification-list">{data.items.map((notification) => <article className={`notification-item${notification.lida ? '' : ' unread'}`} key={notification.id}><span className={`notification-icon notification-icon--${notification.tipo.toLowerCase()}`}><Icon name={typeIcon[notification.tipo] ?? 'bell'} /></span><div className="notification-copy"><div><strong>{notification.titulo}</strong>{!notification.lida && <span className="unread-dot" />}</div><p>{notification.mensagem}</p><span>{dateTime(notification.dataCriacao)}</span></div><Badge tone={notification.tipo === 'RISCO' ? 'danger' : notification.tipo === 'ALERTA' ? 'warning' : notification.tipo === 'META' ? 'success' : 'info'}>{label(notification.tipo)}</Badge><div className="notification-actions">{!notification.lida && <IconButton label="Marcar como lida" icon="check" onClick={() => onRead(notification.id)} />}<IconButton label="Excluir notificação" icon="trash" danger onClick={() => onRemove(notification.id)} /></div></article>)}</div>}
      <PageNavigation label={filter === 'unread' ? 'Páginas de notificações não lidas' : 'Páginas de notificações'} page={page} hasNext={data.temProxima} onPageChange={onPageChange} />
    </section>
  )
}

export function NotificationsPage() {
  const { session } = useAuth()
  const layout = useOutletContext<{ refreshNotificationCount: () => void } | null>()
  const [filter, setFilter] = useState<NotificationFilter>('all')
  const [allPage, setAllPage] = useState(0)
  const [unreadPage, setUnreadPage] = useState(0)
  const [revision, setRevision] = useState(0)
  const [actionError, setActionError] = useState<string | null>(null)
  const [markingAll, setMarkingAll] = useState(false)
  useDocumentTitle('Notificações')

  const token = session?.token
  const countState = useApiResource(useCallback(() => token
    ? financeApi.notificacoesNaoLidas(token)
    : Promise.reject(new Error('Sessão indisponível')), [token]))
  const unreadCount = !countState.loading && !countState.error
    && typeof countState.data === 'number' && Number.isSafeInteger(countState.data) && countState.data >= 0
    ? countState.data : null

  function refreshNotifications() {
    setRevision((current) => current + 1)
    countState.refresh()
    layout?.refreshNotificationCount()
  }

  async function read(id: number) {
    if (!token) return
    setActionError(null)
    try {
      await financeApi.lerNotificacao(token, id)
      refreshNotifications()
    } catch (reason) { setActionError(readableError(reason)) }
  }

  async function remove(id: number) {
    if (!token) return
    setActionError(null)
    try {
      await financeApi.excluirNotificacao(token, id)
      refreshNotifications()
    } catch (reason) { setActionError(readableError(reason)) }
  }

  async function readAll() {
    if (!token || markingAll) return
    setMarkingAll(true)
    setActionError(null)
    try {
      await financeApi.lerTodasNotificacoes(token)
      setUnreadPage(0)
      refreshNotifications()
    } catch (reason) { setActionError(readableError(reason)) }
    finally { setMarkingAll(false) }
  }

  const page = filter === 'all' ? allPage : unreadPage

  return (
    <div className="page-stack notifications-page">
      <PageHeader eyebrow="Central de atenção" title="Notificações" description="Alertas importantes sobre saldos, orçamento, carteira e metas." action={!countState.loading && unreadCount !== 0 ? <SecondaryButton icon="check" disabled={markingAll} onClick={() => void readAll()}>{markingAll ? 'Marcando…' : 'Marcar todas como lidas'}</SecondaryButton> : undefined} />
      <div className="toolbar-row"><SegmentedControl label="Filtrar notificações" value={filter} onChange={setFilter} options={[{ value: 'all', label: 'Todas' }, { value: 'unread', label: 'Não lidas', count: unreadCount ?? undefined }]} /><div className="toolbar-summary"><span>Não lidas</span><strong>{unreadCount ?? (countState.loading ? 'Carregando…' : 'Indisponível')}</strong>{!countState.loading && unreadCount === null && <button className="toolbar-summary-retry" type="button" onClick={countState.refresh}>Tentar novamente</button>}</div></div>
      {actionError && <div className="soft-warning"><Icon name="warning" size={16} />{actionError}<button type="button" onClick={() => setActionError(null)}>Fechar</button></div>}
      {token && <NotificationList key={`${filter}-${page}-${revision}-${token}`} token={token} filter={filter} page={page} onPageChange={filter === 'all' ? setAllPage : setUnreadPage} onRead={(id) => void read(id)} onRemove={(id) => void remove(id)} />}
    </div>
  )
}
