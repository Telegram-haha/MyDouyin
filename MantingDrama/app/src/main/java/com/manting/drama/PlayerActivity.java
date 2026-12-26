package com.manting.drama;

import android.app.Activity;
import android.os.Bundle;
import android.view.WindowManager;
import android.widget.Toast;
import androidx.media3.common.MediaItem;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.ui.PlayerView;

public class PlayerActivity extends Activity {
  public static final String EXTRA_URL = "manting_player_url";
  public static final String EXTRA_TITLE = "manting_player_title";
  private ExoPlayer player;
  private PlayerView playerView;

  @Override protected void onCreate(Bundle state) {
    super.onCreate(state);
    getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    String url=getIntent().getStringExtra(EXTRA_URL);
    if(url==null || !url.startsWith("https://")) { Toast.makeText(this,"播放地址无效或不安全",Toast.LENGTH_LONG).show(); finish(); return; }
    playerView=new PlayerView(this);
    playerView.setUseController(true);
    playerView.setControllerAutoShow(true);
    setContentView(playerView);
    player=new ExoPlayer.Builder(this).build();
    playerView.setPlayer(player);
    player.addListener(new Player.Listener(){
      @Override public void onPlayerError(PlaybackException error) {
        Toast.makeText(PlayerActivity.this,"播放失败：请检查资源是否仍有效、是否有播放授权或地区限制。",Toast.LENGTH_LONG).show();
      }
    });
    setTitle(getIntent().getStringExtra(EXTRA_TITLE));
    player.setMediaItem(MediaItem.fromUri(url));
    player.prepare();
    player.play();
  }
  @Override protected void onStop(){super.onStop();if(player!=null)player.pause();}
  @Override protected void onDestroy(){if(playerView!=null)playerView.setPlayer(null);if(player!=null){player.release();player=null;}super.onDestroy();}
}
