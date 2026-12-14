package br.com.leaosomogyi.lkd.mapeamento.service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import br.com.leaosomogyi.lkd.mapeamento.domain.Product;
import br.com.leaosomogyi.lkd.mapeamento.dto.ProductCard;
import br.com.leaosomogyi.lkd.mapeamento.dto.ProductPatch;
import br.com.leaosomogyi.lkd.mapeamento.dto.ProductRequest;
import br.com.leaosomogyi.lkd.mapeamento.dto.ProductResponse;
import br.com.leaosomogyi.lkd.mapeamento.mapping.ProductMapper;
import br.com.leaosomogyi.lkd.mapeamento.mapping.ProductResponseMapper;
import br.com.leaosomogyi.lkd.mapeamento.repository.ProductRepository;

/**
 * Regras do catálogo. Nenhuma linha de "copiar campo": as conversões são dos mappers GERADOS pelo MapStruct,
 * injetados como beans comuns (tipados, sem {@code ConversionService}).
 */
@Service
public class ProductService {

    /** {@code limit} de {@code /cards}: padrão 100, sempre ajustado para [1, 1000] (fora do intervalo não dá erro). */
    public static final int DEFAULT_LIMIT = 100;
    public static final int MAX_LIMIT = 1000;

    private static final Logger log = LoggerFactory.getLogger(ProductService.class);

    private final ProductRepository repository;
    private final ProductMapper productMapper;
    private final ProductResponseMapper responseMapper;

    public ProductService(ProductRepository repository,
                          ProductMapper productMapper,
                          ProductResponseMapper responseMapper) {
        this.repository = repository;
        this.productMapper = productMapper;
        this.responseMapper = responseMapper;
    }

    public static int clampLimit(Integer limit) {
        int value = limit != null ? limit : DEFAULT_LIMIT;
        return Math.max(1, Math.min(MAX_LIMIT, value));
    }

    public List<ProductResponse> findAll() {
        return repository.findAll().stream()
                .map(responseMapper::convert)
                .toList();
    }

    /** Peça 3: a projeção (só {@code _id}, {@code name} e {@code price} saem do Mongo) fica no repository. */
    public List<ProductCard> cards(Integer limit) {
        return repository.findCards(clampLimit(limit));
    }

    public ProductResponse findById(String id) {
        return responseMapper.convert(load(id));
    }

    /**
     * A entidade, para o controller converter no shape escolhido em runtime (peça 2, {@code ConversionService}).
     * @throws ProductNotFoundException se não existe (ou o id nem é ObjectId)
     */
    public Product load(String id) {
        return repository.findById(id).orElseThrow(() -> new ProductNotFoundException(id));
    }

    public ProductResponse create(ProductRequest request) {
        Product product = productMapper.toEntity(request);
        // O BSON date guarda milissegundos; truncamos já aqui para a resposta do POST ser igual
        // ao que um GET (Java ou .NET) vai ler depois.
        product.setCreatedAt(Instant.now().truncatedTo(ChronoUnit.MILLIS));
        Product saved = repository.insert(product);
        log.info("Product created id={} sku={}", saved.getId(), saved.getSku());
        return responseMapper.convert(saved);
    }

    public ProductResponse update(String id, ProductRequest request) {
        Product product = load(id);
        productMapper.updateFromRequest(request, product);
        return save(id, product, "updated");
    }

    /** Peça 4: aplica só os campos presentes (o mapper gerado ignora {@code null}) e persiste. */
    public ProductResponse patch(String id, ProductPatch patch) {
        Product product = load(id);
        productMapper.applyPatch(patch, product);
        return save(id, product, "patched");
    }

    public void delete(String id) {
        if (!repository.deleteById(id)) {
            throw new ProductNotFoundException(id);
        }
        log.info("Product deleted id={}", id);
    }

    private ProductResponse save(String id, Product product, String action) {
        if (!repository.update(product)) {
            throw new ProductNotFoundException(id);
        }
        log.info("Product {} id={}", action, id);
        return responseMapper.convert(product);
    }
}
