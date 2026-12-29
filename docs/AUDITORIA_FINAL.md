# Auditoria final objetiva do InvestMind

**Data da verificação:** 10 de novembro de 2026
**Escopo:** estado local da branch `main`, incluindo alterações ainda não commitadas
**Parecer:** aprovado como entrega local e portfólio; publicação pública condicionada aos bloqueios operacionais deste relatório

> Nenhum segredo, token, conteúdo do `.env` ou dado financeiro privado foi incluído. Nenhum commit, push, provisionamento ou deploy externo foi executado.

## 1. Resumo executivo

O InvestMind está funcional como aplicação local completa: autenticação com confirmação de e-mail e 2FA, organização financeira, cartões, orçamentos, metas, investimentos contábeis, mercado B3, carteira, notificações e InvestMind AI em modo local. Backend, frontend, migrations, containers e fluxos críticos foram validados com evidências reproduzíveis.

A entrega corrige os bloqueios técnicos identificados nas etapas anteriores:

- mercado de investimentos com busca, filtros, detalhe e histórico;
- proteção de duplo envio por `Idempotency-Key` e constraint no Oracle;
- assistente educativo com consentimento versionado, minimização e isolamento por usuário;
- imagens finais sem vulnerabilidades conhecidas reportadas pelo Docker Scout na data do scan;
- documentação visual, operacional e de publicação segura.

O projeto **não deve ser declarado em produção**. Ainda não foram fornecidos domínio, TLS, infraestrutura Oracle persistente, política de backup/restauração, cofre de segredos, SMTP de produção nem autorização de deploy.

## 2. Evidências executadas

| Verificação | Resultado observado |
| --- | --- |
| Backend `mvnw verify` | 141 testes, 0 falhas, 0 erros; 1 teste Oracle opt-in ignorado na suíte comum |
| Oracle real opt-in | teste dedicado aprovado; 16 migrations, índices condicionais e Hibernate `validate` aprovados |
| Frontend em Node 24.22 | 20 testes aprovados, lint aprovado e build de produção aprovado |
| Docker Compose | frontend, backend, Oracle e Mailpit saudáveis após reconstrução |
| OpenAPI local | 60 caminhos, 86 operações e 4 caminhos do assistente inventariados |
| Docker Scout — backend | 337 pacotes; `0C/0H/0M/0L` |
| Docker Scout — frontend | 39 pacotes; `0C/0H/0M/0L` |
| Gitleaks — histórico | 0 achados em 16 commits |
| Gitleaks — árvore publicável | 0 achados em 445 arquivos rastreados e não ignorados |
| `npm audit --omit=dev` | 0 vulnerabilidades de runtime |
| `npm audit` completo | 10 moderadas, todas restritas a dependências de desenvolvimento |
| `docker compose config --quiet` | aprovado |
| `git diff --check` | aprovado; somente avisos informativos de conversão LF/CRLF no Windows |

Os resultados dos scanners valem para os artefatos e bases analisados em 10 de novembro de 2026. Uma nova build ou atualização de dependência exige nova varredura.

## 3. Banco e integridade

- Oracle Free 23.26 foi usado na validação real.
- Flyway encontrou V1–V16 em ordem, sem reescrever migrations anteriores.
- V13 adiciona índices para agregações e jobs.
- V14 adiciona chaves de idempotência e unicidade por investimento/usuário.
- V15 adiciona `CONSENTIMENTOS_IA`, com chave estrangeira, unicidade por usuário e consistência entre estado e data de revogação.
- V16 substitui as constraints opcionais de investimentos, movimentações e notificações por índices únicos condicionais.
- O teste opt-in confirmou as 16 entradas de migration, tabelas, colunas, índices, expressões e os mapeamentos JPA.
- Um ensaio transacional no Oracle confirmou múltiplas chaves nulas, bloqueio de chaves não nulas repetidas e rollback sem resíduos.
- A próxima mudança de schema deve ser V17.

Investimentos permanecem registros contábeis manuais. Quantidade, preço e data da operação são informados pelo usuário; não há ordem, custódia ou integração com corretora.

## 4. Segurança e privacidade

### Identidade e fronteira HTTP

- JWT assinado com HS256, emissor, audiência, expiração, `jti` e versão de credenciais.
- Alterações sensíveis revogam tokens anteriores.
- 2FA por e-mail obrigatório, códigos temporários com hash, expiração, cooldown e limite de tentativas.
- Rotas de negócio autenticadas e dados consultados no contexto do usuário.
- CORS por origens explícitas, sem curinga; aplicação stateless sem autenticação por cookie.
- Rate limiting por IP nos endpoints públicos sensíveis.
- Erros inesperados não expõem stack trace e podem ser correlacionados por `X-Request-ID`.
- Swagger/OpenAPI pode e deve ser desabilitado em produção.

### InvestMind AI

