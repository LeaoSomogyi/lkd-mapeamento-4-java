package br.com.leaosomogyi.lkd.mapeamento.service;

import java.io.IOException;
import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryUsage;
import java.lang.management.ThreadMXBean;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

import br.com.leaosomogyi.lkd.mapeamento.catalog.CatalogEntry;
import br.com.leaosomogyi.lkd.mapeamento.controller.HealthController;
import br.com.leaosomogyi.lkd.mapeamento.dto.CatalogEntryView;
import br.com.leaosomogyi.lkd.mapeamento.dto.MappingCost;
import br.com.leaosomogyi.lkd.mapeamento.dto.MemorySnapshot;
import br.com.leaosomogyi.lkd.mapeamento.mapping.CatalogEntryMapper;

/**
 * Peça 6: consumo de memória, com as MESMAS fontes do repo .NET sempre que possível.
 * <ul>
 *   <li>RSS: {@code /proc/self/status} ({@code VmRSS}/{@code VmHWM}), igual no .NET. É o número que o
 *       {@code docker stats} e o OOM killer enxergam (heap + metaspace + code cache + threads + nativo).</li>
 *   <li>Heap, alocação e GC: os MXBeans da JVM (no .NET, a classe {@code GC}).</li>
 * </ul>
 * Lembrete do post: entre stacks, a RAM é dominada pelo RUNTIME (JVM x CLR), não pelo mapper. O MapStruct gera uma
 * chamada de método comum; o custo dele aparece no {@code mapping-cost}, não no RSS.
 */
@Service
public class MemoryDiagnostics {

    public static final int DEFAULT_ITERATIONS = 10_000;
    public static final int MAX_ITERATIONS = 1_000_000;
    private static final int MAX_WARMUP = 1_000;

    private static final Logger log = LoggerFactory.getLogger(MemoryDiagnostics.class);
    private static final Path PROC_STATUS = Path.of("/proc/self/status");

    private final CatalogEntryMapper catalogMapper;

    public MemoryDiagnostics(CatalogEntryMapper catalogMapper) {
        this.catalogMapper = catalogMapper;
    }

    public static int clampIterations(Integer iterations) {
        int value = iterations != null ? iterations : DEFAULT_ITERATIONS;
        return Math.max(1, Math.min(MAX_ITERATIONS, value));
    }

    /**
     * Loga no startup o heap máximo e os coletores, para o README citar com número. Com {@code mem_limit: 1g} o
     * heap máximo depende do {@code -XX:MaxRAMPercentage} (padrão da JVM: 25%; o Dockerfile da série usa 75%).
     */
    @EventListener(ApplicationReadyEvent.class)
    public void logRuntimeMemorySettings() {
        String collectors = ManagementFactory.getGarbageCollectorMXBeans().stream()
                .map(GarbageCollectorMXBean::getName)
                .collect(Collectors.joining(", "));
        long maxHeap = Runtime.getRuntime().maxMemory();
        log.info("Memory: max heap = {} bytes ({} MiB), GC = [{}], availableProcessors = {}",
                maxHeap, maxHeap / (1024 * 1024), collectors, Runtime.getRuntime().availableProcessors());
    }

    public MemorySnapshot snapshot() {
        long[] rss = readRss();
        MemoryUsage heap = ManagementFactory.getMemoryMXBean().getHeapMemoryUsage();
        long gcCount = 0;
        for (GarbageCollectorMXBean gc : ManagementFactory.getGarbageCollectorMXBeans()) {
            gcCount += Math.max(0, gc.getCollectionCount()); // -1 = "não suportado"
        }
        return new MemorySnapshot(
                HealthController.STACK,
                HealthController.MAPPER,
                rss[0],
                rss[1],
                Math.max(0, heap.getUsed()),
                Math.max(0, heap.getCommitted()),
                totalAllocatedBytes(),
                gcCount,
                ManagementFactory.getRuntimeMXBean().getUptime());
    }

