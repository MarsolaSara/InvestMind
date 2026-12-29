# Arquitetura do backend InvestMind

**Backend:** Java 21, Spring Boot 4.1.2, API `1.1.0`
**Persistência:** Oracle + Flyway V1–V17
**Última revisão:** 15 de dezembro de 2026

## Visão geral

O backend é um monólito modular. A separação principal segue `controller → service → repository`, com DTOs na fronteira HTTP e entidades JPA restritas à persistência. Segurança, integrações, jobs e observabilidade possuem pacotes próprios.

```text
Browser / Nginx
      │ HTTPS + JWT
      ▼
Controllers + Bean Validation
      ▼
Services + regras + transações
      ├── Repositories JPA ───────────── Oracle
      ├── BrapiClient ────────────────── brapi
      ├── EmailService ───────────────── SMTP / Mailpit local
      └── Assistente
            ├── contexto agregado ────── services do domínio
            ├── insights e respostas determinísticas em Java
            └── AssistenteAiProvider ─── desabilitado nesta entrega
```

O monólito mantém transações financeiras atômicas e reduz complexidade operacional. Fronteiras internas evitam que integrações externas acessem entidades ou repositories diretamente.

## Persistência

- Banco alvo: Oracle Free 23, schema `INVESTMIND_V2` no ambiente local.
- Flyway é o único responsável por alterar o schema.
- Hibernate usa `ddl-auto=validate` fora dos testes rápidos.
- `open-in-view=false` impede consultas tardias durante serialização.
- Migrations publicadas são imutáveis.
- H2 em modo compatível com Oracle oferece feedback rápido, mas não substitui o teste opt-in no Oracle real.

### Histórico de migrations

| Versão | Conteúdo |
| --- | --- |
| V1 | schema inicial |
| V2 | índices e questionário inicial |
| V3 | contas e ledger financeiro |
| V4 | transferências entre contas |
| V5 | recorrências financeiras |
| V6 | cartões, compras, parcelas e faturas |
| V7 | pagamentos de fatura |
| V8 | orçamentos mensais |
| V9 | investimentos integrados ao ledger |
| V10 | segurança e exclusão lógica de usuário |
| V11 | unicidade correta de referências opcionais |
| V12 | unicidade correta de relações opcionais |
| V13 | índices para consultas agregadas e jobs em lote |
| V14 | idempotência de posições e movimentações de investimento |
| V15 | consentimento versionado do assistente |
| V16 | unicidade condicional para idempotência e referências opcionais |
| V17 | sessões de acesso persistidas para validar/revogar JWTs por `jti` |

O índice de e-mail normalizado pertence à V2. V10 adiciona versão de token, auditoria de atualização/exclusão e recuperação de senha. V11–V12 corrigem semântica de unicidade opcional no Oracle. V13 é de performance. V14 e V15 são aditivas. V16 substitui três constraints comuns por índices únicos condicionais, ignorando linhas cuja chave opcional seja nula. V17 acrescenta `sessoes_acesso`, com FK para o usuário e índice por titular/estado; tokens anteriores exigem novo login. A próxima mudança de schema deve começar em **V18**, sem alterar V1–V17.

### Estratégia de consultas

- Agregações financeiras são calculadas no banco por projeções.
- Faturas e compras carregam parcelas em lote.
- DTOs que precisam de associações usam `EntityGraph`.
- Listagens grandes oferecem paginação opt-in com `Slice`, sem `COUNT(*)`; sem parâmetros novos, o array legado é preservado.
- Hibernate usa fetch size `50`, batch fetch `50` e batch de escrita `25` como proteções complementares.
- Jobs percorrem lotes por cursor de `id`, evitando `findAll()` e paginação por offset crescente.

## Regras financeiras centrais

- O ledger é a fonte dos saldos.
- Transferências geram débito e crédito de forma atômica.
- Saldo negativo é permitido e produz alerta em vez de bloquear a operação.
- Recorrências possuem referência externa idempotente.
- Compras criam parcelas/faturas; pagamentos movimentam a conta selecionada.
- Compra de investimento debita a conta e venda credita a conta.
- Movimentação anterior à última movimentação do ativo é rejeitada.
- Concorrência sensível usa versionamento ou bloqueio pessimista.
- Patrimônio global = saldos incluídos + valor atual dos investimentos − parcelas pendentes incluídas.

Investimentos são contabilidade manual. A aplicação não envia ordens, não acessa corretoras e não deduz preço/data históricos a partir da cotação atual.

