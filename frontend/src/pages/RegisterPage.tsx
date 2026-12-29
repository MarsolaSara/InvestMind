import { useState } from 'react'
import type { FormEvent } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { authApi } from '../api/auth'
import { ApiError } from '../api/http'
import { storeConfirmationEmail } from '../auth/flow-state'
import { AuthLayout } from '../components/AuthLayout'
import { FormFeedback } from '../components/FormFeedback'
import { feedbackFromError } from '../components/feedback'
import type { Feedback } from '../components/feedback'
import { useDocumentTitle } from '../hooks/useDocumentTitle'

export function RegisterPage() {
  const navigate = useNavigate()
  const [name, setName] = useState('')
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [passwordConfirmation, setPasswordConfirmation] = useState('')
  const [submitting, setSubmitting] = useState(false)
  const [feedback, setFeedback] = useState<Feedback | null>(null)
  useDocumentTitle('Criar conta')

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setFeedback(null)

    if (password !== passwordConfirmation) {
      setFeedback({
        kind: 'error',
        title: 'Senhas diferentes',
        message: 'A confirmação deve ser igual à senha informada.',
      })
      return
    }

    if (!name.trim() || name.trim().length > 100 || email.trim().length > 150
      || new TextEncoder().encode(password).length > 72) {
      setFeedback({
        kind: 'error',
        title: 'Dados inválidos',
        message: 'Informe nome de até 100 caracteres, e-mail de até 150 e senha de até 72 bytes.',
      })
      return
    }

    setSubmitting(true)
    const normalizedEmail = email.trim().toLowerCase()

    try {
      await authApi.register({
        nome: name.trim(),
        email: normalizedEmail,
        senha: password,
      })
      storeConfirmationEmail(normalizedEmail)
      navigate('/confirmar-email', {
        state: {
          notice: 'Conta criada. Enviamos um código para confirmar seu e-mail.',
        },
      })
    } catch (error) {
      const feedback = feedbackFromError(error)
      setFeedback(error instanceof ApiError && error.status === 0
        ? { ...feedback, message: `${feedback.message} Verifique seu e-mail ou use Reenviar código na confirmação; não repetimos o cadastro automaticamente.` }
        : feedback)
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <AuthLayout
      eyebrow="Novo acesso"
      title="Crie sua conta"
      description="Comece com seus dados de acesso. A confirmação do e-mail vem na próxima etapa."
      footer={
        <p>
          Já possui uma conta? <Link to="/entrar">Entrar agora</Link>
        </p>
      }
    >
      <FormFeedback feedback={feedback} />

      <form className="auth-form" onSubmit={handleSubmit}>
        <label className="form-field">
          <span>Nome</span>
          <input
            type="text"
            name="nome"
            autoComplete="name"
            value={name}
            onChange={(event) => setName(event.target.value)}
            placeholder="Como você quer ser chamado"
            required
            maxLength={100}
            autoFocus
          />
        </label>

        <label className="form-field">
          <span>E-mail</span>
          <input
            type="email"
            name="email"
            autoComplete="email"
            value={email}
            onChange={(event) => setEmail(event.target.value)}
            placeholder="voce@exemplo.com"
            required
            maxLength={150}
          />
        </label>

        <div className="form-grid">
          <label className="form-field">
            <span>Senha</span>
            <input
              type="password"
              name="senha"
              autoComplete="new-password"
              minLength={8}
              maxLength={64}
              value={password}
              onChange={(event) => setPassword(event.target.value)}
              required
            />
          </label>

          <label className="form-field">
            <span>Confirmar senha</span>
            <input
              type="password"
              name="confirmacaoSenha"
              autoComplete="new-password"
              minLength={8}
              maxLength={64}
              value={passwordConfirmation}
              onChange={(event) => setPasswordConfirmation(event.target.value)}
              required
            />
          </label>
        </div>

        <p className="form-hint">Use entre 8 e 64 caracteres.</p>

        <button className="form-submit" type="submit" disabled={submitting}>
          {submitting ? 'Criando conta…' : 'Criar conta com segurança'}
        </button>
      </form>
    </AuthLayout>
  )
}
