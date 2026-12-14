package br.com.leaosomogyi.lkd.mapeamento.mapping;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Modifier;
import java.util.Arrays;

import org.junit.jupiter.api.Test;
import org.springframework.core.convert.converter.Converter;
import org.springframework.stereotype.Component;

/**
 * Peça 5: o mapper é CÓDIGO GERADO no {@code javac}, não mágica de runtime. Os {@code *MapperImpl} existem como
 * classes comuns (em {@code target/generated-sources/annotations}, compiladas para {@code target/classes}),
 * anotadas com {@code @Component} por causa do {@code componentModel = SPRING}.
 */
class GeneratedCodeTest {

    private static final String PACKAGE = "br.com.leaosomogyi.lkd.mapeamento.mapping.";

    @Test
    void productCardMapperImplIsAPlainSpringComponent() throws Exception {
        Class<?> impl = Class.forName(PACKAGE + "ProductCardMapperImpl");

        assertThat(impl.isAnnotationPresent(Component.class)).isTrue();
        assertThat(ProductCardMapper.class).isAssignableFrom(impl);
        assertThat(Converter.class).isAssignableFrom(impl);
        assertThat(Modifier.isPublic(impl.getModifiers())).isTrue();
        assertThat(impl.isSynthetic()).isFalse();
    }

    @Test
    void everyMapperHasAGeneratedImplementation() throws Exception {
        for (Class<?> mapper : new Class<?>[] {CatalogEntryMapper.class, ProductMapper.class,
                ProductResponseMapper.class, ProductCardMapper.class, ProductLabelMapper.class}) {
            Class<?> impl = Class.forName(mapper.getName() + "Impl");
            assertThat(mapper).isAssignableFrom(impl);
            assertThat(impl.isAnnotationPresent(Component.class)).as(impl.getSimpleName()).isTrue();
        }
    }

    /** Com {@code injectionStrategy = CONSTRUCTOR} e sem {@code uses}, nenhum campo é injetado: só código direto. */
    @Test
    void generatedMapperHasNoInjectedFields() throws Exception {
        Class<?> impl = Class.forName(PACKAGE + "ProductMapperImpl");

        assertThat(Arrays.stream(impl.getDeclaredFields()).filter(f -> !f.isSynthetic())).isEmpty();
    }
}
