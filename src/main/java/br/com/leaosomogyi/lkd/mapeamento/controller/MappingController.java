package br.com.leaosomogyi.lkd.mapeamento.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import br.com.leaosomogyi.lkd.mapeamento.dto.CatalogEntryView;
import br.com.leaosomogyi.lkd.mapeamento.service.CatalogService;

/** Peça 1: {@code GET /api/mapping/showcase}, o mapeamento rico (sem banco). */
@RestController
@RequestMapping("/api/mapping")
public class MappingController {

    private final CatalogService catalogService;

    public MappingController(CatalogService catalogService) {
        this.catalogService = catalogService;
    }

    @GetMapping("/showcase")
    public CatalogEntryView showcase() {
        return catalogService.showcase();
    }
}
