package br.com.leaosomogyi.lkd.mapeamento.config;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;

import br.com.leaosomogyi.lkd.mapeamento.AbstractApplicationTest;

/**
 * Swagger/OpenAPI. {@code @SpringBootTest} (via {@link AbstractApplicationTest}) porque o slice
 * {@code @WebMvcTest} não carrega as auto-configurações do springdoc (lição do post #1).
 * <p>
 * Lição do post #3: conferir o schema contra a resposta real. Os DTOs são records comuns (o MapStruct não mexe
 * neles), então o springdoc vê os MESMOS nomes que o Jackson escreve: {@code title} no card, {@code supplierName}
 * no showcase.
 */
class OpenApiTest extends AbstractApplicationTest {

    @Test
    void documentIsPublicAndDescribesTheApi() throws Exception {
        mvc.perform(get("/openapi/v1.json"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("lkd-mapeamento-4-java"))
                .andExpect(jsonPath("$.info.version").value("v1"))
                .andExpect(jsonPath("$.info.description",
                        containsString("https://github.com/LeaoSomogyi/lkd-mapeamento-4-net")))
                .andExpect(jsonPath("$.components.securitySchemes.ApiKey.type").value("apiKey"))
                .andExpect(jsonPath("$.components.securitySchemes.ApiKey.in").value("header"))
                .andExpect(jsonPath("$.components.securitySchemes.ApiKey.name").value("X-Api-Key"))
                .andExpect(jsonPath("$.components.schemas.ProductRequest.properties.name.example").value("Teclado"))
                .andExpect(jsonPath("$.components.schemas.ProductRequest.properties.price.example").value(199.9))
                .andExpect(jsonPath("$.paths['/api/products'].post.responses", hasKey("201")))
                .andExpect(jsonPath("$.paths['/api/products'].post.responses", not(hasKey("200"))))
                .andExpect(jsonPath("$.paths['/api/products/{id}'].delete.responses", hasKey("204")))
                .andExpect(jsonPath("$.paths['/api/products/{id}'].patch").exists())
                .andExpect(jsonPath("$.paths['/api/products/cards'].get").exists())
                .andExpect(jsonPath("$.paths['/api/mapping/showcase'].get").exists());
    }

    @Test
    void schemasUseTheDtoNames() throws Exception {
        mvc.perform(get("/openapi/v1.json"))
                .andExpect(jsonPath("$.components.schemas.ProductCard.properties", hasKey("title")))
                .andExpect(jsonPath("$.components.schemas.ProductCard.properties", not(hasKey("name"))))
                .andExpect(jsonPath("$.components.schemas.ProductLabel.properties", hasKey("text")))
                .andExpect(jsonPath("$.components.schemas.CatalogEntryView.properties", hasKey("supplierName")))
                .andExpect(jsonPath("$.components.schemas.CatalogEntryView.properties", hasKey("totalStock")))
                .andExpect(jsonPath("$.components.schemas.CatalogEntryView.properties", not(hasKey("internalCode"))))
                .andExpect(jsonPath("$.components.schemas.ProductPatch.properties", hasKey("price")));
    }

    @Test
    void diagnosticsAreDocumentedUnderTheirOwnTagWithoutAuth() throws Exception {
        mvc.perform(get("/openapi/v1.json"))
                .andExpect(jsonPath("$.paths['/api/diagnostics/memory'].get.tags[0]").value("Diagnostics"))
                .andExpect(jsonPath("$.paths['/api/diagnostics/mapping-cost'].get.tags[0]").value("Diagnostics"))
                .andExpect(jsonPath("$.paths['/api/diagnostics/mapping-cost'].get.parameters[?(@.name == 'iterations')]").exists())
                .andExpect(jsonPath("$.paths['/api/diagnostics/memory'].get.security").doesNotExist())
                .andExpect(jsonPath("$.components.schemas.MemorySnapshot.properties", hasKey("rssBytes")))
                .andExpect(jsonPath("$.components.schemas.MappingCost.properties", hasKey("bytesPerOp")));
    }

    @Test
    void shapeParameterIsDocumented() throws Exception {
        mvc.perform(get("/openapi/v1.json"))
                .andExpect(jsonPath("$.paths['/api/products/{id}'].get.parameters[?(@.name == 'shape')]").exists());
    }

    @Test
    void onlyWriteOperationsRequireTheApiKey() throws Exception {
        mvc.perform(get("/openapi/v1.json"))
                .andExpect(jsonPath("$.security").doesNotExist())
                .andExpect(jsonPath("$.paths['/api/products'].post.security[0]", hasKey("ApiKey")))
                .andExpect(jsonPath("$.paths['/api/products/{id}'].put.security[0]", hasKey("ApiKey")))
                .andExpect(jsonPath("$.paths['/api/products/{id}'].patch.security[0]", hasKey("ApiKey")))
                .andExpect(jsonPath("$.paths['/api/products/{id}'].delete.security[0]", hasKey("ApiKey")))
                .andExpect(jsonPath("$.paths['/api/products'].get.security").doesNotExist())
                .andExpect(jsonPath("$.paths['/api/products/{id}'].get.security").doesNotExist())
                .andExpect(jsonPath("$.paths['/api/mapping/showcase'].get.security").doesNotExist())
                .andExpect(jsonPath("$.paths['/health'].get.security").doesNotExist());
    }

    @Test
    void swaggerRedirectsToTheUi() throws Exception {
        mvc.perform(get("/swagger"))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/swagger-ui/index.html"));
    }
}
