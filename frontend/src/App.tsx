import { BrowserRouter, Route, Routes } from 'react-router-dom'
import './App.css'
import './dashboard.css'
import './landing.css'
import './investments.css'
import './assistant.css'
import './reports.css'
import { AuthProvider } from './auth/AuthProvider'
import { ProtectedRoute } from './auth/ProtectedRoute'
import { AppLayout } from './components/AppLayout'
import { AccountsPage } from './pages/AccountsPage'
import { BudgetsPage } from './pages/BudgetsPage'
import { CardsPage } from './pages/CardsPage'
import { ConfirmEmailPage } from './pages/ConfirmEmailPage'
import { DashboardPage } from './pages/DashboardPage'
import { HomePage } from './pages/HomePage'
import { GoalsPage } from './pages/GoalsPage'
import { InvestmentsPage } from './pages/InvestmentsPage'
import { AssetDetailsPage } from './pages/AssetDetailsPage'
import { LoginPage } from './pages/LoginPage'
import { NotFoundPage } from './pages/NotFoundPage'
import { PasswordRecoveryPage } from './pages/PasswordRecoveryPage'
import { ProfilePage } from './pages/ProfilePage'
import { RegisterPage } from './pages/RegisterPage'
import { ResetPasswordPage } from './pages/ResetPasswordPage'
import { TwoFactorPage } from './pages/TwoFactorPage'
import { TransactionsPage } from './pages/TransactionsPage'
import { NotificationsPage } from './pages/NotificationsPage'
import { ReportsPage } from './pages/ReportsPage'
import { AssistantPage } from './pages/AssistantPage'
import { ToastProvider } from './components/ToastProvider'
import { ThemeProvider } from './theme/ThemeProvider'

export function AppRoutes() {
  return (
    <Routes>
      <Route path="/" element={<HomePage />} />
      <Route path="/entrar" element={<LoginPage />} />
      <Route path="/verificar-2fa" element={<TwoFactorPage />} />
      <Route path="/cadastro" element={<RegisterPage />} />
      <Route path="/confirmar-email" element={<ConfirmEmailPage />} />
      <Route path="/recuperar-senha" element={<PasswordRecoveryPage />} />
      <Route path="/redefinir-senha" element={<ResetPasswordPage />} />

      <Route element={<ProtectedRoute />}>
        <Route path="/app" element={<AppLayout />}>
          <Route index element={<DashboardPage />} />
          <Route path="transacoes" element={<TransactionsPage />} />
          <Route path="relatorios" element={<ReportsPage />} />
          <Route path="contas" element={<AccountsPage />} />
          <Route path="cartoes" element={<CardsPage />} />
          <Route path="orcamentos" element={<BudgetsPage />} />
          <Route path="investimentos" element={<InvestmentsPage />} />
          <Route path="investimentos/:ticker" element={<AssetDetailsPage />} />
          <Route path="metas" element={<GoalsPage />} />
          <Route path="assistente" element={<AssistantPage />} />
          <Route path="notificacoes" element={<NotificationsPage />} />
          <Route path="perfil" element={<ProfilePage />} />
        </Route>
      </Route>

      <Route path="*" element={<NotFoundPage />} />
    </Routes>
  )
}

function App() {
  return (
    <ThemeProvider>
      <ToastProvider>
        <AuthProvider>
          <BrowserRouter>
            <AppRoutes />
          </BrowserRouter>
        </AuthProvider>
      </ToastProvider>
    </ThemeProvider>
  )
}

export default App
