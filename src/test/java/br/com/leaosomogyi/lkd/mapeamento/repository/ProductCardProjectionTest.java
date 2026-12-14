package br.com.leaosomogyi.lkd.mapeamento.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.springframework.beans.BeanWrapper;
import org.springframework.beans.BeanWrapperImpl;
import org.springframework.data.mongodb.core.query.Query;

import br.com.leaosomogyi.lkd.mapeamento.domain.Product;
import br.com.leaosomogyi.lkd.mapeamento.dto.ProductCard;
import br.com.leaosomogyi.lkd.mapeamento.mapping.ProductCardMapper;
import br.com.leaosomogyi.lkd.mapeamento.mapping.ProductCardMapperImpl;

/**
 * Peça 3 (à mão no Spring): trava JUNTOS o {@link ProductCard}, o {@link ProductCardMapper} e a projeção escrita à
 * mão em {@link MongoProductRepository#cardsQuery(int)}.
 * <p>
 * Equivalente .NET: um teste que imprime a MQL do {@code ProjectToCard} gerado pelo Mapperly (lá a projeção
 * nasce do mapper; aqui ela é mantida à mão e o teste é a rede de segurança).
 */
class ProductCardProjectionTest {

    /**
     * Componente do card → campo do documento, quando o nome muda. ESPELHA o
     * {@code @Mapping(target = "title", source = "name")} do {@link ProductCardMapper} (as anotações do MapStruct
     * têm retenção CLASS e não são lidas em runtime; por isso a constante, e por isso o teste de ida e volta abaixo).
     */
    private static final Map<String, String> CARD_TO_DOCUMENT = Map.of("title", "name");

    private final ProductCardMapper cardMapper = new ProductCardMapperImpl();

    /** O print do post: o que o Spring manda para o Mongo. */
    @Test
    void cardsQueryAsksOnlyForNameAndPrice() {
        Query query = MongoProductRepository.cardsQuery(10);
        Document fields = query.getFieldsObject();

        assertThat(new HashMap<>(fields)).isEqualTo(Map.of("name", 1, "price", 1));
        assertThat(new HashMap<>(query.getSortObject())).isEqualTo(Map.of("_id", 1));
        assertThat(query.getLimit()).isEqualTo(10);
    }

    /** Cada componente do record (menos {@code id}, que o Mongo sempre devolve) tem o seu campo na projeção. */
    @Test
    void projectionCoversEveryCardComponent() {
        Set<String> expected = Arrays.stream(ProductCard.class.getRecordComponents())
                .map(component -> component.getName())
                .filter(name -> !name.equals("id"))
                .map(name -> CARD_TO_DOCUMENT.getOrDefault(name, name))
                .collect(Collectors.toSet());

        assertThat(MongoProductRepository.cardsQuery(1).getFieldsObject().keySet())
                .containsExactlyInAnyOrderElementsOf(expected);
    }

    /**
     * Ida e volta: um {@code Product} PARCIAL, só com o que a projeção traz, precisa virar o MESMO card que o
     * produto completo. Se alguém fizer o card ler {@code sku} (no mapper) sem incluir {@code sku} na projeção,
     * o card parcial sai com {@code null} e este teste quebra.
     */
    @Test
    void partialProductFromTheProjectionMapsToTheSameCard() {
        Product full = new Product("Teclado", "KB-001", new BigDecimal("199.90"), 10, Instant.now());
        full.setId("665f1c2e8a1b2c3d4e5f6a7b");

        Product partial = new Product();
        partial.setId(full.getId());                                  // _id vem sempre
        BeanWrapper source = new BeanWrapperImpl(full);
        BeanWrapper target = new BeanWrapperImpl(partial);
        for (String field : MongoProductRepository.cardsQuery(1).getFieldsObject().keySet()) {
            target.setPropertyValue(field, source.getPropertyValue(field));
        }

        assertThat(cardMapper.convert(partial)).isEqualTo(cardMapper.convert(full));
    }
}
