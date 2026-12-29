# Relatório final do InvestMind

**Data:** 10 de novembro de 2026
**Versão do backend:** `1.1.0`
**Autora:** Sara Marsola
**Estado da entrega:** concluída localmente; não publicada

## 1. Resultado

O InvestMind foi consolidado como uma aplicação web de finanças pessoais pronta para demonstração técnica. A solução reúne identidade segura, ledger financeiro, cartões, orçamentos, metas, investimentos manuais, dados de mercado, carteira e um assistente educativo com privacidade por padrão.

A entrega preserva Java 21, Spring Boot 4, React 19, Oracle e Flyway. As migrations V1–V16 permanecem lineares e imutáveis; uma próxima mudança deve começar em V17.

## 2. Entregas funcionais

### Finanças pessoais

- contas com saldo derivado do ledger;
- receitas, despesas, transferências e recorrências;
- cartões, compras parceladas, faturas e pagamentos;
- orçamentos mensais, metas, notificações e dashboard;
- isolamento de todos os recursos pelo usuário autenticado.

### Investimentos modernos

- busca e autocomplete por nome ou ticker;
- filtros para ações, FIIs, ETFs e BDRs;
- detalhe com dados disponíveis da brapi e posição do próprio usuário;
- fallback para a cotação resumida sem bloquear registros quando o detalhe da fonte falha;
- gráfico histórico de `1M` e `3M` na interface;
- fluxo guiado de registro, revisão e confirmação;
- preço, quantidade e data histórica informados pelo usuário;
- `Idempotency-Key` na criação e nas movimentações, com unicidade opcional corrigida pela V16;
- integração contábil de compra e venda com a conta financeira;
- resumo, distribuição, rentabilidade e evolução da carteira.

Não há negociação real, custódia, sincronização com corretora nem invenção de preço histórico.

### InvestMind AI

- página protegida e responsiva em `/app/assistente`;
- consentimento explícito, individual, versionado e revogável;
- indicadores agregados de fluxo mensal, patrimônio, faturas, metas, orçamentos e posições;
- insights determinísticos locais com aviso educativo;
- perguntas locais determinísticas sem chave externa;
- contexto minimizado sem identificadores pessoais, descrições ou credenciais;
- proteção contra prompt injection e rate limiting por usuário;
- conversas não persistidas;
- contrato de provider isolado do banco;
- modo controlado sem chave com `AI_PROVIDER=disabled`.

Nenhum provider generativo externo foi implementado ou configurado. O endpoint de perguntas responde localmente sobre os totais agregados permitidos, mantendo proteção contra prompt injection, rate limiting e ausência de persistência.

## 3. Evolução técnica

### Segurança

- JWT com assinatura, emissor, audiência, expiração, identificador e versão de credenciais;
- confirmação de e-mail, 2FA obrigatório e recuperação de senha;
- revogação de sessões após mudanças sensíveis;
- rate limiting de rotas públicas, CORS explícito e erros sanitizados;
- containers não privilegiados, headers de segurança e exposição local por padrão;
- Gitleaks sem achados no histórico e na árvore publicável.

### Banco e performance

- agregações executadas no banco, `EntityGraph` e carregamento em lote;
- paginação opt-in com `Slice`, preservando arrays legados;
- jobs por cursor de `id`, sem `findAll()` ou offset crescente;
- V13 com índices para consultas e jobs;
- V14 com idempotência de investimentos;
- V15 com consentimento do assistente;
- V16 com índices únicos condicionais para idempotência e notificações opcionais;
- Hibernate em `validate`, sem geração automática do schema.

### Integrações e empacotamento

- brapi isolada no backend, com timeout, cache e coalescimento;
- SMTP configurável e Mailpit somente para desenvolvimento;
- SPA servida por Nginx com proxy de mesma origem para `/api`;
- backend em Temurin UBI 10 e frontend em Chainguard Nginx;
- Compose com healthchecks para frontend, backend, Oracle e Mailpit.

## 4. Evidências finais

| Área | Evidência |
| --- | --- |
| Backend | 141 testes na suíte comum, sem falhas ou erros |
| Oracle | teste opt-in aprovado com V1–V16, índices condicionais e Hibernate `validate` |
| Frontend | 20 testes, lint e build de produção aprovados em Node 24.22 |
| Stack | quatro serviços saudáveis após reconstrução |
| API | OpenAPI local com 60 caminhos e 86 operações |
| Imagens | Docker Scout com `0C/0H/0M/0L` em ambas |
| Segredos | Gitleaks com 0 achados no histórico e na árvore publicável |
| Dependências web | 0 alertas de runtime; 10 moderados apenas no toolchain de desenvolvimento |
| Interface | revisão equivalente a 390 px e 1280 px sem overflow horizontal observado |
| Higiene | usuário e mensagens sintéticos removidos após os testes |

Detalhes, escopo e riscos estão em [`AUDITORIA_FINAL.md`](AUDITORIA_FINAL.md).

## 5. Documentação entregue

- [`../README.md`](../README.md): apresentação, setup, evidências e screenshots;
- [`API.md`](API.md): convenções e contratos de mercado, idempotência e assistente;
- [`ARQUITETURA_BACKEND.md`](ARQUITETURA_BACKEND.md): decisões de persistência, segurança, integrações e IA;
- [`DEPLOY.md`](DEPLOY.md): pré-condições, backup, release, smoke tests e rollback;
- [`AUDITORIA_FINAL.md`](AUDITORIA_FINAL.md): evidências e riscos residuais;
- [`FASE_2_SEGURANCA.md`](FASE_2_SEGURANCA.md) e [`FASE_3_PERFORMANCE.md`](FASE_3_PERFORMANCE.md): histórico das revisões técnicas.

## 6. Estado de publicação

Não há URL pública e nenhum deploy foi executado. A publicação depende de autorização e de um ambiente com:

1. HTTPS e domínio válidos;
2. Oracle persistente com custo e limites confirmados;
3. backup automático e restauração ensaiada;
4. SMTP transacional validado;
5. cofre de segredos e rede privada;
6. monitoramento, alertas e retenção segura de logs.

Oracle gratuito não é presumido. Mailpit, Swagger, portas administrativas e o banco não podem ser expostos à internet.

## 7. Próximos passos recomendados

1. revisar o diff completo e criar uma release imutável, somente com autorização;
2. escolher a infraestrutura e confirmar custos antes de provisionar;
3. executar o runbook de backup/restauração;
4. configurar segredos, SMTP, TLS e observabilidade;
5. repetir testes e scanners nos artefatos finais;
6. fazer smoke tests e remover os dados sintéticos do ambiente publicado;
7. integrar um provider generativo apenas se houver necessidade, orçamento e nova revisão de privacidade.

## 8. Encerramento

A meta técnica foi atingida sem alterar o histórico Git, sem expor segredos, sem destruir dados reais, sem executar negociação e sem conceder acesso da IA ao Oracle. Commit, push e deploy permanecem fora desta entrega por falta de autorização explícita.
