# Sistema de Estoque e Pedidos

API REST para controle de estoque, pedidos e emissão de notas fiscais, desenvolvida com **Java** e **Spring Boot**.

Este é um projeto de estudo: começou simples, funcionando em memória, e evoluiu em fases até uma aplicação com PostgreSQL, migrations, autenticação JWT com perfis de acesso, testes automatizados e deploy com Docker.

## Sumário

- [Tecnologias](#tecnologias)
- [Entidades](#entidades)
- [Regras de negócio](#regras-de-negócio)
- [Segurança](#segurança)
- [API](#api)
- [Arquitetura](#arquitetura)
- [Como executar](#como-executar)
- [Configuração](#configuração)
- [Testes](#testes)
- [Deploy](#deploy)
- [Roadmap](#roadmap)
- [Fluxo de contribuição](#fluxo-de-contribuição)

## Tecnologias

| Tecnologia | Uso |
|---|---|
| Java | Linguagem principal (versão definida no `pom.xml`) |
| Spring Boot 4 | Framework da API |
| Spring Data JPA / Hibernate | Persistência |
| PostgreSQL 17 | Banco de dados |
| Flyway | Versionamento do schema (migrations) |
| Spring Security + OAuth2 Resource Server | Validação do JWT (HS256) e autorização por perfil |
| BCrypt | Hash das senhas |
| springdoc-openapi | Documentação OpenAPI e Swagger UI |
| JUnit 5 e Mockito | Testes unitários |
| Testcontainers | Testes de integração com PostgreSQL real |
| Maven (wrapper) | Build |
| Docker e Docker Compose | Banco local e empacotamento |
| Render | Hospedagem |

## Entidades

### Produto

| Campo | Descrição |
|---|---|
| `id` | Identificador |
| `codigoProduto` | Código do produto (único) |
| `nome` | Nome do produto (único) |
| `preco` | Preço |
| `estoque` | Saldo em estoque |

### Pedido

| Campo | Descrição |
|---|---|
| `id` | Identificador |
| `itens` | Itens do pedido (lista de `ItemNota`) |
| `valor` | Valor total (soma de preço × quantidade dos itens) |

### ItemNota

| Campo | Descrição |
|---|---|
| `id` | Identificador |
| `produto` | Produto vendido |
| `quantidade` | Quantidade vendida |
| `precoUnitario` | Preço unitário no momento da venda |

### NotaFiscal

| Campo | Descrição |
|---|---|
| `id` | Identificador |
| `pedido` | Pedido que originou a nota (um pedido tem no máximo uma nota) |
| `valor` | Valor total da nota |

### User

| Campo | Descrição |
|---|---|
| `id` | Identificador |
| `email` | E-mail de acesso (único) |
| `usuario` | Nome de usuário (único) |
| `password` | Hash BCrypt da senha (nunca devolvido pela API) |
| `roles` | Perfis de acesso, guardados na tabela `user_roles` |

### Role

| Valor | Quem é |
|---|---|
| `USER` | Acesso básico: consulta produtos e pedidos, cria pedidos e gerencia a própria conta |
| `FUNC` | Funcionário: gerencia produtos, exclui pedidos e emite notas fiscais |
| `ADMIN` | Dono: acesso total, inclusive consultar outros usuários |

### Diagrama

```mermaid
classDiagram
    class Produto {
        Long id
        String codigoProduto
        String nome
        BigDecimal preco
        int estoque
    }
    class Pedido {
        Long id
        BigDecimal valor
    }
    class ItemNota {
        Long id
        int quantidade
        BigDecimal precoUnitario
    }
    class NotaFiscal {
        Long id
        BigDecimal valor
    }
    class User {
        Long id
        String email
        String usuario
        String password
    }
    class Role {
        <<enumeration>>
        USER
        FUNC
        ADMIN
    }
    Pedido "1" --> "*" ItemNota : itens
    ItemNota "*" --> "1" Produto : produto
    NotaFiscal "1" --> "1" Pedido : pedido
    User "1" --> "*" Role : roles
```

## Regras de negócio

**Implementadas**

1. Um pedido só é criado se todos os produtos existem e há estoque suficiente para cada item. Criar o pedido **não** baixa o estoque.
2. O valor do pedido é a soma de preço × quantidade dos itens, e o preço unitário fica gravado no item no momento do pedido.
3. Toda emissão de nota gera baixa no estoque. O saldo é conferido de novo na emissão, porque outra nota pode ter consumido o estoque nesse meio tempo. Tudo acontece em uma transação: se algo falhar, nada é alterado.
4. Cada pedido tem no máximo uma nota fiscal.
5. Produto tem código e nome únicos. O saldo nunca fica negativo, porque a baixa só acontece depois da validação.
6. Usuário tem e-mail e nome de usuário únicos. Todo cadastro nasce com o perfil `USER`. Trocar a senha e excluir a conta valem para a conta do token e exigem a senha atual.
7. O que cada perfil pode fazer está na [tabela de permissões](#permissões).
8. O login é limitado: 5 falhas seguidas no mesmo e-mail e IP, ou 20 falhas de um mesmo IP, bloqueiam novas tentativas por 15 minutos.

**Previstas, ainda não implementadas**

- Cancelamento de nota com estorno do saldo dos itens.
- Status do pedido (ex.: `ABERTO`), com emissão de nota apenas para pedidos abertos.
- Cliente no pedido e número sequencial da nota.

## Segurança

- **Autenticação:** `POST /auth/login` confere a senha (BCrypt) e devolve um JWT assinado com HS256. O token vale 60 minutos e leva o e-mail no `sub`.
- **Autorização:** o token só diz **quem** é o usuário. Os perfis são lidos do banco a cada requisição, então rebaixar ou apagar um usuário vale na hora, mesmo que o token ainda não tenha expirado.
- **Conta própria:** `PUT` e `DELETE /api/users` usam o e-mail do token, nunca um e-mail enviado no corpo. Ninguém altera a conta de outra pessoa.
- **Limite de tentativas de login:** em memória, por IP e por e-mail + IP. Responde `429` com o header `Retry-After`.
- **Erros padronizados** em JSON: `{ "status": 404, "mensagem": "..." }`.
- **Sem sessão e sem CSRF:** a API é stateless e o token vai no header `Authorization: Bearer <token>`.
- **Documentação** (Swagger) fica ligada só em desenvolvimento.

```mermaid
sequenceDiagram
    participant C as Cliente
    participant A as API
    participant D as PostgreSQL
    C->>A: POST /auth/login (email, senha)
    A->>D: busca o usuário
    A-->>C: JWT (ou 401 / 429)
    C->>A: GET /api/produtos (Authorization: Bearer JWT)
    A->>A: valida assinatura, expiração e emissor
    A->>D: carrega o usuário e os perfis
    A-->>C: 200, 401 ou 403
```

### Permissões

| Ação | USER | FUNC | ADMIN |
|---|:---:|:---:|:---:|
| Cadastrar-se e fazer login | público | público | público |
| Consultar produtos e pedidos | ✓ | ✓ | ✓ |
| Criar pedido | ✓ | ✓ | ✓ |
| Trocar a própria senha e excluir a própria conta | ✓ | ✓ | ✓ |
| Criar e excluir produto | – | ✓ | ✓ |
| Excluir pedido | – | ✓ | ✓ |
| Consultar e emitir notas fiscais | – | ✓ | ✓ |
| Consultar outro usuário (`GET /api/users/{id}`) | – | – | ✓ |

Sem token a resposta é `401`. Com token mas sem permissão, `403`.

## API

Todas as listagens são paginadas (`page` começa em 0, `size` padrão 10) e respondem no formato:

```json
{
  "content": [ ],
  "page": { "size": 10, "number": 0, "totalElements": 0, "totalPages": 0 }
}
```

| Método | Rota | Acesso |
|---|---|---|
| `POST` | `/auth/login` | público |
| `POST` | `/api/users` | público (cadastro) |
| `GET` | `/api/users/{id}` | ADMIN |
| `PUT` | `/api/users` | autenticado (troca a senha da própria conta) |
| `DELETE` | `/api/users` | autenticado (exclui a própria conta) |
| `GET` | `/api/produtos` | autenticado (filtros: `nome`, `precoMin`, `precoMax`, `emEstoque`) |
| `GET` | `/api/produtos/{id}` | autenticado |
| `POST` | `/api/produtos` | FUNC, ADMIN |
| `DELETE` | `/api/produtos/{id}` | FUNC, ADMIN |
| `GET` | `/api/pedidos` | autenticado |
| `GET` | `/api/pedidos/{id}` | autenticado |
| `POST` | `/api/pedidos` | autenticado |
| `DELETE` | `/api/pedidos/{id}` | FUNC, ADMIN |
| `GET` | `/api/notas_fiscais` | FUNC, ADMIN |
| `GET` | `/api/notas_fiscais/{id}` | FUNC, ADMIN |
| `POST` | `/api/notas_fiscais/{pedidoId}` | FUNC, ADMIN (emite a nota do pedido) |

**Códigos de erro**

| Código | Quando |
|---|---|
| `400` | Estoque insuficiente, JSON inválido ou parâmetro com tipo errado |
| `401` | Sem token, token inválido ou expirado, e-mail ou senha incorretos no login |
| `403` | O perfil do usuário não tem permissão |
| `404` | Registro não encontrado |
| `409` | E-mail, nome de usuário ou outro campo único já cadastrado |
| `429` | Muitas tentativas de login (veja o header `Retry-After`) |

### Documentação interativa

Com a aplicação rodando em desenvolvimento:

- Swagger UI: http://localhost:8080/swagger-ui/index.html
- Especificação em JSON: http://localhost:8080/v3/api-docs
- Especificação em YAML: http://localhost:8080/v3/api-docs.yaml

Para testar as rotas protegidas na interface: faça login em `POST /auth/login`, copie o `accessToken`, clique em **Authorize** e cole só o token, sem a palavra `Bearer`.

Para salvar a especificação em um arquivo (por exemplo `docs/openapi.yaml`), com a aplicação rodando:

```bash
curl -o docs/openapi.yaml http://localhost:8080/v3/api-docs.yaml
```

## Arquitetura

```
src/main/java/leg/estoque
├── config        # SecurityConfig, JwtConfig, OpenApiConfig, RateLimitConfig, PasswordConfig
├── controller    # endpoints REST
├── service       # regras de negócio (inclui AuthService e TokenService)
├── repository    # Spring Data JPA
├── model         # entidades e o enum Role
├── dto           # objetos de entrada e saída da API
├── exception     # exceções de negócio e tratamento global de erros
└── security      # conversor do JWT para usuário e limitador de tentativas

src/main/resources
├── db/migration  # migrations do Flyway (V1, V2, ...)
└── application*.yml   # configuração comum, dev e prod
```

O fluxo de uma requisição é `controller → service → repository → PostgreSQL`. Os erros de negócio viram respostas JSON em um único lugar, o `GlobalException`.

## Como executar

**Pré-requisitos:** JDK (a versão está no `pom.xml`) e Docker com Docker Compose. O Maven não precisa estar instalado: o projeto usa o Maven Wrapper (`./mvnw`, ou `.\mvnw` no PowerShell).

```bash
git clone https://github.com/gustavoVitor504/Sistema-de-estoque.git
cd Sistema-de-estoque

# 1. sobe o PostgreSQL (porta 5434 no seu computador)
docker compose up -d

# 2. sobe a aplicação (perfil dev por padrão); o Flyway aplica as migrations sozinho
./mvnw spring-boot:run
```

A API fica em http://localhost:8080.

**Primeiro uso**

```bash
# cadastra um usuário (nasce com o perfil USER)
curl -X POST http://localhost:8080/api/users \
  -H "Content-Type: application/json" \
  -d '{"email":"dono@loja.com","usuario":"dono","password":"senha123"}'

# promove o usuário a ADMIN (o primeiro admin nunca é criado pela API)
docker compose exec postgres psql -U estoque -d estoque \
  -c "INSERT INTO user_roles (user_id, role) SELECT id, 'ADMIN' FROM users WHERE email = 'dono@loja.com';"

# faz login e recebe o token
curl -X POST http://localhost:8080/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"dono@loja.com","password":"senha123"}'

# usa o token
curl http://localhost:8080/api/produtos -H "Authorization: Bearer <accessToken>"
```

Para zerar o banco local: `docker compose down -v` e depois `docker compose up -d` de novo (isso apaga os dados).

## Configuração

A aplicação usa perfis do Spring: `dev` (padrão) e `prod`.

| Variável | Perfil | Descrição |
|---|---|---|
| `DB_URL`, `DB_USER`, `DB_PASSWORD` | dev | Conexão com o banco. O padrão aponta para o PostgreSQL do `docker-compose` |
| `JWT_SECRET` | dev (tem padrão) e prod (obrigatória) | Chave de assinatura do JWT, com no mínimo 32 caracteres |
| `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD` | prod | Conexão com o banco, em partes; a URL JDBC é montada pela aplicação |
| `SPRING_PROFILES_ACTIVE` | prod | `prod` |
| `PORT` | prod | Porta HTTP (a Render define; o padrão local é 8080) |

Outras propriedades, no `application.yml`:

| Propriedade | Padrão | Descrição |
|---|---|---|
| `jwt.issuer` | `estoque-api` | Emissor (`iss`) dos tokens |
| `jwt.ttl-minutes` | `60` | Validade do token |
| `login.janela-minutos` | `15` | Duração do bloqueio por excesso de tentativas |
| `login.max-tentativas-conta` | `5` | Falhas por e-mail e IP até bloquear |
| `login.max-tentativas-ip` | `20` | Falhas por IP até bloquear |

> Os valores padrão de desenvolvimento servem só para uso local. Em produção, as senhas e o `JWT_SECRET` ficam em variáveis de ambiente e nunca vão para o repositório. O arquivo `.env` está no `.gitignore`.

## Testes

| Tipo | O que cobre | Ferramentas |
|---|---|---|
| Unitários | Services, `AuthService`, limitador de tentativas | JUnit 5, Mockito |
| Controllers (`@WebMvcTest`) | Rotas, JSON, status HTTP e permissões por perfil, com o service simulado | MockMvc, spring-security-test |
| Integração (`*IT`) | Aplicação completa contra um PostgreSQL real, migrations, login e JWT, limite de tentativas, matriz de permissões por perfil, filtros e paginação, documentação OpenAPI | Testcontainers |

```bash
./mvnw test      # unitários e de controllers
./mvnw verify    # inclui os testes de integração (*IT)
```

Os testes de integração precisam do **Docker em execução**: o Testcontainers sobe um PostgreSQL descartável a cada execução.

## Deploy

A aplicação é empacotada com um `Dockerfile` de duas etapas (compila o jar e roda só com o JRE, como usuário comum) e publicada na [Render](https://render.com).

```bash
# conferir a imagem localmente, usando o PostgreSQL do docker-compose
docker build -t estoque-api .
docker run --rm -p 10000:10000 \
  -e PORT=10000 -e SPRING_PROFILES_ACTIVE=prod \
  -e JWT_SECRET=troque-por-uma-chave-com-mais-de-32-caracteres \
  -e DB_HOST=host.docker.internal -e DB_PORT=5434 -e DB_NAME=estoque \
  -e DB_USER=estoque -e DB_PASSWORD=estoque123 \
  estoque-api
```

Na Render, o arquivo `render.yaml` (Blueprint) cria o banco e o serviço web, gera o `JWT_SECRET` e liga as variáveis de conexão ao banco. O health check é o `/actuator/health/liveness`. Em **New > Blueprint**, aponte para o repositório.

> O plano gratuito é só para testes: o PostgreSQL gratuito expira em 30 dias, o serviço dorme após cerca de 15 minutos sem uso e o limite de tentativas de login (em memória) reinicia junto com a aplicação.

## Roadmap

O desenvolvimento é dividido em fases, cada uma acompanhada por um milestone no GitHub e encerrada com uma tag de versão.

- [x] **Fase 1: MVP em memória.** Sistema funcional com as entidades e regras de negócio, usando banco em memória (H2), sem banco definitivo.
- [x] **Fase 2: PostgreSQL.** Migração para um banco PostgreSQL, com migrations do Flyway e testes de integração com Testcontainers.
- [x] **Fase 3: Segurança.** Autenticação e autorização com Spring Security e JWT, com os perfis `USER`, `FUNC` e `ADMIN` e limite de tentativas de login.
- [x] **Fase 4: Deploy.** Empacotamento com Docker e publicação da aplicação na Render. *(em andamento)*

**Próximos passos**

- Cancelamento de nota com estorno de estoque, status do pedido e cliente no pedido (regras previstas acima).
- Endpoint para o `ADMIN` gerenciar os perfis dos usuários.
- Controle de concorrência na baixa de estoque.
- DTOs de entrada e saída para produto (hoje a entidade é usada direto na API).
- Respostas de erro em JSON também para `401` e `403`.
- Pipeline de integração contínua (GitHub Actions) rodando os testes.

## Fluxo de contribuição

**Branches**

- `main`: versão estável.
- `develop`: integração do que está em desenvolvimento.
- Uma branch por issue, criada a partir de `develop`, no formato `tipo/N-descricao`. Exemplo: `feature/12-cadastro-produto`.

**Commits** seguem o padrão [Conventional Commits](https://www.conventionalcommits.org/pt-br/):

```
feat: adiciona cadastro de produto
fix: impede saldo negativo na baixa de estoque
docs: atualiza README
```

**Pull requests**

- Abertos da branch da issue para `develop`.
- A descrição inclui `Closes #N` para fechar a issue automaticamente.

**Versões**

- Ao concluir um milestone, `develop` é integrada em `main` e uma tag de versão é criada (ex.: `v0.1.0` ao fim do MVP).
