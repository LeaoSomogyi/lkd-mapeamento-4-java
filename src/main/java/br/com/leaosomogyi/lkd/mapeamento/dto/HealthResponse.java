package br.com.leaosomogyi.lkd.mapeamento.dto;

/**
 * {@code GET /health}: {@code {"status":"UP","stack":"spring-boot-4","mapper":"mapstruct"}} (o k6 usa o {@code stack}
 * no nome do arquivo; o {@code mapper} diz qual mapeador está ativo, porque no .NET ele é configurável).
 */
public record HealthResponse(String status, String stack, String mapper) {
}
