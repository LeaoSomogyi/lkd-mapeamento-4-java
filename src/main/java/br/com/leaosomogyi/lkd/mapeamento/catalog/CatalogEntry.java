package br.com.leaosomogyi.lkd.mapeamento.catalog;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Domínio do showcase (peça 1), imutável e sem Mongo. Tem de propósito tudo o que dá trabalho num mapeamento:
 * nome diferente ({@code name}), objeto aninhado ({@code supplier}), enum com outros nomes ({@code status}),
 * data ({@code releaseDate}), lista aninhada ({@code variants}) e um campo que NÃO pode sair na API
 * ({@code internalCode}).
 */
public record CatalogEntry(
        String id,
        String name,
        String sku,
        BigDecimal price,
        StockStatus status,
        LocalDate releaseDate,
        Supplier supplier,
        String internalCode,
        List<Variant> variants) {
}
