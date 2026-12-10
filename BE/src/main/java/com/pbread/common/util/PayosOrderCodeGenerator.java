package com.pbread.common.util;

import java.util.concurrent.atomic.AtomicLong;

public final class PayosOrderCodeGenerator {

    // Strictly monotonic 15-digit positive integer, well below IEEE-754 MAX_SAFE_INTEGER (9_007_199_254_740_991).
    private static final AtomicLong COUNTER = new AtomicLong(System.currentTimeMillis() * 100L);

    private PayosOrderCodeGenerator() {
    }

    public static long nextOrderCode() {
        long candidateBase = System.currentTimeMillis() * 100L;
        return COUNTER.updateAndGet(prev -> Math.max(prev + 1L, candidateBase));
    }
}
