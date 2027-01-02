package com.manting.drama;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;

/** Twenty distinct offline moonlit scenes, grouped into five visual theme families. */
public final class MantingWallpaperDrawable extends Drawable {
  private final int scene;
  private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final int[][] colors = {
    {0xFF101B3D,0xFF294675,0xFF777EAE},
    {0xFF241B43,0xFF674A8A,0xFFC58AC8},
    {0xFF0D2942,0xFF245C78,0xFF6B9DAE},
    {0xFF351F1B,0xFF87532F,0xFFD0A15A},
    {0xFF0C2D42,0xFF26718A,0xFF75B4B7}
  };

  public MantingWallpaperDrawable(int scene) { this.scene = Math.max(0, Math.min(19, scene)); }

  @Override public void draw(Canvas canvas) {
    Rect b=getBounds();float w=b.width(),h=b.height();if(w<=0||h<=0)return;
    canvas.save();canvas.translate(b.left,b.top);
    int[] c=colors[scene/4];
    paint.setShader(new LinearGradient(0,0,w,h,c[0],c[1],Shader.TileMode.CLAMP));
    canvas.drawRect(0,0,w,h,paint);paint.setShader(null);
    switch(scene){
      case 0:drawSakura(canvas,w,h);break;
      case 1:drawSamurai(canvas,w,h);break;
      case 2:drawForest(canvas,w,h);break;
      case 3:drawPalace(canvas,w,h);break;
      case 4:drawHarbour(canvas,w,h);break;
      case 5:drawCrescentMountains(canvas,w,h);break;
      case 6:drawLakeMoon(canvas,w,h);break;
      case 7:drawCityMoon(canvas,w,h);break;
      case 8:drawSnowMoon(canvas,w,h);break;
      case 9:drawBambooMoon(canvas,w,h);break;
      case 10:drawCherryMoon(canvas,w,h);break;
      case 11:drawDesertMoon(canvas,w,h);break;
      case 12:drawLighthouseMoon(canvas,w,h);break;
      case 13:drawCloudVeil(canvas,w,h);break;
      case 14:drawPagodaMoon(canvas,w,h);break;
      case 15:drawFlowerMeadow(canvas,w,h);break;
      case 16:drawWaterfall(canvas,w,h);break;
      case 17:drawRockyCoast(canvas,w,h);break;
      case 18:drawVillageMoon(canvas,w,h);break;
      default:drawEclipse(canvas,w,h);break;
    }
    canvas.restore();
  }

  private void fill(int color){paint.setColor(color);paint.setStyle(Paint.Style.FILL);paint.setShader(null);}
  private void stroke(int color,float width){paint.setColor(color);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(width);paint.setStrokeCap(Paint.Cap.ROUND);paint.setShader(null);}
  private void circle(Canvas c,float x,float y,float r,int color){fill(color);c.drawCircle(x,y,r,paint);}
  private void rect(Canvas c,float l,float t,float r,float b,int color){fill(color);c.drawRect(l,t,r,b,paint);}
  private void path(Canvas c,Path p,int color){fill(color);c.drawPath(p,paint);}
  private void stars(Canvas c,float w,float h,int color){fill(color);for(int i=0;i<42;i++){float x=((i*73)%997)/997f*w;float y=((i*137)%991)/991f*h*.72f;float r=i%6==0?2.1f:1.05f;c.drawCircle(x,y,r,paint);}}
  private void moon(Canvas c,float w,float h,float x,float y,float r,int color){circle(c,w*x,h*y,r,color);circle(c,w*x-r*.24f,h*y-r*.18f,r*.88f,0x22FFFFFF);}
  private void mountain(Canvas c,float w,float h,float y,float peak,int color){Path p=new Path();p.moveTo(0,h*y);p.lineTo(w*.22f,h*peak);p.lineTo(w*.39f,h*(y-.02f));p.lineTo(w*.62f,h*(peak+.08f));p.lineTo(w*.82f,h*(y-.03f));p.lineTo(w,h*y);p.lineTo(w,h);p.lineTo(0,h);p.close();path(c,p,color);}
  private void water(Canvas c,float w,float h,float y,int color){rect(c,0,h*y,w,h,color);stroke(0x667FE2EF,1.5f);for(int i=0;i<12;i++){float yy=h*(y+.04f+i*.025f);float x=w*(.1f+(i%3)*.25f);c.drawLine(x,yy,x+w*(.18f+(i%4)*.04f),yy,paint);}}

