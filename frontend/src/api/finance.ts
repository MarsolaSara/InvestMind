import { apiPageRequest, apiRequest } from './http'

export type TipoConta = 'CORRENTE' | 'POUPANCA' | 'CAIXA'
export type TipoLancamento =
  | 'RECEITA'
  | 'DESPESA'
  | 'TRANSFERENCIA_ENTRADA'
  | 'TRANSFERENCIA_SAIDA'
  | 'INVESTIMENTO'
  | 'RESGATE'
  | 'PAGAMENTO_FATURA'
export type CategoriaFinanceira =
  | 'SALARIO'
  | 'FREELANCE'
  | 'BONUS'
  | 'OUTRA_RECEITA'
  | 'MORADIA'
  | 'ALIMENTACAO'
  | 'MERCADO'
  | 'CARTAO'
  | 'FARMACIA'
  | 'TRANSPORTE'
  | 'EDUCACAO'
  | 'LAZER'
  | 'ASSINATURAS'
  | 'CONTAS'
  | 'SAUDE'
  | 'ROUPAS'
  | 'OUTRA_DESPESA'
export type TipoAtivo =
  | 'ACAO'
  | 'FII'
  | 'ETF'
  | 'BDR'
  | 'RENDA_FIXA'
  | 'CRIPTOMOEDA'
  | 'OUTRO'

export interface DashboardData {
  perfil: 'CONSERVADOR' | 'MODERADO' | 'ARROJADO' | null
  patrimonioTotal: number
  valorInvestido: number
  lucroTotal: number
  lucroRealizado: number
  lucroNaoRealizado: number
  rentabilidadePercentual: number
  rentabilidadeCalculavel: boolean
  quantidadeAtivos: number
  receitasMes: number
  despesasMes: number
  aportesMes: number
  resgatesMes: number
  saldoLivreMes: number
  metasAtivas: number
  metasConcluidas: number
  notificacoesNaoLidas: number
}

export interface ContaFinanceira {
  id: number
  nome: string
  tipo: TipoConta
  instituicao: string | null
  saldoInicial: number
  dataSaldoInicial: string
  saldoAtual: number
  incluirPatrimonio: boolean
  ativa: boolean
  dataCriacao: string
}

export interface ContaPayload {
  nome: string
  tipo: TipoConta
  instituicao?: string
  saldoInicial: number
  dataSaldoInicial: string
  incluirPatrimonio: boolean
}

export interface ContaUpdatePayload {
  nome: string
  tipo: TipoConta
  instituicao?: string
  incluirPatrimonio: boolean
}

export interface Lancamento {
  id: number
  contaId: number
  contaNome: string
  tipo: TipoLancamento
  categoria: CategoriaFinanceira
  descricao: string
  valor: number
  dataLancamento: string
  status: 'PENDENTE' | 'EFETIVADO' | 'CANCELADO'
  origem: 'MANUAL' | 'TRANSFERENCIA' | 'INVESTIMENTO' | 'FATURA' | 'RECORRENCIA'
}

export interface LancamentoPayload {
  contaId: number
  tipo: 'RECEITA' | 'DESPESA'
  categoria: CategoriaFinanceira
  descricao: string
  valor: number
  dataLancamento: string
}

export interface ResumoMensal {
  ano: number
  mes: number
  receitas: number
  despesas: number
  aportes: number
  resgates: number
  investimentoLiquido: number
  saldoLivre: number
}

export interface GastoCategoria {
  categoria: CategoriaFinanceira
  valor: number
}

export interface Transferencia {
  id: number
  contaOrigemId: number
  contaOrigemNome: string
  contaDestinoId: number
  contaDestinoNome: string
  valor: number
  descricao: string | null
  dataTransferencia: string
  status: 'EFETIVADA' | 'CANCELADA'
  dataCriacao: string
}

export interface TransferenciaPayload {
  contaOrigemId: number
  contaDestinoId: number
  valor: number
  descricao?: string
  dataTransferencia: string
}

export interface Recorrencia {
  id: number
  contaId: number
  contaNome: string
  tipo: 'RECEITA' | 'DESPESA'
  categoria: CategoriaFinanceira
  descricao: string
  valor: number
  diaDoMes: number
  dataInicio: string
  dataFim: string | null
  proximaDataGeracao: string
  ativa: boolean
  dataCriacao: string
}

