package com.manting.drama;

import android.content.Context;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/** Bounded, opt-in, low-priority metadata prefetch. Never used for video streams. */
public final class PreloadScheduler {
    private static final Object LOCK = new Object();
    private static ThreadPoolExecutor executor;
    private static final List<Future<?>> tasks = new ArrayList<>();

    private PreloadScheduler() { }

    public static boolean submit(Context context, Runnable metadataTask) {
        final Context appContext = context.getApplicationContext();
        if (metadataTask == null || !ResourceGovernor.get(appContext).canPreload()) return false;
        synchronized (LOCK) {
            for (java.util.Iterator<Future<?>> it = tasks.iterator(); it.hasNext();) {
                if (it.next().isDone()) it.remove();
            }
            if (executor == null || executor.isShutdown()) {
                executor = new ThreadPoolExecutor(1, 1, 15L, TimeUnit.SECONDS,
                        new ArrayBlockingQueue<Runnable>(2), runnable -> {
                    Thread thread = new Thread(runnable, "Manting-Metadata-Preload");
                    thread.setPriority(Thread.MIN_PRIORITY);
                    thread.setDaemon(true);
                    return thread;
                }, new ThreadPoolExecutor.DiscardPolicy());
            }
            if (executor.getQueue().remainingCapacity() == 0) return false;
            Future<?> future = executor.submit(() -> {
                if (ResourceGovernor.get(appContext).canPreload()) metadataTask.run();
            });
            tasks.add(future);
            return true;
        }
    }

    public static void cancelAll() {
        synchronized (LOCK) {
            for (Future<?> task : tasks) task.cancel(true);
            tasks.clear();
            if (executor != null) {
                executor.getQueue().clear();
                executor.purge();
            }
        }
    }
}
