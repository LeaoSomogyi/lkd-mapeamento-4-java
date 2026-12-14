package br.com.leaosomogyi.lkd.mapeamento.repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentSkipListMap;

import org.bson.types.ObjectId;

import br.com.leaosomogyi.lkd.mapeamento.domain.Product;
import br.com.leaosomogyi.lkd.mapeamento.dto.ProductCard;
import br.com.leaosomogyi.lkd.mapeamento.mapping.ProductCardMapper;
import br.com.leaosomogyi.lkd.mapeamento.mapping.ProductCardMapperImpl;

/**
 * Fake em memória que substitui o {@code mongoProductRepository} nos testes {@code @SpringBootTest}.
 * <p>
 * Ordenado por id (ObjectId em hex cresce com o tempo, como o {@code _id} do Mongo). O {@link #findCards(int)}
 * usa o MESMO mapper gerado da produção: {@code new ProductCardMapperImpl()} (classe comum, construtor sem
 * argumentos porque o mapper não depende de nenhum outro). O {@code @TestBean} cria o fake por um método
 * {@code static}, sem acesso aos beans do contexto, por isso o {@code new}.
 */
public class InMemoryProductRepository implements ProductRepository {

    private final ConcurrentSkipListMap<String, Product> store = new ConcurrentSkipListMap<>();
    private final ProductCardMapper cardMapper = new ProductCardMapperImpl();

    @Override
    public List<Product> findAll() {
        return new ArrayList<>(store.values());
    }

    @Override
    public Optional<Product> findById(String id) {
        if (id == null || !ObjectId.isValid(id)) {
            return Optional.empty();
        }
        return Optional.ofNullable(store.get(id));
    }

    @Override
    public Product insert(Product product) {
        product.setId(new ObjectId().toHexString());
        store.put(product.getId(), product);
        return product;
    }

    @Override
    public boolean update(Product product) {
        if (product.getId() == null || !store.containsKey(product.getId())) {
            return false;
        }
        store.put(product.getId(), product);
        return true;
    }

    @Override
    public boolean deleteById(String id) {
        return id != null && store.remove(id) != null;
    }

    @Override
    public List<ProductCard> findCards(int limit) {
        return store.values().stream().limit(limit).map(cardMapper::convert).toList();
    }

    /** Limpa entre testes que contam itens (o contexto, e portanto o fake, é compartilhado). */
    public void clear() {
        store.clear();
    }
}
