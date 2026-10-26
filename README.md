# InvestMind

[![Backend CI](https://github.com/MarsolaSara/InvestMind/actions/workflows/backend-ci.yml/badge.svg)](https://github.com/MarsolaSara/InvestMind/actions/workflows/backend-ci.yml)
[![Frontend CI](https://github.com/MarsolaSara/InvestMind/actions/workflows/frontend-ci.yml/badge.svg)](https://github.com/MarsolaSara/InvestMind/actions/workflows/frontend-ci.yml)

Plataforma de organização financeira e investimentos. O backend V1 reúne identidade segura, ledger financeiro, cartões, orçamentos, investimentos e visão consolidada de patrimônio em uma API REST.

> O backend Java V1 está congelado na tag `backend-v1.0.0`. O frontend React já possui o fluxo público de autenticação e evolui separadamente.

## Funcionalidades

- cadastro, confirmação de e-mail, login com 2FA obrigatório e JWT revogável;
- recuperação/troca de senha, bloqueio de tentativas e exclusão lógica;
- contas, receitas, despesas, transferências e recorrências;
- cartões, compras parceladas, faturas e pagamentos;
- orçamentos mensais, metas, notificações e dashboard;
- investimentos integrados ao saldo da conta e patrimônio global;
- OpenAPI/Swagger, Actuator, Prometheus e logs JSON correlacionados;
- migrations Flyway, testes H2/Oracle, Docker Compose e CI;
- frontend responsivo com cadastro, confirmação, login, 2FA e recuperação de senha.

O escopo funcional completo e os itens que não pertencem à V1 estão em [`docs/ESCOPO_V1.md`](docs/ESCOPO_V1.md).

## Stack

- Java 21, Spring Boot 4, Spring Security e Spring Data JPA;
- Oracle Free 23 e Flyway;
- JUnit, Mockito e H2 para a suíte rápida;
- Mailpit para e-mails locais;
- Docker, Docker Compose e GitHub Actions;
- React 19, TypeScript, Vite e Node.js 24 LTS no frontend.

## Início rápido com Docker

### Pré-requisitos

- Docker Desktop com Docker Compose;
- portas livres: `8080`, `1522`, `1025` e `8025`.

Crie o arquivo local de configuração:

```bash
cp .env.example .env
```

No Windows PowerShell:

```powershell
Copy-Item .env.example .env
```

Altere pelo menos `ORACLE_PASSWORD`, `DB_PASSWORD` e `JWT_SECRET`. O segredo JWT deve ter no mínimo 32 bytes. Depois inicie toda a solução:

```bash
docker compose up --build -d
docker compose ps
```

Na primeira inicialização, o Oracle pode levar alguns minutos. A aplicação só inicia depois que Oracle e Mailpit estiverem saudáveis.

| Serviço | Endereço |
| --- | --- |
| API | <http://localhost:8080> |
| Swagger UI | <http://localhost:8080/swagger-ui.html> |
| OpenAPI JSON | <http://localhost:8080/v3/api-docs> |
| Health | <http://localhost:8080/actuator/health> |
| Mailpit | <http://localhost:8025> |
| Oracle | `localhost:1522/FREEPDB1` |

Para acompanhar a aplicação:

```bash
docker compose logs -f backend
```

Para encerrar sem apagar os dados:

```bash
docker compose down
```

Use `docker compose down -v` somente quando quiser remover também os volumes locais.

## Desenvolvimento local do backend

Suba apenas a infraestrutura:

```bash
docker compose up -d oracle mailpit
```

O Spring não carrega `.env` automaticamente. Exporte as variáveis antes de executar a aplicação.

Linux/macOS:

```bash
cd backend
set -a
source ../.env
set +a
./mvnw spring-boot:run
```

Windows PowerShell:

```powershell
Set-Location backend
Get-Content ..\.env | ForEach-Object {
    if ($_ -and -not $_.StartsWith('#')) {
        $parts = $_ -split '=', 2
        if ($parts.Count -eq 2) {
            Set-Item -Path "Env:$($parts[0])" -Value $parts[1]
        }
    }
}
.\mvnw.cmd spring-boot:run
```

O schema usado é `INVESTMIND_V2`. O Flyway aplica as migrations e o Hibernate apenas valida o mapeamento (`ddl-auto=validate`).

## Desenvolvimento local do frontend

Com Node.js 24 LTS:

```bash
cd frontend
cp .env.example .env.local
npm ci
npm run dev
```

No Windows, use `Copy-Item .env.example .env.local`. A interface fica em <http://localhost:5173> e usa `VITE_API_URL` para localizar o backend. Consulte [`frontend/README.md`](frontend/README.md) para os scripts e o estado do marco atual.

## Testes

Suíte rápida, com H2 em modo de compatibilidade Oracle:

```bash
cd backend
./mvnw test
```

No Windows, use `.\mvnw.cmd test`.

Validação opcional das migrations e dos mapeamentos no Oracle real, após carregar o `.env`:

```bash
RUN_ORACLE_TESTS=true ./mvnw -Dtest=OracleMigrationApplicationTests test
```

Empacotamento reproduzível:

```bash
./mvnw clean verify
```

Validação do frontend:

```bash
cd frontend
npm run check
```

## Segurança e operação

- Todas as rotas de negócio exigem `Authorization: Bearer <token>`.
- Cadastro, autenticação, confirmação e recuperação são públicos.
- O frontend mantém o JWT somente na sessão da aba e respeita a expiração declarada; a API continua responsável por validar assinatura e revogação.
- `health` e `info` são públicos; demais endpoints Actuator exigem `ADMIN`.
- Cada resposta recebe `X-Request-ID`; um identificador válido enviado pelo cliente é preservado.
- Logs de console são JSON no formato Logstash e não devem conter credenciais.
- E-mails locais são capturados pelo Mailpit e não são entregues externamente.

Consulte o fluxo de autenticação e o catálogo de recursos em [`docs/API.md`](docs/API.md), e a arquitetura/decisões operacionais em [`docs/ARQUITETURA_BACKEND.md`](docs/ARQUITETURA_BACKEND.md).

## Estrutura

```text
InvestMind/
├── .github/workflows/     CI do backend e do frontend
├── backend/               API Spring Boot e Dockerfile
├── docs/                  escopo e documentação técnica
├── frontend/              aplicação React e TypeScript
├── compose.yaml           backend, Oracle e Mailpit
└── .env.example           contrato de configuração local
```

## Variáveis principais

| Variável | Obrigatória | Finalidade |
| --- | --- | --- |
| `ORACLE_PASSWORD` | Compose | senha administrativa do Oracle local |
| `DB_PASSWORD` | sim | senha do schema `INVESTMIND_V2` |
| `JWT_SECRET` | sim | assinatura JWT, mínimo de 32 bytes |
| `DB_URL` | execução local | conexão Oracle pela porta `1522` |
| `CORS_ALLOWED_ORIGINS` | não | origens do frontend, separadas por vírgula |
| `BRAPI_TOKEN` | não | token para cotações da brapi |
| `OPENAPI_ENABLED` | não | habilita documentação interativa |
| `LOG_FORMAT` | não | formato estruturado de console; padrão `logstash` |

Nunca versione o arquivo `.env` nem credenciais reais.
