# lkd-mapeamento-4-java · Mapeamento de objetos no Spring Boot 4 (MapStruct)

[![CI](https://github.com/LeaoSomogyi/lkd-mapeamento-4-java/actions/workflows/ci.yml/badge.svg)](https://github.com/LeaoSomogyi/lkd-mapeamento-4-java/actions/workflows/ci.yml)

![Java 25](https://img.shields.io/badge/Java-25-ED8B00?logo=openjdk&logoColor=white)
![Spring Boot 4.2](https://img.shields.io/badge/Spring%20Boot-4.2-6DB33F?logo=springboot&logoColor=white)
![MapStruct 1.6](https://img.shields.io/badge/MapStruct-1.6-E5682A)
![MongoDB 8](https://img.shields.io/badge/MongoDB-8-47A248?logo=mongodb&logoColor=white)
![Docker](https://img.shields.io/badge/Docker-compose-2496ED?logo=docker&logoColor=white)
![k6](https://img.shields.io/badge/k6-load%20test-7D64FF?logo=k6&logoColor=white)
![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)

Este repositório é o **post #4** da série **"ASP.NET Core vs Spring Boot"** no LinkedIn. A ideia da série
**não é eleger um vencedor**: é mostrar, com código rodando, como cada stack resolve o mesmo problema e
onde cada uma brilha. Este é o lado **Java 25 + Spring Boot 4.2 (Spring MVC) + MapStruct 1.6**. O repo irmão, com o
**mesmo contrato HTTP e o mesmo formato de dados no MongoDB**, é o
[`lkd-mapeamento-4-net`](https://github.com/LeaoSomogyi/lkd-mapeamento-4-net) (.NET 10 + Mapperly).
O índice da série e os textos dos posts ficam no [`lkd-java-vs-net-posts`](https://github.com/LeaoSomogyi/lkd-java-vs-net-posts).

Tema deste post: **mapeamento de objetos** (entidade ↔ DTO). Até o post #3, os dois lados copiavam campo a campo
**à mão** (`ProductMapper.java` / `ProductMappings.cs`). Aqui a mão sai e entra um **gerador de código em tempo de
compilação**: o **MapStruct**, um *annotation processor* do `javac`. Do lado .NET, o **Mapperly** faz o mesmo papel
como *source generator* do Roslyn. Mesma filosofia (nada de reflection em runtime, erro de mapeamento vira **erro de
compilação**, o código gerado é Java comum e legível), estilos diferentes: o MapStruct é **explícito** e se pluga no
**`ConversionService` do Spring**; o Mapperly **achata por convenção** e sabe gerar **projeção para `IQueryable`**.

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
9. [Lado a lado com o Mapperly](#9-lado-a-lado-com-o-mapperly)
10. [E o ModelMapper?](#10-e-o-modelmapper)
11. [Testes](#11-testes)
12. [Performance (k6)](#12-performance-k6)
13. [Estrutura de pastas](#13-estrutura-de-pastas)
14. [Licença](#14-licença)

---

## 1. O que este repo demonstra

Cinco peças, cada uma com um endpoint (ou teste) que deixa o comportamento do mapper **visível**:

1. **Mapeamento rico sem banco** (`GET /api/mapping/showcase`): renomear (`name` → `title`), **achatar** objeto
   aninhado (`supplier.name` → `supplierName`), enum → enum com **nomes diferentes** (`LOW` → `LOW_STOCK`), data →
   texto com **formato explícito**, **lista aninhada** com renomeação, **campo calculado** (`totalStock`) e um campo
   de origem que **não pode** sair (`internalCode`). Tudo declarado com anotações em
   [`CatalogEntryMapper`](src/main/java/br/com/leaosomogyi/lkd/mapeamento/mapping/CatalogEntryMapper.java).
2. **"Shapes" por conversão genérica** (`GET /api/products/{id}?shape=detail|card|label`, **pronto no Spring**): o
   formato da resposta é escolhido em **runtime** e quem converte é o **`ConversionService`** do próprio Spring. Cada
   mapper MapStruct estende `Converter<Product, X>`, vira bean, e o Spring Boot o registra **sozinho** no
   `mvcConversionService`.
3. **Projeção no banco** (`GET /api/products/cards`, **feito à mão no Spring**): o Mongo devolve só `_id`, `name` e
   `price`. O MapStruct mapeia objetos em memória e **não gera projeção**: a lista de campos é escrita à mão e um
   teste a trava junto com o DTO e o mapper.
4. **Atualização parcial** (`PATCH /api/products/{id}`): o mapper aplica o patch **sobre a entidade existente**
   (`@MappingTarget`) **ignorando `null`** (`NullValuePropertyMappingStrategy.IGNORE`).
5. **Segurança em compile-time**: propriedade de destino sem origem = **build quebrado**
   (`unmappedTargetPolicy = ReportingPolicy.ERROR`). Veja [Quebre o build de propósito](#7-quebre-o-build-de-propósito).

E o item fixo da série, nos dois sentidos: **o que o Spring tem pronto** e o .NET escreve à mão (o
`ConversionService`, peça 2), e **o que o Spring não tem pronto** e o .NET tem (a projeção derivada do mapper,
peça 3). Veja a [seção 9](#o-que-o-spring-não-tem-pronto-e-tudo-bem).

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
    subgraph Net[".NET · repo irmão"]
        direction LR
        N1["ProductMapper.cs<br/><i>static partial class + [Mapper]</i>"] --> N2["Roslyn +<br/>Riok.Mapperly<br/><i>(source generator)</i>"]
        N2 --> N3["ProductMapper.g.cs<br/><i>obj/Generated</i>"]
        N3 --> N4(["método estático<br/>chamado direto"])
    end
```

Nos dois lados, isso acontece **também dentro do Dockerfile**: o `mvn package` da imagem roda o processor (e o
`dotnet publish`, o source generator). O mapper é gerado dentro do build da imagem.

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
`Select(...)`, e o driver do Mongo traduz para `$project` com `title: "$name"`. A projeção **nasce do mapper**.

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
# {"status":"UP","stack":"spring-boot-4"}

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

| Regra | MapStruct (este repo) | Mapperly (repo irmão) |
|---|---|---|
| mesmo nome (`id`, `sku`, `price`) | automático | automático |
| renomear `name` → `title` | `@Mapping(target = "title", source = "name")` | `[MapProperty(nameof(CatalogEntry.Name), nameof(CatalogEntryView.Title))]` |
| achatar `supplier.name` → `supplierName` (e `country`) | **explícito**: `@Mapping(target = "supplierName", source = "supplier.name")` | **automático por convenção** (`SupplierName` = `Supplier` + `Name`) |
| enum → enum com nomes diferentes (`status` → `availability`) | `toAvailability` com `@ValueMapping` + `@Mapping(target = "availability", source = "status")` | `[MapEnumValue]` + `[MapProperty]` |
| data → texto com formato **explícito** | `@Mapping(target = "releaseDate", dateFormat = "yyyy-MM-dd")` | `[MapProperty(..., StringFormat = "yyyy-MM-dd")]` |
| lista aninhada com renomeação (`colorName` → `color`) | método `VariantView toView(Variant)`; o MapStruct gera o laço da lista e chama esse método por item | método `ToView(Variant)` com `[MapProperty]` |
| campo calculado `totalStock` | `qualifiedByName = "sumStock"` + `@Named("sumStock") default int sumStock(...)` | `[MapProperty(..., Use = nameof(SumStock))]` |
| campo de origem que NÃO vai para o DTO (`internalCode`) | nada a fazer: o MapStruct só reclama de **destino** sem origem | nada a fazer com `RequiredMappingStrategy.Target` |

Três observações que rendem conversa:

- **Achatar não é automático no MapStruct.** Sem os dois `@Mapping` do `supplier`, o build **quebra**
  (`Unmapped target property: "supplierName"`), porque a config é `ERROR`. O Mapperly faria sozinho, por nome. É
  a diferença de estilo do post: o MapStruct quer que você **diga**; o Mapperly **deduz**.
- **Enum com nomes diferentes**: se faltar um `@ValueMapping` para alguma constante de origem, também é erro de
  compilação: o MapStruct lista as constantes da origem que não têm destino. Adicione `DISCONTINUED` ao
  `StockStatus` e veja o build quebrar (a mensagem cita a constante sem destino).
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

> No .NET, o equivalente é `RequiredMappingStrategy.Target` + `dotnet_diagnostic.RMG012.severity = error` no
> `.editorconfig`: os diagnósticos do Mapperly são *warnings* por padrão, a mesma armadilha.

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

## 9. Lado a lado com o Mapperly

| Conceito | MapStruct 1.6 (este repo) | Mapperly 4.3 (repo irmão) |
|---|---|---|
| Onde roda | *annotation processor* do `javac` | *source generator* do Roslyn |
| Declarar o mapper | `@Mapper` numa interface (ou classe abstrata) | `[Mapper]` numa `partial class` |
| Configuração compartilhada | `@MapperConfig` + `@Mapper(config = ...)` | propriedades do `[Mapper]` / `[MapperDefaults]` |
| Renomear | `@Mapping(target = "title", source = "name")` | `[MapProperty(nameof(Name), nameof(Title))]` |
| Ignorar destino | `@Mapping(target = "id", ignore = true)` | `[MapperIgnoreTarget(nameof(Product.Id))]` |
| Achatar | explícito: `source = "supplier.name"` | automático por convenção (`SupplierName`) |
| Enum com nomes diferentes | `@ValueMapping` | `[MapEnumValue]` |
| Formato de data | `dateFormat = "yyyy-MM-dd"` | `StringFormat = "yyyy-MM-dd"` |
| Método de conversão próprio | `qualifiedByName` + `@Named` | `Use = nameof(...)` |
| Valor calculado da origem inteira | `expression = "java(labelText(product))"` | `[MapPropertyFromSource(..., Use = ...)]` |
| Atualizar objeto existente | `@MappingTarget` | método `void` com o destino como 2º parâmetro |
| Ignorar `null` na atualização | `NullValuePropertyMappingStrategy.IGNORE` | `AllowNullPropertyAssignment = false` |
| Destino sem origem = erro | `unmappedTargetPolicy = ReportingPolicy.ERROR` | `RequiredMappingStrategy.Target` + `RMG012` como erro |
| Integração com DI | `componentModel = "spring"` (vira bean) | classe estática (ou `AddSingleton` à mão) |
| Herança/polimorfismo | `@SubclassMapping` | `[MapDerivedType]` |
| Antes/depois do mapeamento | `@BeforeMapping` / `@AfterMapping` | não tem: um método seu que chama o gerado |
| Conversão "objeto → tipo escolhido em runtime" | **`ConversionService` do Spring** (pronto) | à mão (`IObjectMapper` + registry) |
| Projeção no banco a partir do mapper | não tem (à mão) | **`IQueryable<T>`** (pronto) |
| Alternativa por reflection | ModelMapper | AutoMapper |

### O que o Spring tem pronto: o `ConversionService`

`convert(origem, tipoDestino)` é do **próprio framework** (spring-core). O MVC já usa um (`mvcConversionService`)
para converter `@PathVariable`, `@RequestParam` e afins, e o Spring Boot registra nele **todo bean**
`Converter`/`GenericConverter`/`Formatter` da aplicação. Como cada mapper MapStruct estende `Converter<Product, X>`
e vira bean pelo `componentModel = SPRING`, a peça 2 inteira é isto:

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

> No repo .NET, a seção **"O que o .NET não tem pronto (e tudo bem)"** mostra o outro lado: o ASP.NET Core não tem
> conversor genérico (o `IMapper.Map<T>(object)` famoso era do AutoMapper), e o repo escreve um `IObjectMapper` +
> `MapperRegistry` de ~40 linhas, preenchido com os métodos gerados pelo Mapperly.

### O que o Spring não tem pronto (e tudo bem)

No .NET, o Mapperly gera, a partir das MESMAS regras do mapper:

```csharp
[MapProperty(nameof(Product.Name), nameof(ProductCard.Title))]
public static partial IQueryable<ProductCard> ProjectToCard(this IQueryable<Product> query);
```

O resultado é uma expressão `Select(p => new ProductCard { Id = p.Id, Title = p.Name, Price = p.Price })`, que o LINQ
do driver do Mongo traduz para `$project` com `title: "$name"`. A projeção **nasce do mapper**: renomear no mapper
já muda o que sai do banco.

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

## 10. E o ModelMapper?

O equivalente Java do **AutoMapper** é o [**ModelMapper**](https://modelmapper.org/) (Apache 2.0): você cria um
`ModelMapper`, chama `map(product, ProductCard.class)` e ele descobre, **em runtime e por reflection**, como casar
as propriedades (por nome, com estratégias de *matching*). É prático e não exige anotação nenhuma, mas tem o preço
de toda abordagem de runtime:

- **erro de configuração só aparece rodando**: um `title` sem origem não quebra o build; ou você escreve
  `modelMapper.validate()` num teste, ou descobre em produção com um `null`;
- **custo de reflection** no primeiro uso de cada par de tipos (e um cache para isso);
- **código invisível**: não há um arquivo para ler, depurar ou dar *diff* como o `ProductMapperImpl.java`.

O MapStruct faz o mesmo trabalho **no `javac`**. Este repo não usa o ModelMapper, e o raciocínio é o mesmo do lado
.NET, onde o Mapperly faz em compile-time o que o AutoMapper faz em runtime. O README do repo irmão tem a seção
**"E o AutoMapper?"** com o contexto atual (mudança de licença na versão 15 e o CVE da 14, a última MIT).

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
   - `GET /api/products/{id}?shape=label`: conversão escolhida em **runtime** (aqui, `ConversionService`; no .NET, o
     registry à mão);
   - `GET /api/products/cards?limit=50`: **projeção no banco** (50 cards);
   - `GET /api/mapping/showcase`: grafo rico sem banco;
   - `PATCH /api/products/{id}`: atualização parcial (lê, aplica o patch, grava);
3. **thresholds**: p95 < 250 ms (produto, label, showcase), p95 < 500 ms (cards, PATCH) e erro < 1%;
4. **summary** com `avg`, `p(50)`, `p(95)`, `p(99)` no stdout e em `perf/results/summary-spring-boot-4.json`.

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
  `GET` sem shape para ver o custo da indireção.
- A **primeira rodada** inclui o aquecimento do JIT. Compare fria com fria e quente com quente.
- Rode **na mesma máquina**, um app por vez, com os **mesmos limites** (`cpus: "2"`, `mem_limit: 1g`).

### Resultados

_(preenchido após a validação local)_

---

## 13. Estrutura de pastas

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
    │   │   ├── controller/         # ProductController (shapes, cards, PATCH), MappingController, HealthController
    │   │   ├── domain/             # Product (@Document "products", mutável)
    │   │   ├── dto/                # ProductRequest/Response/Card/Label/Patch, CatalogEntryView, VariantView, Availability
    │   │   ├── mapping/            # LkdMapperConfig + mappers MapStruct (interfaces; os *Impl são gerados)
    │   │   ├── repository/         # ProductRepository (domínio), MongoProductRepository (cardsQuery à mão)
    │   │   ├── service/            # ProductService, CatalogService
    │   │   └── web/                # CorrelationIdFilter, ApiKeyInterceptor, GlobalExceptionHandler, UnknownShapeException
    │   └── resources/
    │       └── application.yml
    └── test/java/br/com/leaosomogyi/lkd/mapeamento/
        ├── AbstractApplicationTest.java       # @SpringBootTest + @TestBean (fake em memória)
        ├── MappingApiTest.java
        ├── config/OpenApiTest.java
        ├── controller/ProductControllerTest.java
        ├── mapping/                            # CatalogEntryMapperTest, ProductMapperTest,
        │                                       # ConversionServiceTest, GeneratedCodeTest
        └── repository/                         # InMemoryProductRepository, ProductCardProjectionTest

target/generated-sources/annotations/.../mapping/   # (gerado no build) CatalogEntryMapperImpl, ProductMapperImpl,
                                                    # ProductResponseMapperImpl, ProductCardMapperImpl, ProductLabelMapperImpl
```

---

## 14. Licença

Distribuído sob a licença **MIT**. Veja [`LICENSE`](LICENSE).

Feito por **Leão Somogyi** ([@LeaoSomogyi](https://github.com/LeaoSomogyi)) como parte da série *ASP.NET Core vs Spring Boot*.