### Idempotência de investimentos

Criação de posição e registro de movimentação aceitam `Idempotency-Key`:

1. a chave é validada e normalizada;
2. o service busca uma operação anterior no escopo do usuário ou investimento;
3. repetição compatível devolve o registro existente;
4. repetição incompatível gera `409`;
5. a V16 aplica unicidade condicional no Oracle para fechar a janela de concorrência sem conflitar registros legados sem chave.

O header continua opcional para compatibilidade com clientes legados, mas a SPA o envia nos fluxos novos.

## Mercado e brapi

O navegador fala somente com `/api/mercado`. `BrapiClient` encapsula URL, token, timeout, validação, cache e erros do provedor.

```text
SPA ── JWT ──> MercadoController
                    │
                    ▼
               MercadoService
                ├── BrapiClient ──> brapi
                └── posição do usuário ──> InvestimentoRepository
```

- tipos de mercado aceitos: `ACAO`, `FII`, `ETF` e `BDR`;
- busca combina nome/ticker e filtro de tipo;
- detalhe acrescenta apenas a posição do usuário autenticado;
- falha do detalhe da brapi usa a cotação resumida da busca e sinaliza `cotacaoDetalhadaDisponivel=false`;
- histórico usa pontos diários e não preenche lacunas com valores inventados;
- a API aceita `1M`, `3M`, `6M` e `1A`; a interface oferece `1M` e `3M`;
- tamanho e TTL do cache são configuráveis;
- requisições concorrentes ao mesmo recurso são coalescidas;
- indisponibilidade e respostas inválidas viram erros controlados; registros, carteira e patrimônio usam o preço médio como fallback contábil explicitamente sinalizado quando não há cotação.

Dados da brapi são informativos. O preço atual nunca substitui o preço histórico da operação manual.

## InvestMind AI

### Fluxo

```text
AssistenteController
        │
        ▼
AssistenteService
   ├── ConsentimentoAssistenteRepository ── Oracle
   ├── AssistenteContextoService
   │      └── services/repository do domínio ──> totais e contagens
   ├── AssistenteInsightService ──> regras determinísticas locais
   ├── AssistentePromptGuard
   ├── AssistenteRateLimiter
   └── AssistenteAiProvider
          └── AssistenteAiDesabilitadoProvider
```

### Consentimento

- V15 mantém uma linha por usuário em `CONSENTIMENTOS_IA`.
- O registro guarda versão dos termos e datas de aceite, revogação e atualização.
- Aceite e revogação usam bloqueio para atualização e versionamento otimista.
- Insight ou pergunta exige consentimento ativo na versão atual.
- Alterar `AI_TERMS_VERSION` torna o aceite anterior insuficiente até novo consentimento.
- Revogação impede análise posterior, sem apagar registros financeiros.

### Minimização e isolamento

`AssistenteContextoService` consulta os serviços do próprio domínio no contexto do e-mail autenticado e constrói `AssistenteContextoMinimizado`. O objeto contém somente:

- competência e perfil de investidor opcional;
- totais mensais e patrimoniais;
- quantidade de ativos;
- contagens/totais de metas e orçamentos.

Não contém e-mail, nome, descrições de lançamentos, IDs, tokens, credenciais ou entidades JPA. O contrato de provider recebe apenas instruções fixas, pergunta normalizada e esse objeto agregado. Implementações de provider não recebem repositories nem conexão com Oracle.

### Modos de resposta

- **local:** `AssistenteInsightService` aplica regras Java auditáveis para insights e perguntas sobre totais agregados; não há chamada externa;
- **generativo:** existe somente o contrato `AssistenteAiProvider`; nenhum provider externo foi entregue;
- **padrão:** `AI_PROVIDER=disabled`, status `LOCAL` e perguntas determinísticas respondidas com `200` e `provedor=LOCAL`.

As regras locais classificam fluxo mensal, variação de despesas, orçamento, metas e quantidade de posições. Todo resultado inclui aviso educativo e não representa recomendação individual.

### Proteções adicionais

- consentimento verificado antes de montar o contexto;
- pergunta limitada a 500 caracteres;
- normalização Unicode e recusa de controles inseguros;
- padrões de prompt injection, exfiltração de segredo e marcações de função bloqueados;
- instrução de sistema proíbe ações, ordens, segredos e valores inventados;
- rate limiting por usuário para todas as perguntas;
- resposta limitada a 3.000 caracteres;
- conversas e respostas não são persistidas.

