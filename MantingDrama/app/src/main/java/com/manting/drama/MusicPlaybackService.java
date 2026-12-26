package com.manting.drama;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.os.Build;
import android.os.IBinder;
import android.os.PowerManager;
import android.util.Log;

import java.io.IOException;

/** Lightweight foreground audio service with native media controls for Android TV remotes. */
public class MusicPlaybackService extends Service {
    public static final String ACTION_PLAY = "com.manting.drama.music.PLAY";
    public static final String ACTION_PAUSE = "com.manting.drama.music.PAUSE";
    public static final String ACTION_TOGGLE = "com.manting.drama.music.TOGGLE";
    public static final String ACTION_STOP = "com.manting.drama.music.STOP";
    public static final String EXTRA_URL = "music_url";
    public static final String EXTRA_TITLE = "music_title";
    public static final String EXTRA_ARTIST = "music_artist";
    public static final String EXTRA_TRACK_ID = "music_track_id";
    public static final String EXTRA_LOCAL_PATH = "music_local_path";
    private static final String CHANNEL_ID = "manting_music_playback";
    private static final int NOTIFICATION_ID = 6201;

    private MediaPlayer player;
    private MediaSession session;
    private AudioManager audioManager;
    private boolean prepared = false;
    private boolean resumeOnFocus = false;
    private String currentUrl = "";
    private String currentTitle = "曼婷音乐";
    private String currentArtist = "";
    private String currentTrackId = "";
    private String currentLocalPath = "";

