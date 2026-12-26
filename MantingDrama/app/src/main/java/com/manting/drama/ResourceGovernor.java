package com.manting.drama;

import android.app.ActivityManager;
import android.content.ComponentCallbacks2;
import android.content.Context;
import android.content.res.Configuration;

/** Runtime memory gate. Thresholds are proportional and intentionally conservative. */
public final class ResourceGovernor implements ComponentCallbacks2 {
    private static volatile ResourceGovernor instance;
    private final Context app;
    private volatile boolean memoryPressure;
    private volatile boolean playbackActive;

    private ResourceGovernor(Context context) {
        app = context.getApplicationContext();
        app.registerComponentCallbacks(this);
    }

    public static ResourceGovernor get(Context context) {
        ResourceGovernor current = instance;
        if (current == null) {
            synchronized (ResourceGovernor.class) {
                current = instance;
                if (current == null) instance = current = new ResourceGovernor(context);
            }
        }
        return current;
    }

    public void setPlaybackActive(boolean active) {
        playbackActive = active;
        if (active) PreloadScheduler.cancelAll();
        else refreshMemoryState();
    }

    public boolean isPlaybackActive() { return playbackActive; }

    public void onAppForeground() { refreshMemoryState(); }

    public boolean canPreload() {
        if (playbackActive || memoryPressure) return false;
        if (!app.getSharedPreferences("manting_settings", Context.MODE_PRIVATE)
                .getBoolean("light_preload_enabled", false)) return false;
        ActivityManager manager = (ActivityManager) app.getSystemService(Context.ACTIVITY_SERVICE);
        if (manager == null) return false;
        ActivityManager.MemoryInfo info = new ActivityManager.MemoryInfo();
        manager.getMemoryInfo(info);
        long total = Math.max(1L, info.totalMem);
        long lowWater = Math.max(48L * 1024L * 1024L, (long) (total * 0.12d));
        if (info.lowMemory || info.availMem < lowWater) {
            memoryPressure = true;
            PreloadScheduler.cancelAll();
            return false;
        }
        return true;
    }

    private void refreshMemoryState() {
        ActivityManager manager = (ActivityManager) app.getSystemService(Context.ACTIVITY_SERVICE);
        if (manager == null) return;
        ActivityManager.MemoryInfo info = new ActivityManager.MemoryInfo();
        manager.getMemoryInfo(info);
        long recoveryWater = Math.max(72L * 1024L * 1024L, (long) (Math.max(1L, info.totalMem) * 0.20d));
        if (!info.lowMemory && info.availMem >= recoveryWater) memoryPressure = false;
    }

    @Override public void onTrimMemory(int level) {
        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) {
            memoryPressure = true;
            PreloadScheduler.cancelAll();
        } else {
            refreshMemoryState();
        }
    }

    @Override public void onLowMemory() {
        memoryPressure = true;
        PreloadScheduler.cancelAll();
    }

    @Override public void onConfigurationChanged(Configuration newConfig) { }
}
