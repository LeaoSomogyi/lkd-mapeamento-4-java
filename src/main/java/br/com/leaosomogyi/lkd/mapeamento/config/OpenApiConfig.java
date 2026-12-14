package br.com.leaosomogyi.lkd.mapeamento.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import br.com.leaosomogyi.lkd.mapeamento.web.ApiKeyInterceptor;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;

/**
 * Metadados do documento OpenAPI ({@code /openapi/v1.json}), exibido no Swagger UI ({@code /swagger}).
 * <p>
 * O esquema {@code ApiKey} é só DECLARADO aqui, sem requisito global: quem exige a chave são as
 * operações de escrita, marcadas com {@code @SecurityRequirement} no controller. Quem de fato barra a
 * requisição continua sendo o {@link ApiKeyInterceptor}.
 */
@Configuration(proxyBeanMethods = false)
public class OpenApiConfig {

    /** Nome do esquema de segurança referenciado pelo {@code @SecurityRequirement}. */
    public static final String API_KEY_SCHEME = "ApiKey";

    @Bean
    public OpenAPI openApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("lkd-mapeamento-4-java")
                        .version("v1")
                        .description("""
                                Mapeamento de objetos no Spring Boot 4 com MapStruct (código gerado em tempo de compilação): \
                                post #4 da série "ASP.NET Core vs Spring Boot". \
                                Mesmo contrato HTTP do repo irmão em .NET (Mapperly): \
                                [lkd-mapeamento-4-net](https://github.com/LeaoSomogyi/lkd-mapeamento-4-net)."""))
                .components(new Components()
                        .addSecuritySchemes(API_KEY_SCHEME, new SecurityScheme()
                                .type(SecurityScheme.Type.APIKEY)
                                .in(SecurityScheme.In.HEADER)
                                .name(ApiKeyInterceptor.HEADER)
                                .description("Chave exigida em POST/PUT/PATCH/DELETE. No Docker Compose: lkd-demo-key.")));
    }
}
