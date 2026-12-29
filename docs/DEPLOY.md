# Deploy seguro do InvestMind

**Última revisão:** 15 de dezembro de 2026
**Estado:** runbook atualizado; publicação bloqueada, sem ambiente público provisionado ou validado.

Este documento descreve os requisitos mínimos para publicar o InvestMind. O `compose.yaml` da raiz é um ambiente local e **não deve ser exposto diretamente à internet**.

## Arquitetura mínima de produção

```mermaid
flowchart LR
    I[Internet] -->|HTTPS 443| P[Proxy / plataforma TLS]
    P --> F[Nginx + React]
    F -->|rede privada /api| B[Spring Boot]
    B -->|rede privada| O[(Oracle persistente)]
    B --> S[SMTP transacional]
    B --> R[brapi]
```

Somente o ponto de entrada HTTPS pode ser público. Backend, Oracle, métricas administrativas e serviços de e-mail ficam em rede privada. Mailpit não faz parte da produção.

## Pré-condições obrigatórias

- autorização explícita para provisionar e publicar;
- domínio ou URL da plataforma com TLS válido e renovação automática;
- imagem imutável ou commit revisado; a árvore local atual ainda não é uma release;
- Oracle com armazenamento persistente e política de custo confirmada;
- backup válido e ensaio de restauração antes de aplicar migrations no ambiente de destino;
- SMTP de produção com remetente autorizado e, quando aplicável, SPF, DKIM e DMARC;
- cofre de segredos da plataforma, sem `.env` enviado ao repositório ou à imagem;
- monitoramento de disponibilidade, erros e espaço em disco;
- política de retenção de logs sem códigos, tokens ou dados financeiros sensíveis.

> Custo recorrente zero não é presumido. Limites, disponibilidade e elegibilidade de qualquer oferta gratuita — especialmente Oracle — precisam ser confirmados na conta e região escolhidas.

## Configuração de produção

### Banco

| Variável | Requisito |
| --- | --- |
| `DB_URL` | endpoint Oracle privado com serviço correto |
| `DB_USERNAME` | schema exclusivo da aplicação |
| `DB_PASSWORD` | segredo gerado e armazenado pela plataforma |
| `JPA_DDL_AUTO` | `validate` |

O Flyway deve encontrar **V1–V17**, sem alteração dos checksums já aplicados; V17 adiciona `sessoes_acesso` para validar e revogar JWTs por `jti`. A próxima migration, se necessária, deve ser **V18**. Em uma migração de instalação anterior, os JWTs emitidos antes da V17 exigem novo login; não trate essa exigência como perda de dados financeiros. Confirme backup/restauração antes de migrar o ambiente de destino. Nunca use `flyway clean`, `ddl-auto=create` ou `ddl-auto=update` em produção.

### Identidade e rede

| Variável | Requisito |
| --- | --- |
| `JWT_SECRET` | aleatório, exclusivo e com pelo menos 32 bytes |
| `JWT_ISSUER` / `JWT_AUDIENCE` | valores exclusivos do ambiente |
| `JWT_EXPIRATION_MS` | entre 5 minutos e 24 horas |
| `CORS_ALLOWED_ORIGINS` | somente a origem HTTPS pública exata |
| `FORWARD_HEADERS_STRATEGY` | habilitado apenas atrás do proxy confiável |
| `OPENAPI_ENABLED` | `false` |

O proxy deve sobrescrever `X-Forwarded-For` e `X-Forwarded-Proto`; o backend não pode aceitar tráfego direto da internet. Como o rate limiting atual é local por processo, use uma única instância ou adicione proteção compartilhada no gateway antes de escalar horizontalmente.

### E-mail e integrações

- configure `SMTP_HOST`, `SMTP_PORT`, `SMTP_USERNAME`, `SMTP_PASSWORD`, TLS e `SMTP_FROM` conforme o provedor;
- configure timeouts curtos e alertas para falha de envio;
- mantenha `BRAPI_TOKEN` somente no backend;
- ajuste `BRAPI_CACHE_MAXIMUM_SIZE` e `BRAPI_CACHE_TTL` ao plano contratado;
- use `AI_PROVIDER=disabled`: esta entrega não inclui provider generativo externo, mas mantém perguntas locais ativas;
- preserve `AI_TERMS_VERSION` durante uma release; alterá-la exige novo consentimento de todos os usuários.

## Imagens e serviços

1. Construa as imagens a partir de uma revisão imutável.
2. Execute testes e scanners antes de publicar no registry, usando **Node >=24.15.0** para o frontend; não confunda falha de `npm run check` no Node 20 do host com resultado dos testes da aplicação.
3. Fixe tags ou, preferencialmente, digests no ambiente.
4. Execute os containers como usuários não privilegiados.
5. Não publique portas de Oracle, backend, Mailpit, Actuator administrativo ou Swagger.
6. Defina limites e reservas de CPU/memória e espaço para logs.

