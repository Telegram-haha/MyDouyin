package com.manting.drama;

import android.app.Activity;
import android.content.Context;
import android.net.nsd.NsdManager;
import android.net.nsd.NsdServiceInfo;
import android.os.Bundle;
import android.graphics.Color;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.ServerSocket;
import java.net.Socket;
import java.security.SecureRandom;
import java.util.Locale;

/**
 * First-stage local network receiver: advertises a session and authenticates a short pairing PIN.
 * It intentionally does not claim to stream video yet.
 */
public final class CastReceiverActivity extends Activity {
    private NsdManager nsd;
    private NsdManager.RegistrationListener registration;
    private ServerSocket server;
    private Thread serverThread;
    private volatile boolean running;
    private String pin;
    private TextView status, address;
    private int port;

    private int dp(float n) { return (int)(n * getResources().getDisplayMetrics().density + 0.5f); }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        build();
        startReceiver();
    }

    private void build() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setPadding(dp(32), dp(24), dp(32), dp(24));
        root.setBackgroundColor(Color.rgb(7,16,31));
        TextView title = new TextView(this);
        title.setText("跨设备连接接收器");
        title.setTextColor(Color.WHITE); title.setTextSize(26); title.setGravity(Gravity.CENTER);
        root.addView(title, new LinearLayout.LayoutParams(-1, dp(60)));
        TextView desc = new TextView(this);
        desc.setText("让手机或电脑与本设备处于同一 Wi-Fi 网络，然后在发送端搜索“曼婷专享港剧”。");
        desc.setTextColor(Color.LTGRAY); desc.setTextSize(15); desc.setGravity(Gravity.CENTER);
        root.addView(desc, new LinearLayout.LayoutParams(-1, dp(70)));
        status = new TextView(this); status.setTextColor(Color.rgb(135,205,170)); status.setTextSize(17); status.setGravity(Gravity.CENTER);
        root.addView(status, new LinearLayout.LayoutParams(-1, dp(48)));
        address = new TextView(this); address.setTextColor(Color.WHITE); address.setTextSize(36); address.setGravity(Gravity.CENTER);
        root.addView(address, new LinearLayout.LayoutParams(-1, dp(70)));
        TextView warning = new TextView(this);
        warning.setText("当前阶段已实现局域网发现与 PIN 配对握手；视频镜像、音频传输和电脑接收端仍在开发，尚不能开始实际投屏。");
        warning.setTextColor(Color.rgb(255,205,130)); warning.setTextSize(13); warning.setGravity(Gravity.CENTER);
        root.addView(warning, new LinearLayout.LayoutParams(-1, dp(80)));
        Button close = new Button(this); close.setText("停止接收并返回"); close.setOnClickListener(v -> finish());
        root.addView(close, new LinearLayout.LayoutParams(-1, dp(52)));
        setContentView(root);
    }

    private void startReceiver() {
        try {
            pin = String.format(Locale.US, "%06d", new SecureRandom().nextInt(1000000));
            server = new ServerSocket(0);
            port = server.getLocalPort();
            running = true;
            serverThread = new Thread(this::acceptLoop, "Manting-Cast-Pairing");
            serverThread.setDaemon(true);
            serverThread.start();
            registerNsd();
            status.setText("等待局域网设备配对");
            address.setText("配对码  " + pin + "\n连接地址  " + localAddress() + ":" + port);
        } catch (Exception e) {
            status.setText("接收器启动失败：" + e.getMessage());
        }
    }

    private String localAddress() {
        try {
            java.util.Enumeration<java.net.NetworkInterface> interfaces =
                    java.net.NetworkInterface.getNetworkInterfaces();
            while (interfaces.hasMoreElements()) {
                java.net.NetworkInterface ni = interfaces.nextElement();
                if (!ni.isUp() || ni.isLoopback()) continue;
                java.util.Enumeration<java.net.InetAddress> addresses = ni.getInetAddresses();
                while (addresses.hasMoreElements()) {
                    java.net.InetAddress candidate = addresses.nextElement();
                    if (candidate instanceof java.net.Inet4Address && !candidate.isLoopbackAddress()) {
                        return candidate.getHostAddress();
                    }
                }
            }
        } catch (Exception ignored) {
            // Keep the receiver usable even when the current network has no IPv4 address.
        }
        return "请检查 Wi-Fi";
    }

    private void registerNsd() {
        nsd = (NsdManager)getSystemService(Context.NSD_SERVICE);
        NsdServiceInfo info = new NsdServiceInfo();
        info.setServiceName("曼婷专享港剧");
        info.setServiceType("_manting-cast._tcp.");
        info.setPort(port);
        registration = new NsdManager.RegistrationListener() {
            @Override public void onRegistrationFailed(NsdServiceInfo s, int error) { runOnUiThread(() -> status.setText("局域网广播失败（" + error + "）")); }
            @Override public void onUnregistrationFailed(NsdServiceInfo s, int error) { }
            @Override public void onServiceRegistered(NsdServiceInfo s) { runOnUiThread(() -> status.setText("已在局域网广播，等待配对")); }
            @Override public void onServiceUnregistered(NsdServiceInfo s) { }
        };
        nsd.registerService(info, NsdManager.PROTOCOL_DNS_SD, registration);
    }

    private void acceptLoop() {
        while (running && server != null && !server.isClosed()) {
            try {
                Socket socket = server.accept();
                socket.setSoTimeout(8000);
                new Thread(() -> handlePair(socket), "Manting-Cast-Pair").start();
            } catch (Exception e) {
                if (running) runOnUiThread(() -> status.setText("连接中断，可退出后重新开启。"));
                break;
            }
        }
    }

    private void handlePair(Socket socket) {
        try (Socket s = socket;
             BufferedReader reader = new BufferedReader(new InputStreamReader(s.getInputStream(), "UTF-8"));
             OutputStreamWriter writer = new OutputStreamWriter(s.getOutputStream(), "UTF-8")) {
            String line = reader.readLine();
            JSONObject request = new JSONObject(line == null ? "{}" : line);
            String suppliedPin = request.optString("pin", "");
            JSONObject response = new JSONObject();
            if (pin.equals(suppliedPin) && "MANTING_CAST_PAIR_V1".equals(request.optString("protocol"))) {
                response.put("ok", true);
                response.put("device", "曼婷专享港剧");
                response.put("protocol", 1);
                runOnUiThread(() -> status.setText("已完成一次设备配对验证"));
            } else {
                response.put("ok", false);
                response.put("error", "PAIRING_REJECTED");
            }
            writer.write(response.toString());
            writer.write("\n");
            writer.flush();
        } catch (Exception ignored) { }
    }

    @Override protected void onDestroy() {
        running = false;
        try { if (server != null) server.close(); } catch (Exception ignored) { }
        try { if (nsd != null && registration != null) nsd.unregisterService(registration); } catch (Exception ignored) { }
        super.onDestroy();
    }
}
