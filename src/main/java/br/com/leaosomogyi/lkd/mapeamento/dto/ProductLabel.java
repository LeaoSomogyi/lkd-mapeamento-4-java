package br.com.leaosomogyi.lkd.mapeamento.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/** Shape {@code label} (peça 2): {@code {"sku":"KB-001","text":"KB-001 | Teclado | 199.90"}}. */
public record ProductLabel(
        @Schema(example = "KB-001") String sku,
        @Schema(example = "KB-001 | Teclado | 199.90") String text) {
}
