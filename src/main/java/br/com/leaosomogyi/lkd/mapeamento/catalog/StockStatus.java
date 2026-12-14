package br.com.leaosomogyi.lkd.mapeamento.catalog;

/**
 * Situação do estoque no domínio do catálogo. Os nomes NÃO batem com os do DTO
 * ({@link br.com.leaosomogyi.lkd.mapeamento.dto.Availability}): é o caso do {@code @ValueMapping}.
 */
public enum StockStatus {
    AVAILABLE,
    LOW,
    SOLD_OUT
}
