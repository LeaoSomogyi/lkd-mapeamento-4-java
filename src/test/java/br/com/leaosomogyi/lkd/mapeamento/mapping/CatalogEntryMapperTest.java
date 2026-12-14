package br.com.leaosomogyi.lkd.mapeamento.mapping;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

import br.com.leaosomogyi.lkd.mapeamento.catalog.CatalogEntry;
import br.com.leaosomogyi.lkd.mapeamento.catalog.StockStatus;
import br.com.leaosomogyi.lkd.mapeamento.catalog.Supplier;
import br.com.leaosomogyi.lkd.mapeamento.catalog.Variant;
import br.com.leaosomogyi.lkd.mapeamento.dto.Availability;
import br.com.leaosomogyi.lkd.mapeamento.dto.CatalogEntryView;
import br.com.leaosomogyi.lkd.mapeamento.dto.VariantView;
import br.com.leaosomogyi.lkd.mapeamento.service.CatalogService;

/**
 * Peça 1, sem Spring: o {@code CatalogEntryMapperImpl} gerado é uma classe Java comum.
 * <p>
 * Instanciado com {@code new}. O {@code Mappers.getMapper(...)} do MapStruct também funcionaria AQUI (o mapper
 * não usa outros, então o Impl tem construtor sem argumentos), mas com {@code componentModel = SPRING} +
 * {@code injectionStrategy = CONSTRUCTOR} e algum {@code uses = ...}, o Impl passa a exigir os outros mappers no
 * construtor e o {@code getMapper} quebra. O {@code new} deixa a dependência explícita nos dois casos.
 */
class CatalogEntryMapperTest {

    private final CatalogEntryMapper mapper = new CatalogEntryMapperImpl();

    @Test
    void showcaseEntryFollowsEveryRule() {
        CatalogEntryView view = mapper.toView(CatalogService.SHOWCASE_ENTRY);

        assertThat(view).isEqualTo(new CatalogEntryView(
                "665f1c2e8a1b2c3d4e5f6a7b",
                "Teclado mecânico",                 // name -> title
                "KB-001",
                new BigDecimal("199.90"),
                Availability.LOW_STOCK,             // LOW -> LOW_STOCK (@ValueMapping)
                "2026-12-15",                       // LocalDate -> String (dateFormat)
                "ACME Periféricos Ltda",            // supplier.name -> supplierName (explícito)
                "BR",                               // supplier.country -> supplierCountry
                7,                                  // 5 + 2 (qualifiedByName = "sumStock")
                List.of(new VariantView("preto", 5), new VariantView("branco", 2))));
        assertThat(view.price().scale()).isEqualTo(2);
    }

    @Test
    void everyEnumConstantHasATarget() {
        assertThat(mapper.toAvailability(StockStatus.AVAILABLE)).isEqualTo(Availability.IN_STOCK);
        assertThat(mapper.toAvailability(StockStatus.LOW)).isEqualTo(Availability.LOW_STOCK);
        assertThat(mapper.toAvailability(StockStatus.SOLD_OUT)).isEqualTo(Availability.OUT_OF_STOCK);
    }

    @Test
    void dateFormatDoesNotDependOnTheDefaultLocale() {
        java.util.Locale previous = java.util.Locale.getDefault();
        try {
            java.util.Locale.setDefault(java.util.Locale.forLanguageTag("pt-BR"));
            CatalogEntry entry = new CatalogEntry("1", "x", "s", BigDecimal.ONE, StockStatus.AVAILABLE,
                    LocalDate.of(2026, 1, 5), new Supplier("n", "c"), "i", List.of());
            assertThat(mapper.toView(entry).releaseDate()).isEqualTo("2026-01-05");
        } finally {
            java.util.Locale.setDefault(previous);
        }
    }

    @Test
    void emptyVariantsSumToZero() {
        CatalogEntry entry = new CatalogEntry("1", "x", "s", BigDecimal.ONE, StockStatus.SOLD_OUT,
                LocalDate.of(2026, 1, 5), new Supplier("n", "c"), "i", List.of());

        CatalogEntryView view = mapper.toView(entry);

        assertThat(view.totalStock()).isZero();
        assertThat(view.variants()).isEmpty();
        assertThat(view.availability()).isEqualTo(Availability.OUT_OF_STOCK);
    }

    @Test
    void nestedListUsesTheItemMapper() {
        assertThat(mapper.toView(new Variant("azul", 9))).isEqualTo(new VariantView("azul", 9));
    }
}
