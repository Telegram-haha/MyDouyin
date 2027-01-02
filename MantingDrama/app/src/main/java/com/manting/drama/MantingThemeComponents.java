package com.manting.drama;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.Drawable;

/** Shared lavender glass design tokens for every Manting screen. */
public final class MantingThemeComponents {
  public static final String PREFS = "manting_settings";
  public static final String KEY_GLASS_ALPHA = "glass_alpha_global";
  public static final String KEY_GLASS_BLUR = "glass_blur_global";
  public static final int DEFAULT_GLASS_ALPHA = 204;
  public static final int DEFAULT_GLASS_BLUR = 20;
  private static final int[][] GLASS_TINTS = {{154,159,235}};
  private static final int[] FOCUS_TINTS = {0xD9AAA2F4};
  private static final int[] SELECTED_TINTS = {0xC89B96E8};
  private MantingThemeComponents() {}

  public static int glassAlpha(Context context) {
    SharedPreferences p=context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    return clamp(p.getInt(KEY_GLASS_ALPHA, DEFAULT_GLASS_ALPHA), 120, 242);
  }
  public static int glassBlur(Context context) {
    SharedPreferences p=context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    return clamp(p.getInt(KEY_GLASS_BLUR, DEFAULT_GLASS_BLUR), 0, 100);
  }
  public static Drawable glassSurface(Context context, int radiusDp) {
    int[] tint=GLASS_TINTS[0];
    return new MantingGlassDrawable(context, radiusDp,
        Color.argb(glassAlpha(context),tint[0],tint[1],tint[2]),
        0xBFE9E3FF, 1, glassBlur(context));
  }
  public static Drawable focusSurface(Context context, boolean selected, boolean focused) {
    int index=0;
    int[] tint=GLASS_TINTS[index];
    int base=Color.argb(glassAlpha(context),tint[0],tint[1],tint[2]);
    int fill=focused ? FOCUS_TINTS[index] : selected ? SELECTED_TINTS[index] : base;
    int stroke=focused ? 0xFFF9F4FF : selected ? 0xE6DDD0FF : 0xA6FFFFFF;
    return new MantingGlassDrawable(context,14,fill,stroke,focused?2:1,glassBlur(context));
  }
  private static int clamp(int value,int min,int max) {
    return Math.max(min,Math.min(max,value));
  }
}
