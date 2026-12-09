# Ordem de manutenção · reserva de peças com saga

Microsserviços em Spring Boot que tratam um caso comum na manutenção industrial: o técnico abre uma ordem de manutenção para um equipamento, o sistema confere se as peças existem no catálogo técnico e reserva tudo no estoque. Se uma peça faltar, o sistema procura uma **peça equivalente** antes de desistir da ordem.

Cada serviço tem o próprio banco, então não existe uma transação única que cubra os três. A consistência vem de uma **saga coreografada** sobre Kafka, com **transactional outbox**, **consumo idempotente** e **compensação**.

<p>
  <img src="https://img.shields.io/badge/Java-25-ED8B00?logo=openjdk&logoColor=white" alt="Java 25">
  <img src="https://img.shields.io/badge/Spring%20Boot-4.2-6DB33F?logo=springboot&logoColor=white" alt="Spring Boot 4.2">
  <img src="https://img.shields.io/badge/GraphQL-Spring%20for%20GraphQL-E10098?logo=graphql&logoColor=white" alt="GraphQL">
  <img src="https://img.shields.io/badge/Apache%20Kafka-4.3-231F20?logo=apachekafka&logoColor=white" alt="Apache Kafka">
  <img src="https://img.shields.io/badge/Neo4j-grafo-4581C3?logo=neo4j&logoColor=white" alt="Neo4j">
  <img src="https://img.shields.io/badge/PostgreSQL-4169E1?logo=postgresql&logoColor=white" alt="PostgreSQL">
  <img src="https://img.shields.io/badge/MySQL-8.4-4479A1?logo=mysql&logoColor=white" alt="MySQL 8.4">
  <img src="https://img.shields.io/badge/Flyway-CC0200?logo=flyway&logoColor=white" alt="Flyway">
  <img src="https://img.shields.io/badge/Testcontainers-291A3F?logo=testcontainers&logoColor=white" alt="Testcontainers">
  <img src="https://img.shields.io/badge/Docker-2496ED?logo=docker&logoColor=white" alt="Docker">
</p>

---

## Sumário

