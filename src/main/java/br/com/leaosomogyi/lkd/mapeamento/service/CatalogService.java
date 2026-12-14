package br.com.leaosomogyi.lkd.mapeamento.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.springframework.stereotype.Service;

import br.com.leaosomogyi.lkd.mapeamento.catalog.CatalogEntry;
import br.com.leaosomogyi.lkd.mapeamento.catalog.StockStatus;
import br.com.leaosomogyi.lkd.mapeamento.catalog.Supplier;
import br.com.leaosomogyi.lkd.mapeamento.catalog.Variant;
import br.com.leaosomogyi.lkd.mapeamento.dto.CatalogEntryView;
import br.com.leaosomogyi.lkd.mapeamento.mapping.CatalogEntryMapper;

/**
 * Peça 1: um {@link CatalogEntry} fixo (determinístico, sem Mongo) passado pelo {@link CatalogEntryMapper}.
 * Os valores são os do contrato (o smoke compara o JSON inteiro).
 */
@Service
public class CatalogService {

    /** O mesmo objeto nos dois repos (Java e .NET). */
    public static final CatalogEntry SHOWCASE_ENTRY = new CatalogEntry(
            "665f1c2e8a1b2c3d4e5f6a7b",
            "Teclado mecânico",
            "KB-001",
            new BigDecimal("199.90"),            // construtor de String: mantém a escala (199.90)
            StockStatus.LOW,
            LocalDate.of(2026, 12, 15),
            new Supplier("ACME Periféricos Ltda", "BR"),
            "ACME-7781",                          // interno: NÃO pode aparecer na resposta
            List.of(new Variant("preto", 5), new Variant("branco", 2)));

    private final CatalogEntryMapper mapper;

    public CatalogService(CatalogEntryMapper mapper) {
        this.mapper = mapper;
    }

    public CatalogEntryView showcase() {
        return mapper.toView(SHOWCASE_ENTRY);
    }
}
