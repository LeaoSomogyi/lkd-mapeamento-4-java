package br.com.leaosomogyi.lkd.mapeamento.dto;

import java.math.BigDecimal;
import java.time.Instant;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Representação JSON de um produto (shape {@code detail}, o padrão):
 * {@code { "id", "name", "sku", "price", "stock", "createdAt" }}.
 * <p>
 * Sem {@code static from(Product)}, de propósito: quem cria este DTO é o {@code ProductResponseMapper} (MapStruct).
 * Um factory method aqui faria o {@code ObjectToObjectConverter} do Spring converter "sozinho" (pegadinha da peça 2).
 */
public record ProductResponse(
        @Schema(example = "665f1c2e8a1b2c3d4e5f6a7b") String id,
        @Schema(example = "Teclado") String name,
        @Schema(example = "KB-001") String sku,
        @Schema(example = "199.90") BigDecimal price,
        @Schema(example = "10") int stock,
        Instant createdAt) {
}
