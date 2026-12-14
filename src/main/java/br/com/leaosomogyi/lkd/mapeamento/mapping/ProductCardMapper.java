package br.com.leaosomogyi.lkd.mapeamento.mapping;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.springframework.core.convert.converter.Converter;

import br.com.leaosomogyi.lkd.mapeamento.domain.Product;
import br.com.leaosomogyi.lkd.mapeamento.dto.ProductCard;

/**
 * {@code Product} → {@link ProductCard} ({@code {"id","title","price"}}): shape {@code card} (peça 2) e itens de
 * {@code GET /api/products/cards} (peça 3).
 * <p>
 * Peça 3: o MapStruct mapeia objetos em MEMÓRIA, não gera projeção para o banco. A projeção do {@code /cards}
 * ({@code name} e {@code price}) está escrita à mão em {@code MongoProductRepository.cardsQuery} e PRECISA
 * bater com as regras daqui ({@code title} ← {@code name}). O {@code ProductCardProjectionTest} trava os dois.
 */
@Mapper(config = LkdMapperConfig.class)
public interface ProductCardMapper extends Converter<Product, ProductCard> {

    @Override
    @Mapping(target = "title", source = "name")
    ProductCard convert(Product source);
}