export interface RecorrenciaPayload {
  contaId: number
  tipo: 'RECEITA' | 'DESPESA'
  categoria: CategoriaFinanceira
  descricao: string
  valor: number
  diaDoMes: number
  dataInicio: string
  dataFim?: string
}

export interface Cartao {
  id: number
  nome: string
  instituicao: string | null
  finalCartao: string | null
  limiteTotal: number
  limiteUtilizado: number
  limiteDisponivel: number
  diaFechamento: number
  diaVencimento: number
  contaPagamentoPadraoId: number | null
  incluirPatrimonio: boolean
  status: 'ATIVO' | 'INATIVO'
}

export interface CartaoPayload {
  nome: string
  instituicao?: string
  finalCartao?: string
  limiteTotal: number
  diaFechamento: number
  diaVencimento: number
  contaPagamentoPadraoId?: number
  incluirPatrimonio: boolean
}

export interface ParcelaCartao {
  id: number
  numeroParcela: number
  totalParcelas: number
  valor: number
  dataVencimento: string
  faturaId: number
  status: 'PENDENTE' | 'PAGA' | 'CANCELADA'
}

export interface CompraCartao {
  id: number
  cartaoId: number
  cartaoNome: string
  descricao: string
  categoria: CategoriaFinanceira
  valorTotal: number
  dataCompra: string
  quantidadeParcelas: number
  status: 'ATIVA' | 'CANCELADA'
  parcelas: ParcelaCartao[]
}

export interface CompraCartaoPayload {
  cartaoId: number
  descricao: string
  categoria: CategoriaFinanceira
  valorTotal: number
  dataCompra: string
  quantidadeParcelas: number
}

export interface Fatura {
  id: number
  cartaoId: number
  cartaoNome: string
  ano: number
  mes: number
  dataFechamento: string
  dataVencimento: string
  valorTotal: number
  status: 'ABERTA' | 'FECHADA' | 'PAGA'
  parcelas: ParcelaCartao[]
}

export interface FaturasEmAbertoResumo {
  quantidade: number
  valorTotal: number
}

export interface Orcamento {
  id: number
  categoria: CategoriaFinanceira
  ano: number
  mes: number
  valorLimite: number
  valorConsumido: number
  valorDisponivel: number
  percentualConsumido: number
  status: 'DENTRO_DO_LIMITE' | 'ALERTA' | 'EXCEDIDO'
  dataCriacao: string
  dataAtualizacao: string
}

export interface Investimento {
  id: number
  ticker: string
  nome: string | null
  tipoAtivo: TipoAtivo
  quantidade: number
  precoMedio: number
  precoAtual: number
  cotacaoAtualDisponivel: boolean
  valorInvestido: number
  valorAtual: number
  lucroPrejuizo: number
  rentabilidadePercentual: number
  dataCompra: string | null
}

export interface InvestimentoPayload {
  ticker: string
  tipoAtivo: TipoAtivo
  quantidade: number
  precoMedio: number
  dataCompra: string
  contaId: number
}

export interface MovimentacaoInvestimento {
  id: number
  tipo: 'COMPRA' | 'VENDA'
  quantidade: number
  precoUnitario: number
  valorTotal: number
  lucroRealizado: number | null
  dataMovimentacao: string
  contaId: number
  contaNome: string
}

export interface MercadoAtivoResumo {
  ticker: string
  nome: string | null
  tipoAtivo: Extract<TipoAtivo, 'ACAO' | 'FII' | 'ETF' | 'BDR'>
  preco: number | null
  variacaoPercentual: number | null
  moeda: string | null
  setor: string | null
  volume: number | null
}

export interface MercadoBusca {
  resultados: MercadoAtivoResumo[]
  atualizadoEm: string | null
}

export interface MercadoAtivoDetalhe {
  ticker: string
  nome: string | null
  nomeLongo: string | null
  tipoAtivo: Extract<TipoAtivo, 'ACAO' | 'FII' | 'ETF' | 'BDR'>
  moeda: string | null
  preco: number | null
  variacao: number | null
  variacaoPercentual: number | null
  abertura: number | null
  fechamentoAnterior: number | null
  maximaDia: number | null
  minimaDia: number | null
  maxima52Semanas: number | null
  minima52Semanas: number | null
  valorMercado: number | null
  volume: number | null
  atualizadoEm: string | null
  cotacaoDetalhadaDisponivel: boolean
  investimentoId: number | null
  quantidadeCarteira: number
}

