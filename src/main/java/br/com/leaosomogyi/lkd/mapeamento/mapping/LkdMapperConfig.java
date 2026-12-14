package br.com.leaosomogyi.lkd.mapeamento.mapping;

import org.mapstruct.InjectionStrategy;
import org.mapstruct.MapperConfig;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

/**
 * Configuração compartilhada por TODOS os mappers ({@code @Mapper(config = LkdMapperConfig.class)}).
 * <ul>
 *   <li>{@code componentModel = SPRING}: o {@code *MapperImpl} gerado sai com {@code @Component} e vira bean.
 *       Os que estendem {@code Converter} entram sozinhos no {@code ConversionService} do Spring MVC (peça 2).</li>
 *   <li>{@code injectionStrategy = CONSTRUCTOR}: se um mapper usar outro ({@code uses = ...}), a dependência
 *       chega pelo construtor (e não por {@code @Autowired} em campo).</li>
 *   <li>{@code unmappedTargetPolicy = ERROR} (peça 5): propriedade de destino sem origem é ERRO DE COMPILAÇÃO.
 *       O padrão do MapStruct é {@code WARN}: compila, e o campo sai {@code null} em produção.</li>
 * </ul>
 * Equivalente .NET (Mapperly): {@code [Mapper(RequiredMappingStrategy = RequiredMappingStrategy.Target)]} +
 * {@code dotnet_diagnostic.RMG012.severity = error} no {@code .editorconfig}.
 */
@MapperConfig(componentModel = MappingConstants.ComponentModel.SPRING,
              injectionStrategy = InjectionStrategy.CONSTRUCTOR,
              unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface LkdMapperConfig {
}
