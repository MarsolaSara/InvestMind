import { apiCreatedRequest, apiDownload, apiRequest } from './http'

export interface LoginPayload {
  email: string
  senha: string
}

export interface LoginStartResponse {
  twoFactorRequired: boolean
  desafioId: string
  mensagem: string
}

export interface VerifyTwoFactorPayload {
  desafioId: string
  codigo: string
}

export interface LoginResponse {
  token: string
}

export interface RegisterPayload {
  nome: string
  email: string
  senha: string
}

export interface UserResponse {
  id: number
  nome: string
  email: string
  ativo: boolean
  role: 'USER' | 'ADMIN'
  dataCadastro: string
}

export interface LoginHistoryEvent {
  resultado: 'SUCESSO' | 'SENHA_INCORRETA' | 'CODIGO_INCORRETO' | 'BLOQUEADO'
  data: string
  ip: string | null
  userAgent: string | null
}

export interface AccessSession {
  id: string
  criadaEm: string
  expiraEm: string
  ip: string | null
  userAgent: string | null
  atual: boolean
}

export interface AccessSessionsPage {
  sessoes: AccessSession[]
  pagina: number
  temProxima: boolean
}

export interface ConfirmEmailPayload {
  email: string
  codigo: string
}

export interface ResetPasswordPayload {
  email: string
  codigo: string
  novaSenha: string
  confirmacaoSenha: string
}

export const authApi = {
  exportPersonalData(token: string) {
    return apiDownload('/api/usuarios/me/exportacao', token)
  },

  sessions(token: string, pagina = 0) {
    return apiRequest<AccessSessionsPage>(`/api/auth/sessoes?pagina=${pagina}`, {
      token,
    })
  },

  logout(token: string) {
    return apiRequest<void>('/api/auth/logout', { method: 'POST', token })
  },

  revokeSession(token: string, id: string) {
    return apiRequest<void>(`/api/auth/sessoes/${encodeURIComponent(id)}`, {
      method: 'DELETE', token,
    })
  },

  revokeAllSessions(token: string) {
    return apiRequest<void>('/api/auth/sessoes', { method: 'DELETE', token })
  },

  loginHistory(token: string) {
    return apiRequest<LoginHistoryEvent[]>('/api/usuarios/me/historico-login', {
      token,
    })
  },

  login(payload: LoginPayload) {
    return apiRequest<LoginStartResponse, LoginPayload>('/api/auth/login', {
      method: 'POST',
      body: payload,
    })
  },

  verifyTwoFactor(payload: VerifyTwoFactorPayload) {
    return apiRequest<LoginResponse, VerifyTwoFactorPayload>(
      '/api/auth/2fa/verificar',
      { method: 'POST', body: payload },
    )
  },

  resendTwoFactor(desafioId: string) {
    return apiRequest<void, { desafioId: string }>('/api/auth/2fa/reenviar', {
      method: 'POST',
      body: { desafioId },
    })
  },

  register(payload: RegisterPayload) {
    return apiCreatedRequest<UserResponse, RegisterPayload>('/api/usuarios', payload, (value): value is UserResponse => {
      if (typeof value !== 'object' || value === null) return false
      const user = value as Partial<UserResponse>
      return Number.isSafeInteger(user.id) && (user.id ?? 0) > 0
        && user.nome === payload.nome
        && user.email === payload.email
        && user.ativo === true
        && user.role === 'USER'
        && typeof user.dataCadastro === 'string'
        && !Number.isNaN(Date.parse(user.dataCadastro))
    })
  },

  confirmEmail(payload: ConfirmEmailPayload) {
    return apiRequest<void, ConfirmEmailPayload>('/api/auth/confirmar-email', {
      method: 'POST',
      body: payload,
    })
  },

  resendEmailCode(email: string) {
    return apiRequest<void, { email: string }>('/api/auth/reenviar-codigo', {
      method: 'POST',
      body: { email },
    })
  },

  requestPasswordRecovery(email: string) {
    return apiRequest<void, { email: string }>(
      '/api/auth/senha/recuperacao/solicitar',
      { method: 'POST', body: { email } },
    )
  },

  resetPassword(payload: ResetPasswordPayload) {
    return apiRequest<void, ResetPasswordPayload>(
      '/api/auth/senha/recuperacao/redefinir',
      { method: 'POST', body: payload },
    )
  },
}
