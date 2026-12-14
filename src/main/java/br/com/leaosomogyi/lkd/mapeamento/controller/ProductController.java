package br.com.leaosomogyi.lkd.mapeamento.controller;

import java.net.URI;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.convert.ConversionService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import br.com.leaosomogyi.lkd.mapeamento.config.OpenApiConfig;
import br.com.leaosomogyi.lkd.mapeamento.domain.Product;
import br.com.leaosomogyi.lkd.mapeamento.dto.ProductCard;
import br.com.leaosomogyi.lkd.mapeamento.dto.ProductLabel;
import br.com.leaosomogyi.lkd.mapeamento.dto.ProductPatch;
import br.com.leaosomogyi.lkd.mapeamento.dto.ProductRequest;
import br.com.leaosomogyi.lkd.mapeamento.dto.ProductResponse;
import br.com.leaosomogyi.lkd.mapeamento.service.ProductService;
import br.com.leaosomogyi.lkd.mapeamento.web.UnknownShapeException;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;

/**
 * CRUD do catálogo + as peças 2 (shapes, {@code ConversionService}), 3 ({@code /cards}, projeção) e 4 (PATCH).
 * <p>
 * A rota literal {@code /cards} ganha de {@code /{id}}: o Spring MVC prefere o padrão mais específico.
 */
@RestController
@RequestMapping("/api/products")
public class ProductController {

    /**
     * Peça 2: nome do shape → tipo de destino. O tipo é escolhido em RUNTIME e quem sabe converter é o
     * {@link ConversionService} do Spring (os mappers MapStruct são beans {@code Converter}).
     */
    static final Map<String, Class<?>> SHAPES = Map.of(
            "detail", ProductResponse.class,
            "card", ProductCard.class,
            "label", ProductLabel.class);

    /** Em ordem alfabética, para a mensagem e para o {@code allowed} do 400 (iguais no .NET). */
    static final List<String> SHAPE_NAMES = SHAPES.keySet().stream().sorted().toList();

    private static final String DEFAULT_SHAPE = "detail";

    private final ProductService service;
    private final ConversionService conversionService;

    /**
     * Por que o {@code @Qualifier}: pode haver mais de um {@link ConversionService} no contexto (o MVC tem o
     * dele, e a aplicação pode registrar outro). O qualifier deixa explícito QUAL: o {@code mvcConversionService},
     * onde o Spring Boot registra sozinho todo bean {@code Converter}/{@code GenericConverter}/{@code Formatter}
     * ({@code ApplicationConversionService.addBeans}). É por isso que os {@code *MapperImpl} gerados pelo
     * MapStruct aparecem aqui sem nenhuma linha de registro.
     */
    public ProductController(ProductService service,
                             @Qualifier("mvcConversionService") ConversionService conversionService) {
        this.service = service;
        this.conversionService = conversionService;
    }

    @GetMapping
    public List<ProductResponse> list() {
        return service.findAll();
    }

    /** Peça 3: só {@code id}, {@code title} e {@code price}; do Mongo saem só {@code _id}, {@code name} e {@code price}. */
    @GetMapping("/cards")
    public List<ProductCard> cards(
            @Parameter(description = "Máximo de cards (padrão 100, ajustado para o intervalo [1, 1000]). Ordem por _id.")
            @RequestParam(name = "limit", required = false) Integer limit) {
        return service.cards(limit);
    }

    /**
     * Peça 2: o MESMO produto em três formatos, escolhidos pelo cliente. Sem {@code shape}, o caminho tipado de
     * sempre ({@code ProductResponse}). Com {@code shape}, {@code conversionService.convert(product, tipo)}.
     * <p>
     * O shape é validado ANTES de buscar o produto: shape inválido + id inexistente = 400 (não 404).
     * {@code required = false} sem {@code defaultValue}: com {@code defaultValue}, o Spring trocaria
     * {@code ?shape=} (vazio) pelo padrão, e o contrato diz que vazio é 400.
     */
    @GetMapping("/{id}")
    @ApiResponse(responseCode = "200", description = "OK (o formato depende do shape)",
            content = @Content(mediaType = "application/json",
                    schema = @Schema(oneOf = {ProductResponse.class, ProductCard.class, ProductLabel.class})))
    public Object get(
            @PathVariable("id") String id,
            @Parameter(description = "Formato da resposta: detail (padrão), card ou label.",
                    schema = @Schema(type = "string", allowableValues = {"card", "detail", "label"}))
            @RequestParam(name = "shape", required = false) String shape) {

        if (shape == null) {
            return service.findById(id);
        }
        Class<?> targetType = SHAPES.get(shape);
        if (targetType == null) {
            throw new UnknownShapeException(shape, SHAPE_NAMES);
        }
        Product product = service.load(id);
        return conversionService.convert(product, targetType);
    }

    @PostMapping
    @ApiResponse(responseCode = "201", description = "Created", useReturnTypeSchema = true)
    @SecurityRequirement(name = OpenApiConfig.API_KEY_SCHEME)
    public ResponseEntity<ProductResponse> create(@Valid @RequestBody ProductRequest request) {
        ProductResponse created = service.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PutMapping("/{id}")
    @SecurityRequirement(name = OpenApiConfig.API_KEY_SCHEME)
    public ProductResponse update(@PathVariable("id") String id, @Valid @RequestBody ProductRequest request) {
        return service.update(id, request);
    }

    /**
     * Peça 4: atualização parcial. Ausente ou {@code null} = mantém. Ordem: 401 (interceptor) → 400 (validação
     * só do que veio) → 404.
     */
    @PatchMapping("/{id}")
    @SecurityRequirement(name = OpenApiConfig.API_KEY_SCHEME)
    public ProductResponse patch(@PathVariable("id") String id, @Valid @RequestBody ProductPatch patch) {
        return service.patch(id, patch);
    }

    @DeleteMapping("/{id}")
    @ApiResponse(responseCode = "204", description = "No Content")
    @SecurityRequirement(name = OpenApiConfig.API_KEY_SCHEME)
    public ResponseEntity<Void> delete(@PathVariable("id") String id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
