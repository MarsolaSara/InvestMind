import { useState } from 'react'
import type { FormEvent } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { authApi } from '../api/auth'
import { storeRecoveryEmail } from '../auth/flow-state'
import { AuthLayout } from '../components/AuthLayout'
import { FormFeedback } from '../components/FormFeedback'
import { feedbackFromError } from '../components/feedback'
import type { Feedback } from '../components/feedback'
import { useDocumentTitle } from '../hooks/useDocumentTitle'

export function PasswordRecoveryPage() {
  const navigate = useNavigate()
  const [email, setEmail] = useState('')
  const [submitting, setSubmitting] = useState(false)
  const [feedback, setFeedback] = useState<Feedback | null>(null)
  useDocumentTitle('Recuperar senha')

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setSubmitting(true)
    setFeedback(null)
    const normalizedEmail = email.trim().toLowerCase()

    try {
      await authApi.requestPasswordRecovery(normalizedEmail)
      storeRecoveryEmail(normalizedEmail)
      navigate('/redefinir-senha', {
        state: {
          notice:
            'Se o e-mail estiver cadastrado e ativo, o código foi enviado.',
        },
      })
    } catch (error) {
      setFeedback(feedbackFromError(error))
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <AuthLayout
      eyebrow="Recuperação de acesso"
      title="Recupere sua senha"
      description="Informe seu e-mail para solicitar um código temporário de recuperação."
      footer={<p><Link to="/entrar">Lembrei minha senha</Link></p>}
    >
      <FormFeedback feedback={feedback} />

      <form className="auth-form" onSubmit={handleSubmit}>
        <div className="form-field">
          <label htmlFor="recovery-email">E-mail</label>
          <input
            id="recovery-email"
            type="email"
            name="email"
            autoComplete="email"
            value={email}
            onChange={(event) => setEmail(event.target.value)}
            placeholder="voce@exemplo.com"
            required
            autoFocus
            aria-describedby="recovery-email-hint"
          />
          <small id="recovery-email-hint">
            Por segurança, a resposta não informa se o endereço está cadastrado.
          </small>
        </div>

        <button className="form-submit" type="submit" disabled={submitting}>
          {submitting ? 'Solicitando código…' : 'Enviar código de recuperação'}
        </button>
      </form>
    </AuthLayout>
  )
}
