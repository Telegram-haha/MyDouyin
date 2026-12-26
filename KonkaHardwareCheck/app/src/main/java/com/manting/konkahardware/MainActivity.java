package com.manting.konkahardware;

import android.app.Activity;
import android.app.ActivityManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.StatFs;
import android.content.Intent;
import android.graphics.Typeface;
import android.opengl.GLES20;
import android.opengl.GLSurfaceView;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.util.Locale;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

public class MainActivity extends Activity {
    private TextView reportView;
    private String gpu = "正在读取/系统未提供";
    private String report = "";

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(24, 24, 24, 24);
        root.setBackgroundColor(0xFFF4F6F8);

        TextView title = new TextView(this);
        title.setText("康佳设备硬件检测");
        title.setTextSize(25);
        title.setTypeface(null, Typeface.BOLD);
        title.setTextColor(0xFF17212B);
        root.addView(title);

        TextView hint = new TextView(this);
        hint.setText("本工具只读取设备公开可访问的信息，不会自动上传数据。");
        hint.setTextSize(14);
        hint.setTextColor(0xFF52606D);
        root.addView(hint);

        reportView = new TextView(this);
        reportView.setTextSize(15);
        reportView.setTextColor(0xFF17212B);
        reportView.setTextIsSelectable(true);
        reportView.setPadding(0, 18, 0, 18);

        ScrollView scroll = new ScrollView(this);
        scroll.addView(reportView);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, 0, 1);
        sp.topMargin = 12;
        root.addView(scroll, sp);

        Button share = new Button(this);
        share.setText("分享检测报告给 ChatGPT");
        share.setAllCaps(false);
        share.setOnClickListener(v -> shareReport());
        root.addView(share, new LinearLayout.LayoutParams(-1, -2));
        setContentView(root);

        GLSurfaceView gl = new GLSurfaceView(this);
        gl.setEGLContextClientVersion(2);
        gl.setRenderer(new GLSurfaceView.Renderer() {
            public void onSurfaceCreated(GL10 g, EGLConfig c) {
                String vendor = GLES20.glGetString(GLES20.GL_VENDOR);
                String renderer = GLES20.glGetString(GLES20.GL_RENDERER);
                gpu = (vendor == null ? "" : vendor + " / ") + (renderer == null ? "系统未提供" : renderer);
                runOnUiThread(() -> refreshReport());
            }
            public void onSurfaceChanged(GL10 g, int w, int h) {}
            public void onDrawFrame(GL10 g) {}
        });
        gl.setLayoutParams(new LinearLayout.LayoutParams(1, 1));
        root.addView(gl);
        refreshReport();
    }

    private void refreshReport() {
        StringBuilder s = new StringBuilder();
        s.append("【设备身份】\n品牌：").append(Build.BRAND).append("\n制造商：").append(Build.MANUFACTURER)
         .append("\n型号：").append(Build.MODEL).append("\n设备代号：").append(Build.DEVICE)
         .append("\n产品：").append(Build.PRODUCT).append("\n");
        s.append("\n【系统信息】\nAndroid：").append(Build.VERSION.RELEASE)
         .append("\nAPI：").append(Build.VERSION.SDK_INT).append("\n安全补丁：").append(Build.VERSION.SECURITY_PATCH)
         .append("\n构建指纹：").append(Build.FINGERPRINT).append("\n");
        s.append("\n【CPU / ABI】\n支持 ABI：");
        if (Build.SUPPORTED_ABIS != null) for (String a : Build.SUPPORTED_ABIS) s.append(a).append(" ");
        s.append("\n可用处理器核心数：").append(Runtime.getRuntime().availableProcessors())
         .append("\nCPU 信息：").append(readCpuInfo()).append("\n");
        ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
        ((ActivityManager)getSystemService(ACTIVITY_SERVICE)).getMemoryInfo(mi);
        s.append("\n【内存】\n总 RAM：").append(bytes(mi.totalMem)).append("\n当前可用 RAM：").append(bytes(mi.availMem)).append("\n");
        try {
            StatFs fs = new StatFs(Environment.getDataDirectory().getAbsolutePath());
            s.append("\n【内部存储 /data】\n总量：").append(bytes(fs.getTotalBytes()))
             .append("\n可用：").append(bytes(fs.getAvailableBytes())).append("\n");
        } catch (Exception e) { s.append("\n内部存储：读取失败 ").append(e.getMessage()).append("\n"); }
        WindowManager wm = (WindowManager)getSystemService(WINDOW_SERVICE);
        DisplayMetrics dm = new DisplayMetrics();
        wm.getDefaultDisplay().getRealMetrics(dm);
        s.append("\n【屏幕 / 显示】\n分辨率：").append(dm.widthPixels).append(" × ").append(dm.heightPixels)
         .append("\n密度：").append(dm.densityDpi).append(" dpi")
         .append("\n刷新率：").append(String.format(Locale.US, "%.2f Hz", wm.getDefaultDisplay().getRefreshRate())).append("\n");
        s.append("\n【GPU】\n").append(gpu).append("\n");
        s.append("\n【备注】\n只显示系统允许普通应用读取的信息；部分投影/HDMI参数可能被系统隐藏。\n");
        report = s.toString();
        reportView.setText(report);
    }

    private String readCpuInfo() {
        try (BufferedReader br = new BufferedReader(new FileReader("/proc/cpuinfo"))) {
            String line;
            while ((line = br.readLine()) != null) {
                String low = line.toLowerCase(Locale.US);
                if (low.startsWith("hardware") || low.startsWith("model name") || low.startsWith("processor")) return line.trim();
            }
        } catch (Exception ignored) {}
        return "系统未公开";
    }

    private String bytes(long n) {
        if (n <= 0) return "未知";
        return String.format(Locale.US, "%.2f GB", n / 1073741824.0);
    }

    private void shareReport() {
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType("text/plain");
        i.putExtra(Intent.EXTRA_SUBJECT, "康佳设备硬件检测报告");
        i.putExtra(Intent.EXTRA_TEXT, report);
        startActivity(Intent.createChooser(i, "选择分享方式"));
    }
}
