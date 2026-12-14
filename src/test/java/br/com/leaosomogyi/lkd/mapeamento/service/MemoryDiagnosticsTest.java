package br.com.leaosomogyi.lkd.mapeamento.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

import br.com.leaosomogyi.lkd.mapeamento.dto.MappingCost;
import br.com.leaosomogyi.lkd.mapeamento.mapping.CatalogEntryMapperImpl;

/** Peça 6, sem Spring: limites de {@code iterations}, leitura do {@code /proc/self/status} e o checksum. */
class MemoryDiagnosticsTest {

    private final MemoryDiagnostics diagnostics = new MemoryDiagnostics(new CatalogEntryMapperImpl());

    @Test
    void iterationsAreClampedTo1And1000000() {
        assertThat(MemoryDiagnostics.clampIterations(null)).isEqualTo(10_000);
        assertThat(MemoryDiagnostics.clampIterations(0)).isEqualTo(1);
        assertThat(MemoryDiagnostics.clampIterations(-1)).isEqualTo(1);
        assertThat(MemoryDiagnostics.clampIterations(5)).isEqualTo(5);
        assertThat(MemoryDiagnostics.clampIterations(1_000_000)).isEqualTo(1_000_000);
        assertThat(MemoryDiagnostics.clampIterations(Integer.MAX_VALUE)).isEqualTo(1_000_000);
    }

    @Test
    void parsesVmRssAndVmHwmInKilobytes() {
        long[] rss = MemoryDiagnostics.parseProcStatus(List.of(
                "Name:\tjava",
                "VmPeak:\t 5000000 kB",
                "VmHWM:\t  204800 kB",
                "VmRSS:\t  102400 kB",
                "Threads:\t42"));

        assertThat(rss).containsExactly(102_400L * 1024, 204_800L * 1024);
    }

    @Test
    void missingLinesGiveZero() {
        assertThat(MemoryDiagnostics.parseProcStatus(List.of("Name:\tjava"))).containsExactly(0L, 0L);
    }

    @Test
    void checksumIsSevenTimesN() {
        MappingCost cost = diagnostics.mappingCost(123);

        assertThat(cost.mapper()).isEqualTo("mapstruct");
        assertThat(cost.iterations()).isEqualTo(123);
        assertThat(cost.checksum()).isEqualTo(7L * 123);
        assertThat(cost.bytesPerOp()).isGreaterThanOrEqualTo(0);
        assertThat(cost.nsPerOp()).isGreaterThanOrEqualTo(0);
    }

    @Test
    void snapshotNumbersAreNonNegative() {
        var snapshot = diagnostics.snapshot();

        assertThat(snapshot.rssBytes()).isGreaterThanOrEqualTo(0);
        assertThat(snapshot.peakRssBytes()).isGreaterThanOrEqualTo(snapshot.rssBytes());
        assertThat(snapshot.heapUsedBytes()).isPositive();
        assertThat(snapshot.heapCommittedBytes()).isGreaterThanOrEqualTo(0);
        assertThat(snapshot.totalAllocatedBytes()).isPositive();
        assertThat(snapshot.gcCount()).isGreaterThanOrEqualTo(0);
        assertThat(snapshot.uptimeMs()).isGreaterThanOrEqualTo(0);
    }
}