  private void drawSakura(Canvas c,float w,float h){
    stars(c,w,h,0x99FFFFFF);moon(c,w,h,.78f,.25f,Math.min(w,h)*.105f,0xFFFFE9D6);
    stroke(0xFF34243F,Math.max(4,w*.009f));Path branch=new Path();branch.moveTo(w*.02f,h*.94f);branch.cubicTo(w*.2f,h*.68f,w*.12f,h*.48f,w*.35f,h*.32f);branch.cubicTo(w*.48f,h*.23f,w*.52f,h*.17f,w*.66f,h*.08f);c.drawPath(branch,paint);
    for(int i=0;i<30;i++){float x=((i*83)%997)/997f*w,y=((i*47+31)%997)/997f*h*.74f;if(x<w*.72f)circle(c,x,y,3+(i%3)*1.3f,i%2==0?0xFFEBAACB:0xFFFFD6E2);}
    mountain(c,w,h,.84f,.68f,0xAA251F3D);
  }
  private void drawSamurai(Canvas c,float w,float h){
    stars(c,w,h,0xBFFFFFFF);moon(c,w,h,.28f,.23f,Math.min(w,h)*.115f,0xFFFFE7E8);mountain(c,w,h,.76f,.58f,0xAA30244F);
    fill(0xFF211A35);Path hair=new Path();hair.moveTo(w*.59f,h*.34f);hair.cubicTo(w*.52f,h*.26f,w*.62f,h*.20f,w*.70f,h*.29f);hair.cubicTo(w*.78f,h*.34f,w*.77f,h*.47f,w*.88f,h*.53f);hair.cubicTo(w*.75f,h*.52f,w*.70f,h*.45f,w*.66f,h*.42f);hair.close();c.drawPath(hair,paint);
    circle(c,w*.64f,h*.37f,h*.045f,0xFFE8C6B6);Path body=new Path();body.moveTo(w*.61f,h*.43f);body.cubicTo(w*.54f,h*.49f,w*.54f,h*.63f,w*.46f,h*.92f);body.lineTo(w*.79f,h*.92f);body.cubicTo(w*.72f,h*.73f,w*.72f,h*.55f,w*.67f,h*.43f);body.close();path(c,body,0xFF32234E);
    Path robe=new Path();robe.moveTo(w*.62f,h*.48f);robe.lineTo(w*.49f,h*.88f);robe.lineTo(w*.63f,h*.92f);robe.lineTo(w*.69f,h*.56f);robe.close();path(c,robe,0xFF8A5C9F);
    stroke(0xFFE8C6B6,Math.max(3,w*.008f));c.drawLine(w*.70f,h*.53f,w*.78f,h*.42f,paint);
    Path blade=new Path();blade.moveTo(w*.76f,h*.43f);blade.lineTo(w*.93f,h*.17f);blade.lineTo(w*.90f,h*.34f);blade.lineTo(w*.79f,h*.48f);blade.close();path(c,blade,0xFFE6EDF4);
    stroke(0xFFFFD7A0,Math.max(2,w*.004f));c.drawLine(w*.77f,h*.44f,w*.91f,h*.22f,paint);
    for(int i=0;i<18;i++){float x=((i*71)%997)/997f*w,y=((i*43+17)%997)/997f*h*.72f;if(x<w*.55f)circle(c,x,y,2.5f+(i%3),0xFFFFC5DD);}
  }
  private void drawForest(Canvas c,float w,float h){
    stars(c,w,h,0xCCFFFFFF);moon(c,w,h,.77f,.2f,Math.min(w,h)*.105f,0xFFD8F1F3);
    mountain(c,w,h,.75f,.34f,0xFF1B465D);mountain(c,w,h,.84f,.55f,0xFF102F45);
    for(int i=0;i<15;i++){float x=w*(.02f+i*.068f),base=h*(.96f-(i%3)*.04f);fill(i%2==0?0xFF092A39:0xFF123D4A);Path t=new Path();t.moveTo(x,base-h*.3f);t.lineTo(x-w*.04f,base-h*.13f);t.lineTo(x-w*.02f,base-h*.13f);t.lineTo(x-w*.05f,base-h*.035f);t.lineTo(x+w*.05f,base-h*.035f);t.lineTo(x+w*.02f,base-h*.13f);t.lineTo(x+w*.04f,base-h*.13f);t.close();c.drawPath(t,paint);}
  }
  private void drawPalace(Canvas c,float w,float h){
    stars(c,w,h,0x88FFF2C5);moon(c,w,h,.79f,.2f,Math.min(w,h)*.095f,0xFFFFE2A0);
    rect(c,w*.08f,h*.67f,w*.92f,h*.91f,0xFF4A2B25);rect(c,w*.13f,h*.57f,w*.87f,h*.69f,0xFF70432B);
    fill(0xFFD39A4E);Path roof=new Path();roof.moveTo(w*.04f,h*.59f);roof.quadTo(w*.5f,h*.38f,w*.96f,h*.59f);roof.lineTo(w*.86f,h*.62f);roof.quadTo(w*.5f,h*.48f,w*.14f,h*.62f);roof.close();c.drawPath(roof,paint);
    for(int i=0;i<5;i++){float x=w*(.22f+i*.14f);rect(c,x,h*.73f,x+w*.035f,h*.9f,0xFFFFD17A);rect(c,x+w*.008f,h*.76f,x+w*.027f,h*.88f,0xFF5A3027);}
  }
  private void drawHarbour(Canvas c,float w,float h){
    stars(c,w,h,0xAAFFFFFF);moon(c,w,h,.78f,.19f,Math.min(w,h)*.085f,0xFFFFE5B5);water(c,w,h,.62f,0xAA0B354D);
    for(int i=0;i<13;i++){float x=w*(.03f+i*.074f),bw=w*(.035f+(i%3)*.012f),top=h*(.31f+(i%5)*.055f);rect(c,x,top,x+bw,h*.72f,i%2==0?0xFF183D55:0xFF24546A);for(int r=0;r<5;r++)for(int col=0;col<2;col++)rect(c,x+bw*(.18f+col*.42f),top+h*(.04f+r*.055f),x+bw*(.28f+col*.42f),top+h*(.055f+r*.055f),0xFFFFD18B);}
  }
  private void drawCrescentMountains(Canvas c,float w,float h){
    stars(c,w,h,0xBBFFFFFF);circle(c,w*.72f,h*.2f,Math.min(w,h)*.10f,0xFFE9F2FF);circle(c,w*.76f,h*.17f,Math.min(w,h)*.09f,0xFF382C64);
    mountain(c,w,h,.72f,.32f,0xFF243C66);mountain(c,w,h,.85f,.52f,0xFF152947);
    rect(c,0,h*.86f,w,h,0xFF0D1C36);
  }
  private void drawLakeMoon(Canvas c,float w,float h){
    stars(c,w,h,0xAAFFFFFF);moon(c,w,h,.5f,.24f,Math.min(w,h)*.14f,0xFFFFF1D4);mountain(c,w,h,.66f,.4f,0xFF203B5A);water(c,w,h,.66f,0xAA102E4C);
    stroke(0x99F6E5C5,2);for(int i=0;i<9;i++){float y=h*(.72f+i*.025f);c.drawLine(w*(.4f-i*.018f),y,w*(.6f+i*.018f),y,paint);}
    stroke(0xFF142A3C,Math.max(3,w*.006f));c.drawLine(w*.12f,h*.22f,w*.18f,h*.82f,paint);
  }
  private void drawCityMoon(Canvas c,float w,float h){
    stars(c,w,h,0x99FFFFFF);moon(c,w,h,.74f,.2f,Math.min(w,h)*.14f,0xFF79DFFF);water(c,w,h,.76f,0xAA071D35);
    for(int i=0;i<18;i++){float x=w*(.02f+i*.055f),bw=w*(.035f+(i%4)*.01f),top=h*(.38f+(i%6)*.045f);rect(c,x,top,x+bw,h*.78f,i%2==0?0xFF143E61:0xFF205878);for(int r=0;r<5;r++)rect(c,x+bw*.2f,top+h*(.04f+r*.06f),x+bw*.35f,top+h*(.055f+r*.06f),0xFFFFD68A);}
  }
  private void drawSnowMoon(Canvas c,float w,float h){
    stars(c,w,h,0xCCFFFFFF);moon(c,w,h,.5f,.18f,Math.min(w,h)*.11f,0xFFE8F6FF);
    mountain(c,w,h,.72f,.25f,0xFF456A8A);Path snow=new Path();snow.moveTo(w*.27f,h*.46f);snow.lineTo(w*.5f,h*.25f);snow.lineTo(w*.62f,h*.44f);snow.lineTo(w*.54f,h*.39f);snow.lineTo(w*.5f,h*.46f);snow.close();path(c,snow,0xFFEAF5FF);
    mountain(c,w,h,.86f,.55f,0xFF142E4C);
  }
  private void drawBambooMoon(Canvas c,float w,float h){
    stars(c,w,h,0xAAFFFFFF);moon(c,w,h,.52f,.26f,Math.min(w,h)*.12f,0xFFDDF6E9);
    for(int i=0;i<12;i++){float x=w*(.03f+i*.085f);stroke(i%2==0?0xFF174D49:0xFF23645A,Math.max(3,w*.006f));c.drawLine(x,h*.05f,x+w*.01f,h*.98f,paint);for(int j=0;j<5;j++){float y=h*(.16f+j*.15f);stroke(0xFF3B8B75,2);c.drawLine(x,y,x+w*.06f,y-h*.06f,paint);c.drawLine(x,y+h*.04f,x-w*.05f,y-h*.02f,paint);}}
    rect(c,0,h*.86f,w,h,0xFF0A2630);
  }
  private void drawCherryMoon(Canvas c,float w,float h){
    stars(c,w,h,0xCCFFFFFF);moon(c,w,h,.72f,.22f,Math.min(w,h)*.12f,0xFFFFE4EF);mountain(c,w,h,.83f,.62f,0xFF30224D);
    for(int i=0;i<45;i++){float x=((i*67)%991)/991f*w,y=((i*113+29)%997)/997f*h;circle(c,x,y,2.5f+(i%4),i%2==0?0xFFFFB8D5:0xFFECA4D1);}
    stroke(0xFF3A2449,Math.max(3,w*.007f));c.drawLine(w*.04f,h*.08f,w*.32f,h*.58f,paint);
  }
  private void drawDesertMoon(Canvas c,float w,float h){
    stars(c,w,h,0xAAFFFFFF);moon(c,w,h,.72f,.2f,Math.min(w,h)*.12f,0xFFFFE4B8);
    Path dune=new Path();dune.moveTo(0,h*.66f);dune.cubicTo(w*.28f,h*.45f,w*.52f,h*.9f,w,h*.57f);dune.lineTo(w,h);dune.lineTo(0,h);dune.close();path(c,dune,0xFF76513D);
    Path dune2=new Path();dune2.moveTo(0,h*.83f);dune2.cubicTo(w*.35f,h*.62f,w*.72f,h*.98f,w,h*.75f);dune2.lineTo(w,h);dune2.lineTo(0,h);dune2.close();path(c,dune2,0xFF4C3440);
  }
  private void drawLighthouseMoon(Canvas c,float w,float h){
    stars(c,w,h,0xAAFFFFFF);moon(c,w,h,.72f,.18f,Math.min(w,h)*.11f,0xFFFFE9C9);water(c,w,h,.68f,0xAA0A3046);
    rect(c,w*.76f,h*.37f,w*.81f,h*.76f,0xFFE5E0D8);rect(c,w*.74f,h*.34f,w*.83f,h*.4f,0xFFB9C8D0);rect(c,w*.75f,h*.31f,w*.82f,h*.35f,0xFFFFD58A);
    stroke(0xFFFFE6A8,2);c.drawLine(w*.78f,h*.34f,w*.42f,h*.61f,paint);c.drawLine(w*.78f,h*.34f,w*.98f,h*.54f,paint);
    mountain(c,w,h,.78f,.68f,0xFF1A354A);
  }
  private void drawCloudVeil(Canvas c,float w,float h){
    stars(c,w,h,0xAAFFFFFF);moon(c,w,h,.5f,.27f,Math.min(w,h)*.15f,0xFFFFF2DF);
    for(int i=0;i<7;i++){float x=w*(.05f+i*.14f),y=h*(.18f+(i%3)*.11f);circle(c,x,y,Math.min(w,h)*.09f,0x665D78A1);circle(c,x+w*.06f,y-h*.025f,Math.min(w,h)*.07f,0x665D78A1);}
    mountain(c,w,h,.84f,.66f,0xFF1B2948);
  }
  private void drawPagodaMoon(Canvas c,float w,float h){
    stars(c,w,h,0xBBFFFFFF);moon(c,w,h,.75f,.2f,Math.min(w,h)*.12f,0xFFFFE9CF);
    rect(c,w*.44f,h*.53f,w*.57f,h*.91f,0xFF2B2441);
    for(int i=0;i<4;i++){float y=h*(.55f+i*.085f),half=w*(.16f-i*.025f);fill(0xFFB47B51);Path roof=new Path();roof.moveTo(w*.5f-half,y);roof.quadTo(w*.5f,y-h*.07f,w*.5f+half,y);roof.lineTo(w*.5f+half*.82f,y+h*.02f);roof.quadTo(w*.5f,y-h*.025f,w*.5f-half*.82f,y+h*.02f);roof.close();c.drawPath(roof,paint);}
    mountain(c,w,h,.91f,.76f,0xFF152D43);
  }
  private void drawFlowerMeadow(Canvas c,float w,float h){
    stars(c,w,h,0xAAFFFFFF);moon(c,w,h,.5f,.2f,Math.min(w,h)*.12f,0xFFFFE7D7);mountain(c,w,h,.75f,.57f,0xFF253B54);
    for(int i=0;i<75;i++){float x=((i*47)%997)/997f*w,y=h*(.76f+((i*23)%190)/1000f);circle(c,x,y,2.5f+(i%3),i%3==0?0xFFE9B7DD:(i%3==1?0xFFFFD8AA:0xFFD6E6C0));}
  }
  private void drawWaterfall(Canvas c,float w,float h){
    stars(c,w,h,0x99FFFFFF);moon(c,w,h,.78f,.18f,Math.min(w,h)*.11f,0xFFDDEEFF);mountain(c,w,h,.62f,.28f,0xFF1B3E57);
    rect(c,w*.43f,h*.43f,w*.61f,h*.82f,0xFFB7D8E5);rect(c,w*.47f,h*.45f,w*.57f,h*.85f,0xFF7FC1D4);
    water(c,w,h,.82f,0xAA0A3049);stroke(0xFFD4F4FF,2);for(int i=0;i<7;i++)c.drawLine(w*(.35f+i*.045f),h*.84f,w*(.65f-i*.02f),h*.84f,paint);
  }
  private void drawRockyCoast(Canvas c,float w,float h){
    stars(c,w,h,0xAAFFFFFF);moon(c,w,h,.68f,.2f,Math.min(w,h)*.12f,0xFFFFE6CE);water(c,w,h,.64f,0xAA0A2A43);
    Path rock=new Path();rock.moveTo(0,h*.61f);rock.lineTo(w*.16f,h*.53f);rock.lineTo(w*.29f,h*.75f);rock.lineTo(w*.42f,h*.68f);rock.lineTo(w*.55f,h);rock.lineTo(0,h);rock.close();path(c,rock,0xFF202E42);
    stroke(0xFF9CC8D5,3);for(int i=0;i<8;i++){float y=h*(.72f+i*.025f);c.drawLine(w*.5f,y,w*(.72f+(i%3)*.06f),y,paint);}
  }
  private void drawVillageMoon(Canvas c,float w,float h){
    stars(c,w,h,0xAAFFFFFF);moon(c,w,h,.76f,.18f,Math.min(w,h)*.12f,0xFFFFE8C7);mountain(c,w,h,.64f,.4f,0xFF1A3B4D);
    for(int i=0;i<6;i++){float x=w*(.04f+i*.16f),y=h*(.65f+(i%2)*.08f);rect(c,x,y,x+w*.13f,y+h*.2f,0xFF3D3540);fill(0xFF9C6949);Path roof=new Path();roof.moveTo(x-w*.02f,y);roof.lineTo(x+w*.065f,y-h*.09f);roof.lineTo(x+w*.15f,y);roof.close();c.drawPath(roof,paint);rect(c,x+w*.045f,y+h*.06f,x+w*.075f,y+h*.13f,0xFFFFD18B);}
  }
  private void drawEclipse(Canvas c,float w,float h){
    stars(c,w,h,0xDDFFFFFF);circle(c,w*.5f,h*.27f,Math.min(w,h)*.19f,0xFF9AB5E8);circle(c,w*.5f,h*.27f,Math.min(w,h)*.16f,0xFF10182F);
    stroke(0xFF9BC6FF,Math.max(3,w*.006f));c.drawCircle(w*.5f,h*.27f,Math.min(w,h)*.195f,paint);
    for(int i=0;i<6;i++){float y=h*(.58f+i*.07f);stroke(0x556E9AD0,1.5f);c.drawLine(0,y,w,y,paint);}
    mountain(c,w,h,.88f,.72f,0xFF0A172B);
  }

  @Override public void setAlpha(int alpha){paint.setAlpha(alpha);invalidateSelf();}
  @Override public void setColorFilter(android.graphics.ColorFilter filter){paint.setColorFilter(filter);invalidateSelf();}
  @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
