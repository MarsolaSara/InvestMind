# Fase 2 — segurança e robustez da API

**Status:** concluída em 2 de novembro de 2026.

## Escopo

Esta fase revisou a fronteira HTTP, autenticação, autorização, isolamento entre usuários e exposição operacional do InvestMind. Não alterou regras financeiras nem o schema: as migrations V1–V12 permanecem intactas e qualquer mudança futura de banco deve começar em V13.

## Controles implementados

### Autenticação e JWT

- somente os sete endpoints `POST` de autenticação existentes são públicos; o curinga `/api/auth/**` foi removido;
- tokens são assinados explicitamente com HS256 e validados por assinatura, expiração, emissor, audiência, `jti` e versão de credenciais;
- a expiração configurável é limitada ao intervalo de 5 minutos a 24 horas e a tolerância de relógio a 5 minutos;
- o valor de exemplo de `JWT_SECRET` é recusado no startup e o mínimo permanece em 32 bytes;
- alteração de senha/e-mail e desativação revogam tokens emitidos anteriormente;
- o filtro extrai e valida os claims uma única vez por requisição.

### 2FA, confirmação e recuperação

- códigos continuam aleatórios, de uso único, expirados em 10 minutos, armazenados somente como BCrypt e limitados a cinco tentativas;
- solicitação de recuperação não revela se o e-mail existe;
- reenvio de confirmação responde da mesma forma para e-mail ausente, inativo, já confirmado ou em cooldown;
- confirmar novamente um e-mail já verificado não produz resposta distinta de um código inválido;
- DTOs de identidade têm limites de tamanho compatíveis com o banco e o identificador de desafio exige formato UUID.

### Rate limiting

Os limites são aplicados por endereço IP, antes da execução dos serviços, com cache local limitado:

| Política | Endpoints | Limite padrão |
| --- | --- | --- |
| login | `/api/auth/login` | 10 por 60 s |
| verificação | confirmação, 2FA e redefinição | 15 por 300 s |
| envio de e-mail | reenvios e solicitação de recuperação | 5 por 600 s |
| cadastro | `/api/usuarios` | 5 por 3600 s |

As respostas incluem `RateLimit-Limit`, `RateLimit-Remaining` e `RateLimit-Reset`. Ao exceder o limite, a API retorna HTTP 429, `Retry-After` e erro JSON padronizado. Os valores podem ser ajustados por variáveis `RATE_LIMIT_*`.

### CORS, CSRF e proxy

- CORS aceita somente origens HTTP/HTTPS explícitas, recusa `*` e não permite credenciais;
- CSRF permanece desabilitado porque a API é stateless, não autentica por cookie e exige Bearer token explícito;
- o Nginx sobrescreve `X-Forwarded-For`, impedindo que um valor fornecido pelo cliente altere o IP usado pelo backend;
- no Compose, o backend usa suporte nativo a headers encaminhados e todas as portas são vinculadas a `127.0.0.1` por padrão;
- o Nginx limita corpos HTTP a 64 KiB e normaliza os headers de segurança de `/api`, evitando valores duplicados ou conflitantes.

### Autorização e IDOR

- controllers de negócio passam a identidade autenticada aos serviços;
- consultas por ID de contas, lançamentos, transferências, recorrências, cartões, faturas, pagamentos, orçamentos, investimentos, metas e notificações incluem o usuário na própria query;
- acesso de um usuário comum ao ID de outro usuário responde 404, sem confirmar se o recurso existe;
- administradores mantêm acesso às rotas administrativas;
- a suíte cobre isolamento HTTP de recurso financeiro pertencente a outro usuário.

### Swagger, Actuator e headers

- Swagger/OpenAPI só fica disponível quando `OPENAPI_ENABLED=true`; a configuração recomendada em produção é `false`;
- `health` e `info` permanecem públicos e sem detalhes sensíveis;
- métricas, Prometheus, Flyway e tarefas agendadas permanecem restritos a `ADMIN`;
- respostas recebem `nosniff`, bloqueio de frame, política de referência, política de permissões, CSP restritiva e cache seguro do Spring Security.

### Runtime web e supply chain imediata

- o frontend exige Node.js `>=24.15.0`, requisito mínimo real do `jsdom` utilizado nos testes;
- o runtime foi migrado para `nginx:1.30.6-alpine-slim`;
- o Nginx executa como usuário não privilegiado `nginx`, na porta interna `8080`, mantendo `127.0.0.1:5173` como binding local padrão;
- o healthcheck, o fallback da SPA e o proxy `/api` permaneceram funcionais após o endurecimento.

## Dependências e versões

- Spring Boot atualizado de 4.1.1 para 4.1.2;
- JJWT atualizado de 0.12.6 para 0.12.7;
- versão funcional do InvestMind preservada em 1.1.0;
- migrations preservadas em V1–V12.

## Evidências de validação

### Testes automatizados