O rate limiter atual é em memória e por processo. Uma implantação com múltiplas instâncias precisa de gateway ou armazenamento compartilhado para manter um limite global.

## Identidade e autorização

- Senhas e códigos temporários usam BCrypt.
- O segundo fator por e-mail é obrigatório em todo login.
- Códigos possuem expiração, cooldown, limite de tentativas e bloqueio pessimista.
- JWT contém emissor, audiência, `jti` e versão das credenciais.
- Alterações sensíveis incrementam a versão e invalidam tokens anteriores.
- Repositories e services sempre filtram pelo usuário autenticado.
- Exclusão de usuário é lógica para preservar integridade financeira.
- Rotas administrativas exigem `ROLE_ADMIN`.
- CORS aceita somente origens explícitas; `*` impede o startup.
- CSRF fica desabilitado porque a autenticação é stateless por Bearer, sem cookie.
- Endpoints públicos sensíveis têm rate limiting por IP.

O rate limiting público também é local por processo. Escala horizontal exige proteção compartilhada no gateway.

## Integração de e-mail

Em desenvolvimento, o SMTP aponta para Mailpit. Em produção, as variáveis `SMTP_*` devem apontar para um serviço transacional com TLS e remetente autorizado. Não há credencial real no repositório.

## Jobs agendados

| Job | Horário padrão (`America/Sao_Paulo`) |
| --- | --- |
| recorrências | diariamente às 00:05 |
| fechamento de faturas | diariamente às 00:15 |
| avaliação de orçamentos | diariamente às 00:30 |
| análise de carteiras | diariamente às 08:00 |
| análise de metas | diariamente às 08:00 |
| snapshots de carteira | dias úteis às 18:30 |

Falhas são registradas com contexto estruturado. Nos jobs por usuário ou meta, uma falha isolada não interrompe os itens seguintes. `SCHEDULING_BATCH_SIZE`, padrão `50`, controla os lotes por cursor.

## Observabilidade

- Actuator publica health, info, métricas, Prometheus, Flyway e tarefas agendadas.
- Somente health/info são públicos na configuração HTTP; os demais exigem administrador.
- Produção deve restringir também a conectividade aos probes internos.
- Logs de console usam JSON estruturado no formato Logstash.
- Cada requisição recebe `X-Request-ID`, inserido também no MDC.
- Respostas 4xx são registradas como `WARN`; 5xx como `ERROR`.
- O handler global não devolve detalhes internos em erros inesperados.

## Containers e entrega

- Backend construído em múltiplos estágios com Java 21 e executado em Temurin JRE UBI 10.
- Frontend compilado com Node 24 e servido por Chainguard Nginx.
- Ambos executam como usuários sem privilégios e possuem healthcheck.
- Nginx serve a SPA, aplica headers de segurança e encaminha `/api` ao backend.
- `compose.yaml` orquestra frontend, backend, Oracle e Mailpit com dependências por healthcheck.
- Portas locais usam bind em `127.0.0.1` por padrão.
- CI testa e constrói, mas não publica automaticamente as imagens.

## Estratégia de testes

1. testes unitários de regras, services, guardas e limitadores;
2. testes de integração HTTP, segurança, CORS, JWT, rate limiting e assistente com H2;
3. testes de controllers e persistência;
4. teste opt-in em schema Oracle **descartável** para V1–V17, índices condicionais, sessões e Hibernate `validate`;
5. lint, testes de componentes e build da SPA;
6. smoke tests da stack e revisão visual em desktop/mobile;
7. Gitleaks, `npm audit` e Docker Scout nos artefatos finais.

Na evidência de 10 de novembro de 2026, a suíte comum do backend executou 141 testes sem falha, o frontend executou 20 testes e o teste Oracle dedicado para V1–V16 foi aprovado.

## Limites atuais

- sem Open Finance, pagamentos bancários reais, corretagem, empréstimos, impostos ou múltiplas moedas;
- sem provider generativo externo;
- sem armazenamento de conversas;
- dependência informativa da brapi para mercado;
- sem infraestrutura pública validada;
- sem garantia de custo zero para Oracle ou serviços externos.

O runbook de publicação está em [`DEPLOY.md`](DEPLOY.md) e os riscos verificados em [`AUDITORIA_FINAL.md`](AUDITORIA_FINAL.md).
