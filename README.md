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
  <img src="https://img.shields.io/badge/OpenTelemetry-000000?logo=opentelemetry&logoColor=white" alt="OpenTelemetry">
  <img src="https://img.shields.io/badge/Jaeger-66CFE3?logo=jaeger&logoColor=white" alt="Jaeger">
  <img src="https://img.shields.io/badge/Prometheus-E6522C?logo=prometheus&logoColor=white" alt="Prometheus">
  <img src="https://img.shields.io/badge/Grafana-F46800?logo=grafana&logoColor=white" alt="Grafana">
</p>

---

## Sumário

- [Arquitetura](#arquitetura)
- [Fluxo da saga](#fluxo-da-saga)
- [Serviços](#serviços)
- [Eventos](#eventos)
- [Decisões técnicas](#decisões-técnicas)
- [Observabilidade](#observabilidade)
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
| Timeout | Ordem em `PENDING` há mais de 5 minutos (`ordem.timeout`) vira `REJECTED` e publica `reserva-cancelada`. |
| Cancelada depois de reservada | O order publica `reserva-cancelada` e o estoque devolve o saldo. O tratamento é idempotente. Se o cancelamento chegar antes da reserva, o estoque grava um marcador `CANCELADA` e ignora o pedido atrasado. |
| Mensagem com erro | O consumidor tenta 3 vezes, com 1 s entre as tentativas. Se continuar falhando, a mensagem vai para `<tópico>-dlt` e o consumo segue. JSON inválido vai direto, sem repetir. |

Estados da ordem: `PENDING → APPROVED | REJECTED`.

## Serviços

| Serviço | Porta | Banco | Responsabilidade |
|---|---|---|---|
| **order** | 8080 | PostgreSQL | Recebe a ordem, valida as peças no catálogo, conduz a saga do lado da ordem |
| **catálogo** | 8081 | Neo4j | API GraphQL de peças e equivalências |
| **estoque** | 8082 | MySQL | Consome os pedidos de reserva, controla o saldo e responde reservada ou recusada. Expõe GETs de saldo e de reservas |

Infraestrutura local:

| Componente | Porta |
|---|---|
| Kafka | 9092 · UI em 8090 (tópicos e mensagens) |
| PostgreSQL | 5433 |
| MySQL | 3307 |
| Neo4j | 7474 (browser) · 7687 (bolt) |
| Jaeger | 16686 (UI) · 4318 (OTLP) |
| Prometheus | 9090 |
| Grafana | 3000 |

## Eventos

| Tópico | Produtor | Consumidor (group) | Payload |
|---|---|---|---|
| `reserva-solicitada` | order | estoque (`estoque-group`) | `eventoId`, `ordemId`, `itens[]` |
| `pecas-reservadas` | estoque | order (`order-group`) | `ordemId`, `reservaId`, `itens[]` |
| `reserva-recusada` | estoque | order (`order-group`) | `ordemId`, `reservaId`, `itens[]`, `motivo` |
| `reserva-cancelada` | order | estoque (`estoque-group`) | `eventoId`, `ordemId` |

A chave das mensagens é o `ordemId`. Com isso, todos os eventos de uma mesma ordem caem na mesma partição e chegam em ordem.

Cada tópico consumido tem uma DLT com o sufixo `-dlt` (por exemplo `reserva-solicitada-dlt`), criada na primeira mensagem que falha. A mensagem chega lá com os headers originais e os do erro (`kafka_dlt-exception-message` e outros).

## Decisões técnicas

**GraphQL + Neo4j no catálogo.** Peças formam um grafo: equipamento → componentes → peças → equivalentes. No Neo4j, a equivalência é uma aresta, então consultar "equivalentes da equivalente" é uma travessia, sem cadeia de JOINs. Com GraphQL, quem consulta escolhe a profundidade numa chamada só.

**Saga coreografada, não orquestrada.** São dois participantes e poucos passos. Cada serviço reage a eventos e ninguém precisa de um coordenador central. Se a saga crescer, vale migrar para orquestração.

**Transactional outbox.** O evento é gravado numa tabela `outbox` na mesma transação da mudança de negócio, e um relay agendado publica no Kafka. Isso evita o caso em que o serviço grava no banco e cai antes de publicar o evento, travando a saga.

**Consumo idempotente.** O Kafka entrega pelo menos uma vez. O estoque grava o `eventoId` em `evento_processado` na mesma transação da reserva, e um evento repetido é ignorado.

**Optimistic locking no saldo.** `saldo.versao` com `@Version`: duas reservas simultâneas da mesma peça não sobrescrevem uma à outra.

**Um consumer group por serviço.** Cada serviço lê os tópicos que lhe interessam no seu próprio group. Instâncias do mesmo serviço dividem as partições, e serviços diferentes recebem cada um sua cópia.

**DLT em vez de repetir para sempre.** Sem isso, uma mensagem que nunca vai ser processada (JSON quebrado, bug) é repetida 10 vezes seguidas e depois só aparece no log, perdida. Com a DLT, ela vai para `<tópico>-dlt`, onde dá para inspecionar e reenviar depois. A ordem afetada cai no timeout e vira `REJECTED`.

## Observabilidade

Os três serviços usam o starter de OpenTelemetry do Spring Boot e mandam traces e métricas via OTLP.

| Ferramenta | Endereço | Papel |
|---|---|---|
| Jaeger | http://localhost:16686 | Guarda os traces. Mostra o caminho de uma ordem, com o tempo de cada passo. |
| Prometheus | http://localhost:9090 | Recebe as métricas a cada 10 s (requisições HTTP, consumo do Kafka, JVM). |
| Grafana | http://localhost:3000 | Consulta os dois. Prometheus e Jaeger já vêm cadastrados como fontes de dados (use o Explore). |

O relay da outbox publica em outra thread, um segundo depois da requisição, e ali o trace se perderia. Por isso o `traceparent` é gravado numa coluna da outbox na mesma transação do evento, e o relay o envia no header da mensagem. O consumidor continua o mesmo trace, e a saga inteira (`POST /orders` → catálogo → Kafka → estoque → Kafka → order) aparece num trace só no Jaeger.

Em desenvolvimento todo trace é guardado (`management.tracing.sampling.probability: 1.0`). Em produção, baixe esse valor.

## Como rodar

**Pré-requisitos:** Docker. Para rodar os serviços fora do Docker, também JDK 25.

O `compose.yaml` da raiz faz `include` dos composes de cada microsserviço. Cada um traz o seu banco e um serviço da aplicação, buildado pelo `Dockerfile` da pasta. As aplicações ficam no profile `app`, então só sobem quando você passa `--profile app`. Rode os comandos a partir da raiz do repositório.

**Tudo no Docker** (infraestrutura e os três serviços):

```bash
docker compose --profile app up -d --build   # sobe tudo
docker compose --profile app down            # derruba tudo
docker compose --profile app down -v         # derruba e apaga os dados (volumes)
```

**Só a infraestrutura**, com os serviços rodando pela IDE ou pelo Maven:

```bash
docker compose up -d                 # PostgreSQL, MySQL, Neo4j, Kafka, Jaeger, Prometheus e Grafana
docker compose --profile app down    # sem --profile app, os containers dos serviços ficam de pé e prendem 8080/8081/8082
```

Pela IDE também funciona sem desligar o docker compose do Spring Boot: os três `compose.yaml` têm `name: graph`, o mesmo projeto da raiz, então a aplicação reaproveita os containers que já estão rodando em vez de criar outros.

Depois suba os serviços, cada um num terminal. O Flyway cria as tabelas na subida.

```bash
cd app/catalogo && ./mvnw spring-boot:run -Dspring-boot.run.arguments=--spring.docker.compose.enabled=false
cd app/estoque  && ./mvnw spring-boot:run -Dspring-boot.run.arguments=--spring.docker.compose.enabled=false
cd app/order    && ./mvnw spring-boot:run -Dspring-boot.run.arguments=--spring.docker.compose.enabled=false
```

O Kafka tem dois listeners: `localhost:9092` para quem roda na máquina e `kafka:19092` para os containers.

Para acompanhar os logs dos serviços: `docker compose logs -f order estoque catalogo`.

Por fim, coloque saldo no estoque:

```bash
docker compose exec mysql \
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

Para ver o que foi descontado, consulte o estoque antes e depois do `POST`:

```bash
curl -s localhost:8082/saldos                         # saldo de cada peça agora
curl -s localhost:8080/orders/{id}                    # status da ordem
curl -s "localhost:8082/reservas?ordemId={id}"        # cada tentativa de reserva da ordem
curl -s localhost:8082/saldos                         # a diferença é o que a ordem levou
```

Como ler a resposta:

| Situação | `GET /orders/{id}` | `GET /reservas?ordemId={id}` | Saldo |
|---|---|---|---|
| Tinha saldo | `APPROVED`, `codigoOriginal: null` | uma `RESERVADA` | cai na peça pedida |
| Faltou, trocou pela equivalente | `APPROVED`, `codigoOriginal: "P-001"`, `codigoPeca: "P-002"` | `RECUSADA` (P-001), depois `RESERVADA` (P-002) | cai na equivalente |
| Faltou nas duas | `REJECTED`, com `motivoRejeicao` | duas `RECUSADA` | não muda |
| Cancelada por timeout | `REJECTED`, "Sem resposta do estoque…" | `CANCELADA` | volta ao que era |

Para ver a resposta do estoque direto no Kafka:

```bash
docker compose exec kafka \
  /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server localhost:9092 \
  --topic pecas-reservadas --from-beginning
```

Para ver uma mensagem cair na DLT, publique um JSON inválido e leia `reserva-solicitada-dlt`:

```bash
docker compose exec kafka sh -c \
  'echo "{quebrado" | /opt/kafka/bin/kafka-console-producer.sh --bootstrap-server localhost:9092 --topic reserva-solicitada'
docker compose exec kafka \
  /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server localhost:9092 \
  --topic reserva-solicitada-dlt --from-beginning --property print.headers=true
```

Para ver o caminho de uma ordem, abra o Jaeger em http://localhost:16686, escolha o serviço `order` e abra o trace do `POST /orders`.

## Testes automatizados

```bash
cd app/<serviço> && ./mvnw test
```

Os testes de integração (`*ApplicationTests` e `ReservaSolicitadaTest`) usam **Testcontainers**: sobem PostgreSQL, MySQL, Neo4j e Kafka de verdade em containers. O Docker precisa estar rodando.

Os testes de unidade (saldo, cancelamento, recusa, timeout e DLT) rodam sem Docker:

```bash
cd app/<serviço> && ./mvnw test -Dtest='!*ApplicationTests,!ReservaSolicitadaTest' -Dsurefire.failIfNoSpecifiedTests=false
```

## Estrutura do repositório

```
app/
├── order/      # ordem de manutenção · REST · PostgreSQL · produtor/consumidor Kafka
│               # compose.yaml também sobe Kafka, Jaeger, Prometheus e Grafana
├── catalogo/   # catálogo técnico · GraphQL · Neo4j
└── estoque/    # reserva de peças · MySQL · produtor/consumidor Kafka
compose.yaml    # include dos três composes: sobe tudo de uma vez
```

Cada serviço tem `Dockerfile` e `compose.yaml` próprios.

Os três serviços seguem a mesma divisão de pacotes: `domain`, `repository`, `service`, `kafka`, `dtos`.

---

Feito por [Marcelo Pinotti](https://github.com/marcelopinotti).
