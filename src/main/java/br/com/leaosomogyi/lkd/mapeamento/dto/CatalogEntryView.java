package br.com.leaosomogyi.lkd.mapeamento.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * DTO do showcase ({@code GET /api/mapping/showcase}). Cada componente é preenchido pelo
 * {@code CatalogEntryMapperImpl}, gerado pelo MapStruct a partir das regras de
 * {@link br.com.leaosomogyi.lkd.mapeamento.mapping.CatalogEntryMapper}.
 * <p>
 * "Quebre o build de propósito": adicione um componente (ex.: {@code String color}) e rode {@code mvn compile}.
 * Com {@code unmappedTargetPolicy = ERROR}, o MapStruct recusa: {@code Unmapped target property: "color".}
 */
public record CatalogEntryView(
        String id,
        String title,
        String sku,
        BigDecimal price,
        Availability availability,
        String releaseDate,
        String supplierName,
        String supplierCountry,
        int totalStock,
        List<VariantView> variants) {
}
