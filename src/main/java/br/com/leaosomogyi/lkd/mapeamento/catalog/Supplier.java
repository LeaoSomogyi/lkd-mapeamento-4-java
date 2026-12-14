package br.com.leaosomogyi.lkd.mapeamento.catalog;

/** Objeto aninhado: vira {@code supplierName}/{@code supplierCountry} achatados no DTO. */
public record Supplier(String name, String country) {
}
