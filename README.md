# lkd-mapeamento-4-java · Mapeamento de objetos no Spring Boot 4 (MapStruct)

[![CI](https://github.com/LeaoSomogyi/lkd-mapeamento-4-java/actions/workflows/ci.yml/badge.svg)](https://github.com/LeaoSomogyi/lkd-mapeamento-4-java/actions/workflows/ci.yml)

![Java 25](https://img.shields.io/badge/Java-25-ED8B00?logo=openjdk&logoColor=white)
![Spring Boot 4.2](https://img.shields.io/badge/Spring%20Boot-4.2-6DB33F?logo=springboot&logoColor=white)
![MapStruct 1.6](https://img.shields.io/badge/MapStruct-1.6-E5682A)
![Par no .NET: Mapperly 4.3](https://img.shields.io/badge/par%20no%20.NET-Mapperly%204.3-512BD4?logo=dotnet&logoColor=white)
![MongoDB 8](https://img.shields.io/badge/MongoDB-8-47A248?logo=mongodb&logoColor=white)
![Docker](https://img.shields.io/badge/Docker-compose-2496ED?logo=docker&logoColor=white)
![k6](https://img.shields.io/badge/k6-load%20test-7D64FF?logo=k6&logoColor=white)
![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)

Este repositório é o **post #4** da série **"ASP.NET Core vs Spring Boot"** no LinkedIn. A ideia da série
**não é eleger um vencedor**: é mostrar, com código rodando, como cada stack resolve o mesmo problema e
onde cada uma brilha. Este é o lado **Java 25 + Spring Boot 4.2 (Spring MVC) + MapStruct 1.6**. O repo irmão, com o
**mesmo contrato HTTP e o mesmo formato de dados no MongoDB**, é o
[`lkd-mapeamento-4-net`](https://github.com/LeaoSomogyi/lkd-mapeamento-4-net) (.NET 10 + ASP.NET Core 10 +
**Mapperly 4.3**, com o **AutoMapper 16** no mesmo app como comparação).
O índice da série e os textos dos posts ficam no [`lkd-java-vs-net-posts`](https://github.com/LeaoSomogyi/lkd-java-vs-net-posts).

Tema deste post: **mapeamento de objetos** (entidade ↔ DTO). Até o post #3, os dois lados copiavam campo a campo
**à mão** (`ProductMapper.java` / `ProductMappings.cs`). Aqui a mão sai e entra um **gerador de código em tempo de
compilação** nos dois lados, com a mesma filosofia (nada de reflection em runtime, erro de mapeamento = build
quebrado) e pontos fortes diferentes:

- **MapStruct** (este repo): *annotation processor* do `javac`. O mapper é **código Java gerado no build**, legível
  em `target/generated-sources`; você **diz** cada regra que foge do nome igual (inclusive o achatamento); e ele se
  pluga no **`ConversionService` do Spring**, que já converte "objeto → tipo escolhido em runtime".
- **Mapperly** (repo irmão): *source generator* do Roslyn. O mapper é **código C# gerado no `dotnet build`**; achata
  **por convenção** e gera a **projeção para `IQueryable`** (vira `$project` no Mongo) a partir das mesmas regras.

E o **AutoMapper**, o mapper mais usado no .NET? Ele está no repo irmão como **modo alternativo**
(`APP_MAPPER=automapper`), atrás da mesma API, para comparar a outra filosofia: configuração (`Profile`) transformada
em expressões compiladas **em runtime**, validada só se você chamar `AssertConfigurationIsValid()`. A pergunta que
sempre aparece quando o assunto é AutoMapper, **"isso consome muita RAM?"**, virou a peça 6: os dois repos expõem a
memória do processo e o custo por mapeamento, com as mesmas fontes. Veja [E o AutoMapper?](#e-o-automapper).

---

## Sumário

1. [O que este repo demonstra](#1-o-que-este-repo-demonstra)
2. [Arquitetura](#2-arquitetura)
3. [Como rodar](#3-como-rodar)
4. [Tour pelo código](#4-tour-pelo-código)
5. [Regra por regra](#5-regra-por-regra)
6. [O código gerado](#6-o-código-gerado)
7. [Quebre o build de propósito](#7-quebre-o-build-de-propósito)
8. [Pegadinhas](#8-pegadinhas)
9. [Lado a lado com o Mapperly (e o AutoMapper)](#9-lado-a-lado-com-o-mapperly-e-o-automapper)
10. [E o AutoMapper? E o ModelMapper?](#10-e-o-automapper-e-o-modelmapper)
11. [Testes](#11-testes)
12. [Performance (k6)](#12-performance-k6)
13. [Consumo de RAM](#13-consumo-de-ram)
14. [Estrutura de pastas](#14-estrutura-de-pastas)
15. [Licença](#15-licença)

---

## 1. O que este repo demonstra

Seis peças, cada uma com um endpoint (ou teste) que deixa o comportamento do mapper **visível**:

1. **Mapeamento rico sem banco** (`GET /api/mapping/showcase`): renomear (`name` → `title`), **achatar** objeto
   aninhado (`supplier.name` → `supplierName`), enum → enum com **nomes diferentes** (`LOW` → `LOW_STOCK`), data →
   texto com **formato explícito**, **lista aninhada** com renomeação, **campo calculado** (`totalStock`) e um campo
   de origem que **não pode** sair (`internalCode`). Tudo declarado com anotações em
   [`CatalogEntryMapper`](src/main/java/br/com/leaosomogyi/lkd/mapeamento/mapping/CatalogEntryMapper.java).
2. **"Shapes" por conversão genérica** (`GET /api/products/{id}?shape=detail|card|label`, **pronto no Spring**): o
   formato da resposta é escolhido em **runtime** e quem converte é o **`ConversionService`** do próprio Spring. Cada
   mapper MapStruct estende `Converter<Product, X>`, vira bean, e o Spring Boot o registra **sozinho** no
   `mvcConversionService`. No .NET com Mapperly, isso é um `MapperRegistry` **escrito à mão** (para quem usa
   AutoMapper, o `IMapper.Map(obj, tipoOrigem, tipoDestino)` é o equivalente pronto).
3. **Projeção no banco** (`GET /api/products/cards`, **pronto no .NET, à mão no Spring**): o Mongo devolve só `_id`,
   `name` e `price`. O MapStruct mapeia objetos em memória e **não gera projeção**: a lista de campos é escrita à mão e
   um teste a trava junto com o DTO e o mapper. No .NET, o Mapperly gera o `ProjectToCard(IQueryable)` (e o AutoMapper
   tem o `ProjectTo<T>`).
4. **Atualização parcial** (`PATCH /api/products/{id}`): o mapper aplica o patch **sobre a entidade existente**
   (`@MappingTarget`) **ignorando `null`** (`NullValuePropertyMappingStrategy.IGNORE`).
5. **Segurança em compile-time** (**pronto nos dois**): propriedade de destino sem origem = **build quebrado**
   (`unmappedTargetPolicy = ReportingPolicy.ERROR` aqui; `RMG012` como erro no `.editorconfig` do Mapperly). Veja
   [Quebre o build de propósito](#7-quebre-o-build-de-propósito).
6. **Consumo de RAM** (`GET /api/diagnostics/memory` e `GET /api/diagnostics/mapping-cost?iterations=N`): RSS, heap,
   bytes alocados, coletas e o custo de **um** mapeamento (bytes e ns por operação), com as mesmas fontes do .NET.
   Veja [Consumo de RAM](#13-consumo-de-ram).

E o item fixo da série, nos dois sentidos: **o que o Spring tem pronto** e o .NET com Mapperly faz à mão (a
conversão para um tipo escolhido em runtime, peça 2), e **o que o Spring não tem pronto** e o .NET tem (a projeção
derivada do mapper, peça 3). A validação antes de rodar (peça 5) os dois têm pronta. Veja a
[seção 9](#9-lado-a-lado-com-o-mapperly-e-o-automapper).

Por baixo, o mesmo domínio dos posts anteriores: **MVC + Repository** (`MongoTemplate`), documento no Mongo
**byte a byte compatível** com o app .NET (sem `_class`, `price` em `decimal128` com a escala, `createdAt` em `date`
UTC), **ProblemDetail (RFC 9457)** com `correlationId`, **API key** nas escritas, **Swagger** e **k6**.

---

## 2. Arquitetura

### Camadas

```mermaid
flowchart LR
    Client([Cliente HTTP])

    subgraph Web["Camada web"]
        direction TB
        F[CorrelationIdFilter<br/><i>OncePerRequestFilter</i>]
        I[ApiKeyInterceptor<br/><i>/api/products/** · POST/PUT/PATCH/DELETE</i>]
        PC[ProductController<br/><i>?shape= · /cards · PATCH</i>]
        MC[MappingController<br/><i>/showcase</i>]
        ADV[GlobalExceptionHandler<br/><i>400 Unknown shape · validação</i>]
    end

    subgraph Mappers["Mappers gerados pelo MapStruct (beans)"]
        direction TB
        PM[ProductMapperImpl<br/><i>request/patch → entidade</i>]
        CV[ProductResponse/Card/LabelMapperImpl<br/><i>são Converter&lt;Product, X&gt;</i>]
        CM[CatalogEntryMapperImpl]
    end

    CS{{mvcConversionService<br/><i>Spring registra os Converter sozinho</i>}}

    subgraph App["Aplicação"]
        direction TB
        PS[ProductService]
        CAT[CatalogService<br/><i>dados fixos</i>]
    end

    subgraph Repo["Repository"]
        MR[MongoProductRepository<br/><i>cardsQuery: projeção à mão</i>]
    end

    DB[(MongoDB<br/>lkd.products)]

    Client --> F --> I --> PC
    F --> MC --> CAT --> CM
    PC --> PS --> MR --> DB
    PS --> PM
    PS --> CV
    PC -. só no ?shape= .-> CS
    CV -. registrados em .-> CS
    MR --> CV
```

### Quando o mapper nasce

O mapper não existe no código-fonte: ele é **escrito pelo compilador**. Você escreve uma interface com anotações; o
`javac` chama o *annotation processor* do MapStruct, que gera `ProductMapperImpl.java` em
`target/generated-sources/annotations`; o `javac` compila esse arquivo junto com o resto; o Spring encontra o
`@Component` no scan, como qualquer outro bean. Em runtime não há reflection nem proxy: é uma chamada de método.

```mermaid
flowchart LR
    subgraph Java["Java · este repo"]
        direction LR
        J1["ProductMapper.java<br/><i>interface + @Mapper/@Mapping</i>"] --> J2["javac +<br/>mapstruct-processor<br/><i>(annotation processor)</i>"]
        J2 --> J3["ProductMapperImpl.java<br/><i>target/generated-sources</i>"]
        J3 --> J4["ProductMapperImpl.class<br/><i>@Component</i>"]
        J4 --> J5(["bean do Spring<br/>injetado no service"])
    end
    subgraph Net[".NET · repo irmão (Mapperly)"]
        direction LR
        N1["ProductMapper.cs<br/><i>static partial class + [Mapper]/[MapProperty]</i>"] --> N2["csc +<br/>Riok.Mapperly<br/><i>(source generator)</i>"]
        N2 --> N3["ProductMapper.g.cs<br/><i>obj/.../generated</i>"]
        N3 --> N4(["métodos estáticos<br/>ProductMapper.ToResponse(p)"])
    end
```

No Java isso acontece **também dentro do Dockerfile**: o `mvn package` da imagem roda o processor, e o mapper chega
pronto no `.jar`. O Mapperly faz o mesmo no `dotnet build`/`dotnet publish`: as duas stacks pagam o mapeamento no
**build**. A diferença de estilo é de integração: o MapStruct vira **bean** do Spring (`componentModel = SPRING`); o
Mapperly gera **métodos estáticos** (não precisa de DI). Já o AutoMapper (modo alternativo do repo .NET) "nasce" no
**startup** (`MapperConfiguration` lê os `Profile`s e o primeiro uso de cada par de tipos compila o plano em
memória): é custo de inicialização e de memória que os dois geradores pagam no build.

### `GET /api/products/cards`: onde a projeção acontece

```mermaid
sequenceDiagram
    autonumber
    participant C as Cliente
    participant PC as ProductController
    participant R as MongoProductRepository
    participant M as MongoDB
    participant CM as ProductCardMapperImpl

    C->>PC: GET /api/products/cards?limit=50
    PC->>R: findCards(50) (limit ajustado para [1, 1000])
    Note over R: cardsQuery(50), ESCRITA À MÃO:<br/>fields().include("name").include("price")<br/>sort _id asc · limit 50
    R->>M: find({}, {name: 1, price: 1}).sort({_id: 1}).limit(50)
    M-->>R: só _id, name, price (sku, stock, createdAt nem saem do banco)
    loop cada documento
        R->>CM: convert(Product parcial)
        CM-->>R: ProductCard(id, title ← name, price)
    end
    R-->>PC: List<ProductCard>
    PC-->>C: [{"id","title","price"}, ...]
```

No .NET, o passo 3 não existe: o Mapperly gera `ProjectToCard(this IQueryable<Product>)` como uma expressão
`Select(...)` com a MESMA regra `Name → Title` do mapper, e o driver do Mongo traduz para `$project` com
`title: "$name"`. A projeção **nasce do mapper** (no modo AutoMapper, o `ProjectTo<ProductCard>(configurationProvider)`
faz o mesmo).

### Formato no MongoDB (compartilhado com o .NET)

Banco `lkd`, coleção `products`, idêntico aos posts #1 a #3:

```js
{
  _id: ObjectId("665f1f77bcf86cd799439011"),
  name: "Teclado",
  sku: "KB-001",
  price: NumberDecimal("199.90"),      // decimal128: o expoente guarda a escala
  stock: 10,                           // int32
  createdAt: ISODate("2026-12-14T12:00:00.123Z")
}
```

Sem `_class`: o `DefaultMongoTypeMapper(null)` em [`MongoConfig`](src/main/java/br/com/leaosomogyi/lkd/mapeamento/config/MongoConfig.java)
desliga a chave de tipo. O smoke test deixa um produto (`sku` `KB-KEEP`) gravado para o CI imprimir o documento real.

---

## 3. Como rodar

**Pré-requisito: só Docker** (com Docker Compose v2). Nada de JDK ou Maven na máquina.

```bash
git clone https://github.com/LeaoSomogyi/lkd-mapeamento-4-java.git
cd lkd-mapeamento-4-java
docker compose up --build
```

A API sobe em **http://localhost:8081** (o repo .NET usa a 8082, então dá para rodar os dois juntos).

**Swagger UI: http://localhost:8081/swagger** (documento OpenAPI em
[`/openapi/v1.json`](http://localhost:8081/openapi/v1.json)). Para testar uma escrita por lá:

1. Clique em **Authorize**.
2. Informe `lkd-demo-key`, confirme em **Authorize** e feche a janela.
3. Abra `POST /api/products`, clique em **Try it out** e em **Execute** (o corpo de exemplo já vem preenchido).

| Variável | Default | Para quê |
|---|---|---|
| `MONGODB_URI` | `mongodb://localhost:27017/lkd` (no compose: `mongodb://mongo:27017/lkd`) | conexão com o Mongo |
| `APP_API_KEY` | `lkd-demo-key` | chave exigida em POST/PUT/PATCH/DELETE |

### Testando todos os endpoints com `curl`

```bash
BASE=http://localhost:8081
KEY=lkd-demo-key

# Health
curl -s $BASE/health
# {"status":"UP","stack":"spring-boot-4","mapper":"mapstruct"}

# --- Peça 1: showcase (renomear, achatar, enum, data, lista, calculado) ---------------------------
curl -s $BASE/api/mapping/showcase
# {"id":"665f1c2e8a1b2c3d4e5f6a7b","title":"Teclado mecânico","sku":"KB-001","price":199.90,
#  "availability":"LOW_STOCK","releaseDate":"2026-12-15","supplierName":"ACME Periféricos Ltda",
#  "supplierCountry":"BR","totalStock":7,"variants":[{"color":"preto","stock":5},{"color":"branco","stock":2}]}

# --- CRUD + API key -------------------------------------------------------------------------------
# 401: escrita sem API key
curl -s -X POST $BASE/api/products -H 'Content-Type: application/json' \
  -d '{"name":"Teclado","sku":"KB-001","price":199.90,"stock":10}'

# 400 de validação com "errors" por campo
curl -s -X POST $BASE/api/products -H 'Content-Type: application/json' -H "X-Api-Key: $KEY" \
  -d '{"name":"","sku":"","price":0,"stock":-1}'

# 201 + Location (guarde o id)
ID=$(curl -s -X POST $BASE/api/products -H 'Content-Type: application/json' -H "X-Api-Key: $KEY" \
  -d '{"name":"Teclado","sku":"KB-001","price":199.90,"stock":10}' | jq -r .id)

# --- Peça 2: shapes (ConversionService) -----------------------------------------------------------
curl -s "$BASE/api/products/$ID"                 # sem shape = detail (6 chaves)
curl -s "$BASE/api/products/$ID?shape=detail"
curl -s "$BASE/api/products/$ID?shape=card"      # {"id":"...","title":"Teclado","price":199.90}
curl -s "$BASE/api/products/$ID?shape=label"     # {"sku":"KB-001","text":"KB-001 | Teclado | 199.90"}
curl -s "$BASE/api/products/$ID?shape=xml"       # 400 "Unknown shape" + "allowed":["card","detail","label"]

# --- Peça 3: projeção no banco ----------------------------------------------------------------------
curl -s "$BASE/api/products/cards?limit=10"     # [{"id":"...","title":"Teclado","price":199.90}]

# --- Peça 4: PATCH (ausente ou null = mantém) -------------------------------------------------------
curl -s -X PATCH $BASE/api/products/$ID -H 'Content-Type: application/json' -H "X-Api-Key: $KEY" \
  -d '{"price":149.90}'                          # só o price muda
curl -s -X PATCH $BASE/api/products/$ID -H 'Content-Type: application/json' -H "X-Api-Key: $KEY" \
  -d '{"name":null,"stock":3}'                   # name null é IGNORADO, stock vira 3
curl -s -X PATCH $BASE/api/products/$ID -H 'Content-Type: application/json' -H "X-Api-Key: $KEY" \
  -d '{"name":"   ","stock":-1}'                 # 400 só com errors.name e errors.stock
curl -s -X PATCH $BASE/api/products/$ID -H 'Content-Type: application/json' \
  -d '{"price":1}'                               # 401 (sem chave)

# PUT e DELETE
curl -s -X PUT $BASE/api/products/$ID -H 'Content-Type: application/json' -H "X-Api-Key: $KEY" \
  -d '{"name":"Teclado mecânico","sku":"KB-001","price":249.90,"stock":5}'
curl -s -o /dev/null -w '%{http_code}\n' -X DELETE $BASE/api/products/$ID -H "X-Api-Key: $KEY"   # 204

# --- Peça 6: memória (sem API key) -----------------------------------------------------------------
curl -s $BASE/api/diagnostics/memory
# {"stack":"spring-boot-4","mapper":"mapstruct","rssBytes":...,"peakRssBytes":...,"heapUsedBytes":...,
#  "heapCommittedBytes":...,"totalAllocatedBytes":...,"gcCount":...,"uptimeMs":...}
curl -s "$BASE/api/diagnostics/mapping-cost?iterations=100000"
# {"mapper":"mapstruct","iterations":100000,"bytesPerOp":...,"nsPerOp":...,"checksum":700000}
```

O mesmo roteiro, automatizado, está em [`scripts/smoke.sh`](scripts/smoke.sh) (idêntico ao do repo .NET):

```bash
docker compose up --build -d --wait mongo app
BASE_URL=http://localhost:8081 ./scripts/smoke.sh
```

### Contrato dos erros novos deste post

```json
// GET /api/products/{id}?shape=xml  (o shape é validado ANTES de buscar o produto)
{ "type": "https://tools.ietf.org/html/rfc9110#section-15.5.1", "title": "Unknown shape", "status": 400,
  "detail": "Shape 'xml' is not supported. Use one of: card, detail, label.", "instance": "/api/products/<id>",
  "allowed": ["card", "detail", "label"], "correlationId": "..." }

// PATCH /api/products/{id}  {"name":"   ","stock":-1}  (valida só o que veio)
{ "type": "https://tools.ietf.org/html/rfc9110#section-15.5.1", "title": "One or more validation errors occurred.",
  "status": 400, "detail": "See the 'errors' field for details.", "instance": "/api/products/<id>",
  "errors": { "name": ["name must not be blank"], "stock": ["stock must be greater than or equal to 0"] },
  "correlationId": "..." }
```

---

## 4. Tour pelo código

Base: `src/main/java/br/com/leaosomogyi/lkd/mapeamento/`.

| Peça | Arquivo | O que faz |
|---|---|---|
| 5. Config compartilhada | [`mapping/LkdMapperConfig.java`](src/main/java/br/com/leaosomogyi/lkd/mapeamento/mapping/LkdMapperConfig.java) | `@MapperConfig`: `componentModel = SPRING`, injeção por construtor, **`unmappedTargetPolicy = ERROR`**. |
| 5. Processor | [`pom.xml`](pom.xml) | `mapstruct` (anotações) + `mapstruct-processor` em `annotationProcessorPaths`, versão em `${mapstruct.version}`. |
| 1. Regras do showcase | [`mapping/CatalogEntryMapper.java`](src/main/java/br/com/leaosomogyi/lkd/mapeamento/mapping/CatalogEntryMapper.java) | `@Mapping` (renomear, achatar, `dateFormat`, `qualifiedByName`), `@ValueMapping`, item da lista. |
| 1. Domínio do showcase | [`catalog/`](src/main/java/br/com/leaosomogyi/lkd/mapeamento/catalog/) | Records `CatalogEntry`, `Supplier`, `Variant` e o enum `StockStatus`. |
| 1. DTO do showcase | [`dto/CatalogEntryView.java`](src/main/java/br/com/leaosomogyi/lkd/mapeamento/dto/CatalogEntryView.java) | Record de destino (+ `VariantView`, `Availability`). |
| 1. Dados fixos | [`service/CatalogService.java`](src/main/java/br/com/leaosomogyi/lkd/mapeamento/service/CatalogService.java) | O `CatalogEntry` do contrato, passado pelo mapper. |
| 2. Shapes | [`mapping/ProductResponseMapper.java`](src/main/java/br/com/leaosomogyi/lkd/mapeamento/mapping/ProductResponseMapper.java), [`ProductCardMapper`](src/main/java/br/com/leaosomogyi/lkd/mapeamento/mapping/ProductCardMapper.java), [`ProductLabelMapper`](src/main/java/br/com/leaosomogyi/lkd/mapeamento/mapping/ProductLabelMapper.java) | Um mapper por destino, cada um `extends Converter<Product, X>`. O label usa `expression = "java(labelText(product))"`. |
| 2. Conversão em runtime | [`controller/ProductController.java`](src/main/java/br/com/leaosomogyi/lkd/mapeamento/controller/ProductController.java) | `@Qualifier("mvcConversionService") ConversionService` + `Map<String, Class<?>> SHAPES` + `convert(product, tipo)`. |
| 2. Erro do shape | [`web/UnknownShapeException.java`](src/main/java/br/com/leaosomogyi/lkd/mapeamento/web/UnknownShapeException.java) + [`GlobalExceptionHandler`](src/main/java/br/com/leaosomogyi/lkd/mapeamento/web/GlobalExceptionHandler.java) | 400 "Unknown shape" com `allowed`. |
| 3. Projeção (à mão) | [`repository/MongoProductRepository.java`](src/main/java/br/com/leaosomogyi/lkd/mapeamento/repository/MongoProductRepository.java) | `cardsQuery(limit)`: `fields().include("name").include("price")`, sort `_id`, limit. |
| 3. Trava da projeção | [`ProductCardProjectionTest`](src/test/java/br/com/leaosomogyi/lkd/mapeamento/repository/ProductCardProjectionTest.java) | Prova que DTO, mapper e projeção andam juntos. |
| 4. PATCH | [`mapping/ProductMapper.java`](src/main/java/br/com/leaosomogyi/lkd/mapeamento/mapping/ProductMapper.java) | `applyPatch` com `@MappingTarget` + `IGNORE`; também `toEntity` (POST) e `updateFromRequest` (PUT). |
| 4. Corpo do PATCH | [`dto/ProductPatch.java`](src/main/java/br/com/leaosomogyi/lkd/mapeamento/dto/ProductPatch.java) | Todos opcionais; `@Pattern("(?s).*\\S.*")`, `@DecimalMin`, `@Min` (todos aceitam `null`). |
| Regras de negócio | [`service/ProductService.java`](src/main/java/br/com/leaosomogyi/lkd/mapeamento/service/ProductService.java) | Usa os mappers injetados (tipados). Nenhuma linha de "copiar campo". |
| Correlation id | [`web/CorrelationIdFilter.java`](src/main/java/br/com/leaosomogyi/lkd/mapeamento/web/CorrelationIdFilter.java) | Header + MDC + atributo da requisição. |
| API key | [`web/ApiKeyInterceptor.java`](src/main/java/br/com/leaosomogyi/lkd/mapeamento/web/ApiKeyInterceptor.java) + [`config/WebConfig.java`](src/main/java/br/com/leaosomogyi/lkd/mapeamento/config/WebConfig.java) | `HandlerInterceptor` em `/api/products/**`, POST/PUT/**PATCH**/DELETE, comparação em tempo constante. |
| 6. Memória | [`controller/DiagnosticsController.java`](src/main/java/br/com/leaosomogyi/lkd/mapeamento/controller/DiagnosticsController.java) + [`service/MemoryDiagnostics.java`](src/main/java/br/com/leaosomogyi/lkd/mapeamento/service/MemoryDiagnostics.java) | `/proc/self/status` (RSS), MXBeans (heap, alocação, GC, uptime), microbenchmark do `CatalogEntryMapper` e o log do heap máximo no startup. |
| OpenAPI | [`config/OpenApiConfig.java`](src/main/java/br/com/leaosomogyi/lkd/mapeamento/config/OpenApiConfig.java) | Título, versão, esquema `ApiKey`. |

---

## 5. Regra por regra

O showcase (`GET /api/mapping/showcase`) parte deste objeto de domínio:

```java
new CatalogEntry("665f1c2e8a1b2c3d4e5f6a7b", "Teclado mecânico", "KB-001", new BigDecimal("199.90"),
        StockStatus.LOW, LocalDate.of(2026, 12, 15), new Supplier("ACME Periféricos Ltda", "BR"),
        "ACME-7781", List.of(new Variant("preto", 5), new Variant("branco", 2)));
```

e chega a este JSON, idêntico ao do .NET:

```json
{"id":"665f1c2e8a1b2c3d4e5f6a7b","title":"Teclado mecânico","sku":"KB-001","price":199.90,"availability":"LOW_STOCK","releaseDate":"2026-12-15","supplierName":"ACME Periféricos Ltda","supplierCountry":"BR","totalStock":7,"variants":[{"color":"preto","stock":5},{"color":"branco","stock":2}]}
```

O mapper inteiro ([`CatalogEntryMapper`](src/main/java/br/com/leaosomogyi/lkd/mapeamento/mapping/CatalogEntryMapper.java)):

```java
@Mapper(config = LkdMapperConfig.class)
public interface CatalogEntryMapper {

    @Mapping(target = "title", source = "name")
    @Mapping(target = "supplierName", source = "supplier.name")
    @Mapping(target = "supplierCountry", source = "supplier.country")
    @Mapping(target = "availability", source = "status")
    @Mapping(target = "releaseDate", dateFormat = "yyyy-MM-dd")
    @Mapping(target = "totalStock", source = "variants", qualifiedByName = "sumStock")
    CatalogEntryView toView(CatalogEntry entry);

    @ValueMapping(source = "AVAILABLE", target = "IN_STOCK")
    @ValueMapping(source = "LOW", target = "LOW_STOCK")
    @ValueMapping(source = "SOLD_OUT", target = "OUT_OF_STOCK")
    Availability toAvailability(StockStatus status);

    @Mapping(target = "color", source = "colorName")
    VariantView toView(Variant variant);

    @Named("sumStock")
    default int sumStock(List<Variant> variants) {
        if (variants == null) {
            return 0;
        }
        return variants.stream().mapToInt(Variant::stock).sum();
    }
}
```

| Regra | MapStruct (este repo) | Mapperly 4.3 (repo irmão, `Mapping/Mapperly/CatalogEntryMapper.cs`) |
|---|---|---|
| mesmo nome (`id`, `sku`, `price`) | automático | automático |
| renomear `name` → `title` | `@Mapping(target = "title", source = "name")` | `[MapProperty(nameof(CatalogEntry.Name), nameof(CatalogEntryView.Title))]` |
| achatar `supplier.name` → `supplierName` (e `country`) | **explícito**: `@Mapping(target = "supplierName", source = "supplier.name")` | **automático por convenção** (*flattening*: `SupplierName` = `Supplier` + `Name`); nenhum atributo |
| enum → enum com nomes diferentes (`status` → `availability`) | `toAvailability` com `@ValueMapping` + `@Mapping(target = "availability", source = "status")` | `ToAvailability` com `[MapEnumValue(StockStatus.Low, Availability.LowStock)]` etc. + `[MapProperty(... Status, ... Availability)]` |
| data → texto com formato **explícito** | `@Mapping(target = "releaseDate", dateFormat = "yyyy-MM-dd")` | `[MapProperty(..., StringFormat = "yyyy-MM-dd")]` (sem ele, `ToString()` da cultura corrente) |
| lista aninhada com renomeação (`colorName` → `color`) | método `VariantView toView(Variant)`; o MapStruct gera o laço da lista e chama esse método por item | método `partial VariantView ToVariantView(Variant)` com `[MapProperty]`; o gerador usa por item |
| campo calculado `totalStock` | `qualifiedByName = "sumStock"` + `@Named("sumStock") default int sumStock(...)` | `[MapProperty(nameof(CatalogEntry.Variants), nameof(CatalogEntryView.TotalStock), Use = nameof(SumStock))]` |
| campo de origem que NÃO vai para o DTO (`internalCode`) | nada a fazer: o MapStruct só reclama de **destino** sem origem | nada a fazer: `RequiredMappingStrategy.Target` só cobra o destino (`RMG020` desligado) |

O mesmo showcase no **AutoMapper** (modo alternativo do repo irmão, `CatalogProfile.cs`) troca atributos por
lambdas: `.ForCtorParam("title", o => o.MapFrom(s => s.Name))`, achatamento por convenção (como o Mapperly),
`CreateMap<StockStatus, Availability>().ConvertUsing(s => s switch { ... })`, data com
`s.ReleaseDate.ToString("yyyy-MM-dd", CultureInfo.InvariantCulture)` e `totalStock` com
`MapFrom(s => s.Variants.Sum(v => v.Stock))`. A diferença que importa: **quando** um erro aparece (veja a
[seção 10](#e-o-automapper)).

Observações que rendem conversa:

- **Achatar não é automático no MapStruct.** Sem os dois `@Mapping` do `supplier`, o build **quebra**
  (`Unmapped target property: "supplierName"`), porque a config é `ERROR`. O Mapperly (e o AutoMapper) fazem
  sozinhos, por convenção de nome. É a diferença de estilo do post: o MapStruct quer que você **diga**; o Mapperly
  **deduz** e, se não conseguir deduzir, o build quebra do mesmo jeito (`RMG012`).
- **Enum por nome, ou por número?** O Mapperly do repo irmão usa `EnumMappingStrategy.ByName`: valor sem par vira
  diagnóstico (`RMG037`/`RMG038`, erro pelo `.editorconfig`). No AutoMapper, enum → enum casa pelo nome e, sem
  casar, cai no **valor numérico** (`LOW` = 1 vira `LOW_STOCK` = 1 por coincidência de ordem); por isso o modo
  AutoMapper usa `ConvertUsing` explícito.
- **Enum com nomes diferentes**: se faltar um `@ValueMapping` para alguma constante de origem, também é erro de
  compilação: o MapStruct lista as constantes da origem que não têm destino. Adicione `DISCONTINUED` ao
  `StockStatus` e veja o build quebrar (a mensagem cita a constante sem destino). No Mapperly, o mesmo experimento
  quebra com `RMG038`.
- **`@Named`** tira o `sumStock` da escolha automática: sem ele, o MapStruct poderia usar o método em qualquer
  `List<Variant> → int` que aparecesse. Com ele, só onde alguém pede (`qualifiedByName`).

---

## 6. O código gerado

Depois de `mvn compile`, o MapStruct deixa as implementações em
**`target/generated-sources/annotations/br/com/leaosomogyi/lkd/mapeamento/mapping/`**. A IDE mostra a pasta como
fonte gerada; o CI imprime as primeiras linhas do `ProductMapperImpl.java` no passo *"Trecho do código gerado pelo
MapStruct"*. Abaixo, o `applyPatch` (peça 4) como o MapStruct 1.6.3 o escreveu no CI (JDK 25.0.5):

```java
@Generated(
    value = "org.mapstruct.ap.MappingProcessor",
    comments = "version: 1.6.3, compiler: javac, environment: Java 25.0.5.1 (Eclipse Adoptium)"
)
@Component
public class ProductMapperImpl implements ProductMapper {

    @Override
    public Product toEntity(ProductRequest request) {
        if ( request == null ) {
            return null;
        }

        Product product = new Product();

        product.setName( request.name() );
        product.setSku( request.sku() );
        product.setPrice( request.price() );
        if ( request.stock() != null ) {
            product.setStock( request.stock() );
        }

        return product;
    }

    // ... updateFromRequest ...

    @Override
    public void applyPatch(ProductPatch patch, Product product) {
        if ( patch == null ) {
            return;
        }

        if ( patch.name() != null ) {
            product.setName( patch.name() );
        }
        if ( patch.sku() != null ) {
            product.setSku( patch.sku() );
        }
        if ( patch.price() != null ) {
            product.setPrice( patch.price() );
        }
        if ( patch.stock() != null ) {
            product.setStock( patch.stock() );
        }
    }
}
```

É exatamente o código que você escreveria à mão (e que os posts #1 a #3 escreviam). Repare:

- **`@Component`**: veio do `componentModel = SPRING`. O mapper é um bean comum, injetado por construtor.
- **`if (patch.x() != null)`** em cada campo: é o `NullValuePropertyMappingStrategy.IGNORE`. Sem ele, um
  `{"price":149.90}` apagaria `name` e `sku` (`setName(null)`).
- **`patch.stock()` é `Integer` e `setStock` recebe `int`**: o *unboxing* fica dentro do `if`, sem risco de
  `NullPointerException` e sem virar `0`.
- **`id` e `createdAt` não aparecem**: os `@Mapping(target = ..., ignore = true)` deixam isso explícito (e, com
  `ERROR`, obrigatório).
- O `pom.xml` passa `-Amapstruct.suppressGeneratorTimestamp=true`: sem data no `@Generated`, o arquivo gerado não
  muda entre builds.

---

## 7. Quebre o build de propósito

A peça 5 é a mais importante do post: **um erro de mapeamento não chega em produção, porque nem compila.**

1. Abra [`dto/CatalogEntryView.java`](src/main/java/br/com/leaosomogyi/lkd/mapeamento/dto/CatalogEntryView.java) e
   adicione um componente que o `CatalogEntry` não tem:

   ```java
   public record CatalogEntryView(
           String id,
           String title,
           // ...
           List<VariantView> variants,
           String color) {          // <- novo, sem origem
   }
   ```

2. Compile:

   ```bash
   mvn compile
   # ou, sem JDK local:
   docker run --rm -v "$PWD":/workspace -w /workspace maven:3.9-eclipse-temurin-25 mvn -B -q compile
   ```

3. O resultado esperado (formato da mensagem do MapStruct; linha e coluna variam):

   ```text
   [ERROR] COMPILATION ERROR :
   [ERROR] /workspace/src/main/java/br/com/leaosomogyi/lkd/mapeamento/mapping/CatalogEntryMapper.java:[42,22] Unmapped target property: "color".
   [ERROR] Failed to execute goal org.apache.maven.plugins:maven-compiler-plugin:...:compile (default-compile) on project lkd-mapeamento-4-java: Compilation failure
   ```

O erro aponta para o **método do mapper** (`toView`), não para o DTO: é ali que falta dizer de onde vem o `color`.
As saídas são `@Mapping(target = "color", source = "...")`, `@Mapping(target = "color", ignore = true)` ou
`constant`/`expression`. Desfaça a mudança e o build volta.

Sem a linha `unmappedTargetPolicy = ReportingPolicy.ERROR` no
[`LkdMapperConfig`](src/main/java/br/com/leaosomogyi/lkd/mapeamento/mapping/LkdMapperConfig.java), o padrão do MapStruct
é `WARN`: o build passa com um *warning* que ninguém lê, e o `color` sai `null` em produção.

> **No .NET com Mapperly, o mesmo experimento também quebra o build**: `error RMG012: The member Color on the
> mapping target type Lkd.Mapeamento.Api.Dtos.CatalogEntryView was not found on the mapping source type
> Lkd.Mapeamento.Api.Catalog.CatalogEntry`. Lá, o diagnóstico é *warning* por padrão; o `.editorconfig` do repo o
> promove a erro (`dotnet_diagnostic.RMG012.severity = error`), o papel que aqui é do `ReportingPolicy.ERROR`.
>
> **No modo AutoMapper não existe "build quebrado"**: o `ForCtorParam`/`ForMember` que faltar só aparece em
> `mapper.ConfigurationProvider.AssertConfigurationIsValid()`. O repo irmão chama esse método **à mão** em dois
> lugares (no startup e num teste) e mostra o passo-a-passo em **"Quebre a configuração de propósito"**. Sem essa
> chamada, o campo novo sai com o valor padrão e ninguém percebe.

---

## 8. Pegadinhas

1. **`annotationProcessorPaths` desliga a descoberta pelo classpath.** Ao declarar a lista no
   `maven-compiler-plugin`, o `javac` recebe `-processorpath` e só roda os processors listados. Se o projeto usar
   outro (ex.: `spring-boot-configuration-processor`), ele também precisa entrar na lista. Sem o
   `mapstruct-processor` lá, **compila** e o `ProductMapperImpl` simplesmente não existe: o erro só aparece ao subir o
   contexto (`No qualifying bean of type 'ProductMapper'`). E desde o JDK 23, processor achado só no classpath já
   não roda por padrão: declarar o caminho é o jeito certo.
2. **MapStruct 1.6.3 com JDK 25.** O processor declara suporte à versão mais recente do compilador
   (`SourceVersion.latestSupported()`), e o log do CI (JDK 25.0.5) confirmou: nenhum warning de *"supported source version"*. A 1.7 (com suporte a `Optional` e JSpecify) ainda está em beta.
3. **Achatamento não é automático.** `supplier.name` → `supplierName` precisa de `@Mapping`. Com
   `unmappedTargetPolicy = ERROR`, esquecer quebra o build, o que é bom.
4. **`ObjectToObjectConverter`: o `ConversionService` converte "sozinho".** O conversion service padrão do Spring
   tem um conversor genérico que entra em ação se o destino tiver `static from(Product)`, `of(Product)`,
   `valueOf(Product)` ou um construtor que receba `Product` (ou se o `Product` tiver `toProductCard()`). Aí o
   `convert(product, ProductCard.class)` funciona **por reflection**, por cima do MapStruct e sem checagem de
   compilação. Os DTOs deste repo **não têm** nada disso de propósito; o
   [`ConversionServiceTest`](src/test/java/br/com/leaosomogyi/lkd/mapeamento/mapping/ConversionServiceTest.java)
   mostra os dois lados (sem factory: `canConvert == false`; com um `from(Product)`: converte).
5. **`@WebMvcTest` e os mappers.** O slice carrega beans `Converter`, então os três `Product*Mapper` (que estendem
   `Converter`) **entram sozinhos**, e o `?shape=card` funciona no teste de slice sem `@Import`. Já o `ProductMapper`
   e o `CatalogEntryMapper` são `@Component` comuns e **ficam de fora**. O
   [`ProductControllerTest`](src/test/java/br/com/leaosomogyi/lkd/mapeamento/controller/ProductControllerTest.java)
   prova as duas coisas (`sliceLoadsOnlyTheConverterMappers`).
6. **Projeção à mão desalinha em silêncio.** Se o `ProductCard` ganhar um campo e a `cardsQuery` não o incluir, o
   resultado não é erro: é `null` na resposta. Por isso o
   [`ProductCardProjectionTest`](src/test/java/br/com/leaosomogyi/lkd/mapeamento/repository/ProductCardProjectionTest.java)
   compara os componentes do record com a projeção e mapeia um `Product` **parcial** (só o que a projeção traz):
   ele precisa virar o mesmo card do produto completo.
7. **`@MappingTarget` exige setters.** O PATCH atualiza o objeto existente chamando `setName`, `setPrice`...
   Com um record como destino não há o que atualizar. É por isso que o `Product` continua classe mutável.
8. **`defaultValue` no `@RequestParam` engole o `?shape=` vazio.** Com `defaultValue = "detail"`, o Spring troca a
   string vazia pelo padrão e `?shape=` viraria 200. O contrato diz 400, então o parâmetro é `required = false` e o
   padrão é aplicado no código, só quando o parâmetro **não veio**.
9. **`@NotBlank` não serve para o PATCH.** Ele recusa `null`, e no PATCH `null` significa "não mexe". A regra
   "se veio, não pode ser em branco" é um `@Pattern(regexp = "(?s).*\\S.*")`: o Bean Validation considera `null`
   válido em **todas** as constraints, exceto `@NotNull`/`@NotBlank`/`@NotEmpty`.
10. **`Converter` uma vez por interface.** Uma interface Java não pode estender `Converter<Product, A>` e
    `Converter<Product, B>` ao mesmo tempo (mesma interface genérica com argumentos diferentes). Por isso são três
    mappers de leitura, um por destino.
11. **Lições dos posts anteriores**: `@ApiResponse` 201/204 (o springdoc não enxerga o `ResponseEntity` em runtime);
    `@MockitoBean` (o `@MockBean` não existe mais); springdoc 3.2.1 fixo; `spring.mongodb.*`; sem `_class`; e o
    Maven Central às vezes responde `429` no CI (é só *re-run*).

---

## 9. Lado a lado com o Mapperly (e o AutoMapper)

O par do MapStruct no .NET é o **Mapperly**: os dois geram código comum no build. A última coluna mostra o
**AutoMapper** (modo alternativo do repo irmão) onde a diferença rende conversa.

| Conceito | MapStruct 1.6 (este repo) | Mapperly 4.3 (repo irmão, padrão) | AutoMapper 16 (repo irmão, `APP_MAPPER=automapper`) |
|---|---|---|---|
| Quando o mapper "nasce" | no `javac` (*annotation processor*): `.java` gerado | no `csc` (*source generator*): `.g.cs` gerado | no startup (`MapperConfiguration`): expressões compiladas em memória |
| Declarar as regras | `@Mapper` numa interface | `[Mapper]` numa `static partial class` | `Profile` com `CreateMap<Origem, Destino>()` |
| Configuração compartilhada | `@MapperConfig` + `@Mapper(config = ...)` | propriedades do `[Mapper(...)]` + `.editorconfig` | `services.AddAutoMapper(cfg => cfg.AddProfile<...>())` |
| Renomear | `@Mapping(target = "title", source = "name")` | `[MapProperty(nameof(Product.Name), nameof(ProductCard.Title))]` | `.ForMember(d => d.Title, o => o.MapFrom(s => s.Name))` (ou `ForCtorParam`) |
| Ignorar destino | `@Mapping(target = "id", ignore = true)` | `[MapperIgnoreTarget(nameof(Product.Id))]` | `.ForMember(d => d.Id, o => o.Ignore())` |
| Achatar | explícito: `source = "supplier.name"` | automático por convenção (`SupplierName`) | automático por convenção |
| Enum com nomes diferentes | `@ValueMapping` | `[MapEnumValue]` | `ConvertUsing(s => s switch { ... })` |
| Formato de data | `dateFormat = "yyyy-MM-dd"` | `StringFormat = "yyyy-MM-dd"` | `MapFrom(s => s.Date.ToString("yyyy-MM-dd", CultureInfo.InvariantCulture))` |
| Método de conversão próprio | `qualifiedByName` + `@Named` | `Use = nameof(SumStock)` | `MapFrom(...)` / `ConvertUsing(...)` |
| Valor calculado da origem inteira | `expression = "java(labelText(product))"` | `[MapPropertyFromSource(nameof(ProductLabel.Text), Use = nameof(LabelText))]` | `.ForMember(d => d.Text, o => o.MapFrom(s => ...))` |
| Atualizar objeto existente | `@MappingTarget` | método `void` com o destino como 2º parâmetro | `mapper.Map(patch, product)` |
| Ignorar `null` na atualização | `NullValuePropertyMappingStrategy.IGNORE` | `[Mapper(AllowNullPropertyAssignment = false)]` (por mapper: o PATCH fica num `ProductPatchMapper` separado) | `Condition(...)` / `PreCondition(...)` por membro |
| Destino sem origem = erro | `unmappedTargetPolicy = ReportingPolicy.ERROR` (**build**) | `RequiredMappingStrategy.Target` + `RMG012` como erro (**build**) | `AssertConfigurationIsValid()` (**você chama**, em runtime ou teste) |
| Integração com DI | `componentModel = "spring"` (vira bean) | não precisa: métodos estáticos | `AddAutoMapper` registra o `IMapper` |
| Conversão "objeto → tipo escolhido em runtime" | **`ConversionService`** do Spring (pronto) | `MapperRegistry` **à mão** (~40 linhas) | **`IMapper.Map(obj, tipoOrigem, tipoDestino)`** (pronto) |
| Projeção no banco a partir do mapper | não tem (à mão) | **`ProjectToCard(IQueryable)`** gerado (pronto) | **`ProjectTo<T>(config)`** (pronto) |
| Ver o código do mapper | `target/generated-sources/annotations` | `obj/.../generated/Riok.Mapperly` (`EmitCompilerGeneratedFiles`) | não há arquivo: o plano é uma expressão em memória |
| Licença | Apache 2.0 | Apache 2.0 | dual (RPL 1.5 + comercial) desde a v15 |

### O que o Spring tem pronto: conversão para um tipo escolhido em runtime (peça 2)

No Spring, `convert(origem, tipoDestino)` é do **próprio framework** (spring-core). O MVC já usa um
(`mvcConversionService`) para converter `@PathVariable`, `@RequestParam` e afins, e o Spring Boot registra nele
**todo bean** `Converter`/`GenericConverter`/`Formatter` da aplicação. Como cada mapper MapStruct estende
`Converter<Product, X>` e vira bean pelo `componentModel = SPRING`, a peça 2 inteira é isto:

```java
static final Map<String, Class<?>> SHAPES = Map.of(
        "detail", ProductResponse.class,
        "card", ProductCard.class,
        "label", ProductLabel.class);

// ...
Class<?> targetType = SHAPES.get(shape);
if (targetType == null) {
    throw new UnknownShapeException(shape, SHAPE_NAMES);
}
return conversionService.convert(service.load(id), targetType);
```

Zero código de registro. O `@Qualifier("mvcConversionService")` no construtor do controller deixa explícito **qual**
conversion service: é nele que o Boot registrou os mappers.

No .NET, o ASP.NET Core não tem conversor genérico, e o Mapperly gera métodos tipados (`ProductMapper.ToCard(p)`),
não um "converta para o tipo X". O repo irmão escreve **à mão** um `IObjectMapper` + `MapperRegistry` (~40 linhas:
um `FrozenDictionary<(Type, Type), Func<object, object>>` preenchido no startup com os métodos gerados) e o
controller chama `objectMapper.Map(product, shapeType)`. É o que o `ConversionService` já faz aqui. Para quem usa
AutoMapper, o equivalente pronto é o `IMapper.Map(product, typeof(Product), shapeType)`: **o `IMapper` do AutoMapper
é o `ConversionService` do .NET** (e é o que o modo `automapper` do repo irmão usa).

### Os dois têm pronto: a validação em compile-time (peça 5)

Aqui, um mapeamento inválido **não existe rodando**: com `unmappedTargetPolicy = ReportingPolicy.ERROR`, o
`mvn compile` falha (veja a [seção 7](#7-quebre-o-build-de-propósito)), e o código que roda é o que você lê em
`target/generated-sources`. Não há nada a chamar no startup nem teste a lembrar de escrever.

O Mapperly faz o mesmo no `dotnet build`, com um detalhe: os diagnósticos dele são **warnings por padrão**. O repo
irmão liga `RequiredMappingStrategy.Target` nos mappers e promove o `RMG012` (destino sem origem) a erro no
`.editorconfig`. Aqui é uma linha no `@MapperConfig`; lá, uma linha no `.editorconfig`. Mesmo resultado: build
vermelho.

É exatamente aqui que o **AutoMapper** se separa dos dois: a configuração é montada em runtime e só é **validada se
você pedir**, com `mapper.ConfigurationProvider.AssertConfigurationIsValid()`. O repo irmão chama esse método à mão
no startup (`App:ValidateMappings`) e num teste, que é o que a documentação do AutoMapper recomenda. Sem isso, um
campo novo no DTO sai com o valor padrão em produção.

### O que o Spring não tem pronto (e tudo bem): a projeção derivada do mapper (peça 3)

No .NET, o Mapperly gera a projeção a partir das MESMAS regras do mapper `Product → ProductCard`:

```csharp
[MapProperty(nameof(Product.Name), nameof(ProductCard.Title))]
public static partial IQueryable<ProductCard> ProjectToCard(this IQueryable<Product> query);
// no repository:
var query = collection.AsQueryable().OrderBy(p => p.Id).Take(limit).ProjectToCard();
```

O resultado é uma expressão `Select(p => new ProductCard { Id = p.Id, Title = p.Name, Price = p.Price })`, que o LINQ
do driver do Mongo traduz para `$project` com `title: "$name"`. A projeção **nasce do mapper**: renomear no mapper
já muda o que sai do banco. No modo AutoMapper, o `ProjectTo<ProductCard>(configurationProvider)` faz o mesmo a
partir do `CreateMap<Product, ProductCard>()`.

O MapStruct não faz isso: ele gera código que mapeia **objetos em memória**. Aqui a projeção é escrita à mão,
alinhada com o `ProductCardMapper`
([`MongoProductRepository#cardsQuery`](src/main/java/br/com/leaosomogyi/lkd/mapeamento/repository/MongoProductRepository.java)):

```java
// À mão: o MapStruct não gera projeção. Esta lista PRECISA bater com o ProductCardMapper (teste ProductCardProjectionTest).
static Query cardsQuery(int limit) {
    Query q = new Query().with(Sort.by(Sort.Direction.ASC, "_id")).limit(limit);
    q.fields().include("name").include("price"); // _id vem por padrão
    return q;
}
public List<ProductCard> findCards(int limit) {
    return mongoTemplate.find(cardsQuery(limit), Product.class).stream().map(cardMapper::convert).toList();
}
```

O que vai para o Mongo é o mesmo que o .NET manda (`{name: 1, price: 1}`, `sort {_id: 1}`, `limit`), e o teste
mostra isso (`query.getFieldsObject()` == `{"name": 1, "price": 1}`). A diferença é **quem mantém a lista**: lá o
gerador, aqui você, com um teste de rede de segurança.

E o Spring Data? Ele tem projeção por DTO (`mongoTemplate.query(Product.class).as(ProductCard.class)`), mas ela casa
por **nome** de propriedade: procuraria um campo `title` no documento. Ela não lê o
`@Mapping(source = "name", target = "title")` do MapStruct, então não serve aqui sem renomear o DTO (e aí o card
deixaria de ser o card do contrato).

---

## 10. E o AutoMapper? E o ModelMapper?

### E o AutoMapper?

É o mapper mais usado no .NET, então ele está no repo irmão como **modo alternativo** (`APP_MAPPER=automapper`),
atrás da mesma interface, com os mesmos testes e o mesmo contrato. A filosofia é a oposta da do MapStruct e do
Mapperly: **convenção + expressões compiladas em runtime**, com erro de configuração só aparecendo se alguém chamar
`AssertConfigurationIsValid()`. Duas coisas a saber antes de escolher: a **licença** mudou para dual (RPL 1.5 +
comercial) **a partir da versão 15** (sem chave, só um *warning* no log), e a **14**, a última MIT, é afetada pelo
**CVE-2026-32933** (DoS por recursão sem limite), corrigido só nas linhas comerciais. A seção **"E o AutoMapper?"**
do [README do repo irmão](https://github.com/LeaoSomogyi/lkd-mapeamento-4-net#11-e-o-automapper) tem o showcase escrito nos
três (MapStruct x Mapperly x AutoMapper), os links da licença e do CVE e a peça 6 comparando AutoMapper x Mapperly
no MESMO app (RSS, heap, bytes e ns por mapeamento).

### E o ModelMapper?

O equivalente Java do **AutoMapper** é o [**ModelMapper**](https://modelmapper.org/) (Apache 2.0): você cria um
`ModelMapper`, chama `map(product, ProductCard.class)` e ele descobre, **em runtime e por reflection**, como casar
as propriedades (por nome, com estratégias de *matching*). É prático e não exige anotação nenhuma, mas tem o preço
de toda abordagem de runtime:

- **erro de configuração só aparece rodando**: um `title` sem origem não quebra o build; ou você escreve
  `modelMapper.validate()` num teste, ou descobre em produção com um `null`;
- **custo de reflection** no primeiro uso de cada par de tipos (e um cache para isso);
- **código invisível**: não há um arquivo para ler, depurar ou dar *diff* como o `ProductMapperImpl.java`.

O MapStruct faz o mesmo trabalho **no `javac`**. Este repo não usa o ModelMapper. O paralelo com o .NET é direto:
MapStruct ↔ Mapperly (compile-time), ModelMapper ↔ AutoMapper (runtime). O repo irmão roda os dois mappers .NET
no mesmo app e mede quanto a abordagem de runtime custa (peça 6).

---

## 11. Testes

Nenhum teste depende de Mongo no ar. O job `docker-smoke` do CI cobre o Mongo de verdade.

| Teste | Tipo | Cobre |
|---|---|---|
| [`MappingApiTest`](src/test/java/br/com/leaosomogyi/lkd/mapeamento/MappingApiTest.java) | `@SpringBootTest` + MockMvc | showcase igual ao contrato (árvore JSON + trechos crus), shapes (os 3, desconhecido, vazio, maiúsculo, shape checado antes do 404, `mvcConversionService` com os mappers), cards (3 chaves, `limit`, ajuste do `limit`, rota literal), PATCH (só price, `null` ignorado, `{}`, validação só do que veio, 404 depois da validação, 401), escala `199.90` ponta a ponta |
| [`ProductControllerTest`](src/test/java/br/com/leaosomogyi/lkd/mapeamento/controller/ProductControllerTest.java) | `@WebMvcTest` + `@MockitoBean` | contrato do CRUD, o que o slice carrega sozinho (os `Converter`), shape no slice, 401/400/404/500 ProblemDetail, validação do PATCH, correlation id inseguro → UUID |
| [`CatalogEntryMapperTest`](src/test/java/br/com/leaosomogyi/lkd/mapeamento/mapping/CatalogEntryMapperTest.java) | unitário (`new CatalogEntryMapperImpl()`) | cada regra da peça 1, todas as constantes do enum, data independente do `Locale` |
| [`ProductMapperTest`](src/test/java/br/com/leaosomogyi/lkd/mapeamento/mapping/ProductMapperTest.java) | unitário | `applyPatch` (null não apaga, `0` explícito vale), POST/PUT preservam `id`/`createdAt`, card, label com a escala |
| [`ConversionServiceTest`](src/test/java/br/com/leaosomogyi/lkd/mapeamento/mapping/ConversionServiceTest.java) | unitário (`DefaultConversionService`) | sem mappers não converte; com `static from(Product)` o `ObjectToObjectConverter` converte (pegadinha); registrar o mapper basta |
| [`GeneratedCodeTest`](src/test/java/br/com/leaosomogyi/lkd/mapeamento/mapping/GeneratedCodeTest.java) | unitário | os `*MapperImpl` existem, são `@Component` e implementam as interfaces (peça 5) |
| [`ProductCardProjectionTest`](src/test/java/br/com/leaosomogyi/lkd/mapeamento/repository/ProductCardProjectionTest.java) | unitário | a projeção (`{name: 1, price: 1}`, sort, limit) e a trava DTO + mapper + projeção (peça 3) |
| [`DiagnosticsApiTest`](src/test/java/br/com/leaosomogyi/lkd/mapeamento/DiagnosticsApiTest.java) | `@SpringBootTest` + MockMvc | peça 6: `/memory` (9 chaves, números inteiros >= 0, heap e alocação > 0, pico >= RSS), `/mapping-cost` (`checksum == 7 × N`, padrão 10000, `iterations` ajustado a [1, 1000000]), sem API key, `/health` com `mapper` |
| [`MemoryDiagnosticsTest`](src/test/java/br/com/leaosomogyi/lkd/mapeamento/service/MemoryDiagnosticsTest.java) | unitário | limites de `iterations`, leitura do `VmRSS`/`VmHWM` (kB × 1024), checksum, fotografia sem números negativos |
| [`OpenApiTest`](src/test/java/br/com/leaosomogyi/lkd/mapeamento/config/OpenApiTest.java) | `@SpringBootTest` | documento, esquema `ApiKey` só nas escritas (inclusive PATCH), 201/204, schemas com os nomes do DTO (`title`, `supplierName`), parâmetro `shape`, redirect do `/swagger` |

Os mappers são testados **sem Spring**, com `new XxxMapperImpl()`: o código gerado é uma classe comum. O
`Mappers.getMapper(...)` do MapStruct também funcionaria aqui (nenhum mapper usa outro, então todos têm construtor
sem argumentos), mas com `componentModel = SPRING` + injeção por construtor e algum `uses = ...`, o `Impl` passa a
exigir os outros mappers no construtor e o `getMapper` quebra; o `new` deixa a dependência explícita.

Nos testes `@SpringBootTest`, o bean `mongoProductRepository` é trocado por um fake em memória com **`@TestBean`**.
O `findCards` do fake usa o **mesmo** `ProductCardMapperImpl` da produção.

Com JDK 25 e Maven 3.9 instalados:

```bash
mvn verify
```

Ou só com Docker, sem instalar nada:

```bash
docker run --rm -v "$PWD":/workspace -w /workspace maven:3.9-eclipse-temurin-25 mvn -B verify
```

> O build da imagem (`Dockerfile`) usa `-DskipTests` de propósito, mas **compila**: o annotation processor roda
> dentro do Dockerfile.

---

## 12. Performance (k6)

O script [`perf/load.js`](perf/load.js) é **idêntico** nos dois repos (só muda o ambiente, via env). O objetivo é
medir o **custo do mapeamento** por requisição:

1. **setup**: espera o `/health` (e lê o `stack`) e cria **50 produtos** (com API key);
2. **cenário** `constant-vus`: **50 VUs por 30s**; cada iteração faz:
   - `GET /api/products/{id}`: entidade → DTO pelo mapper tipado;
   - `GET /api/products/{id}?shape=label`: conversão escolhida em **runtime** (aqui, `ConversionService`; no .NET com
     Mapperly, o `MapperRegistry` à mão; no modo AutoMapper, o `IMapper.Map`);
   - `GET /api/products/cards?limit=50`: **projeção no banco** (50 cards);
   - `GET /api/mapping/showcase`: grafo rico sem banco;
   - `PATCH /api/products/{id}`: atualização parcial (lê, aplica o patch, grava);
3. **thresholds**: p95 < 250 ms (produto, label, showcase), p95 < 500 ms (cards, PATCH) e erro < 1%;
4. **memória** (peça 6), como métricas `Gauge` no summary: `mem_idle_*` (lida no `setup`, **antes** de criar os
   produtos), `mem_after_*` (no `teardown`, **depois** da carga) e `mapping_bytes_per_op`/`mapping_ns_per_op`
   (`mapping-cost?iterations=100000`, já aquecido). Veja a [seção 13](#13-consumo-de-ram);
5. **summary** com `avg`, `p(50)`, `p(95)`, `p(99)` no stdout e em `perf/results/summary-spring-boot-4.json`.

No repo .NET, a rodada padrão (`STACK=aspnetcore-10`) é com o **Mapperly**, o par deste repo; a rodada de comparação
é com o AutoMapper, no mesmo app: `APP_MAPPER=automapper STACK=aspnetcore-10-automapper` (gera
`summary-aspnetcore-10-automapper.json`); o comentário do `perf/load.js` cita essa variante.

```bash
# 1) suba o app com o banco zerado (o setup cria os 50 produtos que o cards?limit=50 devolve)
docker compose down -v && docker compose up --build -d

# 2) rodada "fria" (JVM recém-iniciada, JIT ainda aquecendo)
docker compose --profile perf run --rm k6

# 3) rodada "quente" (mesmo container, logo em seguida; o cards continua limitado a 50 itens)
docker compose --profile perf run --rm k6
```

**Como interpretar:**

- NÃO é benchmark definitivo de Java vs .NET. Compare **p95/p99** (cauda), não só a média.
- O mapeamento gerado é uma chamada de método comum nas duas stacks: a diferença entre os endpoints mostra mais o
  custo do **I/O** (Mongo) e da **serialização** do que do mapper. O showcase isola o mapper + JSON (sem banco).
- O `shape=label` passa pelo `ConversionService` (busca do conversor por par de tipos, com cache); compare com o
  `GET` sem shape para ver o custo da indireção. No .NET, o mesmo endpoint passa pelo `MapperRegistry` à mão
  (Mapperly) ou pelo `IMapper.Map(obj, tipo, tipo)` (modo AutoMapper).
- A **primeira rodada** inclui o aquecimento do JIT. Compare fria com fria e quente com quente.
- Rode **na mesma máquina**, um app por vez, com os **mesmos limites** (`cpus: "2"`, `mem_limit: 1g`).

### Resultados

| Configuração | req/s | p50 | p95 | p99 | req/s (mín–máx) | p99 (mín–máx) |
|---|---|---|---|---|---|---|
| Spring Boot 4.2 + MapStruct (SerialGC) | 2.949 | 3,7 ms | 83,2 ms | 101,9 ms | 2.783–3.017 | 99,8–103,3 ms |
| Spring Boot 4.2 + MapStruct (G1) | 3.282 | 3,2 ms | 82,0 ms | 98,8 ms | 3.062–3.464 | 96,9–99,5 ms |

| Configuração | RSS ocioso | RSS depois da carga | pico de RSS | heap usado depois | bytes por mapeamento | ns por mapeamento |
|---|---|---|---|---|---|---|
| Spring Boot 4.2 + MapStruct (SerialGC) | 258 MiB | 425 MiB | 425 MiB | 57 MiB | 552 B | 332 ns |
| Spring Boot 4.2 + MapStruct (G1) | 279 MiB | 514 MiB | 515 MiB | 67 MiB | 552 B | 319 ns |

**Frio x quente** (frio = mediana das rodadas 2 a 5; quente = 2ª execução do k6 no mesmo container, uma medição só):

| Configuração | req/s frio | req/s quente | Variação |
|---|---|---|---|
| Spring Boot 4.2 + MapStruct (SerialGC) | 2.949 | 8.674 | +194% |
| Spring Boot 4.2 + MapStruct (G1) | 3.282 | 14.634 | +346% |

**SerialGC x G1** (mesmo app, mesmo heap máximo de ~75% do container; o G1 reporta 768 MiB e o SerialGC 742 MiB porque o Serial não soma um survivor space):

| | SerialGC | G1 |
|---|---|---|
| req/s (mediana, rodadas 2–5) | 2.949 | 3.282 |
| p50 | 3,7 ms | 3,2 ms |
| p95 | 83,2 ms | 82,0 ms |
| p99 | 101,9 ms | 98,8 ms |
| p99 mín–máx | 99,8–103,3 ms | 96,9–99,5 ms |
| req/s mín–máx | 2.783–3.017 | 3.062–3.464 |
| p99 `get-product` | 96,0 ms | 93,9 ms |
| p99 `shape=label` | 93,7 ms | 91,7 ms |
| p99 `cards` | 116,2 ms | 104,3 ms |
| p99 `showcase` | 87,7 ms | 87,2 ms |
| p99 `PATCH` | 113,0 ms | 105,6 ms |
| RSS ocioso | 258 MiB | 279 MiB |
| RSS depois da carga | 425 MiB | 514 MiB |
| pico de RSS | 425 MiB | 515 MiB |
| heap reservado depois | 75 MiB | 146 MiB |
| `gc_count` | 462 | 190 |
| req/s quente (2ª execução) | 8.674 | 14.634 |
| p95 quente | 53,6 ms | 5,9 ms |

O G1 deu ~11% mais req/s e coletou 2,4x menos vezes, mas **não reduziu a cauda de forma relevante** (p99 ~3 ms menor, p95 igual) e **custou ~89 MiB de RSS depois da carga**. A cauda dessa carga é fila de CPU (50 VUs em 2 CPUs), não pausa de GC. A diferença quente (14.634 contra 8.674 req/s) é uma execução só: indício, não conclusão.

**Como reproduzir a rodada G1** (o `Dockerfile` e o `docker-compose.yml` continuam iguais; use um override temporário, por exemplo `g1.override.yml`, que **não** deve ser commitado):

```yaml
services:
  app:
    environment:
      JAVA_TOOL_OPTIONS: "-XX:MaxRAMPercentage=75.0 -XX:+UseG1GC"
  k6:
    environment:
      STACK: spring-boot-4-g1   # o k6 do compose fixa STACK=spring-boot-4; sem isto o G1 sobrescreve o summary do padrão
```

```bash
docker compose -f docker-compose.yml -f g1.override.yml down -v
docker compose -f docker-compose.yml -f g1.override.yml up -d
docker compose -f docker-compose.yml logs app | grep "Memory: max heap"   # deve listar G1 Young Generation, G1 Concurrent GC, G1 Old Generation
docker compose -f docker-compose.yml -f g1.override.yml --profile perf run --rm k6
```

_Medido em 14/12/2026, Apple M5 (macOS 27.2.1), Docker 29.9.3 (VM de 10 CPUs e 7,7 GiB; cada app limitado a 2 CPUs e 1 GB), k6 v2.4.0, MongoDB 8. Mediana das rodadas 2 a 5 (a rodada 1 é warmup), cinco rodadas por configuração com a ordem alternada e `docker compose down -v` entre elas. Summaries em [`posts/04-mapeamento/perf/results`](https://github.com/LeaoSomogyi/lkd-java-vs-net-posts/tree/main/posts/04-mapeamento/perf/results) do repo central._

---

## 13. Consumo de RAM

A pergunta que sempre aparece quando o assunto é mapper no .NET (e o AutoMapper em particular): **"isso consome
muita RAM?"**. Para responder com número, os dois repos expõem o mesmo contrato, lendo das mesmas fontes sempre que
possível. No repo .NET, o `mapper` da resposta é `mapperly` (padrão) ou `automapper` (com `APP_MAPPER=automapper`).

### `GET /api/diagnostics/memory` (fotografia do processo)

```json
{"stack":"spring-boot-4","mapper":"mapstruct","rssBytes":0,"peakRssBytes":0,"heapUsedBytes":0,
 "heapCommittedBytes":0,"totalAllocatedBytes":0,"gcCount":0,"uptimeMs":0}
```

| Campo | Fonte aqui (JVM) | Fonte no .NET |
|---|---|---|
| `rssBytes` / `peakRssBytes` | `VmRSS` / `VmHWM` de `/proc/self/status` (kB × 1024; `0` fora do Linux) | **mesmo arquivo** |
| `heapUsedBytes` | `MemoryMXBean.getHeapMemoryUsage().getUsed()` | `GC.GetTotalMemory(false)` |
| `heapCommittedBytes` | `getHeapMemoryUsage().getCommitted()` | `GC.GetGCMemoryInfo().TotalCommittedBytes` |
| `totalAllocatedBytes` | `com.sun.management.ThreadMXBean.getTotalThreadAllocatedBytes()` (JDK 21+; plano B no código: somar as threads vivas) | `GC.GetTotalAllocatedBytes(false)` |
| `gcCount` | soma de `GarbageCollectorMXBean.getCollectionCount()` | `GC.CollectionCount(0)` |
| `uptimeMs` | `RuntimeMXBean.getUptime()` | início do processo até agora |

O **RSS** é o número que importa para o container: é o que o `docker stats` mostra e o que o OOM killer usa. Ele
inclui o heap e tudo o que não é heap (metaspace, code cache do JIT, pilhas das threads, buffers nativos).

### `GET /api/diagnostics/mapping-cost?iterations=N` (custo de um mapeamento)

Mapeia o `CatalogEntry` do showcase (o mapeamento mais rico do post) **N vezes** na thread da requisição, depois de
`min(N, 1000)` chamadas de aquecimento, e mede os **bytes alocados por esta thread**
(`ThreadMXBean.getCurrentThreadAllocatedBytes()`) e o tempo (`System.nanoTime()`). `iterations`: padrão 10000,
ajustado para [1, 1000000]. O `checksum` (soma dos `totalStock`, `7 × N`) prova que o trabalho aconteceu e impede o
JIT de jogar o laço fora.

```json
{"mapper":"mapstruct","iterations":100000,"bytesPerOp":0.0,"nsPerOp":0.0,"checksum":700000}
```

É um microbenchmark caseiro, **não é JMH**: serve para ordem de grandeza. No `bytesPerOp` do MapStruct entra o que
o código gerado aloca de verdade (o `CatalogEntryView`, a lista e os `VariantView`, o `String` da data); não há
reflection nem dicionário de configuração no caminho.

### Como ler os números

- **Entre stacks, a RAM é do runtime, não do mapper.** JVM e CLR têm heaps, JIT, GC e metadados diferentes; o RSS
  de um app Spring Boot e o de um app ASP.NET Core vão diferir por motivos que nada têm a ver com MapStruct,
  Mapperly ou AutoMapper. Os números entre stacks entram como **contexto**, sem vencedor.
- **A comparação justa do "custo do AutoMapper" está no repo .NET**: AutoMapper x Mapperly no **mesmo** app, mesmo
  runtime (bytes por mapeamento, RSS ocioso e depois da carga; k6 com `APP_MAPPER=automapper
  STACK=aspnetcore-10-automapper` contra a rodada padrão). Aqui, o `bytesPerOp` do MapStruct mostra o piso de um
  mapper gerado em compile-time na JVM, o mesmo papel que o Mapperly faz lá.
- **Ocioso x depois da carga**: o `mem_idle_*` do k6 é a base; o `mem_after_*` mostra quanto o heap cresceu sob
  carga. Um GC com folga **não devolve** memória ao sistema na hora: RSS alto depois da carga não é vazamento.
- **Heap máximo da JVM.** A JVM 25 é *container-aware*: sem configuração, usa `-XX:MaxRAMPercentage=25`, ou seja,
  com `mem_limit: 1g` o heap máximo seria **~256 MB**. O [`Dockerfile`](Dockerfile) desta série (desde o post #1) define
  `JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75.0"`, então aqui o teto fica em **~768 MB**. O app loga o valor real e o
  coletor em uso no startup (`Memory: max heap = ... MiB, GC = [...]`, em
  [`MemoryDiagnostics`](src/main/java/br/com/leaosomogyi/lkd/mapeamento/service/MemoryDiagnostics.java)):

  ```bash
  docker compose logs app | grep "Memory: max heap"
  ```

  No CI (container com `cpus: "2"` e `mem_limit: 1g`) a linha saiu assim:

  ```text
  Memory: max heap = 778502144 bytes (742 MiB), GC = [Copy, MarkSweepCompact], availableProcessors = 2
  ```

  Repare no **coletor**: `Copy` + `MarkSweepCompact` é o **SerialGC**, não o G1. A ergonomia da JVM só considera a
  máquina "classe servidor" (e escolhe o G1) com pelo menos 2 CPUs **e** 1792 MB de memória; com 1 GB de limite, cai
  no Serial, que coleta com uma thread só e pausa a aplicação inteira. No runner sem limite (4 CPUs, 16 GB) o mesmo
  app subiu com G1 e 3996 MiB de heap. Para fixar o G1 no container: `-XX:+UseG1GC` no `JAVA_TOOL_OPTIONS`. Não
  mexemos no Dockerfile (o SerialGC é o padrão que a série vem medindo desde o post #1), mas medimos a rodada com G1:
  ele **não reduziu a cauda de forma relevante** (p99 de 101,9 para 98,8 ms) e custou ~89 MiB de RSS depois da carga
  (veja os [resultados da seção 12](#12-performance-k6)).

  Um teto maior deixa o GC coletar menos vezes e, portanto, o RSS subir mais sob carga: é configuração do runtime,
  não custo do mapper. No .NET, o Server GC com **DATAS** (padrão desde o .NET 9) ajusta o heap dinamicamente; no CI
  ele subiu com Server GC e 768 MiB de heap disponível (75% do limite do container).

### Resultados

Os números da memória (RSS, heap, bytes e ns por mapeamento) estão na tabela da [seção 12](#12-performance-k6), junto com a rodada G1.
O que cada coletor decidiu no startup (log `Memory: max heap`):

- SerialGC (padrão do repo): `max heap = 742 MiB, GC = [Copy, MarkSweepCompact], availableProcessors = 2`
- G1 (override acima): `max heap = 768 MiB, GC = [G1 Young Generation, G1 Concurrent GC, G1 Old Generation], availableProcessors = 2`

Comparação com o .NET (Mapperly: 86 MiB ociosos, 173 MiB depois da carga, 312 B por mapeamento) no
[repo central](https://github.com/LeaoSomogyi/lkd-java-vs-net-posts/blob/main/posts/04-mapeamento/README.md).

---

## 14. Estrutura de pastas

```text
lkd-mapeamento-4-java/
├── .github/workflows/ci.yml        # build + testes (+ trecho do código gerado), depois compose + smoke test
├── Dockerfile                      # multi-stage: maven:3.9-eclipse-temurin-25 → eclipse-temurin:25-jre
├── docker-compose.yml              # mongo:8 + app (8081) + k6 (profile "perf")
├── pom.xml                         # Spring Boot 4.2.0, Java 25, MapStruct 1.6.3 (processor), springdoc 3.2.1
├── perf/
│   ├── load.js                     # script k6 (idêntico ao do repo .NET)
│   └── results/                    # summaries gerados pelo k6
├── scripts/
│   └── smoke.sh                    # smoke test do contrato HTTP (idêntico ao do repo .NET)
└── src/
    ├── main/
    │   ├── java/br/com/leaosomogyi/lkd/mapeamento/
    │   │   ├── LkdMapeamentoApplication.java
    │   │   ├── catalog/            # domínio do showcase: CatalogEntry, Supplier, Variant, StockStatus
    │   │   ├── config/             # MongoConfig (sem _class), OpenApiConfig, WebConfig
    │   │   ├── controller/         # ProductController (shapes, cards, PATCH), MappingController, HealthController,
    │   │   │                       # DiagnosticsController (peça 6)
    │   │   ├── domain/             # Product (@Document "products", mutável)
    │   │   ├── dto/                # ProductRequest/Response/Card/Label/Patch, CatalogEntryView, VariantView, Availability,
    │   │   │                       # MemorySnapshot, MappingCost, HealthResponse
    │   │   ├── mapping/            # LkdMapperConfig + mappers MapStruct (interfaces; os *Impl são gerados)
    │   │   ├── repository/         # ProductRepository (domínio), MongoProductRepository (cardsQuery à mão)
    │   │   ├── service/            # ProductService, CatalogService, MemoryDiagnostics (peça 6)
    │   │   └── web/                # CorrelationIdFilter, ApiKeyInterceptor, GlobalExceptionHandler, UnknownShapeException
    │   └── resources/
    │       └── application.yml
    └── test/java/br/com/leaosomogyi/lkd/mapeamento/
        ├── AbstractApplicationTest.java       # @SpringBootTest + @TestBean (fake em memória)
        ├── MappingApiTest.java
        ├── DiagnosticsApiTest.java
        ├── config/OpenApiTest.java
        ├── controller/ProductControllerTest.java
        ├── mapping/                            # CatalogEntryMapperTest, ProductMapperTest,
        │                                       # ConversionServiceTest, GeneratedCodeTest
        ├── repository/                         # InMemoryProductRepository, ProductCardProjectionTest
        └── service/MemoryDiagnosticsTest.java

target/generated-sources/annotations/.../mapping/   # (gerado no build) CatalogEntryMapperImpl, ProductMapperImpl,
                                                    # ProductResponseMapperImpl, ProductCardMapperImpl, ProductLabelMapperImpl
```

---

## 15. Licença

Distribuído sob a licença **MIT**. Veja [`LICENSE`](LICENSE).

Feito por **Leão Somogyi** ([@LeaoSomogyi](https://github.com/LeaoSomogyi)) como parte da série *ASP.NET Core vs Spring Boot*.
