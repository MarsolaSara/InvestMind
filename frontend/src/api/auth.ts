import { apiRequest } from './http'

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
    return apiRequest<UserResponse, RegisterPayload>('/api/usuarios', {
      method: 'POST',
      body: payload,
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
