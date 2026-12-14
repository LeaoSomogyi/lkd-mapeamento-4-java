package br.com.leaosomogyi.lkd.mapeamento.dto;

/**
 * Peça 6: {@code GET /api/diagnostics/mapping-cost?iterations=N}.
 * {@code {"mapper":"mapstruct","iterations":1000,"bytesPerOp":123.4,"nsPerOp":456.7,"checksum":7000}}.
 *
 * @param bytesPerOp bytes alocados pela thread por mapeamento (1 casa decimal)
 * @param nsPerOp    nanossegundos por mapeamento (1 casa decimal)
 * @param checksum   soma dos {@code totalStock} das views (7 × N): prova que o trabalho aconteceu
 */
public record MappingCost(String mapper, int iterations, double bytesPerOp, double nsPerOp, long checksum) {
}
