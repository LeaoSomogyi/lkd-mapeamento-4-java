package br.com.leaosomogyi.lkd.mapeamento;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.convert.ConversionService;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

import br.com.leaosomogyi.lkd.mapeamento.domain.Product;
import br.com.leaosomogyi.lkd.mapeamento.dto.ProductCard;
import br.com.leaosomogyi.lkd.mapeamento.dto.ProductLabel;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * As peças 1 a 4 com o contexto inteiro (sem Mongo): mappers gerados como beans, {@code mvcConversionService},
 * validação e o advice.
 * <p>
 * Corpos lidos com {@code getContentAsString(UTF_8)}: o {@code application/json} sai sem {@code charset} e o
 * {@code MockHttpServletResponse} decodificaria em ISO-8859-1 (o "mecânico" viraria lixo SÓ no teste).
 */
class MappingApiTest extends AbstractApplicationTest {

    private static final String API_KEY = "lkd-demo-key";
    private static final String MISSING_ID = "000000000000000000000000";

    /** O JSON do contrato (o mesmo do smoke test). */
    private static final String EXPECTED_SHOWCASE = """
            {"id":"665f1c2e8a1b2c3d4e5f6a7b","title":"Teclado mecânico","sku":"KB-001","price":199.90,\
            "availability":"LOW_STOCK","releaseDate":"2026-12-15","supplierName":"ACME Periféricos Ltda",\
            "supplierCountry":"BR","totalStock":7,"variants":[{"color":"preto","stock":5},{"color":"branco","stock":2}]}""";

    /** Mapper "neutro" só para comparar árvores JSON (igualdade semântica, como o jq do smoke). */
    private static final JsonMapper TREE = JsonMapper.builder().build();

    @Autowired
    @Qualifier("mvcConversionService")
    private ConversionService mvcConversionService;

    private static String body(MvcResult result) throws Exception {
        return result.getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private String newProduct(String name, String price) {
        Product product = new Product(name, "KB-001", new BigDecimal(price), 10,
                Instant.parse("2026-12-14T12:00:00.123Z"));
        return mongoProductRepository.insert(product).getId();
    }

    private ResultActions patchProduct(String id, String json) throws Exception {
        return mvc.perform(patch("/api/products/{id}", id)
                .header("X-Api-Key", API_KEY)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json));
    }

    // ------------------------------------------------------------------ Peça 1: showcase

