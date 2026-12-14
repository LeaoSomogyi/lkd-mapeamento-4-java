package br.com.leaosomogyi.lkd.mapeamento.dto;

/**
 * Enum do contrato HTTP (sai como {@code "LOW_STOCK"}: o Jackson 3 escreve o nome da constante).
 * Vem de {@link br.com.leaosomogyi.lkd.mapeamento.catalog.StockStatus} pelo {@code @ValueMapping}.
 */
public enum Availability {
    IN_STOCK,
    LOW_STOCK,
    OUT_OF_STOCK
}
