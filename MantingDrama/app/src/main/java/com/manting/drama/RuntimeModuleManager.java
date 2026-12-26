package com.manting.drama;

import android.content.Context;

/** Enforces a single active heavy content module on low-memory TV devices. */
public final class RuntimeModuleManager {
    public static final String NONE = "NONE";
    public static final String LIVE = "LIVE";
    public static final String VOD = "VOD";
    private static volatile String activeModule = NONE;

    private RuntimeModuleManager() { }

    public static synchronized boolean activate(Context context, String requested) {
        String next = LIVE.equals(requested) ? LIVE : VOD.equals(requested) ? VOD : NONE;
        boolean changed = !next.equals(activeModule);
        if (changed) {
            // Module-owned work must not survive a switch. Preheat is always cancelled first.
            PreloadScheduler.cancelAll();
            activeModule = next;
        }
        return changed;
    }

    public static String activeModule() { return activeModule; }

    public static synchronized void reset() {
        PreloadScheduler.cancelAll();
        activeModule = NONE;
    }
}