export interface MercadoHistoricoPonto {
  data: string
  abertura: number | null
  maxima: number | null
  minima: number | null
  fechamento: number | null
  fechamentoAjustado: number | null
  volume: number | null
}

export interface MercadoHistorico {
  ticker: string
  periodo: string
  intervalo: string
  atualizadoEm: string | null
  pontos: MercadoHistoricoPonto[]
}

export interface CarteiraResumo {
  patrimonioTotal: number
  saldoContas: number
  valorAtualInvestimentos: number
  faturasEmAberto: number
  valorInvestido: number
  lucroPrejuizo: number
  rentabilidadePercentual: number
  rentabilidadeCalculavel: boolean
  quantidadeAtivos: number
  lucroRealizado: number
  lucroNaoRealizado: number
}

export interface DistribuicaoAtivo {
  tipo: TipoAtivo
  valor: number
  percentual: number
}

export interface EvolucaoCarteira {
  data: string
  patrimonioTotal: number
  valorInvestido: number
  lucroTotal: number
  rentabilidadePercentual: number
}

export interface MetaFinanceira {
  id: number
  nome: string
  valorAlvo: number
  valorAtual: number
  valorRestante: number
  percentualConcluido: number
  valorMensalNecessario: number
  mesesRestantes: number
  dataLimite: string
  concluida: boolean
}

export interface Notificacao {
  id: number
  titulo: string
  mensagem: string
  lida: boolean
  dataCriacao: string
  tipo: 'INFORMACAO' | 'ALERTA' | 'RISCO' | 'META' | 'SISTEMA'
}

export interface Usuario {
  id: number
  nome: string
  email: string
  ativo: boolean
  role: 'USER' | 'ADMIN'
  dataCadastro: string
}

export interface PerfilInvestidor {
  perfil: 'CONSERVADOR' | 'MODERADO' | 'ARROJADO'
  pontuacao: number
  dataCalculo: string
}

export interface PerguntaPerfil {
  id: number
  texto: string
  alternativas: Array<{ id: number; texto: string }>
}

export interface AssistenteStatus {
  consentimentoAtivo: boolean
  requerNovoConsentimento: boolean
  versaoTermos: string
  consentidoEm: string | null
  revogadoEm: string | null
  modo: 'LOCAL' | 'GENERATIVO'
  respostasGenerativasDisponiveis: boolean
  perguntasLocaisDisponiveis: boolean
  provedor: string
  limitePerguntas: number
  janelaLimiteSegundos: number
  conversasPersistidas: boolean
  dadosAnalisados: string[]
}

export interface AssistenteInsight {
  codigo: string
  titulo: string
  descricao: string
  tom: 'POSITIVO' | 'ATENCAO' | 'INFORMATIVO'
}

export interface AssistenteIndicadores {
  competencia: string
  receitas: number
  despesas: number
  saldoLivre: number
  variacaoDespesasPercentual: number | null
  patrimonioTotal: number
  faturasEmAberto: number
  quantidadeAtivos: number
  metasAtivas: number
  orcamentosEmAlerta: number
  orcamentosExcedidos: number
}

export interface AssistenteResumo {
  geradoEm: string
  indicadores: AssistenteIndicadores
  insights: AssistenteInsight[]
  aviso: string
}

export interface AssistenteResposta {
  resposta: string
  provedor: string
  geradoEm: string
  persistida: boolean
  aviso: string
}

function monthQuery(ano: number, mes: number) {
  return `ano=${ano}&mes=${mes}`
}

