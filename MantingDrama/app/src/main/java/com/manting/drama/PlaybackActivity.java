package com.manting.drama;

import android.app.Activity;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.WindowManager;
import android.widget.MediaController;
import android.widget.VideoView;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.Toast;
import android.graphics.Color;
import android.view.Gravity;
import android.widget.FrameLayout.LayoutParams;
import android.net.Uri;
import java.util.ArrayList;

/** Lightweight system-player screen for verified, authorized direct streams. */
public class PlaybackActivity extends Activity {
  private VideoView video;
  private TextView channelLabel;
  private ArrayList<String> urls=new ArrayList<>();
  private ArrayList<String> titles=new ArrayList<>();
  private int index=0;

  @Override public void onCreate(Bundle state) {
    super.onCreate(state);
    getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    getWindow().getDecorView().setSystemUiVisibility(5894 | 1024 | 512);
    ArrayList<String> incomingUrls=getIntent().getStringArrayListExtra("urls");
    ArrayList<String> incomingTitles=getIntent().getStringArrayListExtra("titles");
    if(incomingUrls!=null)urls=incomingUrls;
    if(incomingTitles!=null)titles=incomingTitles;
    index=getIntent().getIntExtra("index",0);
    if(urls.isEmpty()){
      String url=getIntent().getStringExtra("url");
      if(url!=null)urls.add(url);
      titles.add(getIntent().getStringExtra("title")==null?"曼婷专享港剧":getIntent().getStringExtra("title"));
    }
    if(index<0||index>=urls.size())index=0;
    if(urls.isEmpty()||!valid(urls.get(index))){finish();return;}

    // The active movie/live stream has absolute priority over optional background work.
    String module = getIntent().getStringExtra("module");
    if (RuntimeModuleManager.LIVE.equals(module) || RuntimeModuleManager.VOD.equals(module))
      RuntimeModuleManager.activate(this, module);
    ResourceGovernor.get(this).setPlaybackActive(true);
    PreloadScheduler.cancelAll();

    FrameLayout root=new FrameLayout(this);
    root.setBackgroundColor(Color.BLACK);
    video=new VideoView(this);
    root.addView(video,new LayoutParams(-1,-1));
    channelLabel=new TextView(this);
    channelLabel.setTextColor(Color.WHITE);channelLabel.setTextSize(16);channelLabel.setPadding(20,12,20,12);
    channelLabel.setBackgroundColor(0x99000000);
    root.addView(channelLabel,new LayoutParams(-2,-2,Gravity.TOP|Gravity.LEFT));
    setContentView(root);
    MediaController controls=new MediaController(this);
    controls.setAnchorView(video);
    video.setMediaController(controls);
    playCurrent();
    video.requestFocus();
  }

  private boolean valid(String url){return url!=null&&url.startsWith("https://");}
  private void playCurrent(){
    if(video==null||urls.isEmpty())return;
    String url=urls.get(index);
    if(!valid(url)){Toast.makeText(this,"该频道源无效",Toast.LENGTH_SHORT).show();return;}
    String title=index<titles.size()?titles.get(index):"频道";
    channelLabel.setText(title);
    video.setVideoURI(Uri.parse(url));
    video.setOnPreparedListener(mp->{mp.setScreenOnWhilePlaying(true);video.start();});
    video.setOnErrorListener((mp,what,extra)->{
      Toast.makeText(this,"当前频道暂时无法播放，可切换频道",Toast.LENGTH_LONG).show();
      return true;
    });
  }
  private void changeChannel(int step){
    if(urls.size()<2)return;
    index=(index+step+urls.size())%urls.size();
    video.stopPlayback();
    playCurrent();
  }
  @Override public boolean onKeyDown(int keyCode,KeyEvent event) {
    if(keyCode==KeyEvent.KEYCODE_CHANNEL_UP||keyCode==KeyEvent.KEYCODE_DPAD_UP){changeChannel(-1);return true;}
    if(keyCode==KeyEvent.KEYCODE_CHANNEL_DOWN||keyCode==KeyEvent.KEYCODE_DPAD_DOWN){changeChannel(1);return true;}
    if(video!=null){
      if(keyCode==KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE){if(video.isPlaying())video.pause();else video.start();return true;}
      if(keyCode==KeyEvent.KEYCODE_MEDIA_PLAY){video.start();return true;}
      if(keyCode==KeyEvent.KEYCODE_MEDIA_PAUSE){video.pause();return true;}
    }
    return super.onKeyDown(keyCode,event);
  }
  @Override protected void onDestroy(){
    if(video!=null){video.stopPlayback();video=null;}
    ResourceGovernor.get(this).setPlaybackActive(false);
    super.onDestroy();
  }
}
