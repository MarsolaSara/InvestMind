# InvestMind Frontend

Aplicação web do InvestMind construída com React, TypeScript e Vite. O marco atual conecta o fluxo público de identidade ao backend V1 congelado, desde o cadastro até a sessão protegida por 2FA.

## Requisitos

- Node.js 24 LTS;
- npm 11 ou superior;
- backend disponível em `http://localhost:8080` para validar a integração.

Com `nvm`:

```bash
nvm use
```

## Execução local

```bash
cp .env.example .env.local
npm ci
npm run dev
```

No Windows PowerShell:

```powershell
Copy-Item .env.example .env.local
npm ci
npm run dev
```

A aplicação fica disponível em <http://localhost:5173>.

## Configuração

| Variável | Padrão | Finalidade |
| --- | --- | --- |
| `VITE_API_URL` | `http://localhost:8080` | URL pública do backend |

Somente variáveis destinadas ao navegador podem usar o prefixo `VITE_`. Nunca armazene segredos no frontend.

## Scripts

| Comando | Finalidade |
| --- | --- |
| `npm run dev` | servidor local com hot reload |
| `npm run lint` | análise estática |
| `npm run test` | testes de componentes e integração em jsdom |
| `npm run build` | type-check e build de produção |
| `npm run preview` | visualização local do build |
| `npm run check` | lint, testes e build usados pela CI |

## Estado deste marco

- roteamento público e rota `/app` protegida por sessão;
- cadastro e confirmação de e-mail com reenvio de código;
- login em duas etapas, reenvio do 2FA e encerramento da sessão;
- solicitação e redefinição de senha;
- cliente HTTP tipado com `X-Request-ID`, `ErroResponse` e Bearer JWT;
- JWT mantido em `sessionStorage` até logout, fechamento da aba ou expiração;
- layout responsivo e acessível, incluindo a readiness probe do backend;
- testes dos fluxos com Vitest e Testing Library;
- dependências fixadas e lockfile versionado;
- CI dedicada com Node 24.

Em desenvolvimento local, os códigos de e-mail ficam disponíveis no Mailpit em <http://localhost:8025>. A assinatura e a versão do JWT são sempre validadas pelo backend; a leitura local das claims serve apenas para controlar a experiência da interface.

Os módulos financeiros serão implementados nos próximos marcos do frontend.