export const financeApi = {
  dashboard: (token: string) =>
    apiRequest<DashboardData>('/api/dashboard', { token }),

  contas: (token: string) =>
    apiRequest<ContaFinanceira[]>('/api/contas', { token }),
  criarConta: (token: string, body: ContaPayload) =>
    apiRequest<ContaFinanceira, ContaPayload>('/api/contas', {
      method: 'POST', token, body,
    }),
  atualizarConta: (token: string, id: number, body: ContaUpdatePayload) =>
    apiRequest<ContaFinanceira, ContaUpdatePayload>(`/api/contas/${id}`, {
      method: 'PUT', token, body,
    }),
  desativarConta: (token: string, id: number) =>
    apiRequest<void>(`/api/contas/${id}`, { method: 'DELETE', token }),

  lancamentos: (token: string, ano: number, mes: number) =>
    apiRequest<Lancamento[]>(`/api/financeiro/lancamentos?${monthQuery(ano, mes)}`, { token }),
  lancamentosPaginados: (token: string, ano: number, mes: number, pagina: number, tamanho: number) =>
    apiPageRequest<Lancamento>(`/api/financeiro/lancamentos?${monthQuery(ano, mes)}&pagina=${pagina}&tamanho=${tamanho}`, token, pagina, tamanho),
  resumo: (token: string, ano: number, mes: number) =>
    apiRequest<ResumoMensal>(`/api/financeiro/resumo?${monthQuery(ano, mes)}`, { token }),
  gastosCategoria: (token: string, ano: number, mes: number) =>
    apiRequest<GastoCategoria[]>(`/api/financeiro/gastos-categoria?${monthQuery(ano, mes)}`, { token }),
  criarLancamento: (token: string, body: LancamentoPayload) =>
    apiRequest<Lancamento, LancamentoPayload>('/api/financeiro/lancamentos', {
      method: 'POST', token, body,
    }),
  excluirLancamento: (token: string, id: number) =>
    apiRequest<void>(`/api/financeiro/lancamentos/${id}`, { method: 'DELETE', token }),

  transferencias: (token: string, ano: number, mes: number) =>
    apiRequest<Transferencia[]>(`/api/transferencias?${monthQuery(ano, mes)}`, { token }),
  transferenciasPaginadas: (token: string, ano: number, mes: number, pagina: number, tamanho: number) =>
    apiPageRequest<Transferencia>(`/api/transferencias?${monthQuery(ano, mes)}&pagina=${pagina}&tamanho=${tamanho}`, token, pagina, tamanho),
  criarTransferencia: (token: string, body: TransferenciaPayload) =>
    apiRequest<Transferencia, TransferenciaPayload>('/api/transferencias', {
      method: 'POST', token, body,
    }),
  cancelarTransferencia: (token: string, id: number) =>
    apiRequest<void>(`/api/transferencias/${id}`, { method: 'DELETE', token }),

  recorrencias: (token: string) =>
    apiRequest<Recorrencia[]>('/api/recorrencias', { token }),
  criarRecorrencia: (token: string, body: RecorrenciaPayload) =>
    apiRequest<Recorrencia, RecorrenciaPayload>('/api/recorrencias', {
      method: 'POST', token, body,
    }),
  desativarRecorrencia: (token: string, id: number) =>
    apiRequest<void>(`/api/recorrencias/${id}`, { method: 'DELETE', token }),

  cartoes: (token: string) => apiRequest<Cartao[]>('/api/cartoes', { token }),
  criarCartao: (token: string, body: CartaoPayload) =>
    apiRequest<Cartao, CartaoPayload>('/api/cartoes', { method: 'POST', token, body }),
  atualizarCartao: (token: string, id: number, body: CartaoPayload) =>
    apiRequest<Cartao, CartaoPayload>(`/api/cartoes/${id}`, { method: 'PUT', token, body }),
  desativarCartao: (token: string, id: number) =>
    apiRequest<void>(`/api/cartoes/${id}`, { method: 'DELETE', token }),
  comprasCartao: (token: string, cartaoId: number) =>
    apiRequest<CompraCartao[]>(`/api/compras-cartao?cartaoId=${cartaoId}`, { token }),
  comprasCartaoPaginadas: (token: string, pagina: number, tamanho: number) =>
    apiPageRequest<CompraCartao>(`/api/compras-cartao?pagina=${pagina}&tamanho=${tamanho}`, token, pagina, tamanho),
  criarCompraCartao: (token: string, body: CompraCartaoPayload) =>
    apiRequest<CompraCartao, CompraCartaoPayload>('/api/compras-cartao', {
      method: 'POST', token, body,
    }),
  cancelarCompraCartao: (token: string, id: number) =>
    apiRequest<void>(`/api/compras-cartao/${id}`, { method: 'DELETE', token }),
  faturas: (token: string) => apiRequest<Fatura[]>('/api/faturas-cartao', { token }),
  faturasPaginadas: (token: string, pagina: number, tamanho: number) =>
    apiPageRequest<Fatura>(`/api/faturas-cartao?pagina=${pagina}&tamanho=${tamanho}`, token, pagina, tamanho),
  faturasResumo: (token: string) =>
    apiRequest<FaturasEmAbertoResumo>('/api/faturas-cartao/resumo', { token }),
  pagarFatura: (token: string, id: number, body: { contaId?: number; dataPagamento: string }) =>
    apiRequest(`/api/faturas-cartao/${id}/pagamentos`, { method: 'POST', token, body }),

  orcamentos: (token: string, ano: number, mes: number) =>
    apiRequest<Orcamento[]>(`/api/orcamentos?${monthQuery(ano, mes)}`, { token }),
  criarOrcamento: (token: string, body: { categoria: CategoriaFinanceira; ano: number; mes: number; valorLimite: number }) =>
    apiRequest<Orcamento>('/api/orcamentos', { method: 'POST', token, body }),
  atualizarOrcamento: (token: string, id: number, valorLimite: number) =>
    apiRequest<Orcamento>(`/api/orcamentos/${id}`, {
      method: 'PUT', token, body: { valorLimite },
    }),
  excluirOrcamento: (token: string, id: number) =>
    apiRequest<void>(`/api/orcamentos/${id}`, { method: 'DELETE', token }),

  investimentos: (token: string) =>
    apiRequest<Investimento[]>('/api/investimentos', { token }),
  criarInvestimento: (token: string, body: InvestimentoPayload, idempotencyKey?: string) =>
    apiRequest<Investimento, InvestimentoPayload>('/api/investimentos', {
      method: 'POST', token, body, idempotencyKey,
    }),
  movimentarInvestimento: (
    token: string,
    id: number,
    body: { tipo: 'COMPRA' | 'VENDA'; quantidade: number; precoUnitario: number; dataMovimentacao: string; contaId: number },
    idempotencyKey?: string,
  ) => apiRequest<MovimentacaoInvestimento>(`/api/investimentos/${id}/movimentacoes`, {
    method: 'POST', token, body, idempotencyKey,
  }),
  movimentacoesInvestimento: (token: string, id: number) =>
    apiRequest<MovimentacaoInvestimento[]>(`/api/investimentos/${id}/movimentacoes`, { token }),
  movimentacoesInvestimentoPaginadas: (token: string, id: number, pagina: number, tamanho: number) =>
    apiPageRequest<MovimentacaoInvestimento>(
      `/api/investimentos/${id}/movimentacoes?pagina=${pagina}&tamanho=${tamanho}`,
      token, pagina, tamanho,
    ),
  excluirInvestimento: (token: string, id: number) =>
    apiRequest<void>(`/api/investimentos/${id}`, { method: 'DELETE', token }),
  buscarMercado: (
    token: string,
    busca: string,
    tipo?: TipoAtivo | null,
    signal?: AbortSignal,
  ) => {
    const params = new URLSearchParams({ busca, limite: '12' })
    if (tipo) params.set('tipo', tipo)
    return apiRequest<MercadoBusca>(`/api/mercado/ativos?${params}`, { token, signal })
  },
  detalheMercado: (token: string, ticker: string, signal?: AbortSignal) =>
    apiRequest<MercadoAtivoDetalhe>(
      `/api/mercado/ativos/${encodeURIComponent(ticker)}`,
      { token, signal },
    ),
  historicoMercado: (
    token: string,
    ticker: string,
    periodo: '1M' | '3M' | '6M' | '1A' = '3M',
    signal?: AbortSignal,
  ) => apiRequest<MercadoHistorico>(
    `/api/mercado/ativos/${encodeURIComponent(ticker)}/historico?periodo=${periodo}`,
    { token, signal },
  ),
  carteiraResumo: (token: string) =>
    apiRequest<CarteiraResumo>('/api/carteira/resumo', { token }),
  carteiraDistribuicao: (token: string) =>
    apiRequest<DistribuicaoAtivo[]>('/api/carteira/distribuicao', { token }),
  carteiraEvolucao: (token: string) =>
    apiRequest<EvolucaoCarteira[]>('/api/carteira/evolucao', { token }),
  analisarCarteira: (token: string) =>
    apiRequest<void>('/api/carteira/analisar', { method: 'POST', token }),

  metas: (token: string) => apiRequest<MetaFinanceira[]>('/api/metas', { token }),
  criarMeta: (token: string, body: { nome: string; valorAlvo: number; valorAtual: number; dataLimite: string }) =>
    apiRequest<MetaFinanceira>('/api/metas', { method: 'POST', token, body }),
  atualizarValorMeta: (token: string, id: number, valor: number) =>
    apiRequest<MetaFinanceira>(`/api/metas/${id}/valor?valor=${encodeURIComponent(valor)}`, {
      method: 'PATCH', token,
    }),
  excluirMeta: (token: string, id: number) =>
    apiRequest<void>(`/api/metas/${id}`, { method: 'DELETE', token }),

  notificacoes: (token: string) =>
    apiRequest<Notificacao[]>('/api/notificacoes', { token }),
  notificacoesPaginadas: (token: string, pagina: number, tamanho: number) =>
    apiPageRequest<Notificacao>(`/api/notificacoes?pagina=${pagina}&tamanho=${tamanho}`, token, pagina, tamanho),
  notificacoesNaoLidasPaginadas: (token: string, pagina: number, tamanho: number) =>
    apiPageRequest<Notificacao>(`/api/notificacoes/nao-lidas?pagina=${pagina}&tamanho=${tamanho}`, token, pagina, tamanho),
  notificacoesNaoLidas: (token: string) =>
    apiRequest<number>('/api/notificacoes/nao-lidas/count', { token }),
  lerTodasNotificacoes: (token: string) =>
    apiRequest<void>('/api/notificacoes/nao-lidas/lida', { token, method: 'PATCH' }),
  lerNotificacao: (token: string, id: number) =>
    apiRequest<Notificacao>(`/api/notificacoes/${id}/lida`, { method: 'PATCH', token }),
  excluirNotificacao: (token: string, id: number) =>
    apiRequest<void>(`/api/notificacoes/${id}`, { method: 'DELETE', token }),

  usuario: (token: string, id: number) =>
    apiRequest<Usuario>(`/api/usuarios/${id}`, { token }),
  atualizarUsuario: (token: string, id: number, body: { nome: string; email: string }) =>
    apiRequest<Usuario>(`/api/usuarios/${id}`, { method: 'PUT', token, body }),
  trocarSenha: (token: string, body: { senhaAtual: string; novaSenha: string; confirmacaoSenha: string }) =>
    apiRequest<void>('/api/usuarios/me/senha', { method: 'PUT', token, body }),
  excluirConta: (token: string, senha: string) =>
    apiRequest<void>('/api/usuarios/me', { method: 'DELETE', token, body: { senha } }),
  perfilInvestidor: (token: string) =>
    apiRequest<PerfilInvestidor>('/api/perfil/meu-perfil', { token }),
  questionarioPerfil: (token: string) =>
    apiRequest<PerguntaPerfil[]>('/api/perfil/questionario', { token }),
  responderPerfil: (token: string, respostas: Array<{ alternativaId: number }>) =>
    apiRequest<PerfilInvestidor>('/api/perfil/respostas', {
      method: 'POST', token, body: { respostas },
    }),

  assistenteStatus: (token: string) =>
    apiRequest<AssistenteStatus>('/api/assistente/status', { token }),
  aceitarConsentimentoAssistente: (
    token: string,
    versaoTermos: string,
  ) => apiRequest<AssistenteStatus>('/api/assistente/consentimento', {
    method: 'PUT', token, body: { aceito: true, versaoTermos },
  }),
  revogarConsentimentoAssistente: (token: string) =>
    apiRequest<AssistenteStatus>('/api/assistente/consentimento', {
      method: 'DELETE', token,
    }),
  assistenteInsights: (token: string) =>
    apiRequest<AssistenteResumo>('/api/assistente/insights', { token }),
  perguntarAssistente: (token: string, mensagem: string) =>
    apiRequest<AssistenteResposta>('/api/assistente/perguntas', {
      method: 'POST', token, body: { mensagem },
    }),
}

export const categoriasReceita: CategoriaFinanceira[] = [
  'SALARIO', 'FREELANCE', 'BONUS', 'OUTRA_RECEITA',
]

export const categoriasDespesa: CategoriaFinanceira[] = [
  'MORADIA', 'ALIMENTACAO', 'MERCADO', 'CARTAO', 'FARMACIA',
  'TRANSPORTE', 'EDUCACAO', 'LAZER', 'ASSINATURAS', 'CONTAS',
  'SAUDE', 'ROUPAS', 'OUTRA_DESPESA',
]
