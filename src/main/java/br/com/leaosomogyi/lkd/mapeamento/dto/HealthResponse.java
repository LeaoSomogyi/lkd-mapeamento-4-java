package br.com.leaosomogyi.lkd.mapeamento.dto;

/** {@code GET /health}: {@code {"status":"UP","stack":"spring-boot-4"}} (o k6 usa o {@code stack} no nome do arquivo). */
public record HealthResponse(String status, String stack) {
}
