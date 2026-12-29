# Inventário de privacidade e decisões de retenção pendentes

**Situação em 7 de dezembro de 2026:** inventário técnico para decisão da proprietária, **não** uma política de retenção aprovada nem aviso legal pronto para publicação. Nenhum prazo de eliminação foi inventado ou automatizado.

## Registros e comportamento atual

| Categoria | Registros | Estado atual |
| --- | --- | --- |
| Identidade | `usuarios`, perfis e respostas de investidor | exclusão da conta é lógica; acesso bloqueado e versão de credenciais incrementada; registros não são apagados |
| Finanças | contas, lançamentos, transferências, recorrências, cartões, faturas, compras, parcelas, pagamentos, orçamentos, metas, investimentos, movimentações, snapshots e notificações | estados de exclusão/cancelamento são preservados para consistência histórica; não há prazo automático de descarte |
| Segurança | `historico_login`, `sessoes_acesso`, códigos de verificação e desafios 2FA | eventos e sessões expiradas permanecem armazenados; códigos/desafios não são incluídos na exportação por conterem hashes e controles internos |
| Assistente | `consentimentos_ia` | aceite e revogação são persistidos; perguntas e respostas locais não são armazenadas pelo assistente |

`GET /api/usuarios/me/exportacao` entrega ao titular os registros associados à sua conta ainda presentes no banco, sem senha, hashes, desafios, tokens ou segredos. O histórico sem `usuario_id` não pode ser vinculado a uma pessoa específica. As linhas revogadas/expiradas de sessão são exportadas como metadados, sem JWT. A API usa Bearer e `Cache-Control: no-store`, mas arquivos baixados pelo navegador **não** são apagados pelo backend.

## Decisões necessárias antes de publicar

1. Aprovar base legal e prazos por categoria, inclusive registros financeiros, eventos de segurança e backups; avaliar requisitos aplicáveis com orientação jurídica, sem presumir um prazo único.
2. Definir consequências da exclusão lógica, possibilidade de eliminação/anonymização, vínculos e integridade referencial, fluxos de solicitação e reversão, além da preservação obrigatória quando houver fundamento legal.
3. Definir rotação e guarda de backups, restauração testada e eliminação segura de cópias. Documentar quem pode acessar arquivos exportados e como atender solicitações do titular.
4. Implementar limpeza periódica **somente depois** dessas decisões, com limites, auditoria e testes em schema isolado. Não apagar registros financeiros ou históricos atuais sem autorização.

Enquanto essas decisões estiverem abertas, a Fase 2 de privacidade e a publicação externa continuam pendentes. Também é necessária a rotação das credenciais presentes no ZIP anterior, fora do repositório e sem exibir valores.
