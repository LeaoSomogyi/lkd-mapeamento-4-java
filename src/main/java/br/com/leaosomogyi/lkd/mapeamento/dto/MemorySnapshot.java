package br.com.leaosomogyi.lkd.mapeamento.dto;

/**
 * Peça 6: {@code GET /api/diagnostics/memory}. Fotografia do processo, todos os números em {@code long}.
 *
 * @param rssBytes            {@code VmRSS} de {@code /proc/self/status} (memória física do processo; 0 fora do Linux)
 * @param peakRssBytes        {@code VmHWM} (pico de RSS desde o início; 0 fora do Linux)
 * @param heapUsedBytes       heap Java em uso ({@code MemoryMXBean})
 * @param heapCommittedBytes  heap Java reservado do sistema ({@code MemoryMXBean})
 * @param totalAllocatedBytes bytes alocados por todas as threads desde o início ({@code ThreadMXBean})
 * @param gcCount             coletas somadas de todos os coletores
 * @param uptimeMs            tempo de vida da JVM
 */
public record MemorySnapshot(
        String stack,
        String mapper,
        long rssBytes,
        long peakRssBytes,
        long heapUsedBytes,
        long heapCommittedBytes,
        long totalAllocatedBytes,
        long gcCount,
        long uptimeMs) {
}
