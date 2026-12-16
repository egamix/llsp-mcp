package com.luciadmcp.knowledge.ingest.javadoc;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.Function;

/**
 * Runs one task per page on a bounded worker pool. Results come back in the order of the input, so what the
 * caller builds from them does not depend on which page finished first. A task must not write shared state.
 */
final class PageWorkers {
    private static final int THREADS = Math.min(8, Runtime.getRuntime().availableProcessors());

    private PageWorkers() {}

    /**
     * {@code task} applied to every item. A task's exception is thrown as it is, the one of the earliest item
     * in the list first.
     */
    static <T, R> List<R> map(List<T> items, Function<T, R> task) {
        var pool = Executors.newFixedThreadPool(THREADS);
        try {
            List<Future<R>> pending = new ArrayList<>(items.size());
            for (T item : items) pending.add(pool.submit(() -> task.apply(item)));
            List<R> results = new ArrayList<>(items.size());
            for (Future<R> result : pending) results.add(result.get());
            return results;
        } catch (ExecutionException e) {
            if (e.getCause() instanceof RuntimeException cause) throw cause;
            if (e.getCause() instanceof Error cause) throw cause;
            throw new IllegalStateException(e.getCause());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("interrupted while reading pages", e);
        } finally {
            pool.shutdownNow();
        }
    }
}
