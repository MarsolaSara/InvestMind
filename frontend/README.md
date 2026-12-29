# InvestMind Frontend

SPA responsiva do InvestMind, construída com React 19, TypeScript e Vite. A interface cobre os fluxos públicos de identidade e os módulos financeiros da API `1.1.0`.

## Recursos implementados

- landing page pública;
- cadastro, confirmação de e-mail, login, 2FA e recuperação de senha;
- dashboard consolidado;
- contas, lançamentos, transferências e recorrências;
- cartões, compras parceladas, faturas e pagamentos;
- orçamentos, investimentos, metas e notificações;
- perfil, troca de senha, questionário de investidor e exclusão de conta;
- layout responsivo com sidebar móvel, modais e estados de loading, erro e vazio;
- cliente HTTP tipado com Bearer JWT, `X-Request-ID` e erros padronizados.

## Requisitos

- Node.js 24.15 ou superior;
- npm 11 ou superior;
- backend em `http://localhost:8080` para testar a integração local.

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

A interface fica disponível em <http://localhost:5173>.

## Configuração

| Variável | Padrão local | Finalidade |
| --- | --- | --- |
| `VITE_API_URL` | vazio (mesma origem) | URL pública incorporada à SPA; deixe vazio para usar `/api` |
| `VITE_DEV_API_TARGET` | `http://localhost:8080` | destino privado do proxy do Vite no desenvolvimento |

Somente variáveis destinadas ao navegador podem usar o prefixo `VITE_`. Nunca armazene segredos no frontend.

No desenvolvimento, o navegador chama `/api` na mesma origem e o Vite encaminha a requisição ao backend. Isso funciona mesmo quando o Vite usa outra porta e evita depender de CORS. No build Docker, o Compose define `VITE_API_URL=/` e o Nginx faz o mesmo encaminhamento para o serviço `backend`.

## Scripts

| Comando | Finalidade |
| --- | --- |
| `npm run dev` | servidor de desenvolvimento com hot reload |
| `npm run lint` | análise estática |
| `npm run test` | testes com Vitest e Testing Library |
| `npm run build` | type-check e build de produção |
| `npm run preview` | visualização local do build |
| `npm run check` | lint, testes e build usados pela CI |

Validação completa:

```bash
npm run check
```

## Rotas

### Públicas

- `/` — apresentação;
- `/cadastro` e `/confirmar-email`;
- `/entrar` e `/verificar-2fa`;
- `/recuperar-senha` e `/redefinir-senha`.

### Autenticadas

- `/app` — dashboard;
- `/app/transacoes`;
- `/app/contas`;
- `/app/cartoes`;
- `/app/orcamentos`;
- `/app/investimentos`;
- `/app/metas`;
- `/app/notificacoes`;
- `/app/perfil`.

O JWT fica em `sessionStorage`, portanto é removido ao fechar a aba. Logout e expiração também encerram a sessão local; assinatura e revogação continuam sendo responsabilidade do backend.

## Docker e Nginx

Na raiz do repositório:

```bash
docker compose up --build -d
```

O frontend usa build multi-stage com Node 24 e runtime Nginx. O servidor fornece:

- fallback de SPA para URLs acessadas diretamente;
- cache de assets com hash;
- proxy de `/api` para o backend;
- compressão e headers de segurança;
- healthcheck em `/healthz`.

Validação rápida:

```bash
curl http://localhost:5173/healthz
curl -I http://localhost:5173/app/contas
curl -i http://localhost:5173/api/dashboard
```

A última chamada deve retornar `401` sem JWT, demonstrando que o proxy alcançou o backend.

Em desenvolvimento local, os códigos ficam no Mailpit em <http://localhost:8025>, exceto quando o SMTP externo está configurado no `.env` da raiz; nesse caso, são entregues pela caixa real.
