# Arquitetura do backend V1

## Visão geral

O backend é um monólito modular Spring Boot. A separação principal segue `controller → service → repository`, com DTOs na fronteira HTTP e entidades JPA restritas à persistência. Integrações externas, segurança, jobs e observabilidade possuem pacotes próprios.

```text
Cliente
  │ HTTPS / JWT
  ▼
Controllers + validação
  ▼
Services + regras/transações
  ├── Repositories JPA ── Oracle
  ├── BrapiClient ─────── brapi
  └── EmailService ────── SMTP/Mailpit
```

## Persistência

- Banco alvo: Oracle Free 23, schema `INVESTMIND_V2`.
- Flyway é o único responsável por alterar o schema.
- Hibernate usa `ddl-auto=validate` fora dos testes rápidos.
- Migrations publicadas são imutáveis; novas mudanças exigem uma nova versão.
- H2 em modo Oracle é usado para feedback rápido, mas não substitui o teste de migrations no Oracle real.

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

O índice de e-mail normalizado pertence à V2. A V10 adiciona versão de token, auditoria de atualização/exclusão e recuperação de senha.

## Regras financeiras centrais

- O ledger é a fonte dos saldos; transferências geram os dois lados de forma atômica.
- Saldo negativo é permitido e produz alerta, em vez de bloquear a operação.
- Recorrências possuem referência externa idempotente.
- Compras criam parcelas/faturas e pagamentos movimentam a conta escolhida.
- Compra de investimento debita a conta; venda credita a conta.
- Uma movimentação de investimento anterior à última movimentação do ativo é rejeitada na V1.
- Operações concorrentes sensíveis usam versionamento ou bloqueio pessimista.
- Patrimônio global = saldos das contas incluídas + valor atual dos investimentos − parcelas pendentes das faturas incluídas.

## Identidade e autorização

- Senhas e códigos temporários são armazenados com hash BCrypt.
- O segundo fator por e-mail é obrigatório em todo login.
- Códigos têm expiração, cooldown, limite de tentativas e bloqueio pessimista.
- JWT contém a versão das credenciais. Alterações sensíveis incrementam essa versão.
- Dados são sempre consultados no contexto do usuário autenticado.
- Exclusão de usuário é lógica para preservar integridade e histórico financeiro.
- Rotas administrativas exigem `ROLE_ADMIN`.
- CORS aceita somente as origens configuradas em `CORS_ALLOWED_ORIGINS`.

## Integrações

### E-mail

Em desenvolvimento, o SMTP aponta para Mailpit (`mailpit:1025` no Compose). Não há configuração de Gmail ou credencial real no repositório.

### Cotações

O cliente brapi usa timeout, cache e fallback. O token é opcional e fornecido apenas por variável de ambiente.

## Jobs agendados

| Job | Horário padrão (`America/Sao_Paulo`) |
| --- | --- |
| recorrências | diariamente às 00:05 |
| fechamento de faturas | diariamente às 00:15 |
| avaliação de orçamentos | diariamente às 00:30 |
| análise de carteiras | diariamente às 08:00 |
| análise de metas | diariamente às 08:00 |
| snapshots de carteira | dias úteis às 18:30 |

Falhas são registradas com contexto estruturado. Nos jobs por usuário/meta, uma falha isolada não impede o processamento dos itens seguintes.

## Observabilidade

- Actuator publica health, build info, métricas, Prometheus, Flyway e tarefas agendadas.
- Somente health/info são públicos; os demais endpoints exigem administrador.
- Logs de console usam JSON Logstash.
- Cada requisição recebe um `X-Request-ID`, também inserido no MDC e nos logs HTTP.
- Respostas 4xx são registradas como `WARN`; 5xx como `ERROR`.
- O handler global não devolve detalhes internos em erros inesperados.

## Containers e entrega

- A imagem do backend é construída em múltiplos estágios com Java 21.
- O processo final roda como usuário sem privilégios.
- O container possui healthcheck pela readiness probe e encerramento gracioso.
- `compose.yaml` orquestra backend, Oracle e Mailpit com dependências por healthcheck.
- A CI executa `mvn verify`, preserva relatórios e constrói a imagem sem publicá-la.

## Estratégia de testes

1. testes unitários de regras e serviços com Mockito;
2. testes de integração HTTP, segurança, CORS e JWT com H2;
3. testes de persistência das tentativas de autenticação;
4. teste opt-in no Oracle para migrations V1–V10 e validação Hibernate;
5. build e smoke test da imagem Docker antes do congelamento.

## Limites da V1

Open Finance, pagamentos reais, empréstimos, financiamentos, impostos e múltiplas moedas não fazem parte desta versão. Mudanças funcionais no backend após o congelamento devem ser tratadas como novo escopo/versionamento, e não como extensão silenciosa da V1.
