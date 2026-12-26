package com.manting.drama;

import android.app.Activity;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.WindowManager;
import android.widget.MediaController;
import android.widget.VideoView;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.graphics.Color;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.FrameLayout.LayoutParams;
import android.net.Uri;

/** Lightweight system-player screen for verified, authorized direct streams. */
public class PlaybackActivity extends Activity {
  private VideoView video;
  @Override public void onCreate(Bundle state) {
    super.onCreate(state);
    getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    getWindow().getDecorView().setSystemUiVisibility(5894 | 1024 | 512);
    String url=getIntent().getStringExtra("url");
    String title=getIntent().getStringExtra("title");
    if(url==null || !url.startsWith("https://")) { finish(); return; }
    FrameLayout root=new FrameLayout(this);
    root.setBackgroundColor(Color.BLACK);
    video=new VideoView(this);
    root.addView(video,new LayoutParams(-1,-1));
    TextView label=new TextView(this);
    label.setText(title==null?"曼婷专享港剧":title);
    label.setTextColor(Color.WHITE);label.setTextSize(16);label.setPadding(20,12,20,12);
    label.setBackgroundColor(0x99000000);
    LayoutParams labelLp=new LayoutParams(-2,-2,Gravity.TOP|Gravity.LEFT);
    root.addView(label,labelLp);
    setContentView(root);
    MediaController controls=new MediaController(this);
    controls.setAnchorView(video);
    video.setMediaController(controls);
    video.setVideoURI(Uri.parse(url));
    video.setOnPreparedListener(mp->{mp.setScreenOnWhilePlaying(true);video.start();});
    video.setOnErrorListener((mp,what,extra)->{finish();return true;});
    video.requestFocus();
  }
  @Override public boolean onKeyDown(int keyCode,KeyEvent event) {
    if(video!=null){
      if(keyCode==KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE){if(video.isPlaying())video.pause();else video.start();return true;}
      if(keyCode==KeyEvent.KEYCODE_MEDIA_PLAY){video.start();return true;}
      if(keyCode==KeyEvent.KEYCODE_MEDIA_PAUSE){video.pause();return true;}
    }
    return super.onKeyDown(keyCode,event);
  }
  @Override protected void onDestroy(){if(video!=null){video.stopPlayback();video=null;}super.onDestroy();}
}
