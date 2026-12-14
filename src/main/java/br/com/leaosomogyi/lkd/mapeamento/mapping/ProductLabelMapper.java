package br.com.leaosomogyi.lkd.mapeamento.mapping;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.springframework.core.convert.converter.Converter;

import br.com.leaosomogyi.lkd.mapeamento.domain.Product;
import br.com.leaosomogyi.lkd.mapeamento.dto.ProductLabel;

/**
 * {@code Product} → {@link ProductLabel}: shape {@code label} (peça 2),
 * {@code {"sku":"KB-001","text":"KB-001 | Teclado | 199.90"}}.
 * <p>
 * {@code text} não existe na origem: vem de uma {@code expression} que chama o método default abaixo. O texto da
 * expression é copiado para o código gerado (o nome {@code product} é o do parâmetro de {@link #convert}).
 * Equivalente Mapperly: {@code [MapPropertyFromSource(nameof(ProductLabel.Text), Use = nameof(LabelText))]}.
 */
@Mapper(config = LkdMapperConfig.class)
public interface ProductLabelMapper extends Converter<Product, ProductLabel> {

    @Override
    @Mapping(target = "text", expression = "java(labelText(product))")
    ProductLabel convert(Product product);

    /**
     * {@code toPlainString()} mantém a escala ({@code 199.90}, não {@code 199.9}) e nunca usa notação
     * científica. Não depende de {@code Locale} (sempre ponto decimal).
     */
    default String labelText(Product product) {
        return product.getSku() + " | " + product.getName() + " | " + product.getPrice().toPlainString();
    }
}
