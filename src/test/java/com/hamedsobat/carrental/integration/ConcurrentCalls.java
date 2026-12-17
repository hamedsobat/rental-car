package com.hamedsobat.carrental.integration;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static java.util.concurrent.TimeUnit.SECONDS;

final class ConcurrentCalls {
    private ConcurrentCalls() { }

    static <T> List<T> run(int callers, Call<T> call) throws Exception {
        var startTogether = new CyclicBarrier(callers);
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var pending = new ArrayList<Future<T>>();
            for (int index = 0; index < callers; index++) {
                int caller = index;
                pending.add(executor.submit(() -> {
                    startTogether.await(5, SECONDS);
                    return call.run(caller);
                }));
            }

            var results = new ArrayList<T>();
            for (var result : pending) {
                results.add(result.get(15, SECONDS));
            }
            return results;
        }
    }

    @FunctionalInterface
    interface Call<T> {
        T run(int caller) throws Exception;
    }
}
