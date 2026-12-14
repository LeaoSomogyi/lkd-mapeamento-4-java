package br.com.leaosomogyi.lkd.mapeamento.dto;

import java.math.BigDecimal;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;

/**
 * Corpo do {@code PATCH /api/products/{id}} (peça 4). Todos os campos são opcionais: ausente ou {@code null} =
 * mantém o valor atual (NÃO é JSON Merge Patch, RFC 7396, onde {@code null} apaga o campo).
 * <p>
 * Validação "só do que veio": TODAS as constraints abaixo consideram {@code null} válido (regra do Bean
 * Validation), então só o campo presente é checado.
 * <ul>
 *   <li>{@code @Pattern("(?s).*\\S.*")}: pelo menos um caractere que não é espaço. {@code ""} e {@code "   "}
 *       falham; {@code null} passa (o {@code @NotBlank} recusaria o {@code null}, por isso não serve aqui).</li>
 *   <li>{@code @DecimalMin(inclusive = false)} e {@code @Min}: mesmas mensagens do POST/PUT.</li>
 * </ul>
 * {@code id} e {@code createdAt} nem existem aqui: não há como mudá-los pelo PATCH.
 */
public record ProductPatch(
        @Schema(example = "Teclado")
        @Pattern(regexp = "(?s).*\\S.*", message = "name must not be blank")
        String name,

        @Schema(example = "KB-001")
        @Pattern(regexp = "(?s).*\\S.*", message = "sku must not be blank")
        String sku,

        @Schema(example = "149.90")
        @DecimalMin(value = "0", inclusive = false, message = "price must be greater than 0")
        BigDecimal price,

        @Schema(example = "3")
        @Min(value = 0, message = "stock must be greater than or equal to 0")
        Integer stock) {
}