- [Arquitetura](#arquitetura)
- [Fluxo da saga](#fluxo-da-saga)
- [Serviços](#serviços)
- [Eventos](#eventos)
- [Decisões técnicas](#decisões-técnicas)
- [Como rodar](#como-rodar)
- [Testando o fluxo](#testando-o-fluxo)
- [Testes automatizados](#testes-automatizados)
- [Estrutura do repositório](#estrutura-do-repositório)

---

## Arquitetura

![Arquitetura](./assets/arquitetura.png)

## Fluxo da saga

**Caminho feliz**

```mermaid
sequenceDiagram
    autonumber
    actor T as Técnico
    participant O as order
    participant C as catálogo
    participant K as Kafka
    participant E as estoque

    T->>O: POST /orders
    O->>C: query pecas(codigos)
    C-->>O: peças existem
    O->>O: grava ordem PENDING + outbox (mesma transação)
    O-->>T: 201 · ordem PENDING
    O->>K: relay publica reserva-solicitada
    K->>E: consome
    E->>E: abate saldo + reserva + outbox (mesma transação)
    E->>K: relay publica pecas-reservadas
    K->>O: consome
    O->>O: ordem APPROVED
```

**Compensação**

| Situação | O que acontece |
|---|---|
| Sem saldo | O estoque publica `reserva-recusada` com o motivo. O order consulta o catálogo atrás de uma equivalente e, se achar, pede a reserva de novo com a peça trocada (uma tentativa por peça). Se não achar, a ordem vira `REJECTED`. |
| Timeout | Ordem em `PENDING` há mais de X minutos vira `REJECTED` e publica `reserva-cancelada`. |
| Cancelada depois de reservada | O order publica `reserva-cancelada` e o estoque devolve o saldo. O tratamento é idempotente. |
| Mensagem com erro | Depois das tentativas, ela vai para `<tópico>.DLT` em vez de se perder. |

Estados da ordem: `PENDING → APPROVED | REJECTED`.

## Serviços

| Serviço | Porta | Banco | Responsabilidade |
|---|---|---|---|
| **order** | 8080 | PostgreSQL | Recebe a ordem, valida as peças no catálogo, conduz a saga do lado da ordem |
| **catálogo** | 8081 | Neo4j | API GraphQL de peças e equivalências |
| **estoque** | — | MySQL | Consome os pedidos de reserva, controla o saldo e responde reservada ou recusada |

Infraestrutura local:

| Componente | Porta |
|---|---|
| Kafka | 9092 |
| PostgreSQL | 5433 |
| MySQL | 3307 |
| Neo4j | 7474 (browser) · 7687 (bolt) |

## Eventos

| Tópico | Produtor | Consumidor (group) | Payload |
|---|---|---|---|
| `reserva-solicitada` | order | estoque (`estoque-group`) | `eventoId`, `ordemId`, `itens[]` |
| `pecas-reservadas` | estoque | order (`order-group`) | `ordemId`, `reservaId`, `itens[]` |
| `reserva-recusada` | estoque | order (`order-group`) | `ordemId`, `reservaId`, `itens[]`, `motivo` |
| `reserva-cancelada` | order | estoque (`estoque-group`) | `ordemId` |

A chave das mensagens é o `ordemId`. Com isso, todos os eventos de uma mesma ordem caem na mesma partição e chegam em ordem.

## Decisões técnicas

**GraphQL + Neo4j no catálogo.** Peças formam um grafo: equipamento → componentes → peças → equivalentes. No Neo4j, a equivalência é uma aresta, então consultar "equivalentes da equivalente" é uma travessia, sem cadeia de JOINs. Com GraphQL, quem consulta escolhe a profundidade numa chamada só.

**Saga coreografada, não orquestrada.** São dois participantes e poucos passos. Cada serviço reage a eventos e ninguém precisa de um coordenador central. Se a saga crescer, vale migrar para orquestração.

**Transactional outbox.** O evento é gravado numa tabela `outbox` na mesma transação da mudança de negócio, e um relay agendado publica no Kafka. Isso evita o caso em que o serviço grava no banco e cai antes de publicar o evento, travando a saga.

**Consumo idempotente.** O Kafka entrega pelo menos uma vez. O estoque grava o `eventoId` em `evento_processado` na mesma transação da reserva, e um evento repetido é ignorado.

**Optimistic locking no saldo.** `saldo.versao` com `@Version`: duas reservas simultâneas da mesma peça não sobrescrevem uma à outra.

**Um consumer group por serviço.** Cada serviço lê os tópicos que lhe interessam no seu próprio group. Instâncias do mesmo serviço dividem as partições, e serviços diferentes recebem cada um sua cópia.

## Como rodar

**Pré-requisitos:** JDK 25 e Docker.

1. Suba a infraestrutura:

   ```bash
   docker compose -f app/order/compose.yaml up -d      # PostgreSQL + Kafka
   docker compose -f app/estoque/compose.yaml up -d    # MySQL
   docker compose -f app/catalogo/compose.yaml up -d   # Neo4j
   ```

2. Suba os serviços, cada um num terminal. O Flyway cria as tabelas na subida.

   ```bash
   cd app/catalogo && ./mvnw spring-boot:run -Dspring-boot.run.arguments=--spring.docker.compose.enabled=false
   cd app/estoque  && ./mvnw spring-boot:run -Dspring-boot.run.arguments=--spring.docker.compose.enabled=false
   cd app/order    && ./mvnw spring-boot:run -Dspring-boot.run.arguments=--spring.docker.compose.enabled=false
   ```

3. Coloque saldo no estoque:

   ```bash
   docker compose -f app/estoque/compose.yaml exec mysql \
     mysql -uroot -proot estoque \
     -e "INSERT INTO saldo (codigo_peca, quantidade) VALUES ('P-001', 10), ('P-002', 5);"
   ```

## Testando o fluxo

Cadastre as peças e a equivalência no catálogo. Também dá para usar o GraphiQL em `http://localhost:8081/graphiql`.

```bash
curl -s localhost:8081/graphql -H 'Content-Type: application/json' -d '{"query":"mutation { cadastrarPeca(input:{codigo:\"P-001\", nome:\"Rolamento 6205\", fabricante:\"SKF\"}) { codigo } }"}'
curl -s localhost:8081/graphql -H 'Content-Type: application/json' -d '{"query":"mutation { cadastrarPeca(input:{codigo:\"P-002\", nome:\"Rolamento 6205-2RS\", fabricante:\"NSK\"}) { codigo } }"}'
curl -s localhost:8081/graphql -H 'Content-Type: application/json' -d '{"query":"mutation { adicionarEquivalencia(codigo:\"P-001\", equivalente:\"P-002\") { codigo equivalentes { codigo } } }"}'
```

Crie uma ordem:

```bash
curl -s localhost:8080/orders -H 'Content-Type: application/json' -d '{
  "equipamentoTag": "BOMBA-01",
  "itens": [
    { "codigoPeca": "P-001", "quantidade": 2 },
    { "codigoPeca": "P-002", "quantidade": 1 }
  ]
}'
```

Acompanhe a ordem com `GET localhost:8080/orders/{id}`. Uma peça que não existe no catálogo devolve `422`.

Para ver a resposta do estoque direto no Kafka:

```bash
docker compose -f app/order/compose.yaml exec kafka \
  /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server localhost:9092 \
  --topic pecas-reservadas --from-beginning
```

## Testes automatizados

```bash
cd app/<serviço> && ./mvnw test
```

Os testes de integração usam **Testcontainers**: sobem PostgreSQL, MySQL, Neo4j e Kafka de verdade em containers. O Docker precisa estar rodando.

## Estrutura do repositório

```
app/
├── order/      # ordem de manutenção · REST · PostgreSQL · produtor/consumidor Kafka
├── catalogo/   # catálogo técnico · GraphQL · Neo4j
└── estoque/    # reserva de peças · MySQL · produtor/consumidor Kafka
```

Os três serviços seguem a mesma divisão de pacotes: `domain`, `repository`, `service`, `kafka`, `dtos`.

---

Feito por [Marcelo Pinotti](https://github.com/marcelopinotti).
