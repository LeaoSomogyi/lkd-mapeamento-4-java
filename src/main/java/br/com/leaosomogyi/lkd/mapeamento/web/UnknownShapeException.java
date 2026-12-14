package br.com.leaosomogyi.lkd.mapeamento.web;

import java.util.List;

/**
 * Peça 2: {@code GET /api/products/{id}?shape=xml}. Vira 400 "Unknown shape" no {@link GlobalExceptionHandler},
 * com a lista {@code allowed} (ordem alfabética) na extensão do ProblemDetail.
 */
public class UnknownShapeException extends RuntimeException {

    private final transient List<String> allowed;

    public UnknownShapeException(String shape, List<String> allowed) {
        super("Shape '" + shape + "' is not supported. Use one of: " + String.join(", ", allowed) + ".");
        this.allowed = List.copyOf(allowed);
    }

    public List<String> getAllowed() {
        return allowed;
    }
}
