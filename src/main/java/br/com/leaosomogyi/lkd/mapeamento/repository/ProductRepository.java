package br.com.leaosomogyi.lkd.mapeamento.repository;

import java.util.List;
import java.util.Optional;

import br.com.leaosomogyi.lkd.mapeamento.domain.Product;
import br.com.leaosomogyi.lkd.mapeamento.dto.ProductCard;

/**
 * Repository do catálogo como <b>interface do domínio</b> (mesmas operações do {@code IProductRepository}
 * do repo .NET). Id que não é ObjectId é tratado como inexistente (vazio / {@code false}), sem exceção.
 */
public interface ProductRepository {

    List<Product> findAll();

    Optional<Product> findById(String id);

    Product insert(Product product);

    /** @return {@code false} se o produto não existe. */
    boolean update(Product product);

    /** @return {@code false} se o produto não existe. */
    boolean deleteById(String id);

    /**
     * Peça 3: até {@code limit} cards em ordem de {@code _id} (asc), lendo do banco SÓ os campos que o
     * {@link ProductCard} usa. Equivalente .NET: {@code GetCardsAsync(limit, ct)} com o {@code ProjectToCard}
     * gerado pelo Mapperly.
     */
    List<ProductCard> findCards(int limit);
}
