package br.com.leaosomogyi.lkd.mapeamento.mapping;

import java.util.List;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Named;
import org.mapstruct.ValueMapping;

import br.com.leaosomogyi.lkd.mapeamento.catalog.CatalogEntry;
import br.com.leaosomogyi.lkd.mapeamento.catalog.StockStatus;
import br.com.leaosomogyi.lkd.mapeamento.catalog.Variant;
import br.com.leaosomogyi.lkd.mapeamento.dto.Availability;
import br.com.leaosomogyi.lkd.mapeamento.dto.CatalogEntryView;
import br.com.leaosomogyi.lkd.mapeamento.dto.VariantView;

/**
 * Peça 1: as regras do showcase, uma a uma. O MapStruct lê esta interface no {@code javac} e gera
 * {@code CatalogEntryMapperImpl} (em {@code target/generated-sources/annotations}): código Java comum, sem
 * reflection em runtime.
 * <table>
 *   <tr><th>Regra</th><th>Como</th></tr>
 *   <tr><td>mesmo nome ({@code id}, {@code sku}, {@code price})</td><td>automático</td></tr>
 *   <tr><td>renomear {@code name} → {@code title}</td><td>{@code @Mapping(target = "title", source = "name")}</td></tr>
 *   <tr><td>achatar {@code supplier.name}/{@code supplier.country}</td><td>EXPLÍCITO (o Mapperly faz por convenção)</td></tr>
 *   <tr><td>enum → enum com outros nomes</td><td>{@link #toAvailability} com {@code @ValueMapping}</td></tr>
 *   <tr><td>data → texto</td><td>{@code dateFormat = "yyyy-MM-dd"} (formato explícito)</td></tr>
 *   <tr><td>lista aninhada com renomeação</td><td>{@link #toView(Variant)}, usado item a item</td></tr>
 *   <tr><td>campo calculado {@code totalStock}</td><td>{@code qualifiedByName = "sumStock"}</td></tr>
 *   <tr><td>{@code internalCode} não sai</td><td>nada a fazer: o MapStruct só reclama de DESTINO sem origem</td></tr>
 * </table>
 */
@Mapper(config = LkdMapperConfig.class)
public interface CatalogEntryMapper {

    @Mapping(target = "title", source = "name")
    @Mapping(target = "supplierName", source = "supplier.name")
    @Mapping(target = "supplierCountry", source = "supplier.country")
    @Mapping(target = "availability", source = "status")
    @Mapping(target = "releaseDate", dateFormat = "yyyy-MM-dd")
    @Mapping(target = "totalStock", source = "variants", qualifiedByName = "sumStock")
    CatalogEntryView toView(CatalogEntry entry);

    /** Enum → enum com nomes diferentes. Faltou uma constante de origem? Erro de compilação. */
    @ValueMapping(source = "AVAILABLE", target = "IN_STOCK")
    @ValueMapping(source = "LOW", target = "LOW_STOCK")
    @ValueMapping(source = "SOLD_OUT", target = "OUT_OF_STOCK")
    Availability toAvailability(StockStatus status);

    /** O MapStruct usa este método para cada item de {@code variants} (gera o laço da lista sozinho). */
    @Mapping(target = "color", source = "colorName")
    VariantView toView(Variant variant);

    /**
     * Campo calculado. {@code @Named} tira o método da escolha automática: ele só é usado onde alguém pede
     * ({@code qualifiedByName = "sumStock"}).
     */
    @Named("sumStock")
    default int sumStock(List<Variant> variants) {
        if (variants == null) {
            return 0;
        }
        return variants.stream().mapToInt(Variant::stock).sum();
    }
}
