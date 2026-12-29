# API do backend InvestMind

**Versão da aplicação:** `1.1.0`
**Última revisão:** 7 de dezembro de 2026

Este documento resume os contratos de uso. Com `OPENAPI_ENABLED=true`, payloads e schemas completos ficam disponíveis em `/swagger-ui.html` e `/v3/api-docs`. A documentação interativa deve permanecer desabilitada em produção.

## Convenções

- API local direta: `http://localhost:8080`.
- Pelo frontend Docker: mesma origem da SPA, com prefixo `/api` encaminhado pelo Nginx.
- Conteúdo: `application/json`.
- Autenticação: `Authorization: Bearer <token>`.
- Datas e horários: ISO-8601.
- Valores monetários do escopo atual: BRL.
- Toda resposta recebe `X-Request-ID`.
- Endpoints públicos limitados informam `RateLimit-*` e, ao bloquear, `Retry-After`.
- CORS expõe os headers de correlação, paginação e rate limiting ao navegador.

Todas as rotas de negócio exigem JWT, inclusive mercado e assistente. As únicas exceções estão na seção [Endpoints públicos](#endpoints-públicos).

## Paginação opt-in

Listagens de maior volume aceitam `pagina` (base zero) e `tamanho` (de `1` a `100`). Sem os dois parâmetros, o contrato legado é preservado e o corpo continua sendo o array completo. Se somente um for enviado, os padrões são `pagina=0` e `tamanho=50`.

A resposta paginada também é um array, sem envelope, e inclui:

- `X-Page-Number`;
- `X-Page-Size`;
- `X-Has-Next`.

O backend usa `Slice`, portanto não executa uma contagem total apenas para paginar.

| Listagem paginável | Filtros preservados |
| --- | --- |
| `GET /api/financeiro/lancamentos` | `ano`, `mes` |
| `GET /api/transferencias` | `ano`, `mes` |
| `GET /api/faturas-cartao` | — |
| `GET /api/compras-cartao` | `cartaoId` opcional **somente com paginação**; obrigatório sem paginação |
| `GET /api/pagamentos-fatura` | — |
| `GET /api/investimentos/{id}/movimentacoes` | — |
| `GET /api/notificacoes` | — |
| `GET /api/notificacoes/nao-lidas` | — |
| `GET /api/carteira/evolucao` | — |
| `GET /api/carteira/evolucao/periodo` | `inicio`, `fim` |

Exemplo: `GET /api/financeiro/lancamentos?ano=2026&mes=11&pagina=0&tamanho=25`.

Na interface de **Movimentações**, as abas de lançamentos e transferências usam esse contrato paginado, em blocos de 25 (`GET /api/transferencias?ano=2026&mes=11&pagina=0&tamanho=25` para a segunda aba). Cada aba mantém sua própria página. A página começa em `0` na requisição e é mostrada como “Página 1” na interface; “Próxima” depende exclusivamente de `X-Has-Next`. Os três headers devem estar presentes e concordar com `pagina`/`tamanho`, e o corpo precisa ser um array com no máximo `tamanho` itens (com `X-Has-Next: true`, exatamente `tamanho` itens). Resposta `200` com metadados ausentes/incoerentes ou JSON inválido é tratada como erro recuperável, **não** como lista vazia. Não há `totalPages`, `totalElements` ou contagem presumida. Recorrências e consumidores do contrato legado sem paginação permanecem inalterados.

Na aba **Faturas** de Cartões, `GET /api/faturas-cartao?pagina=0&tamanho=25` usa os mesmos headers e regras de validação. O corpo inclui faturas pagas e não pagas, ordenadas pelo backend por ano, mês e ID decrescentes. A seleção para pagamento usa a fatura recebida na página atual. O indicador “Em aberto” e o número na aba **não** são calculados da página: `GET /api/faturas-cartao/resumo` devolve `{ "quantidade": 2, "valorTotal": 125.50 }`, para o titular autenticado. `quantidade` conta todas as faturas com status diferente de `PAGA`, inclusive sem parcelas; `valorTotal` soma as parcelas com status diferente de `CANCELADA` dessas faturas. Sem faturas em aberto, ambos são zero; se a consulta falhar, a interface mostra “Indisponível” e retry, não zero. Esse resumo faz duas agregações de leitura e **não garante snapshot atômico** com a listagem nem entre as agregações. O array completo legado de `GET /api/faturas-cartao` continua disponível quando não se pede paginação.

O **job de fechamento** processa faturas abertas cujo `dataFechamento` é **anterior** à data de referência, em lotes transacionais. Numa regressão H2 isolada, uma falha sintética após enviar ao banco (`flush`) os status de duas faturas do mesmo lote reverteu ambos para `ABERTA`; a terceira, com fechamento na própria data de referência, permaneceu aberta, e as três parcelas pendentes e o total da dívida não mudaram. A execução seguinte foi chamada **explicitamente após conferir o rollback** e fechou apenas as duas elegíveis. A injeção ocorreu antes da execução efetiva de `saveAll`; o teste não valida falha durante o commit, execução do cron, concorrência ou Oracle real. O scheduler registra falha e encerra o ciclo, sem reenvio imediato do lote na mesma execução.

Na aba **Meus cartões**, o histórico consulta `GET /api/compras-cartao?pagina=0&tamanho=25` (Bearer do titular). Sem `cartaoId`, pagina **globalmente entre todos os cartões do usuário**, inclusive os inativos; exclui compras `CANCELADA`, ordena por `dataCompra DESC, id DESC` e carrega as parcelas somente das compras da página. Mantém corpo em array, headers `X-Page-Number`, `X-Page-Size`, `X-Has-Next` e nenhuma contagem total. `GET /api/compras-cartao?cartaoId=...` continua o contrato legado de um cartão ativo (array completo e sem headers), e `?cartaoId=...&pagina=...&tamanho=...` continua a paginação por cartão. **Sem `cartaoId` e sem `pagina`/`tamanho` retorna 400**, não uma lista global ilimitada. Na interface, criar uma compra reinicia o histórico na primeira página; cancelar preserva a página ou recua se ela ficar vazia. Uma falha não significa histórico vazio. A ordenação é estável para compras existentes; inclusão/cancelamento concorrente pode deslocar itens entre páginas de offset, sem snapshot ou cursor.

Na central de **Notificações**, `GET /api/notificacoes?pagina=0&tamanho=25` e `GET /api/notificacoes/nao-lidas?pagina=0&tamanho=25` usam o mesmo contrato paginado, ordenado por `dataCriacao DESC, id DESC`. Cada filtro tem navegação própria; os dois arrays completos sem paginação continuam disponíveis para clientes legados. O número de **não lidas** vem de `GET /api/notificacoes/nao-lidas/count`, não da página; não se presume a contagem total de “Todas”. Falha na contagem mostra “Indisponível” e retry, nunca zero. `PATCH /api/notificacoes/nao-lidas/lida` exige Bearer, marca em uma operação todas as notificações ainda não lidas **do titular**, inclusive fora da página, e retorna `204` sem corpo; repetir a chamada é seguro. Não equivale a fazer PATCH apenas nos 25 itens visíveis. Após ações confirmadas, a tela e o indicador do cabeçalho atualizam lista/contagem; uma falha não apaga dados já confirmados. Como nas demais listas por offset, alterações concorrentes podem deslocar itens entre páginas.

No **dashboard**, “Atividade recente” consulta apenas `GET /api/financeiro/lancamentos?ano=<ano>&mes=<mes>&pagina=0&tamanho=5` com Bearer, para o mês corrente e ordenação `dataLancamento DESC, id DESC`. A prévia mostra os itens dessa página; “Ver todas” abre a lista de movimentações. A resposta deve ter corpo em array e os três headers paginados coerentes; uma resposta inválida ou falha mostra erro com retry só nessa seção, não um estado vazio. Uma página vazia válida mostra o estado vazio. `X-Has-Next` não é contagem total, e os indicadores de patrimônio e fluxo **não** são calculados a partir desses cinco lançamentos: vêm de `GET /api/dashboard`; gastos por categoria e saldo em contas mantêm suas consultas próprias. O array completo legado de lançamentos permanece disponível sem `pagina`/`tamanho`.

## Fluxo de autenticação

### 1. Cadastro

```http
POST /api/usuarios
Content-Type: application/json

{
  "nome": "Pessoa de teste",
  "email": "usuario@example.test",
  "senha": "SenhaSegura123"
}
```

Um código de confirmação é enviado por e-mail. No ambiente local padrão, a mensagem fica no Mailpit em <http://localhost:8025>.

### 2. Confirmação de e-mail

```http
POST /api/auth/confirmar-email
Content-Type: application/json

{
  "email": "usuario@example.test",
  "codigo": "<codigo-recebido>"
}
```

### 3. Senha e início do 2FA

```http
POST /api/auth/login
Content-Type: application/json

{
  "email": "usuario@example.test",
  "senha": "SenhaSegura123"
}
```

Uma autenticação válida devolve `twoFactorRequired`, `desafioId` e uma mensagem segura. O JWT ainda não é emitido nessa etapa.

### 4. Verificação do 2FA

```http
POST /api/auth/2fa/verificar
Content-Type: application/json

{
  "desafioId": "<identificador-do-desafio>",
  "codigo": "<codigo-recebido>"
}
```

A resposta contém o `token`. Use-o nas rotas protegidas:

```http
Authorization: Bearer <token>
```

Troca de e-mail ou senha, recuperação de senha e desativação da conta incrementam a versão de credenciais e revogam tokens anteriores.

Desde a migration V17, cada JWT emitido após o 2FA possui um `jti` UUID registrado em `sessoes_acesso`. A API só aceita o token se a assinatura, emissor, audiência, validade, versão de credenciais **e** sessão ativa do mesmo titular conferirem. Tokens anteriores à V17 exigem novo login; a migration não remove dados financeiros. A autenticação permanece por Bearer, não por cookie.

## Endpoints públicos

| Método | Caminho | Finalidade |
| --- | --- | --- |
| `POST` | `/api/usuarios` | cadastrar usuário |
| `POST` | `/api/auth/confirmar-email` | confirmar e-mail |
| `POST` | `/api/auth/reenviar-codigo` | reenviar confirmação |
| `POST` | `/api/auth/login` | validar senha e iniciar 2FA |
| `POST` | `/api/auth/2fa/verificar` | validar 2FA e emitir JWT |
| `POST` | `/api/auth/2fa/reenviar` | reenviar código 2FA |
| `POST` | `/api/auth/senha/recuperacao/solicitar` | solicitar recuperação sem revelar se o e-mail existe |
| `POST` | `/api/auth/senha/recuperacao/redefinir` | redefinir senha com código |

Somente o método indicado é público. Um `GET` no mesmo caminho não herda essa permissão.

## Recursos autenticados

| Recurso | Base | Operações principais |
| --- | --- | --- |
| usuário | `/api/usuarios/{id}` | consultar e atualizar o próprio cadastro |
| histórico de acesso | `GET /api/usuarios/me/historico-login` | últimos 20 eventos de autenticação do titular (`resultado`, `data`, `ip`, `userAgent`) |
| exportação pessoal | `GET /api/usuarios/me/exportacao` | download JSON dos registros do próprio titular |
| sessões ativas | `/api/auth/sessoes` | listar e encerrar acessos do titular |
| logout | `POST /api/auth/logout` | encerrar a sessão do Bearer atual |
| credenciais | `/api/usuarios/me/senha` | trocar senha |
| conta pessoal | `/api/usuarios/me` | exclusão lógica com confirmação de senha |
| contas | `/api/contas` | criar, listar, consultar, alterar e desativar |
| lançamentos | `/api/financeiro` | receitas, despesas, resumo e gastos por categoria |
| transferências | `/api/transferencias` | criar, listar, consultar e estornar |
| recorrências | `/api/recorrencias` | criar, listar, consultar e desativar |
| cartões | `/api/cartoes` | criar, listar, consultar, alterar e desativar |
| compras | `/api/compras-cartao` | registrar, listar e cancelar |
| faturas | `/api/faturas-cartao` | listar (legado ou paginado), consultar e pagar; `/resumo` agrega as não pagas do titular |
| pagamentos | `/api/pagamentos-fatura` | listar, consultar e estornar |
| orçamentos | `/api/orcamentos` | CRUD mensal por categoria |
| investimentos | `/api/investimentos` | criar, listar, consultar, alterar e desativar |
| movimentações | `/api/investimentos/{id}/movimentacoes` | comprar, vender e listar movimentos |
| carteira | `/api/carteira` | resumo, distribuição, análise e evolução |
| mercado | `/api/mercado` | buscar ativos, detalhe, histórico e cotação legada |
| assistente | `/api/assistente` | status, consentimento, insights e perguntas controladas |
| metas | `/api/metas` | criar, listar, consultar, aportar e excluir |
| perfil | `/api/perfil` | questionário e perfil de investidor |
| notificações | `/api/notificacoes` | listar, contar, marcar leitura e excluir |
| dashboard | `/api/dashboard` | visão financeira consolidada |

`POST /api/metas` e `PATCH /api/metas/{id}/valor?valor=...` agora mantêm a gravação da meta e a análise de avisos na **mesma transação do serviço**. Em H2 isolado, uma falha sintética no aviso após salvar a meta nova reverteu a criação; após atualizar uma meta de `20,00` para concluída em `100,00`, reverteu valor e conclusão. A notificação foi mockada: o ensaio não comprova entrega nem persistência de aviso real. As tentativas seguintes no teste ocorreram somente após consultar a ausência da nova meta ou o valor anterior confirmado. Metas são valores informados pelo titular, **não** lançamentos do ledger e não alteram saldo por si. O POST não implementa `Idempotency-Key`; desconexão ou `5xx` exigem conferir lista, valor e conclusão antes de considerar nova tentativa, sem repetição automática. H2 não certifica Oracle real ou falha de commit.

`valorMensalNecessario` usa o **menor valor constante em centavos**, arredondado para cima, cujo produto pelos `mesesRestantes` calculados pelo serviço cobre `valorRestante` (quando os valores informados estão em centavos). Ex.: restante `100,00` em 3 meses sugere `33,34/mês`, não `33,33`; restante `0,01` em 4 meses sugere `0,01/mês`, não zero. Divisões exatas permanecem exatas e meta concluída sugere zero. `mesesRestantes` mantém a regra anterior: diferença entre os meses da data atual e do prazo, com mínimo 1; não distribui aportes por datas específicas nem ajusta o último mês. Pode haver excedente por arredondamento ao repetir o mesmo aporte mensal; a sugestão **não** é previsão de rendimento, ordem de transferência, lançamento automático ou promessa de atingir a meta. Regressões H2 cobrem criação, atualização e leitura, sem escrita em contas ou no Oracle persistente.

O **job de metas** seleciona registros pendentes e chama a análise em uma transação **por meta**. Em H2, quando o aviso de conclusão da primeira meta falhou sinteticamente, a conclusão dela foi revertida e a segunda meta do mesmo lote foi processada; ela continuou selecionável para uma **nova execução explícita**, que então a concluiu. O cursor em memória do lote prossegue após a falha: não há retry automático imediato da mesma meta. O teste chamou o método do job manualmente e mockou o aviso; não prova disparo do cron, entrega de notificação real, persistência de aviso nem comportamento no Oracle ou sob desconexão.

`POST /api/orcamentos` e `PUT /api/orcamentos/{id}` gravam o orçamento e avaliam o alerta na mesma transação. Em H2, depois de uma despesa manual já confirmada, uma falha sintética no alerta reverteu a criação de um orçamento excedido; outra falha reverteu a redução do limite de `100,00` para `40,00`, preservando o orçamento anterior. Em ambos os casos a despesa, o consumo e o saldo da conta permaneceram intactos. Os alertas foram mockados, sem prova de entrega ou persistência de aviso real. As tentativas explícitas no teste só ocorreram após consultar a ausência do novo orçamento ou o limite anterior. Não há `Idempotency-Key` nesses pedidos: desconexão ou `5xx` não provam rollback; conferir competência, categoria, limite e lançamentos antes de decidir por nova tentativa, sem reenvio automático. H2 não certifica Oracle real, concorrência nem falha de commit.

Os níveis de orçamento usam **valores monetários exatos**: `ALERTA` somente quando `consumido × 100 >= limite × 80`, e `EXCEDIDO` quando `consumido >= limite` (inclui o limite atingido exatamente). O campo `percentualConsumido` continua arredondado a duas casas **apenas para apresentação**: um percentual exibido como `80,00%` ou `100,00%` pode coexistir com status abaixo do respectivo limiar se ainda faltam centavos. Por exemplo, para limite `1.000,01`, consumo `800,00` permanece `DENTRO_DO_LIMITE` sem aviso; `1.000,00` fica em `ALERTA`, com `0,01` disponível e **sem** aviso `RISCO`; `1.000,01` chega a `EXCEDIDO`. O aviso de proximidade identifica o percentual arredondado e inclui consumo e limite em reais. Três regressões H2 verificaram status, listagem, saldo e **avisos persistidos reais no banco de teste**; não reprocessam nem apagam avisos históricos gerados antes da correção. H2 e o teste focado Java 21 não certificam o Oracle real ou toda a suíte atual nesse runtime.

`DELETE /api/financeiro/lancamentos/{id}` cancela logicamente um lançamento do titular e preserva o histórico (`204` quando concluído). A exclusão direta exige **origem `MANUAL`, tipo `RECEITA` ou `DESPESA` e ausência de vínculos** com transferência, recorrência, pagamento de fatura ou movimentação de investimento; origem manual isolada não basta. Um lançamento gerenciado ou com origem/tipo/vínculo incompatíveis retorna o `409` existente antes de alterar status, data de exclusão ou saldo; a resposta ainda usa o título genérico legado `Operação de cartão inválida`. Para lançamentos gerenciados coerentes, use a operação de cancelamento/estorno do recurso de origem, com conferência prévia se o resultado de rede for incerto. A guarda não repara dados históricos incoerentes nem autoriza cancelá-los individualmente.

Em H2 isolado, uma falha sintética no **alerta de saldo negativo** após `POST /api/financeiro/lancamentos` para despesa manual reverteu o novo lançamento sem afetar um anterior confirmado. Outra falha sintética, após `DELETE /api/financeiro/lancamentos/{id}` para uma receita manual, reverteu status e data de exclusão, preservando o saldo. As tentativas seguintes ocorreram no teste apenas depois de consultar o estado persistido. O POST manual **não implementa `Idempotency-Key`**; nem ele nem o DELETE devem ser repetidos automaticamente diante de desconexão ou `5xx`: conferir lançamentos, status e saldo antes de decidir uma nova tentativa. Os ensaios não provam resultado de falha de rede real ou comportamento no Oracle.

`DELETE /api/recorrencias/{id}` **desativa a agenda**; não cancela os lançamentos já gerados nem altera retroativamente o saldo. Ao gerar ocorrências pendentes, o servidor evita duplicatas tanto pelo vínculo **recorrência/data** (mesmo se a origem ou a referência textual de uma linha antiga divergir) quanto pela origem/referência existente. Uma linha vinculada já cancelada também não é recriada caso o cursor de geração volte à mesma data: o cursor avança sem novo lançamento. Essa verificação não valida o conteúdo de todas as ocorrências antigas, não repara inconsistências e não certifica concorrência no Oracle real.

O **lote de geração de recorrências** grava as ocorrências e avança os cursores na mesma transação. Em H2 descartável, uma exceção sintética no alerta de saldo negativo, após duas competências da mesma recorrência estarem visíveis dentro da transação, reverteu ambas e restaurou seu cursor, sem afetar uma ocorrência anterior. Outro teste H2 falhou no **alerta da segunda recorrência do mesmo lote**, após a primeira ter sido processada: reverteu os dois lançamentos e os dois cursores, preservando os saldos das duas contas. Em ambos os ensaios, a execução explícita ocorreu somente depois de conferir o estado persistido e criou cada ocorrência uma vez. Isso não certifica o Oracle real nem significa que uma falha operacional ou de rede sempre resulte em rollback; antes de reprocessar um lote incerto, conferir os cursores, os lançamentos e os saldos.

`POST /api/transferencias` registra a transferência e **dois lançamentos efetivados**, saída da origem e entrada no destino, na mesma transação. Um teste com H2 e transações próprias confirmou que uma exceção sintética no alerta de saldo negativo **depois** da tentativa de gravar ambos reverte os dois lançamentos e a nova transferência, sem afetar uma transferência anterior. Isso não certifica falhas reais de rede ou `5xx` nem execução no Oracle. Diferentemente dos POSTs de investimento descritos adiante, transferências **não implementam `Idempotency-Key`**: não reenviar automaticamente uma transferência incerta; conferir os registros e os saldos das duas contas antes de considerar nova tentativa.

`DELETE /api/transferencias/{id}` é **estorno lógico**: cancela a transferência e seus dois lançamentos, não apaga as linhas. **Antes de alterar qualquer registro**, exige exatamente uma saída efetivada na conta de origem e uma entrada efetivada na conta de destino, ambas de origem `TRANSFERENCIA`, do mesmo titular, data e valor da transferência. Par ausente, trocado, duplicado ou divergente retorna `409 Transferência inconsistente`, sem cancelar registros; não depende de comparar texto livre ou referência externa histórica. Isso não repara dados antigos incoerentes nem os torna automaticamente estornáveis. Em H2, uma falha sintética no alerta após tentar os três cancelamentos reverte os três status e as datas de cancelamento, preservando os saldos anteriores; o estorno explícito posterior, feito somente após conferência, cancela os três registros. Esse ensaio não torna uma resposta de rede/`5xx` conclusiva nem autoriza repetir às cegas um `DELETE` incerto.

`POST /api/compras-cartao` grava compra, parcelas, faturas necessárias e avaliação do orçamento na mesma transação do serviço. Em H2 descartável, um alerta de orçamento sinteticamente falho após essas gravações reverteu a compra, suas duas parcelas e uma fatura nova, preservando outra compra e fatura já confirmadas; limite utilizado e consumo do orçamento voltaram aos valores anteriores. O teste repetiu o POST **somente após consultar** a ausência da nova compra, parcelas e fatura. Essa rota **não implementa `Idempotency-Key`**: uma desconexão ou `5xx` não prova rollback; antes de qualquer nova tentativa, conferir compras, parcelas, faturas, limite e orçamento, sem reenvio automático.

`DELETE /api/compras-cartao/{id}` cancela logicamente a compra ativa e **todas as suas parcelas**, sem apagar o histórico. Antes de alterar status, exige que as parcelas estejam todas `PENDENTE`, em quantidade e sequência completas, com `total_parcelas` coerente e soma igual a `valor_total`; cartão de cada parcela e da respectiva fatura deve corresponder ao da compra, e a fatura não pode estar `PAGA`. Parcela paga mantém o `409` já existente; ausência, cancelamento prévio ou divergência dos demais dados retorna `409 Operação de cartão inválida` com mensagem de compra inconsistente, sem cancelamento parcial. Em H2 isolado, uma compra sintética com uma parcela removida da fixture foi recusada sem cancelar a compra ou a parcela restante nem alterar o limite utilizado. A validação não repara dados antigos incoerentes, não certifica corrida com pagamento concorrente no Oracle real e não autoriza repetir um `DELETE` de resultado incerto sem conferir compra, parcelas e faturas.

Um segundo ensaio em H2 injeta falha na chamada final de gravação da compra, **depois de `saveAll` das duas parcelas**, durante o cancelamento. A transação reverte: a compra continua ativa, com data de cancelamento vazia, as duas parcelas pendentes, as duas faturas fechadas com seus valores e o limite utilizado original. Somente após consultar esses registros o teste realiza o cancelamento explícito, sem repetir automaticamente uma operação incerta. A falha foi injetada **antes da execução efetiva do `save` da compra**; o teste não certifica falhas de commit, desconexões, `5xx` nem concorrência no Oracle real. Conferir compra, parcelas, faturas e limite antes de decidir sobre um `DELETE` incerto.

`POST /api/faturas-cartao/{id}/pagamentos` registra o pagamento, o lançamento de débito e a mudança de status da fatura e das parcelas na **mesma transação**. Uma regressão em H2, sem transação externa de teste, injeta falha no alerta de saldo negativo após essas escritas: a fatura permanece aberta, as parcelas pendentes e não restam pagamento nem débito; saldo e limite utilizado permanecem como antes. A repetição no teste ocorre **só após consulta que confirmou a ausência do pagamento**. Essa rota não implementa `Idempotency-Key`, e o teste não prova rollback de qualquer `5xx` ou desconexão: antes de considerar novo pagamento incerto, conferir fatura, pagamentos e conta, sem reenvio automático.

Antes de gravar o pagamento, cada parcela ativa da fatura deve estar `PENDENTE`, ter valor positivo, pertencer à própria fatura e ao mesmo cartão tanto diretamente quanto pela **compra `ATIVA` vinculada**. Parcela sem vínculo, de compra cancelada ou de outro cartão retorna `409 Operação de cartão inválida` sem fechar a fatura nem criar pagamento ou débito. Duas fixtures H2 de histórico incoerente (compra cancelada ainda com parcela pendente; parcela apontando para cartão de outro titular) foram recusadas, preservando saldos e limites anteriores. A verificação não repara histórico incoerente, não certifica a completude de todas as parcelas da compra, nem valida concorrência no Oracle real. Um resultado de rede incerto continua exigindo conferência antes de nova tentativa.

`DELETE /api/pagamentos-fatura/{id}` é **estorno lógico**: cancela pagamento e lançamento, reabre a fatura como `FECHADA` e devolve as parcelas pagas a `PENDENTE`, na mesma transação. **Antes de alterar status**, exige que as parcelas pagas somem o valor do pagamento e que o débito vinculado esteja efetivado, seja `PAGAMENTO_FATURA` de origem `FATURA` e categoria `CARTAO`, e corresponda ao mesmo titular, conta, data e valor. Divergência retorna `409 Operação de cartão inválida`, sem estorno parcial; descrição e referência textual não são comparadas. A regra não repara registros antigos incoerentes. Em H2, uma exceção sintética no aviso após tentar essas escritas manteve pagamento e lançamento efetivados, fatura e parcelas pagas, saldo e limite inalterados; somente após essa conferência o teste repetiu o estorno. Um `DELETE` incerto por desconexão ou `5xx` exige conferência, não repetição às cegas.

O estorno também exige, **antes de cancelar o débito**, que cada parcela paga ainda pertença à própria fatura e ao mesmo cartão, tanto diretamente quanto pela compra `ATIVA` vinculada, com valor positivo. Uma compra cancelada com parcela paga, ou uma parcela paga apontando para cartão de outro titular, retorna `409 Operação de cartão inválida` sem reabrir parcelas nem alterar pagamento, fatura, lançamento, saldos ou limites. As duas situações foram construídas somente em H2 descartável; registros antigos inconsistentes requerem conferência, não reparo automático. A guarda não certifica a completude de todas as parcelas da compra, concorrência no Oracle real ou o resultado de uma operação com resposta de rede incerta.

O **relatório mensal** em `/app/relatorios` é uma página protegida do frontend, **não** um novo endpoint de backend. Para a competência escolhida, faz três GETs com Bearer: `/api/financeiro/resumo?ano=...&mes=...` para o mês selecionado, o mesmo endpoint para o mês imediatamente anterior (inclusive na virada do ano) e `/api/financeiro/gastos-categoria?ano=...&mes=...` para todas as categorias da competência escolhida. Cada resumo devolve `ano`, `mes`, `receitas`, `despesas`, `aportes`, `resgates`, `investimentoLiquido` e `saldoLivre`; os valores exibidos são os agregados do backend, não uma soma de páginas de lançamentos. Categorias são exibidas integralmente, ordenadas no navegador pelos valores já agregados, **sem limite de cinco**, contagem presumida ou cálculo de total a partir da lista parcial. As despesas do resumo e das categorias incluem parcelas de cartão no vencimento e não repetem o pagamento da fatura. **Aportes e resgates** somam os lançamentos financeiros `INVESTIMENTO` e `RESGATE` efetivados na competência, já arredondados individualmente a centavos quando registrados; não somam produtos brutos `quantidade × preço` das movimentações nem páginas visíveis. Assim, seguem os mesmos valores debitados/creditados nas contas. `saldoLivre = receitas − despesas − aportes + resgates` no backend. Cada leitura tem erro e retry independentes; respostas malformadas ou de período divergente para o resumo não são convertidas em zero. Uma lista de categorias validamente vazia é distinta de falha. Não há projeção futura, retorno de investimentos nem comparação percentual. Como são três consultas independentes, não existe snapshot atômico entre as competências e as categorias durante atualizações concorrentes.

Uma regressão de **ciclo completo de cartão** em H2 confirmou essa distinção: uma parcela ativa de `50,01` vencendo no mês e uma despesa manual de `10,00` compõem `60,01` no resumo, na categoria e no orçamento; outra compra de `25,00` cancelada antes do pagamento não entra nessas somas. Pagar a fatura muda a parcela para `PAGA`, reduz o saldo da conta e quita a dívida, mas **mantém os `60,01` de despesa reconhecida no vencimento**. Estornar o pagamento reabre a dívida e restaura o saldo, sem criar outra despesa ou remover a parcela da competência. Com conta incluída no patrimônio, o ensaio manteve `939,99` antes, durante e após o pagamento/estorno, pois a redução da conta substituiu a dívida quitada (e o estorno fez o inverso). Os números são apenas fixture descartável, não dados financeiros do produto; o ensaio não certifica Oracle real, concorrência, HTTP, falha de commit/rede ou reconciliação de pedidos incertos. Não repetir pagamento incerto automaticamente: conferir pagamento, fatura, parcela, conta e lançamentos antes de decidir nova tentativa.

O quadro **Diferença absoluta** mostra `competência selecionada − mês anterior` para receitas, despesas, investimento líquido e saldo livre **somente quando ambos os resumos foram confirmados**. Valores positivos recebem `+`, negativos recebem `−` e uma diferença realmente nula aparece como zero; o sinal não representa ganho, perda ou recomendação. O cálculo converte cada valor a centavos apenas se for exatamente representável com duas casas e inteiro seguro no JavaScript; se houver fração de centavo, magnitude fora dessa precisão ou diferença fora do intervalo seguro, o quadro indica indisponibilidade **sem zerar ou esconder os resumos originais**. Falha ou demora de um resumo também não produz diferença artificial; retry ocorre no próprio resumo. A diferença não faz requisições adicionais nem é uma comparação percentual, projeção ou extrato auditado. Consultas dos dois meses não compartilham snapshot transacional, então alterações concorrentes podem afetar a comparação.

**Baixar CSV** é uma ação explícita nessa página, **não** uma rota adicional da API. Só fica disponível após os dois resumos, as categorias e as quatro diferenças estarem confirmados e representáveis como centavos seguros; erro, resposta pendente ou precisão insuficiente bloqueia o arquivo em vez de exportar uma seção parcial. O navegador gera `investmind-relatorio-AAAA-MM.csv` (UTF-8 com BOM, delimitador `;`, decimal `,`), contendo os quatro indicadores exibidos de cada competência, as quatro diferenças e **todas** as categorias recebidas, sem soma de páginas de lançamentos. Textos são colocados entre aspas, controles substituídos por espaços e prefixos que planilhas poderiam executar (`=`, `+`, `-`, `@`) neutralizados; valores monetários vêm apenas de números validados. Não inclui token, e-mail, cadastro nem a exportação pessoal completa. O Blob e a URL temporária são locais à aba, sem novo envio ao servidor; o navegador pode gravar o arquivo no dispositivo, que deve ser guardado em local privado e descartado quando não for necessário. Não é backup restaurável, snapshot atômico, extrato certificado ou prova de que o download foi salvo pelo navegador.

`GET /api/usuarios` e `DELETE /api/usuarios/{id}` são administrativos. Um administrador não usa a rota administrativa para excluir a própria conta.

O histórico de acesso usa exclusivamente o usuário autenticado; não aceita ID de outra conta. É diferente da lista de sessões: mostra eventos de login, inclusive falhas, e não permite revogação.

### Sessões e encerramento

Todas as rotas abaixo exigem `Authorization: Bearer <token>`:

| Método | Caminho | Resposta |
| --- | --- | --- |
| `GET` | `/api/auth/sessoes?pagina=0&tamanho=20` | `200` com `{ "sessoes": [...], "pagina": 0, "temProxima": false }` |
| `POST` | `/api/auth/logout` | `204`, revoga apenas o token atual |
| `DELETE` | `/api/auth/sessoes/{id}` | `204` se a sessão ativa pertencer ao titular; `404` se não existir, for alheia, revogada ou expirada |
| `DELETE` | `/api/auth/sessoes` | `204`, encerra todas as sessões do titular, **inclusive a atual** |

`GET /api/auth/sessoes` retorna somente sessões não revogadas e não expiradas do titular, em ordem de criação decrescente; `pagina` começa em `0` e `tamanho` aceita `1` a `50`. São parâmetros obrigatoriamente limitados nessa rota, diferentemente da paginação opt-in das listagens financeiras; valores inválidos devolvem `400`. Cada item contém `id` (UUID do `jti`), `criadaEm`, `expiraEm`, `ip`, `userAgent` e `atual`. O marcador `atual` compara o item ao token Bearer da chamada; não fornece o token de outras sessões.

`DELETE /api/auth/sessoes` também incrementa a versão de credenciais: um login 2FA iniciado antes do encerramento global não deve deixar válido um JWT emitido com a versão antiga. Sem autenticação ativa, as rotas devolvem `401`. A revogação afeta novas verificações de acesso após o commit; requisições já autenticadas em execução não são interrompidas. Sessões expiradas deixam de autenticar e de aparecer na lista, mas as linhas permanecem no banco até existir uma política operacional de retenção aprovada.

IP e User-Agent são informações da requisição, podem ser ausentes ou inexatas e não identificam com certeza um dispositivo. Se o frontend perder a conexão durante o logout, remove o token local **sem afirmar que a revogação remota ocorreu**. O Bearer ainda é guardado em `sessionStorage`; uma eventual troca para cookie HttpOnly exigirá projeto conjunto de SameSite, CSRF e CORS.

### Exportação dos dados do titular

`GET /api/usuarios/me/exportacao` exige Bearer ativo e **não aceita ID ou filtros de outro usuário**. Retorna `200`, `Content-Type: application/json; charset=UTF-8`, `Content-Disposition: attachment` com nome fixo datado, `Cache-Control: no-store` e `X-Accel-Buffering: no`; sem autenticação válida, `401`. O backend gera o JSON linha a linha e não armazena uma cópia do arquivo; o header pede ao Nginx local que não crie buffer temporário em disco. Outros proxies devem ser verificados separadamente. O navegador baixa a resposta como Blob, o que pode consumir memória proporcional ao tamanho da exportação em contas volumosas. Guarde o arquivo em local privado.

O objeto contém `formato="investmind-exportacao-pessoal"`, `versao=1`, `geradoEm` (UTC) e as seções `usuario`, `contasFinanceiras`, `lancamentosFinanceiros`, `transferenciasFinanceiras`, `recorrenciasFinanceiras`, `cartoesCredito`, `faturasCartao`, `comprasCartao`, `parcelasCartao`, `pagamentosFatura`, `orcamentosMensais`, `metasFinanceiras`, `investimentos`, `movimentacoes`, `snapshotsCarteira`, `perfilInvestidor`, `respostasPerfil`, `notificacoes`, `consentimentosIa`, `historicoLogin` e `sessoesAcesso`. A **última propriedade** é `"exportacaoConcluida":true`, escrita apenas após todas as seções; clientes devem recusar um arquivo sem esse rodapé, mesmo se a resposta HTTP for `200`. A interface verifica o prefixo do formato/versão e o rodapé antes de oferecer o download; isso detecta interrupções comuns, mas **não** é checksum, autenticação do conteúdo ou validação integral de cada byte. Todas as seções são arrays, inclusive `usuario`; coleções sem registros retornam `[]`. Contém registros ativos, inativos, cancelados, revogados e expirados **ainda presentes no banco**, filtrados pelo titular ou pelo vínculo com seus recursos. Valores decimais (montantes, quantidades e percentuais) são **strings** com ponto decimal para preservar a precisão; inteiros e identificadores são números JSON. Campos de data/hora refletem timestamps locais do schema sem fuso explícito. IP e User-Agent podem ser inexatos. O histórico anônimo sem `usuario_id` não pode ser atribuído a uma conta e não é exportado.

Não inclui senha, hashes de códigos, desafios 2FA, segredo de assinatura, token Bearer ou chaves internas de idempotência. Não é backup restaurável nem extrato certificado; não calcula preços de mercado. Cada consulta lê o estado corrente do banco, sem garantia de snapshot único se houver alterações concorrentes entre seções. A exportação **não elimina** registros nem define prazo de retenção; ver [`docs/PRIVACIDADE_RETENCAO.md`](PRIVACIDADE_RETENCAO.md).

## Investimentos e idempotência

Os endpoints de escrita abaixo aceitam o header opcional `Idempotency-Key`:

| Método | Caminho | Escopo da unicidade |
| --- | --- | --- |
| `POST` | `/api/investimentos` | usuário autenticado |
| `POST` | `/api/investimentos/{investimentoId}/movimentacoes` | investimento do usuário |

A chave deve ter de 8 a 64 caracteres e corresponder a `[A-Za-z0-9._:-]`. Um UUID é adequado.

```http
Idempotency-Key: 550e8400-e29b-41d4-a716-446655440000
```

- a primeira chamada cria a operação;
- uma repetição com a mesma chave e dados compatíveis devolve o resultado já associado;
- reutilizar a chave com conteúdo incompatível devolve `409`;
- a V16 usa índices condicionais para garantir unicidade somente quando a chave opcional foi informada;
- sem o header, o contrato legado continua aceito, mas o cliente perde essa proteção contra reenvio.

Quantidade, preço unitário e data representam o registro histórico informado pelo usuário. A cotação da brapi serve para acompanhamento de mercado e não substitui esses dados nem representa execução de ordem.

Na **compra**, além de validar cada pedido (`quantidade` com até 11 dígitos inteiros e 8 decimais), o servidor valida **a soma com a posição existente** antes de alterar custo médio ou gravar movimentação/lançamento. `investimentos.quantidade` é `NUMBER(19,8)`: o maior valor permitido é `99.999.999.999,99999999`; uma soma igual a `100.000.000.000` ou maior retorna `400` (`Operação financeira inválida`, mensagem de limite da posição). O limite é da **quantidade acumulada**, não do valor monetário nem de um pedido isolado. A compra rejeitada não cria registro nem débito; uma compra cuja soma seja exatamente o máximo permitido continua válida. Repetição idempotente de uma operação já confirmada mantém o contrato de retorno da operação original. Essa validação não recalcula posições históricas nem modifica migrations.

Na criação inicial, a posição zerada e a compra/lançamento inicial participam da **mesma transação do servidor**. Uma rejeição financeira explícita antes da confirmação reverte a posição inicial e não reserva a chave idempotente; uma compra posterior rejeitada pelo limite da posição também conserva os registros e o saldo já confirmados. Esses caminhos foram ensaiados com transações próprias em H2 descartável, não no Oracle real. Isso **não** permite assumir que uma conexão interrompida ou `5xx` não gravou: nesses casos a interface mantém a operação incerta, não faz POST automático e exige conferência dos registros conforme o contrato de retry acima. Para corrigir pedido rejeitado explicitamente (`400/422`), o cliente usa uma nova chave.

Regressões em H2, também sem transação externa de teste, injetam exceção no aviso de saldo negativo **depois** da chamada de gravação do lançamento e da leitura do saldo. Na compra de posição existente, a transação reverte posição, movimento, chave e lançamento novos, preservando a compra anterior confirmada. Na venda total com saldo ainda negativo, reverte também o custo médio que seria zerado, o lucro realizado e o crédito do resgate. Na **criação inicial**, o rollback abrange inclusive a posição recém-criada e a chave da posição, além da primeira compra e do débito. Após conferir a ausência dos registros, uma repetição **explícita** do mesmo pedido/chave é aceita; repetir a venda ou o cadastro já confirmado devolve o mesmo ID, sem novo lançamento. As falhas são sintéticas e não estabelecem que toda resposta `5xx` ou desconexão signifique rollback: a orientação de conferir antes de repetir permanece.

Em **Meus ativos** (`/app/investimentos`), `GET /api/investimentos` devolve as posições ativas e seus campos `precoMedio`, `precoAtual`, `cotacaoAtualDisponivel`, `valorAtual`, `lucroPrejuizo` e `rentabilidadePercentual`. Os nomes legados `precoAtual`/`valorAtual` **não garantem preço de mercado**: `cotacaoAtualDisponivel=true` indica que a consulta da lista obteve preço B3 para `ACAO`, `FII`, `ETF` ou `BDR`; se não obteve, `precoAtual` usa o preço médio registrado. `RENDA_FIXA`, `CRIPTOMOEDA` e `OUTRO` não usam esse provedor e sempre usam o preço médio como referência contábil. `lucroPrejuizo` da posição é `quantidade × (precoAtual − precoMedio)` arredondado pelo backend, **sem lucro de vendas já realizadas**. Posições com quantidade zero podem permanecer na lista, mas não compõem o valor das posições abertas; a interface não as conta no aviso de falta de cotação. Uma cotação do explorador de mercado não muda a origem do valor devolvido para a posição por essa chamada independente.

`GET /api/investimentos/{id}` e a resposta de `PUT /api/investimentos/{id}` seguem o mesmo fallback da lista quando a brapi devolve **um objeto de cotação sem `regularMarketPrice`**: `cotacaoAtualDisponivel=false` e `precoAtual=precoMedio` registrado, com `valorAtual` calculado a partir desse preço informado, **não zero por falta de preço externo**. Uma cotação com preço continua marcando `true` e usando o preço recebido. A mudança não altera a posição, o custo, o ledger nem faz consulta adicional ao mercado. Regressões unitárias com resposta parcial sintética e repositórios mockados cobrem lista, detalhe e atualização; não comprovam a frequência dessa resposta na brapi real, persistência da atualização, Oracle ou igualdade entre leituras feitas em momentos diferentes. O fallback é referência contábil, não cotação de mercado nem execução de ordem.

`GET /api/carteira/resumo` calcula separadamente valor de referência dos investimentos, patrimônio (`saldoContas + valorAtualInvestimentos − faturasEmAberto`) e resultado **incluindo lucro realizado**. `GET /api/carteira/distribuicao` usa sua própria consulta de valores por tipo; `GET /api/carteira/evolucao` devolve snapshots contábeis armazenados, não preços históricos dos ativos. A página mostra os **18 pontos finais** da evolução carregada, acrescentando o patrimônio do resumo para a data local de hoje e substituindo eventual snapshot dessa data; nenhum ponto intermediário é interpolado. Mesmo sem snapshots anteriores, um único ponto de hoje é o resumo confirmado, não uma série histórica inventada. Cotações, preços médios, faturas e contas podem mudar entre essas leituras; **não inferir que lista, resumo, distribuição ou snapshots compartilham uma cotação ou snapshot transacional**. Em falha de uma dessas consultas, a composição inicial não converte a falha em zero. Os indicadores são informativos, não extrato certificado nem retorno de mercado verificado.

O `lucroRealizado` de cada venda usa `(precoUnitario − precoMedio) × quantidade`: é guardado com quatro casas e **exibido** com duas casas, `HALF_UP`. No resumo da carteira, o agregado por titular soma **cada lucro de venda já arredondado a centavos**, inclusive vendas de posições posteriormente desativadas; não soma uma página de histórico nem arredonda apenas o total das quatro casas. `lucroNaoRealizado` é o resultado das posições abertas agregado e arredondado a centavos; `lucroPrejuizo` soma os dois componentes exibidos. A rentabilidade ainda divide esse resultado pelo custo das **posições abertas** quando positivo; não é uma taxa de retorno comprovada para uma posição totalmente vendida. O preço médio permanece com quatro casas, e o saldo da conta usa os lançamentos de compra/venda arredondados a centavos: **lucro calculado pelo preço médio não equivale necessariamente à variação de caixa** em operações com frações de centavo. Valores da lista de posições são calculados em consulta independente e podem divergir do resumo por arredondamento/fonte de cotação.

`GET /api/carteira/resumo` e `GET /api/dashboard` acrescentam `rentabilidadeCalculavel`: **`true` apenas quando o custo bruto das posições abertas é positivo**, mesmo que o campo monetário `valorInvestido` arredonde para `0,00`; caso contrário, `false`. Para compatibilidade, `rentabilidadePercentual` continua numérico e retorna `0,00` quando não há denominador, **mas esse zero não deve ser interpretado nem exibido como retorno calculado**. `valorInvestido` é custo das posições abertas, não total histórico aportado. As telas só mostram o percentual se o sinalizador for explicitamente `true` e o número for finito; sinalizador ausente também não autoriza exibir um percentual. Posição individual zerada não mostra `0%` como retorno. Snapshots antigos continuam contendo o percentual numérico legado sem sinalizador histórico; o gráfico de patrimônio não apresenta taxa desses snapshots, e nenhum dado antigo foi recalculado. Mesmo com denominador positivo, a fórmula ainda mistura lucro realizado de vendas anteriores com custo das posições **atuais**: não é uma medida certificada de retorno ao longo de toda a vida da carteira.

Na **análise automática de risco da carteira** (`RegraCarteiraService`), uma posição individual gera aviso de concentração somente se seu valor de referência representar **mais de 50%** do total. Para perfil `CONSERVADOR`, a soma de `ACAO`, `FII`, `ETF` e `BDR` gera aviso somente se representar **mais de 30%**; para `MODERADO`, **mais de 60%**; não há esse aviso de perfil para `ARROJADO`. A igualdade com o limiar não dispara aviso. A comparação usa multiplicação dos valores decimais **antes de arredondar qualquer percentual**; a mensagem continua apresentando percentual aproximado com duas casas. Portanto, um aviso pode mostrar `50,00%`, `30,00%` ou `60,00%` embora a participação não arredondada seja ligeiramente superior ao respectivo limite. A análise considera posições abertas com quantidade positiva e os preços de referência disponíveis: para ativos B3, a cotação obtida ou, se indisponível, o preço médio informado; para os outros tipos, o preço médio. Esses avisos não são cotação certificada nem recomendação de investimento. A regressão de seis limiares usa cotações sintéticas e mock de notificação; não valida brapi real, persistência do aviso, Oracle ou execução efetiva do agendamento. Avisos já existentes não são reprocessados por esta mudança; o serviço evita repetir um aviso com o mesmo título que ainda esteja não lido.

No **detalhe de um ativo B3**, o histórico visível de compras e vendas do titular usa `GET /api/investimentos/{id}/movimentacoes?pagina=0&tamanho=8`, com navegação por páginas de oito registros, ordenados por `dataMovimentacao DESC, id DESC`. Exige Bearer, array, campos essenciais válidos e os três headers paginados coerentes; metadados/valores inválidos, falha ou página posterior vazia não são tratados como ausência de operações: há retry ou retorno à página anterior. `X-Has-Next` não é contagem total. A página não busca todas as operações apenas para mostrar a primeira página. Se o histórico de preços de mercado funcionar, o gráfico usa **somente** seus pontos. Se a consulta de mercado falhar, e houver uma posição registrada, a página solicita **separadamente** o array legado completo de operações sem `pagina`/`tamanho` para o fallback contábil; aguarda e valida esse corpo e os campos de todas as operações antes de desenhar preços informados. Uma página visível nunca alimenta o gráfico como se fosse o histórico todo. Falha ou resposta inválida do array completo deixa o gráfico indisponível e permite retry, sem transformá-la em série parcial ou zero. Se o array completo vier validamente vazio (ou não existir posição), somente uma cotação resumida efetivamente recebida pode ser mostrada como **um único ponto**, não como série histórica. Sem cotação, não se calcula valor indicativo. Esse fallback legado ainda pode transferir muitos registros em contas grandes: a paginação da lista reduz a leitura habitual, mas **não elimina** o custo da recuperação integral quando o mercado falha. Lista paginada, consulta de mercado e fallback contábil não compartilham snapshot; escritas concorrentes podem deslocar páginas de offset. Preços das operações são informados pelo usuário e não representam cotações históricas, execuções de bolsa ou máximas/mínimas de mercado.

No formulário **manual da carteira** (`/app/investimentos`), nem `precoAtual` nem `precoMedio` preenchem automaticamente o campo de compra/venda: o preço unitário deve ser informado pelo usuário, inclusive quando há cotação B3. A prévia de valor só aparece após quantidade e preço positivos gerarem um valor estimado com centavos seguros; campo ausente ou estimativa que arredondaria a zero aparece como `—`, não `R$ 0,00`. Essa prévia não é confirmação de execução nem substitui os cálculos e validações do backend. Para registrar, a interface oferece apenas **contas ativas**, desabilita venda de posição zerada e impede fechar o modal enquanto a requisição de escrita está pendente. A resposta `2xx` da movimentação é conferida quanto a ID, tipo, quantidade, preço unitário, conta, data e total em centavos **igual ao produto arredondado** do pedido; a resposta `2xx` da posição inicial exige ID seguro, ticker e tipo correspondentes (não afirma que a resposta da posição inclui a movimentação). Somente após essa conferência o formulário fecha e a carteira é reconsultada; o formulário manual **não emite comprovante**. Resposta incompleta/incoerente, `5xx` ou falha de conexão deixam a confirmação **incerta**, reconsultam a carteira e não fazem POST automático. O formulário permanece aberto e congelado; a repetição explícita conserva **endpoint, corpo e chave `Idempotency-Key` originais**, mesmo se a leitura já mostrar a posição criada. `400/422` de validação explícita liberam edição e nova chave; se uma tentativa anterior já era incerta, o bloqueio só é removido após leitura e conferência indicada antes de usar a nova chave. Se o formulário incerto for fechado, um aviso permanece e as ações locais ficam pausadas até uma leitura bem-sucedida e conferência indicada pela pessoa; isso **não comprova** a escrita. O aviso sobrevive à navegação e recarga na mesma aba por meio do marcador mínimo descrito abaixo, mas não reconcilia transacionalmente gravação, conta e posição. Após escrita confirmada, durante a reconsulta, os valores anteriores são marcados como potencialmente desatualizados e as ações locais são pausadas; se a atualização falhar, os dados da última leitura confirmada continuam visíveis **com aviso e retry**, não como valor atualizado. O fluxo guiado do detalhe do ativo tem regras próprias abaixo; nenhuma cotação ou preço informado corresponde a uma ordem real.

No **fluxo guiado do detalhe B3** (`/app/investimentos/{ticker}`), a cotação exibida é **apenas referência**: o preço unitário começa vazio tanto com quanto sem cotação e deve ser digitado pelo usuário. Antes de quantidade e preço positivos com estimativa representável em centavos seguros, o total fica `—`, sem saldo projetado nem revisão válida; estimativas não substituem a validação e o arredondamento feitos pelo backend. A revisão distingue uma operação *a registrar* da gravação confirmada. `POST /api/investimentos/{id}/movimentacoes` confirma compras/vendas de uma posição existente e fornece dados para o comprovante `MOV-{id}`; `POST /api/investimentos` confirma a criação da primeira posição e permite o comprovante `POS-{id}` **imediatamente**, sem esperar um `GET` completo de todas as operações. Nessa segunda situação, preço, total e data do comprovante são identificados como **informados/estimados**, pois a resposta da criação não devolve a movimentação individual. Ambos os registros mantêm a chave idempotente e não enviam ordem ao mercado.

Depois de uma escrita confirmada, a consulta do detalhe/contas e o carregamento **separado** da lista paginada são independentes do comprovante: durante a reconsulta, o comprovante continua acessível e indica que a posição ainda pode estar desatualizada. Se a reconsulta falhar, o comprovante oferece retry **somente da leitura**; após seu fechamento, a página conserva aviso e retry. Compra e venda ficam pausadas até uma consulta bem-sucedida. Conclusão da consulta do detalhe não garante que a lista paginada ou o histórico de mercado já tenham carregado. Se o histórico de mercado falhar após uma nova posição, o fallback contábil completo descrito acima ainda é uma consulta separada; a criação da posição não o usa para obter o comprovante.

Uma resposta HTTP `2xx` de **movimentação** só gera `MOV-{id}` após validar ID, tipo, quantidade, preço, conta, data e total positivo representável **igual ao produto arredondado do pedido**, além da correspondência de tipo/quantidade/preço/conta com o POST enviado. Na **criação inicial**, `POS-{id}` exige ID seguro, ticker e tipo correspondentes; quantidade, preço, total e data continuam marcados como informados/estimados, não atribuídos à resposta da API. Resposta `2xx` incompleta/incoerente, falha de conexão ou `5xx` **não confirma nem descarta** a escrita: não apresenta comprovante, não reenvia POST automaticamente, reconsulta posição e lista e avisa para conferir o histórico. Se a revisão continuar aberta, o retry mantém **a mesma chave, corpo e endpoint do primeiro envio**, mesmo se a nova consulta já mostrar uma posição criada. A edição fica travada após envio incerto; falha explícita de validação `400/422` libera correção e troca a chave antes de um novo envio, mas, se houve uma tentativa anterior incerta, exige indicação de conferência após a reconsulta antes de usar a nova chave. Ao fechar a revisão incerta, a página conserva aviso e bloqueia novas operações até a leitura terminar e a pessoa indicar que conferiu o histórico. Essa indicação não certifica que uma escrita ocorreu: não existe reconciliação transacional entre POST, detalhe e lista. O aviso permanece ao sair da página e voltar na mesma aba, conforme o marcador descrito abaixo.

Ambas as telas marcam uma tentativa como **pendente antes do POST** e a mantêm como **incerta** se a resposta não confirmar o registro. O marcador de `sessionStorage` contém apenas `pending` ou `uncertain`, em chave separada pelo ID do titular autenticado; **não** guarda token, preço, quantidade, corpo, chave idempotente ou comprovante. Ele mantém o aviso e o bloqueio entre carteira, detalhe e recargas **na mesma aba**, mesmo se a navegação ocorreu durante uma requisição pendente. Uma resposta validada limpa o marcador; `400/422` limpa apenas a pendência inicial, nunca apaga incerteza de tentativa anterior. Depois de sair do formulário/revisão, **não há retry retomável com a chave antiga**, pois os dados do POST não são persistidos: confira conta/posição/histórico antes de iniciar um novo registro. A conferência indicada habilita novas ações após uma leitura bem-sucedida, mas não prova que o POST ocorreu. Outras abas, dispositivos, fechamento da sessão da aba ou indisponibilidade de `sessionStorage` podem não conservar o aviso; isso não é trilha auditável nem substitui a idempotência e o histórico do servidor.

As prévias dos formulários **manual e guiado** calculam o produto de quantidade e preço a partir dos decimais digitados, com as escalas máximas aceitas pelo DTO (8 e 4 casas, respectivamente) e arredondamento positivo `HALF_UP` para centavos, como o backend. O navegador envia números JSON: se a conversão para `Number` alterar o decimal digitado, se for usada notação científica no campo, se o total arredondar a zero ou exceder centavos inteiros seguros, **não há prévia válida nem envio pelo formulário**. Total e saldo projetado são formatados a partir de centavos inteiros; quando o saldo da conta recebido não é representável nessa precisão, o saldo projetado fica `—`, sem bloquear um total válido. Na revisão e no comprovante, o preço **unitário** conserva até quatro casas, distinguindo-o do total arredondado a duas. A prévia não é resposta do POST, execução de bolsa ou confirmação da regra completa do backend; valores que já chegaram à API como JSON `number` podem ter perdido precisão antes do navegador e não são restaurados pelo cálculo local.

## Mercado

O backend mantém a credencial e a comunicação com a brapi; o navegador não acessa o provedor diretamente.

| Método | Caminho | Parâmetros | Resultado |
| --- | --- | --- | --- |
| `GET` | `/api/mercado/ativos` | `busca`, `tipo`, `limite` | busca por nome/ticker |
| `GET` | `/api/mercado/ativos/{ticker}` | — | detalhe e posição do usuário |
| `GET` | `/api/mercado/ativos/{ticker}/historico` | `periodo` | série diária |
| `GET` | `/api/mercado/{ticker}` | — | contrato legado de cotação |

### Busca

- `busca`: texto opcional;
- `tipo`: `ACAO`, `FII`, `ETF` ou `BDR`;
- `limite`: de `1` a `20`, padrão `8`.

Exemplo: `GET /api/mercado/ativos?busca=PETR&tipo=ACAO&limite=8`.

A resposta contém `resultados` e `atualizadoEm`. Cada resultado pode trazer ticker, nome, tipo, preço, variação percentual, moeda, setor e volume, conforme a disponibilidade do provedor.

### Detalhe

`GET /api/mercado/ativos/{ticker}` normaliza o ticker, consulta a cotação e acrescenta `investimentoId` e `quantidadeCarteira` somente a partir da posição pertencente ao usuário autenticado. Não existe leitura cruzada de carteira.

Quando o endpoint detalhado da brapi recusa ou não conclui a consulta, mas a busca encontrou o ticker, a API devolve os dados resumidos já recebidos com `cotacaoDetalhadaDisponivel=false`. Preço resumido, variação percentual e volume continuam sendo dados da fonte; indicadores ausentes permanecem `null`. A interface mantém compra e venda manuais disponíveis e não inventa os campos faltantes.

### Histórico

`periodo` aceita `1M`, `3M`, `6M` ou `1A`; o padrão da API é `3M`. A interface atual oferece `1M` e `3M`. O intervalo solicitado ao provedor é diário.

O backend devolve apenas pontos recebidos e válidos. Ticker ausente, resposta incompleta, timeout ou autorização recusada pelo provedor geram erros controlados; nenhum preço é sintetizado.

## InvestMind AI

Todos os endpoints exigem JWT e operam exclusivamente no contexto do usuário autenticado.

| Método | Caminho | Finalidade |
| --- | --- | --- |
| `GET` | `/api/assistente/status` | consultar consentimento, modo e limites |
| `PUT` | `/api/assistente/consentimento` | aceitar a versão atual dos termos |
| `DELETE` | `/api/assistente/consentimento` | revogar o consentimento |
| `GET` | `/api/assistente/insights` | gerar indicadores e insights locais |
| `POST` | `/api/assistente/perguntas` | responder localmente ou usar provider opcional |

### Status e consentimento

O status informa:

- se o consentimento está ativo ou precisa ser renovado;
- versão atual dos termos e datas de aceite/revogação;
- modo `LOCAL` ou `GENERATIVO`;
- disponibilidade separada de perguntas locais e respostas generativas, além do nome do provider;
- limite e janela de perguntas;
- confirmação de que conversas não são persistidas;
- categorias agregadas de dados analisados.

Para aceitar:

```http
PUT /api/assistente/consentimento
Authorization: Bearer <token>
Content-Type: application/json

{
  "aceito": true,
  "versaoTermos": "1.0"
}
```

A versão enviada deve ser exatamente a retornada por `/status`. Alterar `AI_TERMS_VERSION` exige novo aceite. O `DELETE` devolve o status já revogado e impede novas análises.

### Insights locais

`GET /api/assistente/insights` exige consentimento ativo e monta somente contexto agregado:

- competência, receitas, despesas, aportes, resgates e saldo livre;
- patrimônio, saldo de contas, investimentos e faturas;
- quantidade de posições, metas e orçamentos;
- perfil de investidor, quando preenchido.

A resposta contém `geradoEm`, `indicadores`, `insights` e `aviso`. Os insights são regras determinísticas executadas em Java; não chamam modelo externo. E-mail, nomes, descrições, IDs, tokens e credenciais não fazem parte desse contexto.

Na variação das despesas, `indicadores.variacaoDespesasPercentual` é **apresentado** com duas casas e fica `null` se não houve despesas no mês anterior (sem base percentual). O insight `VARIACAO_DESPESAS` classifica aumento de pelo menos 5% como atenção e queda de pelo menos 5% como positiva, comparando **a diferença monetária não arredondada** com 5% do mês anterior. Assim, `4,998…%` pode ser exibido como `5,00%` e ainda ter classificação estável; a igualdade real com 5% mantém o alerta. Nas respostas **locais** a perguntas sobre gastos, apenas totais exatamente iguais são descritos como “sem variação”. Quando existe diferença mas o percentual exibido arredonda a `0,00%`, a resposta descreve uma alta ou queda **inferior a 0,01%**, sem afirmar igualdade. São diagnósticos dos valores agregados registrados, não previsão, recomendação nem validação de lançamentos no Oracle real. Regressões unitárias usam contexto sintético; não comprovam a coleta dos dados, execução remota ou tratamento de atualizações concorrentes entre competências.

Sem consentimento válido, o endpoint devolve `403`.

### Perguntas locais e provider opcional

```http
POST /api/assistente/perguntas
Authorization: Bearer <token>
Content-Type: application/json

{
  "mensagem": "Como está meu fluxo mensal?"
}
```

- limite da mensagem: 500 caracteres;
- padrões de prompt injection e solicitação de segredo são recusados com `400`;
- o rate limiting é individual por usuário;
- a resposta é limitada e marcada como não persistida;
- no modo local, a intenção é classificada por regras Java e a resposta usa somente o contexto agregado;
- se futuramente houver provider generativo aprovado, ele receberá instruções fixas, pergunta normalizada e contexto minimizado, nunca acesso ao Oracle.

Nesta entrega, o único provider configurável é `disabled`. Nesse modo, o endpoint responde `200` com `provedor="LOCAL"` para perguntas sobre receitas, despesas, saldo livre, patrimônio, carteira, faturas, metas, orçamentos e perfil. Perguntas fora desse conjunto recebem orientação sobre os temas disponíveis; pedidos de recomendação de compra ou venda são recusados de forma educativa. Não há integração generativa externa implícita.

## Erros

Erros seguem a mesma estrutura:

```json
{
  "timestamp": "<data-hora-ISO-8601>",
  "status": 400,
  "erro": "<categoria-segura>",
  "mensagem": "<descrição-segura>"
}
```

| Status | Situação típica |
| --- | --- |
| `400` | validação, parâmetro, chave de idempotência ou pergunta inválida |
| `401` | JWT ausente ou inválido |
| `403` | autorização insuficiente ou consentimento da IA ausente |
| `404` | recurso inexistente no contexto do usuário |
| `409` | conflito financeiro ou repetição idempotente incompatível |
| `429` | limite de requisições excedido |
| `502` | autorização recusada pelo serviço de mercado |
| `503` | mercado temporariamente indisponível ou falha de um provider generativo configurado |
| `500` | erro inesperado sanitizado |

Respostas inesperadas não incluem stack trace. Use `X-Request-ID` para localizar a ocorrência nos logs.

## Observabilidade

| Endpoint | Acesso | Uso |
| --- | --- | --- |
| `/actuator/health` | público | estado geral |
| `/actuator/health/liveness` | público | liveness probe |
| `/actuator/health/readiness` | público | readiness probe |
| `/actuator/info` | público | identificação da build |
| `/actuator/metrics` | `ADMIN` | métricas Micrometer |
| `/actuator/prometheus` | `ADMIN` | scrape Prometheus |
| `/actuator/flyway` | `ADMIN` | migrations aplicadas |
| `/actuator/scheduledtasks` | `ADMIN` | tarefas agendadas |

Em produção, health/readiness devem ser consumidos pela rede do orquestrador; endpoints administrativos, backend e banco não devem ficar expostos diretamente à internet.
