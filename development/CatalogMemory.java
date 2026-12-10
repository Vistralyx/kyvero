package dev.kyvero.core;

import dev.kyvero.api.Key;
import dev.kyvero.api.Label;
import dev.kyvero.api.ModuleDescriptor;

import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.IntStream;

/** Estimates live Java heap added by the synthetic catalog in an isolated JVM. */
public final class CatalogMemory {
    private static volatile KyveroRuntime retained;

    public static void main(String[] args) throws Exception {
        Path config = Path.of(args[0]);
        Files.createDirectories(config);
        KyveroRuntime runtime = new KyveroRuntime(config, new LocalPlatform());
        populate(runtime);
        runtime = null;
        var heap = ManagementFactory.getMemoryMXBean();
        for (int sample = 1; sample <= 3; sample++) {
            long empty = settledHeap(heap);
            retained = new KyveroRuntime(config, new LocalPlatform());
            populate(retained);
            long populated = settledHeap(heap);
            System.out.printf("Sample %d, 10,000 indexed modules + first sorted query: %.2f MiB live heap delta%n",
                    sample, (populated - empty) / 1048576.0);
            retained = null;
        }
    }

    private static void populate(KyveroRuntime runtime) {
        runtime.loadProvider("memory_fixture", () -> registry ->
                IntStream.range(0, 10_000).forEach(index -> registry.register(new ModuleDescriptor(
                        "memory_fixture:module_" + index,
                        Label.of("Example module " + index, "Beispielmodul " + index),
                        Label.of("Synthetic description", "Synthetische Beschreibung"),
                        "KYVERO", "0.1.0", "", index % 2 == 0 ? "tools" : "hud",
                        List.of("synthetic")), List.of(), (context, scope) -> { })));
        int size = runtime.catalog().query("", "all", "all", false, false, "name").size();
        if (size != 10_000) {
            throw new IllegalStateException("Expected 10,000 indexed modules, saw " + size);
        }
    }

    private static long settledHeap(java.lang.management.MemoryMXBean heap) throws InterruptedException {
        for (int i = 0; i < 3; i++) {
            System.gc();
            Thread.sleep(110);
        }
        return heap.getHeapMemoryUsage().getUsed();
    }

    private static final class LocalPlatform implements Platform {
        public boolean german() { return false; }
        public boolean hasWorld() { return false; }
        public boolean onClientThread() { return true; }
        public void execute(Runnable task) { task.run(); }
        public void notify(Label message) { }
        public String keyName(Key key) { return key.toString(); }
    }
}