    @Override public void onCreate() {
        super.onCreate();
        audioManager = (AudioManager) getSystemService(AUDIO_SERVICE);
        createNotificationChannel();
        session = new MediaSession(this, "MantingMusic");
        session.setFlags(MediaSession.FLAG_HANDLES_MEDIA_BUTTONS | MediaSession.FLAG_HANDLES_TRANSPORT_CONTROLS);
        session.setCallback(new MediaSession.Callback() {
            @Override public void onPlay() { resumePlayback(); }
            @Override public void onPause() { pausePlayback(); }
            @Override public void onStop() { stopPlayback(); }
            @Override public void onSkipToNext() { }
            @Override public void onSkipToPrevious() { }
        });
        session.setActive(true);
        updateSessionState(PlaybackState.STATE_NONE);
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null) return START_NOT_STICKY;
        String action = intent.getAction();
        if (ACTION_PLAY.equals(action)) {
            String localPath = intent.getStringExtra(EXTRA_LOCAL_PATH);
            String url = intent.getStringExtra(EXTRA_URL);
            if (localPath != null && isPrivateOfflineFile(localPath)) {
                currentLocalPath = localPath;
                currentUrl = "";
            } else if (isHttps(url)) {
                currentLocalPath = "";
                currentUrl = url;
            } else {
                stopSelf(startId);
                return START_NOT_STICKY;
            }
            currentTitle = safeText(intent.getStringExtra(EXTRA_TITLE), "曼婷音乐");
            currentArtist = safeText(intent.getStringExtra(EXTRA_ARTIST), "");
            currentTrackId = safeText(intent.getStringExtra(EXTRA_TRACK_ID), "");
            if (session != null) session.setActive(true);
            startForeground(NOTIFICATION_ID, buildNotification(false));
            requestAudioFocus();
            prepareTrack();
        } else if (ACTION_PAUSE.equals(action)) {
            pausePlayback();
        } else if (ACTION_TOGGLE.equals(action)) {
            if (prepared && player != null && player.isPlaying()) pausePlayback();
            else resumePlayback();
        } else if (ACTION_STOP.equals(action)) {
            stopPlayback();
        }
        return START_NOT_STICKY;
    }

    private boolean isPrivateOfflineFile(String path) {
        if (path == null || path.length() > 2048) return false;
        try {
            java.io.File base = new java.io.File(getFilesDir(), "music-offline").getCanonicalFile();
            java.io.File file = new java.io.File(path).getCanonicalFile();
            return file.isFile() && file.length() > 0 && file.getPath().startsWith(base.getPath() + java.io.File.separator)
                && file.getName().endsWith(".audio") && file.length() <= 25L * 1024L * 1024L;
        } catch (Exception ignored) { return false; }
    }

    private boolean isHttps(String url) {
        return url != null && url.startsWith("https://") && url.length() <= 2048;
    }

    private String safeText(String value, String fallback) {
        if (value == null) return fallback;
        String cleaned = value.trim();
        return cleaned.length() > 160 ? cleaned.substring(0, 160) : cleaned;
    }

    private void prepareTrack() {
        releasePlayer();
        prepared = false;
        try {
            player = new MediaPlayer();
            if (Build.VERSION.SDK_INT >= 21) {
                player.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build());
            } else {
                player.setAudioStreamType(AudioManager.STREAM_MUSIC);
            }
            player.setWakeMode(getApplicationContext(), PowerManager.PARTIAL_WAKE_LOCK);
            player.setOnPreparedListener(mp -> {
                prepared = true;
                mp.start();
                updateSessionState(PlaybackState.STATE_PLAYING);
                updateNotification(true);
            });
            player.setOnCompletionListener(mp -> stopPlayback());
            player.setOnErrorListener((mp, what, extra) -> {
                Log.w("MantingMusic", "Audio playback error " + what + "/" + extra);
                updateSessionState(PlaybackState.STATE_ERROR);
                stopForeground(true);
                stopSelf();
                return true;
            });
            if (!currentLocalPath.isEmpty()) player.setDataSource(currentLocalPath);
            else player.setDataSource(currentUrl);
            player.prepareAsync();
            updateSessionMetadata();
            updateSessionState(PlaybackState.STATE_BUFFERING);
            updateNotification(false);
        } catch (IOException | IllegalArgumentException | IllegalStateException error) {
            Log.w("MantingMusic", "Unable to prepare audio", error);
            stopPlayback();
        }
    }

    private void requestAudioFocus() {
        if (audioManager == null) return;
        try {
            int result = audioManager.requestAudioFocus(focusChangeListener,
                AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN);
            if (result != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) resumeOnFocus = false;
        } catch (Exception ignored) { }
    }

    private final AudioManager.OnAudioFocusChangeListener focusChangeListener = change -> {
        if (change == AudioManager.AUDIOFOCUS_LOSS || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
            if (player != null && player.isPlaying()) {
                resumeOnFocus = change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT;
                pausePlayback();
            }
        } else if (change == AudioManager.AUDIOFOCUS_GAIN && resumeOnFocus) {
            resumeOnFocus = false;
            resumePlayback();
        } else if (change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK) {
            // Keep playback stable on low-memory TV devices; do not create another player.
            if (player != null) player.setVolume(0.35f, 0.35f);
        } else if (change == AudioManager.AUDIOFOCUS_GAIN && player != null) {
            player.setVolume(1f, 1f);
        }
    };

    private void resumePlayback() {
        if (!prepared || player == null) return;
        requestAudioFocus();
        try {
            player.start();
            updateSessionState(PlaybackState.STATE_PLAYING);
            updateNotification(true);
            startForeground(NOTIFICATION_ID, buildNotification(true));
        } catch (IllegalStateException ignored) { }
    }

    private void pausePlayback() {
        if (prepared && player != null) {
            try { if (player.isPlaying()) player.pause(); } catch (IllegalStateException ignored) { }
        }
        updateSessionState(PlaybackState.STATE_PAUSED);
        updateNotification(false);
    }

    private void stopPlayback() {
        releasePlayer();
        prepared = false;
        updateSessionState(PlaybackState.STATE_STOPPED);
        if (session != null) session.setActive(false);
        if (audioManager != null) {
            try { audioManager.abandonAudioFocus(focusChangeListener); } catch (Exception ignored) { }
        }
        stopForeground(true);
        stopSelf();
    }

    private void releasePlayer() {
        if (player != null) {
            try { player.setOnPreparedListener(null); player.setOnCompletionListener(null); player.setOnErrorListener(null); player.reset(); } catch (Exception ignored) { }
            try { player.release(); } catch (Exception ignored) { }
            player = null;
        }
    }

    private void updateSessionMetadata() {
        if (session == null) return;
        android.media.MediaMetadata metadata = new android.media.MediaMetadata.Builder()
            .putString(android.media.MediaMetadata.METADATA_KEY_TITLE, currentTitle)
            .putString(android.media.MediaMetadata.METADATA_KEY_ARTIST, currentArtist)
            .putString(android.media.MediaMetadata.METADATA_KEY_ALBUM, "曼婷音乐")
            .build();
        session.setMetadata(metadata);
    }

    private void updateSessionState(int state) {
        if (session == null) return;
        long actions = PlaybackState.ACTION_PLAY | PlaybackState.ACTION_PAUSE
            | PlaybackState.ACTION_PLAY_PAUSE | PlaybackState.ACTION_STOP;
        session.setPlaybackState(new PlaybackState.Builder().setActions(actions).setState(state,
            player != null && prepared ? playerPosition() : 0L, state == PlaybackState.STATE_PLAYING ? 1f : 0f).build());
    }

    private long playerPosition() {
        try { return player == null ? 0L : player.getCurrentPosition(); }
        catch (IllegalStateException ignored) { return 0L; }
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(CHANNEL_ID, "曼婷音乐播放", NotificationManager.IMPORTANCE_LOW);
            channel.setDescription("显示当前音乐和播放控制");
            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager != null) manager.createNotificationChannel(channel);
        }
    }

    private Notification buildNotification(boolean playing) {
        Intent open = new Intent(this, MusicActivity.class);
        PendingIntent content = PendingIntent.getActivity(this, 6202, open,
            Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE : PendingIntent.FLAG_UPDATE_CURRENT);
        Intent control = new Intent(this, MusicPlaybackService.class);
        control.setAction(ACTION_TOGGLE);
        PendingIntent toggle = PendingIntent.getService(this, 6203, control,
            Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE : PendingIntent.FLAG_UPDATE_CURRENT);
        Notification.Builder builder = Build.VERSION.SDK_INT >= 26
            ? new Notification.Builder(this, CHANNEL_ID) : new Notification.Builder(this);
        builder.setSmallIcon(playing ? android.R.drawable.ic_media_play : android.R.drawable.ic_media_pause)
            .setContentTitle(currentTitle)
            .setContentText(currentArtist.isEmpty() ? "曼婷音乐" : currentArtist)
            .setContentIntent(content)
            .setOngoing(playing)
            .setOnlyAlertOnce(true)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .addAction(new Notification.Action.Builder(
                playing ? android.R.drawable.ic_media_pause : android.R.drawable.ic_media_play,
                playing ? "暂停" : "播放", toggle).build());
        if (Build.VERSION.SDK_INT >= 21) {
            builder.setStyle(new Notification.MediaStyle()
                .setMediaSession(session == null ? null : session.getSessionToken())
                .setShowActionsInCompactView(0));
        }
        return builder.build();
    }

    private void updateNotification(boolean playing) {
        NotificationManager manager = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (manager != null) manager.notify(NOTIFICATION_ID, buildNotification(playing));
    }

    @Override public IBinder onBind(Intent intent) { return null; }

    @Override public void onDestroy() {
        releasePlayer();
        if (session != null) { session.setActive(false); session.release(); session = null; }
        if (audioManager != null) {
            try { audioManager.abandonAudioFocus(focusChangeListener); } catch (Exception ignored) { }
        }
        super.onDestroy();
    }
}
