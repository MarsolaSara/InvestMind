# API do backend V1

## Convenções

- URL local: `http://localhost:8080`.
- Conteúdo: `application/json`.
- Autenticação: `Authorization: Bearer <token>`.
- Datas seguem ISO-8601.
- Valores monetários são em BRL na V1.
- Toda resposta contém o header `X-Request-ID`.
- O contrato detalhado de payloads, validações e respostas fica disponível em `/swagger-ui.html` e `/v3/api-docs`.

## Fluxo de autenticação

### 1. Cadastro

```http
POST /api/usuarios
Content-Type: application/json

{
  "nome": "Sara",
  "email": "sara@example.com",
  "senha": "SenhaSegura123"
}
```

O código de confirmação é enviado por e-mail. Em desenvolvimento, consulte-o no Mailpit em <http://localhost:8025>.

### 2. Confirmação de e-mail

```http
POST /api/auth/confirmar-email
Content-Type: application/json

{
  "email": "sara@example.com",
  "codigo": "123456"
}
```

### 3. Senha e início do 2FA

```http
POST /api/auth/login
Content-Type: application/json

{
  "email": "sara@example.com",
  "senha": "SenhaSegura123"
}
```

Resposta:

```json
{
  "twoFactorRequired": true,
  "desafioId": "identificador-do-desafio",
  "mensagem": "Código de acesso enviado"
}
```

### 4. Verificação do 2FA

```http
POST /api/auth/2fa/verificar
Content-Type: application/json

{
  "desafioId": "identificador-do-desafio",
  "codigo": "654321"
}
```

Resposta:

```json
{
  "token": "jwt"
}
```

Use o token nas rotas protegidas:

```http
Authorization: Bearer jwt
```

Troca de e-mail ou senha, recuperação de senha e desativação da conta incrementam a versão de credenciais e revogam imediatamente tokens anteriores.

## Endpoints públicos

| Método | Caminho | Finalidade |
| --- | --- | --- |
| `POST` | `/api/usuarios` | cadastrar usuário |
| `POST` | `/api/auth/confirmar-email` | confirmar e-mail |
| `POST` | `/api/auth/reenviar-codigo` | reenviar confirmação |
| `POST` | `/api/auth/login` | validar senha e iniciar 2FA |
| `POST` | `/api/auth/2fa/verificar` | validar 2FA e emitir JWT |
| `POST` | `/api/auth/2fa/reenviar` | reenviar código 2FA |
| `POST` | `/api/auth/senha/recuperacao/solicitar` | solicitar recuperação sem revelar existência do e-mail |
| `POST` | `/api/auth/senha/recuperacao/redefinir` | redefinir senha com código |

## Recursos autenticados

| Recurso | Base | Operações principais |
| --- | --- | --- |
| usuário | `/api/usuarios/{id}` | consultar e atualizar o próprio cadastro |
| credenciais | `/api/usuarios/me/senha` | trocar senha |
| conta pessoal | `/api/usuarios/me` | exclusão lógica com confirmação de senha |
| contas | `/api/contas` | criar, listar, consultar, alterar e desativar |
| lançamentos | `/api/financeiro` | receitas, despesas, resumo e gastos por categoria |
| transferências | `/api/transferencias` | criar, listar, consultar e estornar |
| recorrências | `/api/recorrencias` | criar, listar, consultar e desativar |
| cartões | `/api/cartoes` | criar, listar, consultar, alterar e desativar |
| compras | `/api/compras-cartao` | registrar, listar e cancelar |
| faturas | `/api/faturas-cartao` | listar, consultar e pagar |
| pagamentos | `/api/pagamentos-fatura` | listar, consultar e estornar |
| orçamentos | `/api/orcamentos` | CRUD mensal por categoria |
| investimentos | `/api/investimentos` | criar, listar, consultar, alterar e desativar |
| movimentações | `/api/investimentos/{id}/movimentacoes` | comprar, vender e listar movimentos |
| carteira | `/api/carteira` | resumo, distribuição, análise e evolução |
| mercado | `/api/mercado/{ticker}` | consultar cotação |
| metas | `/api/metas` | criar, listar, consultar, aportar e excluir |
| perfil | `/api/perfil` | questionário e perfil de investidor |
| notificações | `/api/notificacoes` | listar, contar, marcar leitura e excluir |
| dashboard | `/api/dashboard` | visão financeira consolidada |

`GET /api/usuarios` e `DELETE /api/usuarios/{id}` são administrativos. Um administrador não pode usar a rota administrativa para excluir a própria conta.

## Erros

Erros da API seguem uma estrutura comum:

```json
{
  "timestamp": "2026-10-26T10:00:00",
  "status": 400,
  "erro": "Operação financeira inválida",
  "mensagem": "Descrição segura do problema"
}
```

Respostas inesperadas retornam `500` sem expor stack trace ou detalhes internos. O `X-Request-ID` permite localizar a ocorrência nos logs.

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
