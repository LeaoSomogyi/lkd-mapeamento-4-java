package br.com.leaosomogyi.lkd.mapeamento.mapping;

import org.mapstruct.Mapper;
import org.springframework.core.convert.converter.Converter;

import br.com.leaosomogyi.lkd.mapeamento.domain.Product;
import br.com.leaosomogyi.lkd.mapeamento.dto.ProductResponse;

/**
 * {@code Product} → {@link ProductResponse} (shape {@code detail}). Mesmos nomes dos dois lados: nenhuma regra.
 * <p>
 * Estende o {@link Converter} do Spring: o {@code ProductResponseMapperImpl} gerado é um bean {@code Converter}
 * e o Spring Boot o registra SOZINHO no {@code mvcConversionService} (peça 2). O service também o usa
 * diretamente ({@code convert(product)}, tipado).
 * <p>
 * Um mapper por destino: uma interface Java não pode estender {@code Converter<Product, A>} e
 * {@code Converter<Product, B>} ao mesmo tempo (mesma interface genérica com argumentos diferentes).
 */
@Mapper(config = LkdMapperConfig.class)
public interface ProductResponseMapper extends Converter<Product, ProductResponse> {

    @Override
    ProductResponse convert(Product source);
}
