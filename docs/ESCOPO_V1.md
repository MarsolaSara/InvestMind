# Escopo congelado da V1

Este documento evita que o backend cresça indefinidamente. Depois que os itens abaixo estiverem implementados, testados e documentados, o backend será congelado e o desenvolvimento seguirá para o React.

## Identidade e segurança

- Cadastro e confirmação de e-mail.
- Login com 2FA obrigatório por e-mail.
- JWT de acesso, sem refresh token na V1.
- Troca e recuperação de senha.
- Perfis `USER` e `ADMIN`.
- Bloqueio de tentativas, histórico de autenticação, IP e User-Agent.
- Isolamento completo dos dados de cada usuário.
- Exclusão lógica de conta e preservação do histórico necessário.

## Financeiro

- Contas dos tipos corrente, poupança e caixa.
- Saldo inicial e saldo acumulado real.
- Receitas, despesas e transferências entre contas.
- Receitas e despesas recorrentes com geração idempotente.
- Contas podem ficar negativas, gerando alerta.
- Cartões, limites, datas de fechamento e vencimento.
- Compras à vista ou parceladas, faturas e pagamento por uma conta.
- Orçamento mensal por categoria e alertas de limite.
- Valores somente em BRL na V1.

Não fazem parte da V1: Open Finance, integração bancária, pagamentos reais, empréstimos, financiamentos, cálculo tributário ou múltiplas moedas.

## Investimentos

- Ações, FIIs, ETFs, BDRs, renda fixa, criptomoedas e outros ativos.
- Compras, vendas, quantidade, preço médio e lucro realizado.
- Compras debitam e vendas creditam automaticamente a conta escolhida.
- Movimentações anteriores à última movimentação do ativo serão bloqueadas na V1.
- Integração brapi com timeout, cache, fallback e indicação de atualização da cotação.
- Concorrência protegida para impedir perda de atualização ou venda acima do saldo.

## Visão consolidada

- Patrimônio global: saldos das contas + investimentos - faturas e dívidas abertas.
- Resumo mensal de receitas, despesas, aportes, resgates e fluxo livre.
- Distribuição da carteira, lucro realizado/não realizado e evolução histórica.
- Metas financeiras, perfil do investidor e alertas de risco.
- Notificações com leitura e prevenção de duplicidade.

## Qualidade e entrega

- Oracle gerenciado exclusivamente por migrations Flyway.
- Testes unitários, de segurança, integração e migrations.
- OpenAPI/Swagger, Actuator e logs estruturados com SLF4J.
- Docker Compose para aplicação, Oracle e Mailpit.
- CI no GitHub e documentação de execução.
- Nenhum segredo versionado.
