package br.com.leaosomogyi.lkd.mapeamento.mapping;

import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;

import br.com.leaosomogyi.lkd.mapeamento.domain.Product;
import br.com.leaosomogyi.lkd.mapeamento.dto.ProductPatch;
import br.com.leaosomogyi.lkd.mapeamento.dto.ProductRequest;

/**
 * Escrita: request/patch → entidade. (Leitura, entidade → DTO, fica nos três {@code Product*Mapper} que
 * também são {@code Converter}.)
 * <p>
 * {@code id} e {@code createdAt} são ignorados nos três métodos: quem cuida deles é o service (e o Mongo).
 * Sem o {@code ignore = true}, o {@code unmappedTargetPolicy = ERROR} quebraria o build: nenhum dos DTOs de
 * entrada tem esses campos.
 */
@Mapper(config = LkdMapperConfig.class)
public interface ProductMapper {

    /** POST: produto novo. */
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    Product toEntity(ProductRequest request);

    /** PUT: substitui name, sku, price e stock do produto existente. */
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    void updateFromRequest(ProductRequest request, @MappingTarget Product product);

    /**
     * Peça 4 (PATCH): aplica só o que veio. Com {@code IGNORE}, o código gerado envolve cada atribuição num
     * {@code if (patch.x() != null)}: {@code null} (ou ausente) mantém o valor atual.
     * <p>
     * {@code @MappingTarget} atualiza o objeto recebido (chamando setters), em vez de criar outro.
     * Equivalente Mapperly: método {@code void ApplyPatch(ProductPatch patch, Product product)} com
     * {@code AllowNullPropertyAssignment = false}.
     */
    @BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    void applyPatch(ProductPatch patch, @MappingTarget Product product);
}
