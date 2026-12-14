package br.com.leaosomogyi.lkd.mapeamento.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import br.com.leaosomogyi.lkd.mapeamento.dto.MappingCost;
import br.com.leaosomogyi.lkd.mapeamento.dto.MemorySnapshot;
import br.com.leaosomogyi.lkd.mapeamento.service.MemoryDiagnostics;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * Peça 6: consumo de RAM. Sem auth (fica fora de {@code /api/products/**}, onde o interceptor atua).
 * Mesmo contrato do repo .NET.
 */
@RestController
@RequestMapping("/api/diagnostics")
@Tag(name = "Diagnostics", description = "Consumo de memória do processo e custo do mapeamento (peça 6)")
public class DiagnosticsController {

    private final MemoryDiagnostics diagnostics;

    public DiagnosticsController(MemoryDiagnostics diagnostics) {
        this.diagnostics = diagnostics;
    }

    @GetMapping("/memory")
    @Operation(summary = "Fotografia da memória do processo",
            description = "RSS e pico de RSS (/proc/self/status; 0 fora do Linux), heap usado/reservado, bytes "
                    + "alocados desde o início, total de coletas e uptime. Todos os números em bytes/ms (long).")
    public MemorySnapshot memory() {
        return diagnostics.snapshot();
    }

    @GetMapping("/mapping-cost")
    @Operation(summary = "Custo do mapeamento isolado (microbenchmark caseiro)",
            description = "Mapeia o CatalogEntry do showcase N vezes (depois de min(N, 1000) de aquecimento) e mede "
                    + "bytes alocados pela thread e tempo por operação. checksum = 7 × N. Não é JMH: ordem de grandeza.")
    public MappingCost mappingCost(
            @Parameter(description = "Número de mapeamentos (padrão 10000, ajustado para o intervalo [1, 1000000]).")
            @RequestParam(name = "iterations", required = false) Integer iterations) {
        return diagnostics.mappingCost(iterations);
    }
}