    /**
     * Microbenchmark caseiro (não é JMH): mapeia o {@code CatalogEntry} do showcase N vezes na thread da requisição e
     * mede os bytes alocados POR ESTA THREAD e o tempo. Aquecimento: {@code min(N, 1000)} chamadas não medidas.
     */
    public MappingCost mappingCost(Integer requestedIterations) {
        int iterations = clampIterations(requestedIterations);
        CatalogEntry entry = CatalogService.SHOWCASE_ENTRY;

        long warmupSink = 0;
        for (int i = 0, n = Math.min(iterations, MAX_WARMUP); i < n; i++) {
            warmupSink += catalogMapper.toView(entry).totalStock();
        }

        com.sun.management.ThreadMXBean threads = sunThreadMXBean();
        long bytesBefore = currentThreadAllocatedBytes(threads);
        long start = System.nanoTime();
        long checksum = 0;
        for (int i = 0; i < iterations; i++) {
            CatalogEntryView view = catalogMapper.toView(entry);
            checksum += view.totalStock();
        }
        long elapsed = System.nanoTime() - start;
        long bytesAfter = currentThreadAllocatedBytes(threads);

        if (warmupSink < 0) {
            log.trace("impossível: {}", warmupSink); // só para o JIT não descartar o aquecimento
        }
        long allocated = Math.max(0, bytesAfter - bytesBefore);
        return new MappingCost(HealthController.MAPPER, iterations,
                oneDecimal((double) allocated / iterations),
                oneDecimal((double) elapsed / iterations),
                checksum);
    }

    // ---------------------------------------------------------------------------------------------

    private static double oneDecimal(double value) {
        return BigDecimal.valueOf(value).setScale(1, RoundingMode.HALF_UP).doubleValue();
    }

    /** {@code [VmRSS, VmHWM]} em bytes; {@code [0, 0]} fora do Linux (arquivo ausente). */
    static long[] readRss() {
        if (!Files.isReadable(PROC_STATUS)) {
            return new long[] {0, 0};
        }
        try {
            return parseProcStatus(Files.readAllLines(PROC_STATUS));
        } catch (IOException | RuntimeException e) {
            return new long[] {0, 0};
        }
    }

    /** Linhas no formato {@code "VmRSS:\t  123456 kB"}. */
    static long[] parseProcStatus(List<String> lines) {
        long rss = 0;
        long hwm = 0;
        for (String line : lines) {
            if (line.startsWith("VmRSS:")) {
                rss = kiloBytes(line);
            } else if (line.startsWith("VmHWM:")) {
                hwm = kiloBytes(line);
            }
        }
        return new long[] {rss, Math.max(hwm, rss)};
    }

    private static long kiloBytes(String line) {
        String[] parts = line.substring(line.indexOf(':') + 1).trim().split("\\s+");
        return Long.parseLong(parts[0]) * 1024;
    }

    private static com.sun.management.ThreadMXBean sunThreadMXBean() {
        ThreadMXBean bean = ManagementFactory.getThreadMXBean();
        return (bean instanceof com.sun.management.ThreadMXBean sun) ? sun : null;
    }

    private static long currentThreadAllocatedBytes(com.sun.management.ThreadMXBean threads) {
        if (threads == null) {
            return 0;
        }
        return Math.max(0, threads.getCurrentThreadAllocatedBytes());
    }

    /**
     * {@code getTotalThreadAllocatedBytes()} (JDK 21+): inclui threads que já terminaram. Plano B, se a JVM não
     * suportar (-1 ou exceção): somar {@code getThreadAllocatedBytes(ids)} das threads vivas.
     */
    static long totalAllocatedBytes() {
        com.sun.management.ThreadMXBean threads = sunThreadMXBean();
        if (threads == null) {
            return 0;
        }
        try {
            long total = threads.getTotalThreadAllocatedBytes();
            if (total >= 0) {
                return total;
            }
        } catch (UnsupportedOperationException ignored) {
            // cai no plano B
        }
        try {
            long[] perThread = threads.getThreadAllocatedBytes(threads.getAllThreadIds());
            return Arrays.stream(perThread).filter(v -> v > 0).sum();
        } catch (UnsupportedOperationException e) {
            return 0;
        }
    }
}
