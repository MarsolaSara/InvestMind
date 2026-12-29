import { useCallback, useState, type FormEvent } from 'react'
import { useNavigate } from 'react-router-dom'
import { ApiError } from '../api/http'
import { financeApi } from '../api/finance'
import { storeAuthNotice } from '../auth/flow-state'
import { useAuth } from '../auth/useAuth'
import { Icon } from '../components/Icon'
import { LoginHistoryPanel } from '../components/LoginHistoryPanel'
import { PersonalDataExportPanel } from '../components/PersonalDataExportPanel'
import { SessionManagementPanel } from '../components/SessionManagementPanel'
import { Badge, ErrorState, FormError, LoadingState, Modal, PageHeader, PrimaryButton, SecondaryButton } from '../components/ui'
import { readableError, useApiResource } from '../hooks/useApiResource'
import { useDocumentTitle } from '../hooks/useDocumentTitle'
import { dateTime, initials, label } from '../utils/format'

type Tab = 'personal' | 'investor' | 'security'

export function ProfilePage() {
  const { session, signOut } = useAuth()
  const navigate = useNavigate()
  const [tab, setTab] = useState<Tab>('personal')
  const [userForm, setUserForm] = useState<{ nome: string; email: string } | null>(null)
  const [passwordForm, setPasswordForm] = useState({ atual: '', nova: '', confirmacao: '' })
  const [answers, setAnswers] = useState<Record<number, number>>({})
  const [deleteOpen, setDeleteOpen] = useState(false)
  const [deletePassword, setDeletePassword] = useState('')
  const [submitting, setSubmitting] = useState(false)
  const [formError, setFormError] = useState<string | null>(null)
  const [success, setSuccess] = useState<string | null>(null)
  useDocumentTitle('Meu perfil')

  const loader = useCallback(async () => {
    if (!session) throw new Error('Sessão indisponível')
    const [user, questions, investor] = await Promise.all([
      financeApi.usuario(session.token, session.claims.id),
      financeApi.questionarioPerfil(session.token),
      financeApi.perfilInvestidor(session.token).catch((reason: unknown) => {
        if (reason instanceof ApiError && reason.status === 404) return null
        throw reason
      }),
    ])
    return { user, questions, investor }
  }, [session])
  const { data, loading, error, refresh } = useApiResource(loader)

  async function savePersonal(event: FormEvent) {
    event.preventDefault()
    if (!session || !data) return
    setSubmitting(true); setFormError(null); setSuccess(null)
    try {
      const values = userForm ?? { nome: data.user.nome, email: data.user.email }
      await financeApi.atualizarUsuario(session.token, data.user.id, { nome: values.nome.trim(), email: values.email.trim().toLowerCase() })
      if (values.email.trim().toLowerCase() !== session.claims.sub) {
        storeAuthNotice('E-mail atualizado. Entre novamente para validar sua nova sessão.')
        signOut(); navigate('/entrar', { replace: true }); return
      }
      setUserForm(null); setSuccess('Dados pessoais atualizados com sucesso.'); refresh()
    } catch (reason) { setFormError(readableError(reason)) } finally { setSubmitting(false) }
  }

  async function savePassword(event: FormEvent) {
    event.preventDefault()
    if (!session) return
    if (passwordForm.nova !== passwordForm.confirmacao) { setFormError('A confirmação deve ser igual à nova senha.'); return }
    setSubmitting(true); setFormError(null); setSuccess(null)
    try {
      await financeApi.trocarSenha(session.token, { senhaAtual: passwordForm.atual, novaSenha: passwordForm.nova, confirmacaoSenha: passwordForm.confirmacao })
      storeAuthNotice('Senha alterada. Entre novamente para receber um novo código de segurança.')
      signOut(); navigate('/entrar', { replace: true })
    } catch (reason) { setFormError(readableError(reason)) } finally { setSubmitting(false) }
  }

  async function saveInvestor(event: FormEvent) {
    event.preventDefault()
    if (!session || !data) return
    if (Object.keys(answers).length !== data.questions.length) { setFormError('Responda todas as perguntas antes de calcular seu perfil.'); return }
    setSubmitting(true); setFormError(null); setSuccess(null)
    try {
      await financeApi.responderPerfil(session.token, Object.values(answers).map((alternativaId) => ({ alternativaId })))
      setSuccess('Perfil de investidor recalculado.'); refresh()
    } catch (reason) { setFormError(readableError(reason)) } finally { setSubmitting(false) }
  }

  async function deleteAccount(event: FormEvent) {
    event.preventDefault()
    if (!session) return
    setSubmitting(true); setFormError(null)
    try {
      await financeApi.excluirConta(session.token, deletePassword)
      storeAuthNotice('Sua conta foi desativada com segurança.')
      signOut(); navigate('/', { replace: true })
    } catch (reason) { setFormError(readableError(reason)) } finally { setSubmitting(false) }
  }

  if (loading && !data) return <LoadingState />
  if (error && !data) return <ErrorState message={error} onRetry={refresh} />
  if (!data) return null

  const personalForm = userForm ?? { nome: data.user.nome, email: data.user.email }

  return (
    <div className="page-stack profile-page">
      <PageHeader eyebrow="Preferências e segurança" title="Meu perfil" description="Mantenha seus dados, credenciais e perfil de investidor atualizados." />
      <section className="profile-banner"><span className="profile-avatar">{initials(data.user.nome)}</span><div><h2>{data.user.nome}</h2><p>{data.user.email}</p><div><Badge tone="success">Conta ativa</Badge><Badge>{data.user.role === 'ADMIN' ? 'Administrador' : 'Usuário'}</Badge></div></div><span className="profile-since">Membro desde<br /><strong>{new Intl.DateTimeFormat('pt-BR', { month: 'long', year: 'numeric' }).format(new Date(data.user.dataCadastro))}</strong></span></section>
      <div className="profile-layout">
        <div className="settings-nav" role="group" aria-label="Configurações do perfil"><button type="button" aria-pressed={tab === 'personal'} className={tab === 'personal' ? 'active' : ''} onClick={() => { setTab('personal'); setFormError(null); setSuccess(null) }}><Icon name="user" />Dados pessoais<Icon name="chevron-right" size={16} /></button><button type="button" aria-pressed={tab === 'investor'} className={tab === 'investor' ? 'active' : ''} onClick={() => { setTab('investor'); setFormError(null); setSuccess(null) }}><Icon name="chart" />Perfil de investidor<Icon name="chevron-right" size={16} /></button><button type="button" aria-pressed={tab === 'security'} className={tab === 'security' ? 'active' : ''} onClick={() => { setTab('security'); setFormError(null); setSuccess(null) }}><Icon name="shield" />Segurança<Icon name="chevron-right" size={16} /></button></div>
        <section className="panel settings-panel">
          {success && <div className="inline-success"><Icon name="check" size={17} />{success}</div>}
          {tab === 'personal' && <><header><span className="settings-icon"><Icon name="user" /></span><div><h2>Dados pessoais</h2><p>Essas informações identificam sua conta.</p></div></header><form className="resource-form" onSubmit={savePersonal}><FormError message={formError} /><label className="field"><span>Nome</span><input value={personalForm.nome} onChange={(event) => setUserForm({ ...personalForm, nome: event.target.value })} required /></label><label className="field"><span>E-mail</span><input type="email" value={personalForm.email} onChange={(event) => setUserForm({ ...personalForm, email: event.target.value })} required /><small>Alterar o e-mail encerra as sessões atuais por segurança.</small></label><div className="account-metadata"><div><span>Identificador</span><strong>#{data.user.id}</strong></div><div><span>Última referência</span><strong>{dateTime(data.user.dataCadastro)}</strong></div></div><div className="form-actions"><PrimaryButton type="submit" icon="check" disabled={submitting}>{submitting ? 'Salvando…' : 'Salvar alterações'}</PrimaryButton></div></form></>}
          {tab === 'investor' && <><header><span className="settings-icon settings-icon--purple"><Icon name="chart" /></span><div><h2>Perfil de investidor</h2><p>Responda com sinceridade para receber análises compatíveis com você.</p></div>{data.investor && <Badge tone="info">{label(data.investor.perfil)}</Badge>}</header>{data.investor && <div className="investor-result"><span><Icon name="sparkles" /></span><div><span>Perfil atual</span><strong>{label(data.investor.perfil)}</strong><small>Pontuação {data.investor.pontuacao} · calculado em {dateTime(data.investor.dataCalculo)}</small></div></div>}<form className="questionnaire" onSubmit={saveInvestor}><FormError message={formError} />{data.questions.map((question, index) => <fieldset key={question.id}><legend><span>{String(index + 1).padStart(2, '0')}</span>{question.texto}</legend><div>{question.alternativas.map((alternative) => <label key={alternative.id} className={answers[question.id] === alternative.id ? 'selected' : ''}><input type="radio" name={`question-${question.id}`} checked={answers[question.id] === alternative.id} onChange={() => setAnswers({ ...answers, [question.id]: alternative.id })} /><span>{alternative.texto}</span><Icon name="check" size={16} /></label>)}</div></fieldset>)}<div className="form-actions"><PrimaryButton type="submit" icon="sparkles" disabled={submitting}>{submitting ? 'Calculando…' : data.investor ? 'Recalcular perfil' : 'Descobrir meu perfil'}</PrimaryButton></div></form></>}
          {tab === 'security' && <><header><span className="settings-icon settings-icon--green"><Icon name="shield" /></span><div><h2>Segurança da conta</h2><p>Troque sua senha ou gerencie o encerramento da conta.</p></div></header><div className="security-status"><span><Icon name="check" /></span><div><strong>Autenticação em duas etapas ativa</strong><p>Todo login exige um código temporário enviado ao e-mail.</p></div><Badge tone="success">Ativa</Badge></div><form className="resource-form password-form" onSubmit={savePassword}><h3>Alterar senha</h3><FormError message={formError} /><label className="field"><span>Senha atual</span><input type="password" autoComplete="current-password" value={passwordForm.atual} onChange={(event) => setPasswordForm({ ...passwordForm, atual: event.target.value })} required /></label><div className="form-row"><label className="field"><span>Nova senha</span><input type="password" minLength={8} maxLength={64} autoComplete="new-password" value={passwordForm.nova} onChange={(event) => setPasswordForm({ ...passwordForm, nova: event.target.value })} required /></label><label className="field"><span>Confirmar nova senha</span><input type="password" minLength={8} maxLength={64} autoComplete="new-password" value={passwordForm.confirmacao} onChange={(event) => setPasswordForm({ ...passwordForm, confirmacao: event.target.value })} required /></label></div><div className="form-actions"><PrimaryButton type="submit" icon="shield" disabled={submitting}>{submitting ? 'Alterando…' : 'Alterar senha'}</PrimaryButton></div></form><div className="danger-zone"><div><strong>Desativar minha conta</strong><p>O acesso será encerrado e seus dados ficarão indisponíveis.</p></div><button type="button" onClick={() => { setDeleteOpen(true); setFormError(null) }}>Desativar conta</button></div></>}
          {tab === 'security' && <LoginHistoryPanel />}
          {tab === 'security' && <SessionManagementPanel />}
          {tab === 'personal' && <PersonalDataExportPanel />}
        </section>
      </div>

      {deleteOpen && <Modal title="Desativar sua conta?" description="Esta ação encerra todas as sessões e não pode ser desfeita pelo aplicativo." onClose={() => setDeleteOpen(false)} size="small"><form className="resource-form" onSubmit={deleteAccount}><FormError message={formError} /><label className="field"><span>Confirme sua senha</span><input type="password" value={deletePassword} onChange={(event) => setDeletePassword(event.target.value)} required autoFocus /></label><div className="form-actions"><SecondaryButton type="button" onClick={() => setDeleteOpen(false)}>Cancelar</SecondaryButton><PrimaryButton type="submit" className="button button--danger" icon="trash" disabled={submitting}>{submitting ? 'Desativando…' : 'Desativar definitivamente'}</PrimaryButton></div></form></Modal>}
    </div>
  )
}
