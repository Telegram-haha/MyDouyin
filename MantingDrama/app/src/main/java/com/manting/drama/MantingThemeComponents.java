package com.manting.drama;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;

/**
 * Shared design system for every Manting screen.
 * Glass opacity and backdrop blur are independent settings. Android 9 does
 * not expose a native real-time backdrop blur API; callers must not label a
 * tinted surface as a true blur. The blur preference is retained for a
 * compatible renderer and the UI may fall back gracefully on API 28.
 */
public final class MantingThemeComponents {
  public static final String PREFS = "manting_settings";
  public static final String KEY_GLASS_ALPHA = "glass_alpha_global";
  public static final String KEY_GLASS_BLUR = "glass_blur_global";
  public static final int DEFAULT_GLASS_ALPHA = 204; // 80% opaque = 20% translucent
  public static final int DEFAULT_GLASS_BLUR = 20;   // independent blur strength
  private MantingThemeComponents() {}

  public static int glassAlpha(Context context) {
    SharedPreferences p=context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    return clamp(p.getInt(KEY_GLASS_ALPHA, DEFAULT_GLASS_ALPHA), 120, 242);
  }
  public static int glassBlur(Context context) {
    SharedPreferences p=context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    return clamp(p.getInt(KEY_GLASS_BLUR, DEFAULT_GLASS_BLUR), 0, 100);
  }
  public static GradientDrawable glassSurface(Context context, int radiusDp) {
    GradientDrawable d=new GradientDrawable();
    d.setColor(Color.argb(glassAlpha(context),43,27,73));
    d.setCornerRadius(dp(context,radiusDp));
    d.setStroke(dp(context,1),0x88E9D8FF);
    return d;
  }
  public static GradientDrawable focusSurface(Context context, boolean selected, boolean focused) {
    GradientDrawable d=new GradientDrawable();
    int base=Color.argb(glassAlpha(context),43,27,73);
    d.setColor(focused ? 0xD98558D8 : selected ? 0xC86F4DB7 : base);
    d.setCornerRadius(dp(context,14));
    d.setStroke(dp(context,focused ? 2 : 1),
        focused ? 0xFFF1E5FF : selected ? 0xCCCAA5FF : 0x88FFFFFF);
    return d;
  }
  private static int dp(Context context, float value) {
    return (int)(value*context.getResources().getDisplayMetrics().density+0.5f);
  }
  private static int clamp(int value,int min,int max) {
    return Math.max(min,Math.min(max,value));
  }
}
