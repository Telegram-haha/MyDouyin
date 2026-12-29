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
  private static final int[][] GLASS_TINTS = {
      {43,27,73}, {22,45,72}, {72,34,56}, {72,47,24}, {23,55,49}
  };
  private static final int[] FOCUS_TINTS = {
      0xD98558D8, 0xD94A93C8, 0xD9D45D8A, 0xD9C28A3F, 0xD94DAB84
  };
  private static final int[] SELECTED_TINTS = {
      0xC86F4DB7, 0xC83E729E, 0xC89D4F78, 0xC895682F, 0xC846806B
  };
  private MantingThemeComponents() {}

  public static int glassAlpha(Context context) {
    SharedPreferences p=context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    return clamp(p.getInt(KEY_GLASS_ALPHA, DEFAULT_GLASS_ALPHA), 120, 242);
  }
  public static int glassBlur(Context context) {
    SharedPreferences p=context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    return clamp(p.getInt(KEY_GLASS_BLUR, DEFAULT_GLASS_BLUR), 0, 100);
  }
  private static int themeIndex(Context context) {
    return clamp(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt("theme_style", 0), 0, GLASS_TINTS.length - 1);
  }
  public static GradientDrawable glassSurface(Context context, int radiusDp) {
    GradientDrawable d=new GradientDrawable();
    int[] tint=GLASS_TINTS[themeIndex(context)];
    d.setColor(Color.argb(glassAlpha(context),tint[0],tint[1],tint[2]));
    d.setCornerRadius(dp(context,radiusDp));
    int stroke = themeIndex(context)==2 ? 0x88FFD0E4 : themeIndex(context)==3 ? 0x88F5D59B : 0x88E9D8FF;
    if (themeIndex(context)==1) stroke=0x8898D8F5;
    if (themeIndex(context)==4) stroke=0x889FE4C4;
    d.setStroke(dp(context,1),stroke);
    return d;
  }
  public static GradientDrawable focusSurface(Context context, boolean selected, boolean focused) {
    GradientDrawable d=new GradientDrawable();
    int index=themeIndex(context);
    int[] tint=GLASS_TINTS[index];
    int base=Color.argb(glassAlpha(context),tint[0],tint[1],tint[2]);
    d.setColor(focused ? FOCUS_TINTS[index] : selected ? SELECTED_TINTS[index] : base);
    d.setCornerRadius(dp(context,14));
    int stroke = focused ? 0xFFF1E5FF : selected ? 0xCCCAA5FF : 0x88FFFFFF;
    if (index==2 && !focused) stroke=selected ? 0xFFFFB8D6 : 0x88FFD0E4;
    if (index==3 && !focused) stroke=selected ? 0xFFFFD18A : 0x88F5D59B;
    if (index==4 && !focused) stroke=selected ? 0xFF9FE4C4 : 0x889FE4C4;
    if (index==1 && !focused) stroke=selected ? 0xFF98D8F5 : 0x8898D8F5;
    d.setStroke(dp(context,focused ? 2 : 1),stroke);
    return d;
  }
  private static int dp(Context context, float value) {
    return (int)(value*context.getResources().getDisplayMetrics().density+0.5f);
  }
  private static int clamp(int value,int min,int max) {
    return Math.max(min,Math.min(max,value));
  }
}
