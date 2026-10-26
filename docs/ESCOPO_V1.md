# Escopo congelado da V1

Este documento evita que o backend cresça indefinidamente. Depois que os itens abaixo estiverem implementados, testados e documentados, o backend será congelado e o desenvolvimento seguirá para o React.

**Status: CONGELADO em 26 de outubro de 2026.** Todos os itens abaixo foram implementados, testados e documentados. Mudanças funcionais posteriores exigem um novo escopo/versionamento.

## Identidade e segurança

- [x] Cadastro e confirmação de e-mail.
- [x] Login com 2FA obrigatório por e-mail.
- [x] JWT de acesso, sem refresh token na V1.
- [x] Troca e recuperação de senha.
- [x] Perfis `USER` e `ADMIN`.
- [x] Bloqueio de tentativas, histórico de autenticação, IP e User-Agent.
- [x] Isolamento completo dos dados de cada usuário.
- [x] Exclusão lógica de conta e preservação do histórico necessário.

## Financeiro

- [x] Contas dos tipos corrente, poupança e caixa.
- [x] Saldo inicial e saldo acumulado real.
- [x] Receitas, despesas e transferências entre contas.
- [x] Receitas e despesas recorrentes com geração idempotente.
- [x] Contas podem ficar negativas, gerando alerta.
- [x] Cartões, limites, datas de fechamento e vencimento.
- [x] Compras à vista ou parceladas, faturas e pagamento por uma conta.
- [x] Orçamento mensal por categoria e alertas de limite.
- [x] Valores somente em BRL na V1.

Não fazem parte da V1: Open Finance, integração bancária, pagamentos reais, empréstimos, financiamentos, cálculo tributário ou múltiplas moedas.

## Investimentos

- [x] Ações, FIIs, ETFs, BDRs, renda fixa, criptomoedas e outros ativos.
- [x] Compras, vendas, quantidade, preço médio e lucro realizado.
- [x] Compras debitam e vendas creditam automaticamente a conta escolhida.
- [x] Movimentações anteriores à última movimentação do ativo serão bloqueadas na V1.
- [x] Integração brapi com timeout, cache, fallback e indicação de atualização da cotação.
- [x] Concorrência protegida para impedir perda de atualização ou venda acima do saldo.

## Visão consolidada

- [x] Patrimônio global: saldos das contas + investimentos - faturas e dívidas abertas.
- [x] Resumo mensal de receitas, despesas, aportes, resgates e fluxo livre.
- [x] Distribuição da carteira, lucro realizado/não realizado e evolução histórica.
- [x] Metas financeiras, perfil do investidor e alertas de risco.
- [x] Notificações com leitura e prevenção de duplicidade.

## Qualidade e entrega

- [x] Oracle gerenciado exclusivamente por migrations Flyway.
- [x] Testes unitários, de segurança, integração e migrations.
- [x] OpenAPI/Swagger, Actuator e logs estruturados com SLF4J.
- [x] Docker Compose para aplicação, Oracle e Mailpit.
- [x] CI no GitHub e documentação de execução.
- [x] Nenhum segredo versionado.

## Evidências de congelamento

- suíte rápida: 74 testes aprovados e 1 teste Oracle opt-in ignorado, sem falhas;
- validação separada no Oracle 23.26: teste aprovado, migrations V1–V10 e Hibernate `validate`;
- imagem Docker multi-stage construída com sucesso e executada como usuário sem privilégios;
- smoke tests aprovados para health/readiness, OpenAPI, Swagger, build info, autorização do Actuator e correlação por `X-Request-ID`;
- contrato de execução, API e arquitetura registrado no README e em `docs/`.
