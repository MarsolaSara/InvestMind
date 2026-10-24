# Auditoria inicial do backend InvestMind

> Documento histórico da primeira revisão estática. O escopo vigente está em `ESCOPO_V1.md` e o estado atual deve ser consultado no README principal.

Correções aplicadas nesta revisão:

- `InvestimentoService` atualizado para a nova assinatura do `BrapiClient` (`BrapiCotacaoDataDTO`).
- `InvestimentoService.listar()` passou a usar busca de cotações em lote.
- `MercadoController` atualizado para retornar `BrapiCotacaoDataDTO`.
- `BrapiClient` ajustado para não transformar ticker inválido em fallback genérico na busca em lote.
- `MetaAutomacaoService` teve bloco duplicado de conclusão removido.
- `MetaFinanceiraService` voltou a chamar a automação após criar/atualizar metas.
- `VerificacaoEmailService` agora marca códigos como `CONFIRMACAO_EMAIL` e busca pelo tipo correto.
- `UsuarioNaoEncontradoException` ganhou construtor por identificador textual.
- `CarteiraController` teve imports duplicados/sem uso limpos.

Pendências antes da versão 1.0:

1. Segurança final: autorização de endpoints de usuário, CORS, variáveis de ambiente, JWT secret externo, histórico de login/IP/User-Agent e revisão de rotas públicas.
2. Erros/validações: remover `RuntimeException` genérica, padronizar respostas de validação e criar exceções próprias.
3. Swagger/OpenAPI.
4. Testes unitários e de integração.
5. Flyway e troca de `ddl-auto=update` por `validate`.
6. Logs SLF4J e remoção de qualquer debug temporário.
7. Revisão de performance/JPA e paginação onde necessário.
8. Revisão de banco, índices e constraints.
9. Docker.
10. README técnico final.
11. Checklist/build final.

Observação: o build Maven não pôde ser executado neste ambiente porque o wrapper tentou baixar o Maven da internet e a rede do container não permitiu o download. A revisão foi feita estaticamente sobre o código-fonte.
