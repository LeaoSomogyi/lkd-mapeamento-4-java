package br.com.leaosomogyi.lkd.mapeamento;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

import tools.jackson.databind.json.JsonMapper;

/**
 * Peça 6 com o contexto inteiro: {@code /api/diagnostics/memory} e {@code /api/diagnostics/mapping-cost}, sem API key.
 * Os valores dependem da máquina; o teste confere o CONTRATO (chaves, tipos, limites) e o checksum (7 × N).
 */
class DiagnosticsApiTest extends AbstractApplicationTest {

    private static final JsonMapper TREE = JsonMapper.builder().build();

    @SuppressWarnings("unchecked")
    private static Map<String, Object> json(MvcResult result) throws Exception {
        return TREE.readValue(result.getResponse().getContentAsString(StandardCharsets.UTF_8), Map.class);
    }

    @Test
    void memoryHasEveryFieldAsANonNegativeInteger() throws Exception {
        MvcResult result = mvc.perform(get("/api/diagnostics/memory"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stack").value("spring-boot-4"))
                .andExpect(jsonPath("$.mapper").value("mapstruct"))
                .andReturn();

        Map<String, Object> body = json(result);
        assertThat(body.keySet()).containsExactlyInAnyOrder("stack", "mapper", "rssBytes", "peakRssBytes",
                "heapUsedBytes", "heapCommittedBytes", "totalAllocatedBytes", "gcCount", "uptimeMs");
        for (String key : new String[] {"rssBytes", "peakRssBytes", "heapUsedBytes", "heapCommittedBytes",
                "totalAllocatedBytes", "gcCount", "uptimeMs"}) {
            assertThat(body.get(key)).as(key).isInstanceOfAny(Integer.class, Long.class);
            assertThat(((Number) body.get(key)).longValue()).as(key).isGreaterThanOrEqualTo(0);
        }
        assertThat(((Number) body.get("heapUsedBytes")).longValue()).isPositive();
        assertThat(((Number) body.get("totalAllocatedBytes")).longValue()).isPositive();
        assertThat(((Number) body.get("peakRssBytes")).longValue())
                .isGreaterThanOrEqualTo(((Number) body.get("rssBytes")).longValue());
    }

    @Test
    void mappingCostMapsNTimes() throws Exception {
        MvcResult result = mvc.perform(get("/api/diagnostics/mapping-cost").param("iterations", "1000"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mapper").value("mapstruct"))
                .andExpect(jsonPath("$.iterations").value(1000))
                .andExpect(jsonPath("$.checksum").value(7000))
                .andReturn();

        Map<String, Object> body = json(result);
        assertThat(body.keySet()).containsExactlyInAnyOrder("mapper", "iterations", "bytesPerOp", "nsPerOp", "checksum");
        assertThat(((Number) body.get("bytesPerOp")).doubleValue()).isGreaterThanOrEqualTo(0);
        assertThat(((Number) body.get("nsPerOp")).doubleValue()).isGreaterThan(0);
    }

    @Test
    void mappingCostDefaultsTo10000() throws Exception {
        mvc.perform(get("/api/diagnostics/mapping-cost"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.iterations").value(10000))
                .andExpect(jsonPath("$.checksum").value(70000));
    }

    @Test
    void iterationsAreClampedInsteadOfFailing() throws Exception {
        mvc.perform(get("/api/diagnostics/mapping-cost").param("iterations", "0"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.iterations").value(1))
                .andExpect(jsonPath("$.checksum").value(7));
        mvc.perform(get("/api/diagnostics/mapping-cost").param("iterations", "-5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.iterations").value(1));
    }

    @Test
    void diagnosticsNeedNoApiKey() throws Exception {
        mvc.perform(get("/api/diagnostics/memory")).andExpect(status().isOk());
        mvc.perform(get("/api/diagnostics/mapping-cost").param("iterations", "1")).andExpect(status().isOk());
    }

    @Test
    void healthSaysWhichMapperIsActive() throws Exception {
        mvc.perform(get("/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.stack").value("spring-boot-4"))
                .andExpect(jsonPath("$.mapper").value("mapstruct"));
    }
}
