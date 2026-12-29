# InvestMind

[![Backend CI](https://github.com/MarsolaSara/InvestMind/actions/workflows/backend-ci.yml/badge.svg)](https://github.com/MarsolaSara/InvestMind/actions/workflows/backend-ci.yml) [![Frontend CI](https://github.com/MarsolaSara/InvestMind/actions/workflows/frontend-ci.yml/badge.svg)](https://github.com/MarsolaSara/InvestMind/actions/workflows/frontend-ci.yml)

**Finanças pessoais e investimentos em uma aplicação web completa.** O InvestMind reúne contas, lançamentos, cartões, metas, carteira e relatórios em uma interface responsiva. A API Java 21 persiste dados no Oracle, com migrations Flyway; o frontend React/TypeScript roda atrás de Nginx no Docker Compose.

> **Gestão, não corretagem.** Compras e vendas de investimentos são registros informados pelo usuário; nenhuma ordem é enviada à bolsa. Cotações e séries vêm da brapi quando disponíveis. Sem série confirmada, a interface distingue cotação pontual e preços das operações, sem fabricar histórico.

## Veja a aplicação

Capturas da aplicação **real** em ambiente Docker isolado, com conta e movimentações sintéticas, em 28–29/12/2026. O gráfico PETR4 foi renderizado somente após a API entregar uma série válida de 59 pontos; disponibilidade e preços da fonte externa variam.

| Dashboard · 1366 px | Carteira · 1366 px | Ação · 390 px |
| :---: | :---: | :---: |
| <img src="docs/images/investmind-dashboard-desktop.png" alt="Dashboard real com contas, fluxo e movimentações sintéticas" width="340"> | <img src="docs/images/investmind-carteira-desktop.png" alt="Carteira real com posição PETR4 da conta sintética" width="340"> | <img src="docs/images/investmind-acao-mobile.png" alt="Detalhe móvel da ação PETR4 com histórico de mercado confirmado" width="180"> |

[Dashboard móvel](docs/images/investmind-dashboard-mobile.png) · [Carteira móvel](docs/images/investmind-carteira-mobile.png) · [Ação desktop](docs/images/investmind-acao-desktop.png). As telas foram conferidas em **390 px e 1366 px**, sem rolagem horizontal nos três percursos.

▶ [Demonstração em vídeo (MP4, ~2 min)](docs/videos/investmind-demo.mp4) — versão sem áudio, com dados de acesso ocultos.

## O que foi construído

- **Identidade e segurança:** cadastro com confirmação por e-mail, login com 2FA, JWT vinculado a sessão revogável, recuperação de senha, limites por IP, histórico de login e exportação pessoal. Falha de entrega de código retorna `503` e desfaz o cadastro; a interface só avança após `201` com JSON e usuário correspondente.
- **Finanças:** contas e saldos derivados das operações; receitas, despesas, transferências, recorrências, cartões, faturas, orçamentos, metas, notificações, dashboard e relatórios mensais/CSV. Listas grandes usam paginação sem inventar totais.
- **Investimentos:** registros manuais de posição e operações com chave de idempotência; saldos de contas atualizados atomicamente; carteira, rentabilidade, distribuição e detalhe do ativo. O gráfico valida ticker, período e preços e apresenta fallback contábil com rótulo próprio quando a série externa falha.
- **InvestMind AI:** insights e perguntas **determinísticos locais** com consentimento revogável. O modo generativo externo está desabilitado por padrão e marcado como trabalho em andamento para produção; não há aconselhamento financeiro individual.

```mermaid
flowchart LR
    Browser[React + TypeScript] --> Nginx[Nginx: SPA e proxy /api]
    Nginx --> API[Spring Boot · Java 21]
    API --> DB[(Oracle · Flyway V1–V17)]
    API --> SMTP[Mailpit local ou SMTP configurado]
    API --> BRAPI[brapi: cotações e histórico]
```

**Stack:** Spring Boot 4, Spring Security, JPA/Hibernate, Oracle Free 23, Flyway, React 19, Vite 8, TypeScript, Nginx, Mailpit, Docker Compose, JUnit/Mockito/H2, Vitest e Testing Library.

## Rodar localmente

Pré-requisitos: Docker Desktop com Compose e portas `5173`, `8080`, `1522` e `8025` livres. Por padrão, os serviços publicados ficam vinculados a `127.0.0.1`.

```bash
cp .env.example .env
# Windows PowerShell: Copy-Item .env.example .env
```

No `.env` **local e ignorado pelo Git**, substitua `ORACLE_PASSWORD`, `DB_PASSWORD` e `JWT_SECRET` (segredo aleatório com pelo menos 32 bytes). Sem `SMTP_*` externos, o backend Docker usa Mailpit. Em seguida:

```bash
docker compose up --build -d
docker compose ps
```

| Serviço | Endereço local |
| --- | --- |
| Interface | <http://localhost:5173> |
| API e health | <http://localhost:8080/actuator/health> |
| Mailpit (códigos de teste) | <http://localhost:8025> |
| Swagger local, se habilitado | <http://localhost:8080/swagger-ui.html> |

O Oracle pode demorar na primeira inicialização. O Nginx serve a SPA e encaminha `/api` ao backend no mesmo domínio. **Não use `docker compose down -v` em uma instalação com dados que deseja preservar.**

### Percurso de demonstração

1. Abra a interface, crie uma conta **sintética** e confirme o código recebido no Mailpit. O código expira; use **Reenviar código** se necessário.
2. Entre com senha, consulte o novo código 2FA no Mailpit e conclua o login. Registre duas contas, uma receita, uma despesa e uma transferência; confira os saldos e o dashboard.
3. Registre um investimento com preço informado, confira a carteira e abra o detalhe. O histórico de ação requer resposta válida da brapi; sem ela, o app mostra indisponibilidade ou fallback identificado, não uma curva inventada.
4. Encerre a sessão pelo perfil. A exportação de dados e os controles de sessões também ficam no perfil.

Para desenvolver fora do Docker: Java 21 para `cd backend && ./mvnw spring-boot:run` (no Windows, `mvnw.cmd`); Node.js **24.15.0+** para `cd frontend && npm ci && npm run dev`. O Spring não lê `.env` automaticamente nesse modo: exporte as variáveis antes de iniciar. Veja [frontend/README.md](frontend/README.md) e [docs/DEPLOY.md](docs/DEPLOY.md).

## Validação desta revisão

| Verificação | Resultado no ambiente local isolado |
| --- | --- |
| `cd backend && ./mvnw verify` em Java 21, testes Oracle opt-in desligados | **299 testes, 0 falhas/erros; 7 ignorados** (incluindo opt-in) |
| `cd frontend && npm run check` em Node 24.15.0, imagem limpa | **250 testes em 21 arquivos**, lint e build aprovados |
| `npm audit` / `npm audit --omit=dev` | **0 vulnerabilidades** em ambas após atualização compatível |
| Docker Compose principal | Backend e frontend reconstruídos e saudáveis; Flyway validou **V1–V17** sem alterar as migrations |
| Ensaio de identidade | SMTP indisponível: `503` e rollback; nova tentativa com Mailpit: `201`; confirmação, 2FA e acesso no navegador |
| Ensaio financeiro | Receita, despesa, transferência, compra e venda; operações idempotentes não duplicaram registros; outro usuário recebeu `404` ao acessar dados alheios |
| Gráfico e responsividade | PETR4: série válida de 59 pontos no ensaio; dashboard, carteira e ação conferidos em 390/1366 px |

Os testes Oracle opt-in exigem **schema descartável separado**; nunca execute essas suítes no schema com dados. Com `BRAPI_TOKEN` vazio, a brapi pode restringir ativos, séries e quantidade de consultas. O SMTP externo **não** foi ensaiado: só Mailpit e falha controlada foram exercitados. Os serviços principais não foram usados para enviar e-mail ou criar dados de demonstração.

## Limites e documentação

Open Finance, movimentação bancária real e execução de ordens estão fora do escopo. O modo de IA generativa não está ativo por padrão.

[API](docs/API.md) · [Arquitetura](docs/ARQUITETURA_BACKEND.md) · [Escopo](docs/ESCOPO_V1.md) · [Deploy e cuidados operacionais](docs/DEPLOY.md) · [Privacidade e retenção](docs/PRIVACIDADE_RETENCAO.md)

Desenvolvido por **Sara Marsola**, com apoio de IA na revisão do projeto e da documentação: **OpenCode** via API, provedor **OpenAI**, modelo **GPT-6 Sol Fast** (`gpt-6-sol-fast`).
