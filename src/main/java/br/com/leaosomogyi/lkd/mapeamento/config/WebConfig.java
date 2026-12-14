package br.com.leaosomogyi.lkd.mapeamento.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import br.com.leaosomogyi.lkd.mapeamento.web.ApiKeyInterceptor;

/**
 * Registro do {@link ApiKeyInterceptor} em {@code /api/products/**} (ele mesmo decide: só POST/PUT/PATCH/DELETE
 * exigem a chave). {@code /api/mapping/**}, {@code /api/diagnostics/**}, {@code /health}, {@code /swagger*} e {@code /openapi/**} ficam livres.
 */
@Configuration(proxyBeanMethods = false)
public class WebConfig implements WebMvcConfigurer {

    private final ApiKeyInterceptor apiKeyInterceptor;

    public WebConfig(ApiKeyInterceptor apiKeyInterceptor) {
        this.apiKeyInterceptor = apiKeyInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(apiKeyInterceptor).addPathPatterns("/api/products/**");
    }
}
