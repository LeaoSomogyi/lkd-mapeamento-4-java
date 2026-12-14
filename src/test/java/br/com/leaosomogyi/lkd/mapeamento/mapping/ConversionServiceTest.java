package br.com.leaosomogyi.lkd.mapeamento.mapping;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.springframework.core.convert.ConverterNotFoundException;
import org.springframework.core.convert.support.DefaultConversionService;

import br.com.leaosomogyi.lkd.mapeamento.domain.Product;
import br.com.leaosomogyi.lkd.mapeamento.dto.ProductCard;
import br.com.leaosomogyi.lkd.mapeamento.dto.ProductLabel;

/**
 * Peça 2, sem Spring Boot: o {@code ConversionService} é do Spring Framework (spring-core) e os mappers gerados
 * são {@code Converter} comuns.
 */
class ConversionServiceTest {

    private static Product product() {
        Product product = new Product("Teclado", "KB-001", new BigDecimal("199.90"), 10, Instant.now());
        product.setId("665f1c2e8a1b2c3d4e5f6a7b");
        return product;
    }

    /**
     * Sem os mappers, o conversion service padrão NÃO sabe converter: os DTOs não têm {@code from(Product)},
     * {@code of(Product)}, {@code valueOf(Product)} nem construtor que receba {@code Product}, então o
     * {@code ObjectToObjectConverter} não se aplica. Quem converte é o MapStruct, e só ele.
     */
    @Test
    void defaultConversionServiceCannotConvertOurDtos() {
        DefaultConversionService service = new DefaultConversionService();

        assertThat(service.canConvert(Product.class, ProductCard.class)).isFalse();
        assertThat(service.canConvert(Product.class, ProductLabel.class)).isFalse();
        assertThatThrownBy(() -> service.convert(product(), ProductCard.class))
                .isInstanceOf(ConverterNotFoundException.class);
    }

    /**
     * A pegadinha: basta um {@code static from(Product)} no DTO para o {@code ObjectToObjectConverter} converter
     * "sozinho", por reflection, passando por cima do MapStruct (e sem nenhuma checagem de compilação).
     */
    @Test
    void aStaticFactoryMethodMakesTheObjectToObjectConverterKickIn() {
        DefaultConversionService service = new DefaultConversionService();

        assertThat(service.canConvert(Product.class, CardWithFactory.class)).isTrue();
        assertThat(service.convert(product(), CardWithFactory.class))
                .isEqualTo(new CardWithFactory("Teclado"));
    }

    /** Registrar o mapper gerado é exatamente o que o Spring Boot faz com cada bean {@code Converter}. */
    @Test
    void registeringTheGeneratedMapperIsEnough() {
        DefaultConversionService service = new DefaultConversionService();
        service.addConverter(new ProductCardMapperImpl());
        service.addConverter(new ProductLabelMapperImpl());

        assertThat(service.convert(product(), ProductCard.class))
                .isEqualTo(new ProductCard("665f1c2e8a1b2c3d4e5f6a7b", "Teclado", new BigDecimal("199.90")));
        assertThat(service.convert(product(), ProductLabel.class))
                .isEqualTo(new ProductLabel("KB-001", "KB-001 | Teclado | 199.90"));
    }

    /** DTO "errado" de propósito, só para o teste: NÃO faça isso nos DTOs da aplicação. */
    public record CardWithFactory(String title) {
        public static CardWithFactory from(Product product) {
            return new CardWithFactory(product.getName());
        }
    }
}
