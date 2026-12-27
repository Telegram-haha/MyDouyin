package com.manting.drama;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;

/** Five distinct offline TV wallpapers, drawn locally with no network or extra asset downloads. */
public final class MantingWallpaperDrawable extends Drawable {
  private final int theme;
  private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final int[][] colors = {
    {0xFF17152F,0xFF56365F,0xFFB56E91},
    {0xFF3F2834,0xFF9B5D63,0xFFE7B68C},
    {0xFF0D2942,0xFF245C78,0xFF6B9DAE},
    {0xFF351F1B,0xFF87532F,0xFFD0A15A},
    {0xFF0C2D42,0xFF26718A,0xFF75B4B7}
  };

  public MantingWallpaperDrawable(int theme) { this.theme = Math.max(0, Math.min(4, theme)); }

  @Override public void draw(Canvas canvas) {
    Rect b = getBounds();
    float w=b.width(), h=b.height();
    if (w<=0 || h<=0) return;
    canvas.save();
    canvas.translate(b.left,b.top);
    int[] c=colors[theme];
    paint.setShader(new LinearGradient(0,0,w,h,c[0],c[1],Shader.TileMode.CLAMP));
    canvas.drawRect(0,0,w,h,paint);
    paint.setShader(null);
    switch(theme) {
      case 0: drawSakura(canvas,w,h); break;
      case 1: drawSpring(canvas,w,h); break;
      case 2: drawForest(canvas,w,h); break;
      case 3: drawPalace(canvas,w,h); break;
      default: drawHarbour(canvas,w,h); break;
    }
    canvas.restore();
  }

  private void fill(Canvas c,int color) { paint.setColor(color); paint.setStyle(Paint.Style.FILL); paint.setShader(null); }
  private void stroke(Canvas c,int color,float width) { paint.setColor(color); paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(width); paint.setStrokeCap(Paint.Cap.ROUND); paint.setShader(null); }
  private void circle(Canvas c,float x,float y,float r,int color) { fill(c,color); c.drawCircle(x,y,r,paint); }
  private void rect(Canvas c,float l,float t,float r,float b,int color) { fill(c,color); c.drawRect(l,t,r,b,paint); }
  private void path(Canvas c,Path p,int color) { fill(c,color); c.drawPath(p,paint); }
  private void stars(Canvas c,float w,float h,int color) {
    fill(c,color);
    for(int i=0;i<34;i++){float x=((i*73)%997)/997f*w;float y=((i*137)%991)/991f*h*0.72f;float r=(i%5==0)?2.1f:1.1f;c.drawCircle(x,y,r,paint);}
  }

  private void drawSakura(Canvas c,float w,float h) {
    stars(c,w,h,0x99FFFFFF);
    circle(c,w*.78f,h*.25f,Math.min(w,h)*.105f,0xFFFFE9D6);
    circle(c,w*.82f,h*.22f,Math.min(w,h)*.095f,0xFF6D4A70);
    stroke(c,0xFF34243F,Math.max(4,w*.009f));
    Path branch=new Path();branch.moveTo(w*.02f,h*.94f);branch.cubicTo(w*.2f,h*.68f,w*.12f,h*.48f,w*.35f,h*.32f);branch.cubicTo(w*.48f,h*.23f,w*.52f,h*.17f,w*.66f,h*.08f);c.drawPath(branch,paint);
    Path twig=new Path();twig.moveTo(w*.19f,h*.69f);twig.quadTo(w*.33f,h*.53f,w*.36f,h*.39f);twig.moveTo(w*.34f,h*.42f);twig.quadTo(w*.5f,h*.35f,w*.55f,h*.23f);twig.moveTo(w*.47f,h*.27f);twig.quadTo(w*.57f,h*.19f,w*.6f,h*.12f);c.drawPath(twig,paint);
    for(int i=0;i<22;i++){float x=((i*83)%997)/997f*w;float y=((i*47+31)%997)/997f*h*.74f;if(x>w*.12f&&x<w*.7f)circle(c,x,y,3+(i%3)*1.3f,i%2==0?0xFFEBAACB:0xFFFFD6E2);}
    Path hill=new Path();hill.moveTo(0,h*.82f);hill.quadTo(w*.4f,h*.72f,w*.66f,h*.88f);hill.quadTo(w*.85f,h*.94f,w,h*.78f);hill.lineTo(w,h);hill.lineTo(0,h);hill.close();path(c,hill,0xAA251F3D);
  }

  private void drawSpring(Canvas c,float w,float h) {
    circle(c,w*.76f,h*.25f,Math.min(w,h)*.12f,0xFFFFD79B);
    Path hill1=new Path();hill1.moveTo(0,h*.7f);hill1.quadTo(w*.25f,h*.5f,w*.52f,h*.72f);hill1.quadTo(w*.78f,h*.84f,w,h*.62f);hill1.lineTo(w,h);hill1.lineTo(0,h);hill1.close();path(c,hill1,0xAA6D4955);
    Path hill2=new Path();hill2.moveTo(0,h*.84f);hill2.quadTo(w*.4f,h*.7f,w*.7f,h*.86f);hill2.quadTo(w*.86f,h*.95f,w,h*.83f);hill2.lineTo(w,h);hill2.lineTo(0,h);hill2.close();path(c,hill2,0xCC3E4C49);
    stroke(c,0xFF573A35,Math.max(5,w*.012f));Path trunk=new Path();trunk.moveTo(w*.17f,h*.91f);trunk.cubicTo(w*.2f,h*.7f,w*.12f,h*.57f,w*.25f,h*.43f);c.drawPath(trunk,paint);
    for(int i=0;i<18;i++){float x=w*(.12f+((i*31)%100)/260f);float y=h*(.35f+((i*19)%100)/250f);circle(c,x,y,5+(i%4)*2,i%2==0?0xFFFFC5A6:0xFFFFD9B5);}
    for(int i=0;i<14;i++)circle(c,w*(.05f+((i*71)%90)/100f),h*(.79f+((i*17)%16)/100f),2.5f,0xFFFFE5B2);
  }

