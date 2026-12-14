package br.com.leaosomogyi.lkd.mapeamento.mapping;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;

import org.junit.jupiter.api.Test;

import br.com.leaosomogyi.lkd.mapeamento.domain.Product;
import br.com.leaosomogyi.lkd.mapeamento.dto.ProductCard;
import br.com.leaosomogyi.lkd.mapeamento.dto.ProductLabel;
import br.com.leaosomogyi.lkd.mapeamento.dto.ProductPatch;
import br.com.leaosomogyi.lkd.mapeamento.dto.ProductRequest;
import br.com.leaosomogyi.lkd.mapeamento.dto.ProductResponse;

/** Mappers de produto, sem Spring (os {@code *MapperImpl} gerados, instanciados com {@code new}). */
class ProductMapperTest {

    private static final Instant CREATED_AT = Instant.parse("2026-12-14T12:00:00.123Z");
    private static final String ID = "665f1c2e8a1b2c3d4e5f6a7b";

    private final ProductMapper productMapper = new ProductMapperImpl();
    private final ProductResponseMapper responseMapper = new ProductResponseMapperImpl();
    private final ProductCardMapper cardMapper = new ProductCardMapperImpl();
    private final ProductLabelMapper labelMapper = new ProductLabelMapperImpl();

    private static Product product() {
        Product product = new Product("Teclado", "KB-001", new BigDecimal("199.90"), 10, CREATED_AT);
        product.setId(ID);
        return product;
    }

    // ------------------------------------------------------------------ Peça 4: PATCH

    @Test
    void patchWithOnlyPriceKeepsTheRest() {
        Product product = product();

        productMapper.applyPatch(new ProductPatch(null, null, new BigDecimal("149.90"), null), product);

        assertThat(product.getPrice()).isEqualTo(new BigDecimal("149.90"));
        assertThat(product.getName()).isEqualTo("Teclado");
        assertThat(product.getSku()).isEqualTo("KB-001");
        assertThat(product.getStock()).isEqualTo(10);              // Integer null NÃO virou 0
        assertThat(product.getId()).isEqualTo(ID);
        assertThat(product.getCreatedAt()).isEqualTo(CREATED_AT);
    }

    @Test
    void nullPriceDoesNotEraseThePrice() {
        Product product = product();

        productMapper.applyPatch(new ProductPatch("Mouse", null, null, 0), product);

        assertThat(product.getName()).isEqualTo("Mouse");
        assertThat(product.getPrice()).isEqualTo(new BigDecimal("199.90"));
        assertThat(product.getStock()).isZero();                    // 0 explícito é valor, não "ausente"
    }

    @Test
    void emptyPatchChangesNothing() {
        Product product = product();

        productMapper.applyPatch(new ProductPatch(null, null, null, null), product);

        assertThat(responseMapper.convert(product)).isEqualTo(responseMapper.convert(product()));
    }

    // ------------------------------------------------------------------ POST / PUT

    @Test
    void requestToEntityLeavesIdAndCreatedAtToTheService() {
        Product product = productMapper.toEntity(new ProductRequest("Teclado", "KB-001", new BigDecimal("199.90"), 10));

        assertThat(product.getId()).isNull();
        assertThat(product.getCreatedAt()).isNull();
        assertThat(product.getName()).isEqualTo("Teclado");
        assertThat(product.getSku()).isEqualTo("KB-001");
        assertThat(product.getPrice()).isEqualTo(new BigDecimal("199.90"));
        assertThat(product.getStock()).isEqualTo(10);
    }

    @Test
    void putKeepsIdAndCreatedAt() {
        Product product = product();

        productMapper.updateFromRequest(new ProductRequest("Mouse", "MS-001", new BigDecimal("89.90"), 3), product);

        assertThat(product.getId()).isEqualTo(ID);
        assertThat(product.getCreatedAt()).isEqualTo(CREATED_AT);
        assertThat(product.getName()).isEqualTo("Mouse");
        assertThat(product.getSku()).isEqualTo("MS-001");
        assertThat(product.getPrice()).isEqualTo(new BigDecimal("89.90"));
        assertThat(product.getStock()).isEqualTo(3);
    }

    // ------------------------------------------------------------------ Shapes

    @Test
    void responseHasTheSixFields() {
        assertThat(responseMapper.convert(product())).isEqualTo(
                new ProductResponse(ID, "Teclado", "KB-001", new BigDecimal("199.90"), 10, CREATED_AT));
    }

    @Test
    void cardRenamesNameToTitle() {
        assertThat(cardMapper.convert(product()))
                .isEqualTo(new ProductCard(ID, "Teclado", new BigDecimal("199.90")));
    }

    @Test
    void labelKeepsTheScaleAndUsesAPoint() {
        assertThat(labelMapper.convert(product()))
                .isEqualTo(new ProductLabel("KB-001", "KB-001 | Teclado | 199.90"));

        Product round = product();
        round.setPrice(new BigDecimal("1E+3"));                     // toString() daria "1E+3"
        assertThat(labelMapper.convert(round).text()).isEqualTo("KB-001 | Teclado | 1000");
    }
}
