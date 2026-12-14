package br.com.leaosomogyi.lkd.mapeamento.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import br.com.leaosomogyi.lkd.mapeamento.dto.HealthResponse;

/**
 * Health "simples", para paridade com o repo .NET
 * ({@code GET /health -> {"status":"UP","stack":"spring-boot-4","mapper":"mapstruct"}}).
 * O health completo do Actuator continua em {@code /actuator/health} (inclui o ping no Mongo).
 */
@RestController
public class HealthController {

    public static final String STACK = "spring-boot-4";

    /** No Java o mapeador é fixo (MapStruct). No .NET é {@code automapper} (padrão) ou {@code mapperly} (baseline). */
    public static final String MAPPER = "mapstruct";

    @GetMapping("/health")
    public HealthResponse health() {
        return new HealthResponse("UP", STACK, MAPPER);
    }
}
