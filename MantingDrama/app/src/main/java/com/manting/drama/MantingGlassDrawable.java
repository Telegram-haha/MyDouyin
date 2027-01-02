package com.manting.drama;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.PorterDuff;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.renderscript.Allocation;
import android.renderscript.Element;
import android.renderscript.RenderScript;
import android.renderscript.ScriptIntrinsicBlur;
import android.view.View;
import android.view.ViewGroup;

import java.lang.ref.WeakReference;

/**
 * Android 9-compatible backdrop glass. It samples the root wallpaper only,
 * downsamples it for low-memory TVs, applies a real RenderScript Gaussian blur,
 * then draws the matching screen region under a rounded lavender tint.
 */
final class MantingGlassDrawable extends Drawable {
  private static WeakReference<Bitmap> cachedBitmap = new WeakReference<>(null);
  private static WeakReference<Drawable> cachedBackground = new WeakReference<>(null);
  private static int cachedBlur = -1;
  private final Context context;
  private final float radius;
  private final int tint;
  private final int stroke;
  private final float strokeWidth;
  private final int blurLevel;
  private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);

  MantingGlassDrawable(Context context,int radiusDp,int tint,int stroke,int strokeDp,int blurLevel) {
    this.context=context.getApplicationContext();
    this.radius=radiusDp*context.getResources().getDisplayMetrics().density;
    this.tint=tint;
    this.stroke=stroke;
    this.strokeWidth=strokeDp*context.getResources().getDisplayMetrics().density;
    this.blurLevel=blurLevel;
  }

  @Override public void draw(Canvas canvas) {
    Rect b=getBounds();
    if(b.isEmpty())return;
    View target=getCallback() instanceof View?(View)getCallback():null;
    Bitmap backdrop=target==null?null:blurredBackdrop(target);
    Path clip=new Path();
    RectF bounds=new RectF(b);
    clip.addRoundRect(bounds,radius,radius,Path.Direction.CW);
    int save=canvas.save();
    canvas.clipPath(clip);
    if(backdrop!=null) {
      View root=contentRoot(target);
      int[] targetPos=new int[2],rootPos=new int[2];
      target.getLocationOnScreen(targetPos);
      root.getLocationOnScreen(rootPos);
      canvas.save();
      canvas.translate(rootPos[0]-targetPos[0]-b.left,rootPos[1]-targetPos[1]-b.top);
      canvas.scale(root.getWidth()/(float)backdrop.getWidth(),root.getHeight()/(float)backdrop.getHeight());
      canvas.drawBitmap(backdrop,0,0,paint);
      canvas.restore();
    } else {
      canvas.drawColor(0xFF20203A);
    }
    paint.setColor(tint);
    paint.setStyle(Paint.Style.FILL);
    canvas.drawRoundRect(bounds,radius,radius,paint);
    canvas.restoreToCount(save);
    // Soft lavender halo followed by the crisp pale edge in the approved glass reference.
    paint.setColor(0x40D8D0FF);
    paint.setStyle(Paint.Style.STROKE);
    paint.setStrokeWidth(Math.max(strokeWidth * 3.5f, 3f));
    canvas.drawRoundRect(bounds,radius,radius,paint);
    paint.setColor(stroke);
    paint.setStrokeWidth(strokeWidth);
    canvas.drawRoundRect(bounds,radius,radius,paint);
    paint.setStyle(Paint.Style.FILL);
  }

  private Bitmap blurredBackdrop(View target) {
    View root=contentRoot(target);
    Drawable background=root.getBackground();
    if(background==null||root.getWidth()<=0||root.getHeight()<=0)return null;
    Bitmap cached=cachedBitmap.get();
    if(cached!=null&&cachedBackground.get()==background&&cachedBlur==blurLevel)return cached;
    synchronized(MantingGlassDrawable.class) {
      cached=cachedBitmap.get();
      if(cached!=null&&cachedBackground.get()==background&&cachedBlur==blurLevel)return cached;
      int width=Math.max(1,root.getWidth()/4);
      int height=Math.max(1,root.getHeight()/4);
      Bitmap source=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888);
      Canvas sourceCanvas=new Canvas(source);
      Rect previous=new Rect(background.getBounds());
      background.setBounds(0,0,width,height);
      background.draw(sourceCanvas);
      background.setBounds(previous);
      if(blurLevel<=0) {
        cachedBitmap=new WeakReference<>(source);
        cachedBackground=new WeakReference<>(background);
        cachedBlur=blurLevel;
        return source;
      }
      RenderScript rs=null;
      Allocation input=null,output=null;
      try {
        rs=RenderScript.create(context);
        input=Allocation.createFromBitmap(rs,source);
        output=Allocation.createTyped(rs,input.getType());
        ScriptIntrinsicBlur blur=ScriptIntrinsicBlur.create(rs,Element.U8_4(rs));
        blur.setRadius(Math.max(1f,Math.min(25f,blurLevel*0.25f)));
        blur.setInput(input);
        blur.forEach(output);
        Bitmap result=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888);
        output.copyTo(result);
        cachedBitmap=new WeakReference<>(result);
        cachedBackground=new WeakReference<>(background);
        cachedBlur=blurLevel;
        source.recycle();
        return result;
      } catch(Exception error) {
        android.util.Log.w("MantingGlass","RenderScript backdrop blur failed; using unblurred wallpaper",error);
        cachedBitmap=new WeakReference<>(source);
        cachedBackground=new WeakReference<>(background);
        cachedBlur=blurLevel;
        return source;
      } finally {
        if(input!=null)input.destroy();
        if(output!=null)output.destroy();
        if(rs!=null)rs.destroy();
      }
    }
  }

  private View contentRoot(View target) {
    View root=target.getRootView().findViewById(android.R.id.content);
    if(root instanceof ViewGroup && ((ViewGroup)root).getChildCount()>0)
      return ((ViewGroup)root).getChildAt(0);
    return root==null?target.getRootView():root;
  }

  @Override public void setAlpha(int alpha) { }
  @Override public void setColorFilter(android.graphics.ColorFilter filter) { paint.setColorFilter(filter); invalidateSelf(); }
  @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
