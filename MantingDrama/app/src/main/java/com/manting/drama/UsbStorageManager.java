package com.manting.drama;

import android.content.Context;
import android.os.Environment;
import android.os.StatFs;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Finds app-specific directories on mounted removable volumes.
 *
 * Android 8/9 permits an app to use its own external-files directory without
 * asking the user to pick a SAF tree. This deliberately does not attempt to
 * bypass Android storage permissions or write to arbitrary USB directories.
 */
public final class UsbStorageManager {
  private UsbStorageManager() {}

  public static final class Volume {
    public final File appDirectory;
    public final long availableBytes;
    public final long totalBytes;
    public final String label;

    Volume(File directory) {
      appDirectory = directory;
      availableBytes = directory.getUsableSpace();
      totalBytes = directory.getTotalSpace();
      label = findVolumeLabel(directory);
    }
  }

  private static String findVolumeLabel(File appDirectory) {
    // Typical Android removable path: /storage/XXXX-XXXX/Android/data/<package>/files.
    String[] parts = appDirectory.getAbsolutePath().split("/");
    for (int i = 0; i < parts.length - 1; i++) {
      if ("storage".equalsIgnoreCase(parts[i]) && i + 1 < parts.length) {
        String candidate = parts[i + 1];
        if (!candidate.isEmpty() && !"emulated".equalsIgnoreCase(candidate)
            && !"self".equalsIgnoreCase(candidate)) return candidate;
      }
    }
    return appDirectory.getName() == null ? "可移动存储" : appDirectory.getName();
  }

  private static String formatCapacity(Context context, long bytes) {
    return android.text.format.Formatter.formatFileSize(context, Math.max(0L, bytes));
  }

  /** Returns writable app-specific removable-volume directories, largest first. */
  public static List<Volume> getRemovableAppDirectories(Context context) {
    File[] candidates;
    try {
      candidates = context.getExternalFilesDirs(null);
    } catch (RuntimeException e) {
      return Collections.emptyList();
    }
    if (candidates == null || candidates.length == 0) return Collections.emptyList();

    String primary = Environment.getExternalStorageDirectory().getAbsolutePath();
    List<Volume> result = new ArrayList<>();
    for (File candidate : candidates) {
      if (candidate == null) continue;
      String path = candidate.getAbsolutePath();
      if (path.startsWith(primary)) continue;
      try {
        if (!Environment.MEDIA_MOUNTED.equals(Environment.getExternalStorageState(candidate))) continue;
        if (!candidate.exists() && !candidate.mkdirs()) continue;
        // Use a unique probe name: a previous process may have been killed
        // before deleting a fixed-name probe, which must not make a healthy
        // volume appear read-only on the next scan.
        File probe = File.createTempFile(".manting_write_test_", ".tmp", candidate);
        // A volume that cannot remove its own probe file is not a safe cache
        // target: do not report it as writable or leave test debris behind.
        if (!probe.delete()) {
          android.util.Log.w("MantingDrama", "USB write probe could not be removed: "
              + probe.getAbsolutePath());
          continue;
        }
        long free = candidate.getUsableSpace();
        if (free > 0) result.add(new Volume(candidate));
      } catch (Exception ignored) {
        // A removed, read-only, or unsupported volume is simply skipped.
      }
    }
    Collections.sort(result, (a, b) -> Long.compare(b.availableBytes, a.availableBytes));
    return result;
  }

  /** Preferred cache directory: removable USB first, internal cache as safe fallback. */
  public static File getPreferredCacheDirectory(Context context, String childName) {
    List<Volume> volumes = getRemovableAppDirectories(context);
    for (Volume volume : volumes) {
      File directory = new File(volume.appDirectory, childName);
      if (directory.exists() || directory.mkdirs()) {
        if (directory.canWrite()) return directory;
      }
    }
    File fallback = new File(context.getCacheDir(), childName);
    if (!fallback.exists()) fallback.mkdirs();
    return fallback;
  }

  public static String describeVolumes(Context context) {
    List<Volume> volumes = getRemovableAppDirectories(context);
    if (volumes.isEmpty()) return "未检测到可写入的 USB 扩展存储；将使用设备内部缓存。";
    StringBuilder out = new StringBuilder();
    out.append("检测到 ").append(volumes.size()).append(" 个可写 USB 扩展卷");
    for (int i = 0; i < volumes.size(); i++) {
      Volume volume = volumes.get(i);
      if (i > 0) out.append("\n");
      out.append("USB ").append(i + 1).append("（").append(volume.label).append("）：")
          .append(formatCapacity(context, volume.availableBytes)).append(" 可用 / ")
          .append(formatCapacity(context, volume.totalBytes)).append(" 总容量 · 可写");
    }
    return out.toString();
  }
}
