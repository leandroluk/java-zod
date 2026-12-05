package com.github.leandroluk.zod.internal;

import com.github.leandroluk.zod.ParseOptions;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Bounded lock-free pool for {@link ParseContext} instances, safe across platform and virtual threads.
 */
// @spec REQ-CORE-012
public final class ParseContextPool {
    private static final int MAX_POOL_SIZE = 128;
    private static final ConcurrentLinkedDeque<ParseContext> POOL = new ConcurrentLinkedDeque<>();
    private static final AtomicInteger SIZE = new AtomicInteger();

    private ParseContextPool() {}

    public static ParseContext acquire(ParseOptions options) {
        ParseContext ctx = POOL.pollFirst();
        if (ctx != null) {
            SIZE.decrementAndGet();
        } else {
            ctx = new ParseContext();
        }
        ctx.init(options);
        return ctx;
    }

    public static void release(ParseContext ctx) {
        if (ctx == null) {
            return;
        }
        ctx.reset();
        if (SIZE.get() < MAX_POOL_SIZE) {
            SIZE.incrementAndGet();
            POOL.offerFirst(ctx);
        }
    }
}
