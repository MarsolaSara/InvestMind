import { useState } from 'react'
import { authApi } from '../api/auth'
import { useAuth } from '../auth/useAuth'
import { readableError } from '../hooks/useApiResource'
import '../personal-data-export.css'

export function PersonalDataExportPanel() {
  const { session } = useAuth()
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState<string | null>(null)

  async function download() {
    if (!session || loading) return
    setLoading(true)
    setError(null)
    try {
      const file = await authApi.exportPersonalData(session.token)
      const url = URL.createObjectURL(file)
      const link = document.createElement('a')
      link.href = url
      link.download = `investmind-dados-pessoais-${new Date().toISOString().slice(0, 10)}.json`
      document.body.append(link)
      link.click()
      link.remove()
      window.setTimeout(() => URL.revokeObjectURL(url), 1000)
    } catch (reason) {
      setError(readableError(reason))
    } finally {
      setLoading(false)
    }
  }

  return (
    <section className="personal-data-export" aria-labelledby="export-title">
      <h3 id="export-title">Baixar meus dados</h3>
      <p>Exporte um JSON com seu cadastro, registros financeiros, perfil, consentimento e histórico de acesso. Senhas, códigos e tokens não são incluídos.</p>
      <p>O arquivo contém informações sensíveis. Guarde-o em um local privado e exclua cópias que não precisar.</p>
      <button type="button" className="button button--secondary" onClick={() => void download()} disabled={loading}>
        {loading ? 'Preparando arquivo…' : 'Baixar arquivo JSON'}
      </button>
      {error && <p role="alert" className="personal-data-export-error">{error}</p>}
    </section>
  )
}
