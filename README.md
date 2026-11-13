# Sistema de Estoque e Pedidos

API REST para controle de estoque, pedidos e emissão de notas fiscais, desenvolvida com **Java** e **Spring Boot**.

Este é um projeto de estudo: ele começa simples, funcionando sem banco de dados definitivo, e evolui em fases até chegar a uma aplicação com PostgreSQL, autenticação JWT e deploy.

## Sumário

- [Tecnologias](#tecnologias)
- [Entidades](#entidades)
- [Regras de negócio](#regras-de-negócio)
- [Roadmap](#roadmap)
- [Como executar](#como-executar)
- [Fluxo de contribuição](#fluxo-de-contribuição)

## Tecnologias

| Tecnologia | Uso |
|---|---|
| Java | Linguagem principal |
| Spring Boot | Framework da API |
| H2 | Banco em memória na fase inicial |
| PostgreSQL | Banco definitivo |
| Spring Security + JWT | Autenticação e autorização |
| Docker | Empacotamento e deploy |

## Entidades

### Produto

| Campo | Descrição |
|---|---|
| `id` | Identificador |
| `codigoProduto` | Código do produto |
| `nome` | Nome do produto |
| `quantidade` | Saldo em estoque |
| `preco` | Preço |

### NotaFiscal

| Campo | Descrição |
|---|---|
| `id` | Identificador |
| `numeroNota` | Número da nota |
| `valor` | Valor total da nota |
| `itemNota` | Itens da nota (lista de `ItemNota`) |

### ItemNota

| Campo           | Descrição                          |
|-----------------|------------------------------------|
| `id`            | Identificador                      |
| `produto`       | Produto vendido                    |
| `quantidade`    | Quantidade vendida                 |
| `precoUnitario` | Preço unitário no momento da venda |

### Pedido

| Campo     | Descrição                          |
|-----------|------------------------------------|
| `id`      | Identificador                      |
| `cliente` | Cliente do pedido                  |
| `status`  | Situação do pedido (ex.: `ABERTO`) |
| `itens`   | Itens do pedido                    |
| `total`   | Valor total                        |

### User

| Campo | Descrição |
|---|---|
| `id` | Identificador |
| `nome` | Nome do usuário |
| `email` | E-mail de acesso |
| `senha` | Senha |
| `role` | Perfil de acesso (ex.: `OPERADOR`) |

### Diagrama

```mermaid
classDiagram
    class Produto {
        id
        codigoProduto
        nome
        quantidade
        preco
    }
    class NotaFiscal {
        id
        numeroNota
        valor
        itemNota
    }
    class ItemNota {
        produto
        quantidade
        precoUnitario
    }
    class Pedido {
        cliente
        status
        itens
        total
    }
    class User {
        id
        nome
        email
        senha
        role
    }
    NotaFiscal "1" --> "*" ItemNota : itemNota
    ItemNota "*" --> "1" Produto : produto
    Pedido "1" --> "*" ItemNota : itens
```

## Regras de negócio

1. Não é permitido vender produto com estoque zerado ou com saldo inferior à quantidade pedida.
2. Toda emissão de nota gera baixa no estoque.
3. Todo cancelamento de nota gera estorno do saldo dos itens da nota.
4. Produtos não podem ter saldo negativo.
5. Usuário com role `OPERADOR` não pode excluir nem cancelar notas.
6. Notas só podem ser emitidas se o pedido estiver com status `ABERTO`.

## Roadmap

O desenvolvimento é dividido em fases, cada uma acompanhada por um milestone no GitHub e encerrada com uma tag de versão.

- [ ] **Fase 1: MVP em memória.** Sistema funcional com as entidades e regras de negócio, usando banco em memória (H2), sem banco definitivo.
- [ ] **Fase 2: PostgreSQL.** Migração para um banco PostgreSQL.
- [ ] **Fase 3: Segurança.** Autenticação e autorização com Spring Security e JWT, aplicando as restrições por role.
- [ ] **Fase 4: Deploy.** Empacotamento com Docker e publicação da aplicação.

## Como executar

> 🚧 Em construção. As instruções serão adicionadas assim que a primeira versão do projeto estiver disponível.

```bash
git clone https://github.com/gustavoVitor504/Sistema-de-estoque.git
cd Sistema-de-estoque
# comandos de build e execução virão aqui
```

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
