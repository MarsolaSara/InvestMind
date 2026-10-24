# InvestMind

Plataforma web de organização financeira e investimentos, construída como uma aplicação completa de portfólio.

> Projeto em desenvolvimento. Nesta etapa, o backend Java será concluído e estabilizado antes do início do frontend React.

## Estrutura

```text
InvestMind/
├── backend/       API REST Spring Boot
├── docs/          decisões e documentação do projeto
└── frontend/      será criado após o congelamento do backend
```

## Tecnologias planejadas

- Java 21 e Spring Boot
- Spring Security, JWT e autenticação em duas etapas
- Spring Data JPA / Hibernate
- Oracle e Flyway
- brapi para cotações de ativos
- JUnit, Mockito e testes de integração
- Docker Compose e Mailpit
- OpenAPI/Swagger e Actuator
- React no frontend

## Configuração local

As credenciais não ficam no repositório. Use `.env.example` como referência e forneça os valores por variáveis de ambiente.

O roteiro e o escopo fechado da primeira versão estão em [`docs/ESCOPO_V1.md`](docs/ESCOPO_V1.md).