| Validação | Resultado |
| --- | --- |
| backend — `mvnw verify` | 90 testes, 0 falhas, 0 erros e 1 teste Oracle opt-in ignorado |
| Oracle real 23.26 | 1 teste opt-in aprovado; 12 migrations aplicadas, schema na versão 12 e Hibernate `validate` aprovado |
| frontend com Node 24.22.1 | lint e type-check aprovados; 4 arquivos e 17 testes Vitest aprovados; build de produção aprovado |
| Compose | configuração válida e os serviços frontend, backend, Oracle e Mailpit saudáveis |

O Node 20.15.1 disponível originalmente no host não atende ao contrato do projeto. A validação frontend foi repetida com Node 24.22.1, sem trocar ou reduzir dependências para contornar a incompatibilidade.

### Smoke tests HTTP e JWT

- fluxo real de cadastro, confirmação, login e 2FA concluído com SMTP temporariamente direcionado ao Mailpit;
- confirmação respondeu 204; login, 2FA e dashboard autenticado responderam 200;
- JWT com três segmentos, emissor e audiência esperados, `sub`, `jti`, expiração futura e TTL de 7200 segundos;
- após desativar a conta sintética, o mesmo token respondeu 401;
- nove logins inválidos responderam 401 e a décima tentativa respondeu 429, com limite 10, saldo 0, `RateLimit-Reset` e `Retry-After`;
- variar `X-Forwarded-For` enviado pelo cliente não contornou o limite aplicado através do Nginx;
- preflight da origem permitida respondeu 200; origem não autorizada respondeu 403;
- rota protegida, curinga inexistente sob `/api/auth/**` e Actuator restrito responderam 401;
- Swagger UI e `/v3/api-docs` responderam 200 na configuração local habilitada;
- corpo acima de 64 KiB respondeu 413;
- `nginx -t`, `/healthz`, fallback da SPA e proxy `/api` foram aprovados;
- headers de `/api` foram entregues uma única vez após a normalização no proxy.

A conta, os desafios, os códigos e as mensagens sintéticas foram removidos após o teste; as consultas residuais retornaram zero. A configuração SMTP original foi restaurada sem registrar ou expor credenciais.

### Auditoria de dependências e imagens

- `npm audit --omit=dev`: 0 vulnerabilidades nas dependências de produção;
- auditoria npm completa: 12 alertas moderados restritos às ferramentas de desenvolvimento ESLint/minimatch;
- Docker Scout no frontend final: 26 pacotes e `0C/0H/0M/0L`;
- Docker Scout no backend, dependências Maven: 147 pacotes e nenhuma vulnerabilidade detectada;
- Docker Scout no backend completo: `0C/0H`, com 2 médias e 1 baixa em `coreutils` sem versão corrigida no repositório Alpine utilizado, além de 1 achado sem severidade em `musl` cuja correção indicada ainda não está disponível nesse repositório;
- OWASP Dependency-Check 12.1.9 não concluiu: expirou após 20 minutos durante a carga da NVD, sem API key. Esse resultado não foi tratado como aprovação; a cobertura executável foi complementada pelo scan Maven do Docker Scout.

## Riscos residuais e decisões

1. O rate limiting é por processo/instância. Antes de escalar horizontalmente, deve migrar para Redis ou para um gateway/reverse proxy compartilhado.
2. O cadastro ainda retorna conflito para e-mail já utilizado, preservando o contrato de onboarding; isso permite enumeração nessa rota, mitigada pelo limite de cadastro.
3. O bloqueio temporário por senha protege contra força bruta, mas um ataque distribuído pode causar negação temporária a uma conta conhecida.
4. HTTPS, rotação operacional de segredos, WAF e regras de firewall pertencem à implantação; o Compose local não substitui TLS e controles de produção.
5. O segundo fator por e-mail depende da segurança e disponibilidade do provedor SMTP.
6. Os 12 alertas npm moderados permanecem em ferramentas de desenvolvimento; devem ser reavaliados quando houver atualização compatível sem regressão.
7. Os achados Alpine residuais do backend não possuem correção disponível no repositório atual; devem ser monitorados e a imagem deve ser reconstruída quando o patch chegar.
8. O Scout sinaliza pacotes com licenças copyleft nas imagens oficiais; a compatibilidade de licenças precisa de revisão de governança antes de distribuição comercial.
9. As imagens locais não possuem attestations próprias de SBOM/proveniência. A futura CI deve gerar SBOM, proveniência SLSA e assinatura da imagem.

## Encerramento

- nenhuma migration nova ou alteração de schema foi criada;
- nenhum segredo foi incorporado ao código, documentação ou imagens;
- nenhuma conta ou mensagem sintética permaneceu no ambiente;
- nenhuma publicação, commit, push ou deploy foi realizado;
- `docker compose config --quiet` e `git diff --check` foram aprovados, restando apenas avisos locais de conversão LF/CRLF.