    @Test
    void showcaseMatchesTheContract() throws Exception {
        MvcResult result = mvc.perform(get("/api/mapping/showcase").header("X-Correlation-Id", "show-1"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Correlation-Id", "show-1"))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andReturn();

        String json = body(result);
        JsonNode actual = TREE.readTree(json);
        JsonNode expected = TREE.readTree(EXPECTED_SHOWCASE);
        assertThat(actual).isEqualTo(expected);

        // trechos crus que o smoke também confere
        assertThat(json).contains("\"title\":\"Teclado mecânico\"");
        assertThat(json).contains("\"price\":199.90");
        assertThat(json).doesNotContain("internalCode", "colorName", "\"name\"", "ACME-7781");
    }

    // ------------------------------------------------------------------ Peça 2: shapes

    @Test
    void shapeDetailIsTheFullProduct() throws Exception {
        String id = newProduct("Teclado", "199.90");

        MvcResult result = mvc.perform(get("/api/products/{id}", id).param("shape", "detail"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.name").value("Teclado"))
                .andExpect(jsonPath("$.sku").value("KB-001"))
                .andExpect(jsonPath("$.stock").value(10))
                .andExpect(jsonPath("$.createdAt").value("2026-12-14T12:00:00.123Z"))
                .andReturn();
        assertThat(body(result)).contains("\"price\":199.90");
    }

    @Test
    void withoutShapeIsTheSameAsDetail() throws Exception {
        String id = newProduct("Teclado", "199.90");

        String plain = body(mvc.perform(get("/api/products/{id}", id)).andExpect(status().isOk()).andReturn());
        String detail = body(mvc.perform(get("/api/products/{id}", id).param("shape", "detail")).andReturn());
        assertThat(TREE.readTree(plain)).isEqualTo(TREE.readTree(detail));
    }

    @Test
    void shapeCardHasOnlyIdTitleAndPrice() throws Exception {
        String id = newProduct("Teclado", "199.90");

        MvcResult result = mvc.perform(get("/api/products/{id}", id).param("shape", "card"))
                .andExpect(status().isOk())
                .andReturn();

        String json = body(result);
        assertThat(TREE.readTree(json)).isEqualTo(
                TREE.readTree("{\"id\":\"" + id + "\",\"title\":\"Teclado\",\"price\":199.90}"));
        assertThat(json).contains("\"price\":199.90");
    }

    @Test
    void shapeLabelKeepsTheDecimalScale() throws Exception {
        String id = newProduct("Teclado", "199.90");

        mvc.perform(get("/api/products/{id}", id).param("shape", "label"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sku").value("KB-001"))
                .andExpect(jsonPath("$.text").value("KB-001 | Teclado | 199.90"))
                .andExpect(jsonPath("$.price").doesNotExist());
    }

    @Test
    void unknownShapeIs400WithTheAllowedList() throws Exception {
        String id = newProduct("Teclado", "199.90");

        mvc.perform(get("/api/products/{id}", id).param("shape", "xml").header("X-Correlation-Id", "shape-1"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("https://tools.ietf.org/html/rfc9110#section-15.5.1"))
                .andExpect(jsonPath("$.title").value("Unknown shape"))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.detail").value("Shape 'xml' is not supported. Use one of: card, detail, label."))
                .andExpect(jsonPath("$.instance").value("/api/products/" + id))
                .andExpect(jsonPath("$.allowed", contains("card", "detail", "label")))
                .andExpect(jsonPath("$.correlationId").value("shape-1"));
    }

    @Test
    void emptyShapeIsAlsoUnknown() throws Exception {
        String id = newProduct("Teclado", "199.90");

        mvc.perform(get("/api/products/{id}", id).param("shape", ""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Shape '' is not supported. Use one of: card, detail, label."));
    }

    @Test
    void shapeIsCaseSensitive() throws Exception {
        String id = newProduct("Teclado", "199.90");

        mvc.perform(get("/api/products/{id}", id).param("shape", "CARD"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shapeIsCheckedBeforeTheProductIsLoaded() throws Exception {
        // shape inválido + produto inexistente = 400 (e não 404)
        mvc.perform(get("/api/products/{id}", MISSING_ID).param("shape", "xml"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Unknown shape"));
    }

    @Test
    void validShapeOfMissingProductIs404() throws Exception {
        mvc.perform(get("/api/products/{id}", MISSING_ID).param("shape", "card"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Product not found"))
                .andExpect(jsonPath("$.detail").value("Product '" + MISSING_ID + "' was not found."));
    }

    /** O Boot registrou os mappers gerados no ConversionService do MVC sem nenhuma linha nossa. */
    @Test
    void mvcConversionServiceKnowsTheGeneratedMappers() {
        Product product = new Product("Teclado", "KB-001", new BigDecimal("199.90"), 10, Instant.now());
        product.setId("665f1c2e8a1b2c3d4e5f6a7b");

        assertThat(mvcConversionService.canConvert(Product.class, ProductCard.class)).isTrue();
        assertThat(mvcConversionService.convert(product, ProductCard.class))
                .isEqualTo(new ProductCard("665f1c2e8a1b2c3d4e5f6a7b", "Teclado", new BigDecimal("199.90")));
        assertThat(mvcConversionService.convert(product, ProductLabel.class))
                .isEqualTo(new ProductLabel("KB-001", "KB-001 | Teclado | 199.90"));
    }

    // ------------------------------------------------------------------ Peça 3: cards

    @Test
    void cardsHaveThreeKeysAndRespectTheLimit() throws Exception {
        repository().clear();
        String first = newProduct("Teclado", "199.90");
        newProduct("Mouse", "89.90");
        newProduct("Monitor", "1299.00");

        MvcResult result = mvc.perform(get("/api/products/cards").param("limit", "1000"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[0].id").value(first))
                .andExpect(jsonPath("$[0].title").value("Teclado"))
                .andExpect(jsonPath("$[0].name").doesNotExist())
                .andExpect(jsonPath("$[0].sku").doesNotExist())
                .andReturn();
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> cards = TREE.readValue(body(result), List.class);
        for (Map<String, Object> card : cards) {
            assertThat(card.keySet()).containsExactlyInAnyOrder("id", "title", "price");
        }
        assertThat(body(result)).contains("\"price\":199.90").contains("\"price\":1299.00");

        mvc.perform(get("/api/products/cards").param("limit", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(first));
    }

    @Test
    void cardsLimitIsClampedInsteadOfFailing() throws Exception {
        repository().clear();
        newProduct("Teclado", "199.90");
        newProduct("Mouse", "89.90");

        mvc.perform(get("/api/products/cards").param("limit", "0"))       // ajustado para 1
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));
        mvc.perform(get("/api/products/cards"))                           // padrão 100
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    void literalCardsRouteWinsOverId() throws Exception {
        // "/cards" não é tratado como id (senão seria 404 "Product 'cards' was not found.")
        mvc.perform(get("/api/products/cards"))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("Product not found"))));
    }

    // ------------------------------------------------------------------ Peça 4: PATCH

    @Test
    void patchWithOnlyPriceKeepsEverythingElse() throws Exception {
        String id = newProduct("Teclado", "199.90");

        MvcResult result = patchProduct(id, "{\"price\":149.90}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.name").value("Teclado"))
                .andExpect(jsonPath("$.sku").value("KB-001"))
                .andExpect(jsonPath("$.stock").value(10))
                .andExpect(jsonPath("$.createdAt").value("2026-12-14T12:00:00.123Z"))
                .andReturn();
        assertThat(body(result)).contains("\"price\":149.90");

        // persistido
        Product stored = mongoProductRepository.findById(id).orElseThrow();
        assertThat(stored.getPrice()).isEqualByComparingTo("149.90");
        assertThat(stored.getPrice().scale()).isEqualTo(2);
        assertThat(stored.getName()).isEqualTo("Teclado");
    }

    @Test
    void patchIgnoresExplicitNull() throws Exception {
        String id = newProduct("Teclado", "199.90");

        patchProduct(id, "{\"name\":null,\"stock\":3}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Teclado"))
                .andExpect(jsonPath("$.stock").value(3));
    }

    @Test
    void emptyPatchChangesNothing() throws Exception {
        String id = newProduct("Teclado", "199.90");

        MvcResult result = patchProduct(id, "{}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Teclado"))
                .andExpect(jsonPath("$.stock").value(10))
                .andReturn();
        assertThat(body(result)).contains("\"price\":199.90");
    }

    @Test
    void patchValidatesOnlyWhatWasSent() throws Exception {
        String id = newProduct("Teclado", "199.90");

        patchProduct(id, "{\"name\":\"   \",\"stock\":-1}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("One or more validation errors occurred."))
                .andExpect(jsonPath("$.detail").value("See the 'errors' field for details."))
                .andExpect(jsonPath("$.errors.name[0]").value("name must not be blank"))
                .andExpect(jsonPath("$.errors.stock[0]").value("stock must be greater than or equal to 0"))
                .andExpect(jsonPath("$.errors.price").doesNotExist())
                .andExpect(jsonPath("$.errors.sku").doesNotExist())
                .andExpect(jsonPath("$.correlationId").exists());

        patchProduct(id, "{\"sku\":\"\",\"price\":0}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.sku[0]").value("sku must not be blank"))
                .andExpect(jsonPath("$.errors.price[0]").value("price must be greater than 0"));

        // nada mudou
        Product stored = mongoProductRepository.findById(id).orElseThrow();
        assertThat(stored.getName()).isEqualTo("Teclado");
        assertThat(stored.getStock()).isEqualTo(10);
    }

    @Test
    void patchOfMissingProductIs404AfterValidation() throws Exception {
        patchProduct(MISSING_ID, "{\"stock\":1}")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Product not found"));

        // validação vem antes do 404
        patchProduct(MISSING_ID, "{\"stock\":-1}")
                .andExpect(status().isBadRequest());
    }

    @Test
    void patchWithoutApiKeyIs401() throws Exception {
        String id = newProduct("Teclado", "199.90");

        mvc.perform(patch("/api/products/{id}", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"price\":1}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.title").value("Unauthorized"))
                .andExpect(jsonPath("$.detail").value("Missing X-Api-Key header."));

        assertThat(mongoProductRepository.findById(id).orElseThrow().getPrice()).isEqualByComparingTo("199.90");
    }

    @Test
    void patchWithoutApiKeyAndInvalidBodyIs401InJava() throws Exception {
        // Diferença intencional da série: o interceptor roda antes do binding/@Valid. No .NET dá 400.
        mvc.perform(patch("/api/products/{id}", MISSING_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"stock\":-1}"))
                .andExpect(status().isUnauthorized());
    }

    // ------------------------------------------------------------------ CRUD ponta a ponta (mappers de escrita)

    @Test
    void postThenGetKeepsTheScaleAndFillsIdAndCreatedAt() throws Exception {
        MvcResult created = mvc.perform(post("/api/products")
                        .header("X-Api-Key", API_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Teclado\",\"sku\":\"KB-001\",\"price\":199.90,\"stock\":10}"))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andReturn();

        Map<?, ?> json = TREE.readValue(body(created), Map.class);
        String id = (String) json.get("id");
        assertThat(id).hasSize(24);
        assertThat((String) json.get("createdAt")).endsWith("Z");
        assertThat(body(created)).contains("\"price\":199.90");

        MvcResult fetched = mvc.perform(get("/api/products/{id}", id))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(body(fetched)).contains("\"price\":199.90");
        @SuppressWarnings("unchecked")
        Map<String, Object> product = TREE.readValue(body(fetched), Map.class);
        assertThat(product.keySet()).containsExactlyInAnyOrder("id", "name", "sku", "price", "stock", "createdAt");
    }
}