- consentimento individual, versionado, revogável e exigido antes da análise;
- mudança de `AI_TERMS_VERSION` invalida o aceite anterior;
- contexto limitado a totais, contagens, competência e perfil agregado;
- e-mail, nomes, descrições, IDs, tokens e credenciais não entram no contexto do provider;
- insights locais determinísticos em Java, sem envio a terceiros;
- provider generativo abstrato sem acesso a repositories ou Oracle;
- provider generativo entregue como `disabled`, mantendo perguntas locais determinísticas com resposta `200`;
- perguntas limitadas a 500 caracteres, normalizadas e filtradas contra padrões de prompt injection;
- limite por usuário para perguntas locais ou generativas e nenhuma persistência de conversa;
- avisos explícitos de conteúdo educativo, sem recomendação individual ou execução de ação.

Os testes de integração cobrem isolamento de consentimento, exigência de novo aceite, revogação, ausência do e-mail na resposta e perguntas locais seguras com provider generativo desabilitado.

### Segredos e containers

- Gitleaks não encontrou segredo no histórico nem na árvore publicável.
- O `.env` real permanece ignorado e não foi exibido.
- Backend final usa Temurin JRE UBI 10; frontend usa Chainguard Nginx.
- Ambos executam sem usuário root e possuem healthcheck.
- As portas do Compose ficam vinculadas a `127.0.0.1` por padrão.

## 5. Investimentos e mercado

- busca por nome ou ticker e filtro por `ACAO`, `FII`, `ETF` e `BDR`;
- detalhe de mercado combina cotação e, somente para o usuário autenticado, sua posição contábil;
- falha da cotação detalhada usa somente os dados resumidos já recebidos e não bloqueia compra ou venda manual;
- histórico diário via brapi; a interface oferece `1M` e `3M`;
- cache configurável e coalescimento de chamadas concorrentes do mesmo recurso;
- histórico indisponível permanece um erro isolado e controlado, sem impedir a abertura do ativo;
- criação de posição e registro de movimentação aceitam `Idempotency-Key` de 8 a 64 caracteres;
- repetição compatível retorna o resultado existente; reutilização com outro payload retorna `409`;
- índices condicionais da V16 protegem concorrência sem conflitar operações legadas sem chave.

Preço atual vindo da brapi não substitui o preço histórico informado na operação. Nenhuma cotação foi inventada ou persistida como se fosse execução real.

## 6. Interface e validação visual

- SPA React 19 validada pelo proxy Nginx contra o backend real.
- Fluxo do assistente validado com status, aceite, insights locais e revogação.
- Layout revisado em larguras equivalentes a 390 px e 1280 px.
- Não foi observado overflow horizontal nem erro no console durante a revisão.
- Screenshots reais estão em:
  - [`images/investmind-ai-desktop.png`](images/investmind-ai-desktop.png);
  - [`images/investmind-ai-mobile.png`](images/investmind-ai-mobile.png).

A conta sintética usada nessa validação, seus consentimentos, códigos, desafios, histórico de login e mensagens no Mailpit foram removidos por seleção explícita. Não houve limpeza ampla nem exclusão de dados reais.

## 7. Riscos residuais

| Prioridade | Risco ou limitação | Tratamento necessário |
| --- | --- | --- |
| bloqueante | não existe infraestrutura pública autorizada | provisionar domínio/TLS, rede privada e cofre de segredos antes do deploy |
| bloqueante | Oracle persistente e restauração não foram contratados nem ensaiados em produção | confirmar custos/limites, criar backup e provar restauração |
| bloqueante | SMTP de produção não foi validado | configurar remetente, TLS, reputação e alertas no ambiente escolhido |
| alta | rate limits público e da IA são locais por processo | manter uma instância ou adicionar gateway/armazenamento compartilhado antes de escalar |
| média | mercado depende da disponibilidade, contrato e qualidade da brapi | monitorar, respeitar plano e manter tratamento de indisponibilidade |
| média | 10 alertas moderados existem no toolchain de desenvolvimento do frontend | acompanhar atualizações; runtime auditado permanece com zero achados |
| média | nenhum provider generativo externo foi implementado | manter `AI_PROVIDER=disabled` ou fazer nova revisão de privacidade, segurança e custo antes de integrar |
| média | não houve teste externo de intrusão, carga sustentada ou matriz ampla de navegadores/dispositivos | executar conforme criticidade do ambiente público |
| operacional | a árvore local contém trabalho não commitado e não é uma release imutável | revisar diff e criar release somente após autorização |

Não se presume disponibilidade gratuita do Oracle ou de qualquer serviço de nuvem.

## 8. Parecer final

O estado auditado está **aprovado para demonstração local, avaliação técnica e portfólio**, com testes, imagens, migrations e documentação coerentes. O modo local do InvestMind AI é utilizável sem chave externa e mantém o processamento dentro do backend.

O estado auditado está **condicionado para publicação pública**. O código não é o bloqueio principal; faltam decisões e evidências operacionais de infraestrutura, persistência, backup, SMTP, TLS e autorização. O procedimento seguro está em [`DEPLOY.md`](DEPLOY.md).

Nenhuma URL pública, credencial, cotação, screenshot ou conclusão de deploy foi inventada.
