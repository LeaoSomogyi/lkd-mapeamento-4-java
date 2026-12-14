package br.com.leaosomogyi.lkd.mapeamento.dto;

import java.math.BigDecimal;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Shape {@code card} (peça 2) e item de {@code GET /api/products/cards} (peça 3): {@code {"id","title","price"}}.
 * <p>
 * {@code title} vem de {@code Product.name} ({@code ProductCardMapper}). ATENÇÃO: a projeção do Mongo de
 * {@code /cards} é escrita À MÃO ({@code MongoProductRepository.cardsQuery}); um componente novo aqui exige
 * atualizar a projeção. O {@code ProductCardProjectionTest} trava os dois juntos.
 */
public record ProductCard(
        @Schema(example = "665f1c2e8a1b2c3d4e5f6a7b") String id,
        @Schema(example = "Teclado") String title,
        @Schema(example = "199.90") BigDecimal price) {
}
