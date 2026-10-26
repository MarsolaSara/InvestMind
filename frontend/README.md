# InvestMind Frontend

Base web do InvestMind construída com React, TypeScript e Vite. Este primeiro marco estabelece o ambiente, a identidade visual inicial e a integração de saúde com o backend V1 congelado.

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
| `npm run build` | type-check e build de produção |
| `npm run preview` | visualização local do build |
| `npm run check` | lint e build usados pela CI |

## Estado deste marco

- scaffold React/TypeScript sem conteúdo demonstrativo do Vite;
- layout responsivo e acessível da identidade inicial;
- verificação manual da readiness probe do backend;
- dependências fixadas e lockfile versionado;
- CI dedicada com Node 24.

Autenticação, roteamento e módulos financeiros serão implementados nos próximos marcos do frontend.
