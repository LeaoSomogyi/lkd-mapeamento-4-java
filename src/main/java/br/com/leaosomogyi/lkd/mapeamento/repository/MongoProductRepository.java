package br.com.leaosomogyi.lkd.mapeamento.repository;

import java.util.List;
import java.util.Optional;

import org.bson.types.ObjectId;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Repository;

import br.com.leaosomogyi.lkd.mapeamento.domain.Product;
import br.com.leaosomogyi.lkd.mapeamento.dto.ProductCard;
import br.com.leaosomogyi.lkd.mapeamento.mapping.ProductCardMapper;

/**
 * O repository "de verdade", com {@link MongoTemplate}.
 * <p>
 * Nome explícito ({@code "mongoProductRepository"}): é por ele que os testes trocam este bean por um fake
 * em memória ({@code @TestBean}).
 */
@Repository("mongoProductRepository")
public class MongoProductRepository implements ProductRepository {

    private static final Sort BY_ID = Sort.by(Sort.Direction.ASC, "_id");

    private final MongoTemplate mongoTemplate;
    private final ProductCardMapper cardMapper;

    public MongoProductRepository(MongoTemplate mongoTemplate, ProductCardMapper cardMapper) {
        this.mongoTemplate = mongoTemplate;
        this.cardMapper = cardMapper;
    }

    @Override
    public List<Product> findAll() {
        return mongoTemplate.find(new Query().with(BY_ID), Product.class);
    }

    @Override
    public Optional<Product> findById(String id) {
        if (!isValid(id)) {
            return Optional.empty();
        }
        return Optional.ofNullable(mongoTemplate.findById(id, Product.class));
    }

    @Override
    public Product insert(Product product) {
        return mongoTemplate.insert(product);
    }

    @Override
    public boolean update(Product product) {
        if (!isValid(product.getId()) || !mongoTemplate.exists(byId(product.getId()), Product.class)) {
            return false;
        }
        mongoTemplate.save(product);
        return true;
    }

    @Override
    public boolean deleteById(String id) {
        if (!isValid(id)) {
            return false;
        }
        return mongoTemplate.remove(byId(id), Product.class).getDeletedCount() > 0;
    }

    /**
     * Peça 3 (à mão no Spring). O MapStruct não gera projeção: a lista de campos abaixo é escrita à mão e
     * PRECISA bater com o {@link ProductCardMapper} ({@code title} ← {@code name}, {@code price}, {@code id}).
     * Esquecer um campo novo do card aqui não dá erro: dá {@code null} na resposta. Por isso o
     * {@code ProductCardProjectionTest} trava DTO + mapper + projeção.
     * <p>
     * Por que não {@code mongoTemplate.query(Product.class).as(ProductCard.class)}? A projeção por DTO do Spring
     * Data casa por NOME de propriedade: ela procuraria um campo {@code title} no documento e não sabe que ele
     * vem de {@code name} (a regra está no {@code @Mapping} do MapStruct, que o Spring Data não lê).
     */
    static Query cardsQuery(int limit) {
        Query q = new Query().with(Sort.by(Sort.Direction.ASC, "_id")).limit(limit);
        q.fields().include("name").include("price"); // _id vem por padrão
        return q;
    }

    /**
     * O {@code Product} volta PARCIAL ({@code sku}/{@code createdAt} null, {@code stock} 0), e tudo bem: o
     * {@code ProductCardMapper} só lê {@code id}, {@code name} e {@code price}.
     */
    @Override
    public List<ProductCard> findCards(int limit) {
        return mongoTemplate.find(cardsQuery(limit), Product.class).stream().map(cardMapper::convert).toList();
    }

    private static boolean isValid(String id) {
        return id != null && ObjectId.isValid(id);
    }

    /** O mapeador converte o String (24 hex) para ObjectId porque o campo é o {@code @Id}. */
    private static Query byId(String id) {
        return new Query(Criteria.where("id").is(id));
    }
}
