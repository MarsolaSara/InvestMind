# Fase 3 — Performance, banco e escalabilidade

Status: **concluída em 6 de novembro de 2026**.

A fase preserva a versão funcional `1.1.0` e não adiciona capacidades de negócio. O objetivo foi reduzir consultas repetidas, limitar o uso de memória em jobs e permitir que listagens grandes sejam consumidas gradualmente sem quebrar os clientes atuais.

## Compatibilidade preservada

- Java/Spring/React/Oracle foram mantidos.
- As migrations V1–V12 não foram alteradas; a mudança de banco está somente na V13.
- Investimentos continuam sendo registros contábeis manuais, sem corretagem ou custódia.
- Listagens sem parâmetros novos continuam retornando o mesmo array JSON completo.
- Nenhum commit, push, provisionamento ou deploy externo foi realizado.

## Consultas e N+1

- Faturas e compras carregam as parcelas de toda a coleção em uma consulta em lote.
- Saldos de contas e limites utilizados de cartões são agrupados no banco.
- Resumo mensal, gastos por categoria, consumo de orçamentos e lucro realizado usam agregações SQL/JPQL.
- Associações `LAZY` necessárias para DTOs são carregadas com `EntityGraph` nas consultas correspondentes.
- O Hibernate usa `default_batch_fetch_size=50` como proteção adicional; ele não substitui as consultas explícitas em lote.

As regressões automatizadas verificam que coleções de contas, cartões, faturas, compras e orçamentos não voltam a executar uma soma ou busca de parcelas para cada item.

## Jobs em lotes

Os jobs de carteiras, snapshots, metas, recorrências, fechamento de faturas e orçamentos percorrem os registros por cursor crescente de `id`. Não usam `findAll()` nem paginação por deslocamento.

- Variável: `SCHEDULING_BATCH_SIZE`.
- Padrão: `50`.
- Cada lote é limitado e o cursor avança pelo último `id` processado.
- Os métodos globais antigos foram mantidos para compatibilidade interna e testes, mas os schedulers de produção usam os métodos em lote.

## Cache de cotações

O cache Caffeine da brapi agora aceita:

| Variável | Padrão | Finalidade |
| --- | --- | --- |
| `BRAPI_CACHE_MAXIMUM_SIZE` | `500` | máximo de tickers em memória |
| `BRAPI_CACHE_TTL` | `60s` | validade de uma cotação |

Chamadas concorrentes para o mesmo ticker compartilham um único carregamento por meio de `Cache.get`. O fallback para a última cotação conhecida foi preservado.

## Paginação HTTP opt-in

As listagens de maior volume aceitam `pagina` e `tamanho`, sem envelope no corpo:

- `pagina`: base zero; padrão `0` quando somente `tamanho` é enviado;
- `tamanho`: entre `1` e `100`; padrão `50` quando somente `pagina` é enviada;
- ambos ausentes: contrato legado, com a lista completa;
- paginação ativa: mesmo array JSON e headers `X-Page-Number`, `X-Page-Size` e `X-Has-Next`.

O backend usa `Slice`, evitando uma consulta adicional de contagem total. Os headers foram expostos no CORS.

Rotas cobertas:

- lançamentos e transferências mensais;
- faturas, compras e pagamentos de fatura;
- movimentações de investimento;
- notificações gerais e não lidas;
- evolução completa e evolução por período da carteira.

## Migration V13

`V13__indices_para_consultas_agregadas_e_jobs.sql` adiciona seis índices:

| Índice | Consulta principal |
| --- | --- |
| `idx_usuarios_ativo_id` | cursores de usuários ativos |
| `idx_faturas_fechamento` | fechamento de faturas por status/data/id |
| `idx_orcamentos_comp_ativos` | job de orçamento por competência |
| `idx_metas_pendentes_id` | metas pendentes por cursor |
| `idx_lanc_usr_status_data` | agregações mensais do ledger |
| `idx_parcelas_cartao_venc` | agregações de parcelas por vencimento |

A V13 foi aplicada no Oracle Free 23.26 local. O Flyway validou as 13 migrations, o Hibernate validou os mapeamentos e o teste confirmou a presença dos seis índices.

## Validações executadas

| Validação | Resultado |
| --- | --- |
| `mvnw verify` | 105 testes, 0 falhas, 0 erros e 1 teste Oracle opt-in ignorado no perfil comum |
| teste Oracle opt-in | aprovado com Flyway V1–V13 e `ddl-auto=validate` |
| frontend em Node 24.15.0 | lint, 17 testes e build aprovados |
| `npm audit --omit=dev` | 0 vulnerabilidades nas dependências de runtime |
| Compose | configuração válida, imagens reconstruídas e quatro serviços saudáveis |
| smoke tests | backend health `200`, Nginx health `200`, rota SPA `200` e proxy protegido `401` sem JWT |
| `git diff --check` | sem erros de whitespace; apenas avisos locais de conversão LF/CRLF |

O `npm ci` ainda informa 10 vulnerabilidades moderadas na ferramenta de desenvolvimento. A correção automática com quebra de versão não foi aplicada nesta fase; as dependências entregues em runtime não apresentam vulnerabilidades no audit separado.

## Pendências e operação

- Executar teste de carga com volume representativo antes de definir metas de latência; esta fase valida complexidade e regressões, não publica números artificiais de desempenho.
- Acompanhar planos de execução e cardinalidade no banco hospedado antes de criar novos índices.
- Avaliar atualizações não disruptivas da cadeia de desenvolvimento do frontend para eliminar os alertas restantes do audit.
- Não houve publicação externa. O plano futuro de custo recorrente zero permanece: Cloudflare Pages para o frontend, OCI Always Free Ampere A1 para o backend, Oracle Autonomous Always Free para o banco, OCI Email Delivery para SMTP e DNS/TLS gratuitos. O provisionamento deve ser uma etapa explícita e autorizada.