  private void drawForest(Canvas c,float w,float h) {
    stars(c,w,h,0xCCFFFFFF);
    circle(c,w*.77f,h*.2f,Math.min(w,h)*.105f,0xFFD8F1F3);
    Path m1=new Path();m1.moveTo(0,h*.75f);m1.lineTo(w*.25f,h*.34f);m1.lineTo(w*.43f,h*.7f);m1.lineTo(w*.64f,h*.4f);m1.lineTo(w,h*.76f);m1.lineTo(w,h);m1.lineTo(0,h);m1.close();path(c,m1,0xFF1B465D);
    Path m2=new Path();m2.moveTo(0,h*.84f);m2.lineTo(w*.32f,h*.55f);m2.lineTo(w*.52f,h*.82f);m2.lineTo(w*.78f,h*.56f);m2.lineTo(w,h*.82f);m2.lineTo(w,h);m2.lineTo(0,h);m2.close();path(c,m2,0xFF102F45);
    for(int i=0;i<13;i++){float x=w*(.03f+i*.078f);float base=h*(.94f-(i%3)*.04f);fill(c,i%2==0?0xFF092A39:0xFF123D4A);Path tree=new Path();tree.moveTo(x,base-h*.28f);tree.lineTo(x-w*.035f,base-h*.13f);tree.lineTo(x-w*.018f,base-h*.13f);tree.lineTo(x-w*.05f,base-h*.035f);tree.lineTo(x+w*.05f,base-h*.035f);tree.lineTo(x+w*.018f,base-h*.13f);tree.lineTo(x+w*.035f,base-h*.13f);tree.close();c.drawPath(tree,paint);}
  }

  private void drawPalace(Canvas c,float w,float h) {
    stars(c,w,h,0x88FFF2C5);
    circle(c,w*.79f,h*.2f,Math.min(w,h)*.095f,0xFFFFE2A0);
    rect(c,w*.08f,h*.67f,w*.92f,h*.91f,0xFF4A2B25);
    rect(c,w*.13f,h*.57f,w*.87f,h*.69f,0xFF70432B);
    fill(c,0xFFD39A4E);Path roof=new Path();roof.moveTo(w*.04f,h*.59f);roof.quadTo(w*.5f,h*.38f,w*.96f,h*.59f);roof.lineTo(w*.86f,h*.62f);roof.quadTo(w*.5f,h*.48f,w*.14f,h*.62f);roof.close();c.drawPath(roof,paint);
    fill(c,0xFFB87939);Path roof2=new Path();roof2.moveTo(w*.18f,h*.7f);roof2.quadTo(w*.5f,h*.53f,w*.82f,h*.7f);roof2.lineTo(w*.76f,h*.73f);roof2.quadTo(w*.5f,h*.63f,w*.24f,h*.73f);roof2.close();c.drawPath(roof2,paint);
    for(int i=0;i<5;i++){float x=w*(.22f+i*.14f);rect(c,x,h*.73f,x+w*.035f,h*.9f,0xFFFFD17A);rect(c,x+w*.008f,h*.76f,x+w*.027f,h*.88f,0xFF5A3027);}
    for(int i=0;i<3;i++){float x=w*(.12f+i*.38f);circle(c,x,h*.48f,5,0xFFFFD58A);stroke(c,0xFFFFD58A,2);c.drawLine(x,h*.48f,x,h*.61f,paint);}
  }

  private void drawHarbour(Canvas c,float w,float h) {
    circle(c,w*.78f,h*.19f,Math.min(w,h)*.085f,0xFFFFE5B5);
    rect(c,0,h*.62f,w,h,0xAA0B354D);
    for(int i=0;i<13;i++){float x=w*(.03f+i*.074f);float bw=w*(.035f+(i%3)*.012f);float top=h*(.31f+(i%5)*.055f);rect(c,x,top,x+bw,h*.72f,i%2==0?0xFF183D55:0xFF24546A);for(int row=0;row<5;row++)for(int col=0;col<2;col++)rect(c,x+bw*(.18f+col*.42f),top+h*(.04f+row*.055f),x+bw*(.28f+col*.42f),top+h*(.055f+row*.055f),0xFFFFD18B);}
    stroke(c,0x887FE2E5,1.5f);for(int i=0;i<12;i++){float y=h*(.76f+i*.02f);c.drawLine(w*.08f,y,w*(.25f+(i%4)*.13f),y,paint);}
    stroke(c,0x77F8D7B0,1.2f);for(int i=0;i<9;i++){float y=h*(.79f+i*.022f);c.drawLine(w*.56f,y,w*(.72f+(i%3)*.07f),y,paint);}
  }

  @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); invalidateSelf(); }
  @Override public void setColorFilter(android.graphics.ColorFilter filter) { paint.setColorFilter(filter); invalidateSelf(); }
  @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