Imagens locais validadas em 10 de novembro de 2026:

- `investmind-backend:local`: 337 pacotes, `0C/0H/0M/0L` no Docker Scout;
- `investmind-frontend:local`: 39 pacotes, `0C/0H/0M/0L` no Docker Scout.

Esses resultados pertencem aos digests locais auditados. Reconstruir ou trocar a base exige novo scan.

## Backup e restauração

### Antes de publicar

1. Gere um backup consistente do schema e registre data, versão do Oracle e checksum do artefato.
2. Armazene-o fora do host da aplicação, criptografado e com retenção definida.
3. Restaure-o em um ambiente isolado.
4. Confirme tabelas críticas, contagens, constraints e histórico do Flyway.
5. Documente RPO e RTO reais; não estime números sem ensaio.

Use a ferramenta suportada pelo serviço Oracle escolhido, como Data Pump ou o mecanismo gerenciado da plataforma. Credenciais nunca devem aparecer na linha de comando registrada pela CI.

### Rotina

- backup automático e monitorado;
- teste periódico de restauração;
- alerta para falha, crescimento anormal e pouco espaço;
- retenção compatível com privacidade e obrigações aplicáveis;
- cópia anterior a cada migration.

## Sequência de release

1. Revisar `git status`, diff e migrations; não lançar arquivos locais ou ignorados.
2. Executar:

   ```bash
   cd backend && ./mvnw verify
   cd ../frontend && npm ci && npm run check  # Node >=24.15.0
   docker compose config --quiet
   ```

3. Executar Gitleaks, auditoria de dependências e Docker Scout nos artefatos finais.
4. Criar e validar o backup.
5. Publicar imagens imutáveis no registry autorizado.
6. Aplicar variáveis pelo cofre da plataforma.
7. Subir primeiro Oracle/rede privada e depois o backend; aguardar readiness.
8. Confirmar Flyway até **V17**, tabela/índice de sessões e Hibernate `validate` nos logs; sem validar no Oracle de destino, não declarar a migration concluída.
9. Subir o frontend/proxy e validar TLS.
10. Executar os smoke tests abaixo.

## Smoke tests de produção

Defina `BASE_URL` no terminal autorizado e execute os testes públicos:

```bash
curl --fail --show-error "$BASE_URL/healthz"
curl --fail --show-error "$BASE_URL/app/assistente"
curl -i "$BASE_URL/api/dashboard"
```

Da rede privada do orquestrador, defina `BACKEND_INTERNAL_URL` e valide o backend sem publicar sua porta:

```bash
curl --fail --show-error "$BACKEND_INTERNAL_URL/actuator/health/readiness"
curl -i "$BACKEND_INTERNAL_URL/swagger-ui.html"
curl -i "$BACKEND_INTERNAL_URL/v3/api-docs"
```

Resultados esperados:

- HTTPS válido e sem redirecionamento para HTTP;
- SPA e health do Nginx em `200`;
- readiness do backend em `200` somente pela rede interna do orquestrador;
- rota protegida sem JWT em `401`;
- Swagger/OpenAPI desabilitados no backend interno, sem contrato ou interface retornados;
- headers CSP, `nosniff`, bloqueio de frame, referência e permissões presentes;
- nenhum detalhe de banco, stack trace ou segredo nas respostas.

Depois, com uma conta de teste autorizada, valide cadastro, e-mail, login, 2FA, uma operação financeira reversível, mercado, consentimento/insights/revogação e isolamento entre usuários. Remova todos os dados sintéticos ao terminar.

## Observabilidade e incidente

- monitore readiness, latência, respostas 5xx/429, falha SMTP, indisponibilidade da brapi e espaço do Oracle;
- restrinja `/actuator/metrics`, `/actuator/prometheus`, `/actuator/flyway` e tarefas agendadas a uma rede administrativa;
- correlacione incidentes por `X-Request-ID`;
- rotacione imediatamente segredos suspeitos e invalide sessões alterando credenciais quando necessário;
- preserve logs e evidências sem copiar dados financeiros para tickets públicos.

## Rollback

- mantenha a imagem anterior disponível por digest;
- não edite nem reverta migrations já aplicadas;
- V16 troca constraints de unicidade opcional por índices condicionais; qualquer rollback deve ser ensaiado contra uma cópia restaurada;
- V17 introduz sessões persistidas; planeje a compatibilidade de autenticação com a imagem anterior e exija novo login quando necessário, sem apagar a tabela de sessões;
- em falha de migration, interrompa a publicação, preserve logs e restaure o backup conforme o runbook do Oracle;
- após rollback, repita health, autenticação e smoke tests.

## Bloqueios atuais

Não há URL pública, infraestrutura, domínio, cofre de segredos ou política de backup fornecidos nesta sessão. Por isso, o deploy não foi executado nem declarado concluído. Commit, push e publicação também dependem de autorização explícita.
