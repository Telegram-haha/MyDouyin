package com.manting.drama;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Enumeration;

/** Small, foreground-only HTTP control page bound to the projector's private LAN address. */
public final class LanControlServer {
    public interface Listener {
        void onImport(String key, String value);
    }

    private volatile boolean running;
    private ServerSocket socket;
    private Thread worker;
    private String address = "";

    public synchronized boolean start(Listener listener) {
        stop();
        try {
            InetAddress lan = findPrivateIpv4();
            if (lan == null) return false;
            ServerSocket server = new ServerSocket();
            server.setReuseAddress(true);
            server.bind(new InetSocketAddress(lan, 0), 8);
            socket = server;
            address = "http://" + lan.getHostAddress() + ":" + server.getLocalPort() + "/";
            running = true;
            worker = new Thread(() -> serve(server, listener), "Manting-LAN-Control");
            worker.setDaemon(true);
            worker.start();
            return true;
        } catch (Exception e) {
            stop();
            return false;
        }
    }

    public synchronized void stop() {
        running = false;
        if (socket != null) {
            try { socket.close(); } catch (Exception ignored) { }
            socket = null;
        }
        worker = null;
        address = "";
    }

    public boolean isRunning() { return running; }
    public String getAddress() { return address; }

    private InetAddress findPrivateIpv4() throws Exception {
        Enumeration<NetworkInterface> all = NetworkInterface.getNetworkInterfaces();
        InetAddress fallback = null;
        while (all != null && all.hasMoreElements()) {
            NetworkInterface nic = all.nextElement();
            if (!nic.isUp() || nic.isLoopback() || nic.isVirtual()) continue;
            Enumeration<InetAddress> addresses = nic.getInetAddresses();
            while (addresses.hasMoreElements()) {
                InetAddress candidate = addresses.nextElement();
                if (!(candidate instanceof Inet4Address) || candidate.isLoopbackAddress()) continue;
                byte[] b = candidate.getAddress();
                boolean privateIp = (b[0] & 255) == 10
                    || ((b[0] & 255) == 172 && (b[1] & 255) >= 16 && (b[1] & 255) <= 31)
                    || ((b[0] & 255) == 192 && (b[1] & 255) == 168);
                if (!privateIp) continue;
                String name = nic.getName().toLowerCase();
                if (name.startsWith("wlan") || name.contains("wifi") || name.startsWith("eth")) return candidate;
                if (fallback == null) fallback = candidate;
            }
        }
        return fallback;
    }

    private void serve(ServerSocket server, Listener listener) {
        while (running) {
            try {
                Socket client = server.accept();
                client.setSoTimeout(6000);
                handle(client, listener);
            } catch (Exception e) {
                if (running) android.util.Log.w("MantingLAN", "LAN request failed", e);
            }
        }
    }

    private void handle(Socket client, Listener listener) {
        try (Socket s = client) {
            InputStream in = s.getInputStream();
            OutputStream out = s.getOutputStream();
            String header = readHeader(in);
            if (header.isEmpty()) return;
            String[] lines = header.split("\\r?\\n");
            String[] first = lines[0].split(" ");
            if (first.length < 2) { respond(out, 400, "text/plain; charset=utf-8", "Bad Request"); return; }
            String method = first[0];
            String path = first[1];
            int length = 0;
            for (int i = 1; i < lines.length; i++) {
                int colon = lines[i].indexOf(':');
                if (colon > 0 && "content-length".equalsIgnoreCase(lines[i].substring(0, colon).trim())) {
                    try { length = Integer.parseInt(lines[i].substring(colon + 1).trim()); } catch (Exception ignored) { }
                }
            }
            if (length < 0 || length > 8192) { respond(out, 413, "text/plain; charset=utf-8", "Payload too large"); return; }
            if ("GET".equals(method) && ("/".equals(path) || "/index.html".equals(path))) {
                respond(out, 200, "text/html; charset=utf-8", page());
                return;
            }
            if ("GET".equals(method) && "/health".equals(path)) {
                respond(out, 200, "application/json; charset=utf-8", "{\\"ok\\":true}");
                return;
            }
            if ("POST".equals(method) && "/api/source".equals(path)) {
                byte[] body = readBody(in, length);
                JSONObject json = new JSONObject(new String(body, StandardCharsets.UTF_8));
                String key = json.optString("key", "");
                String value = json.optString("value", "").trim();
                if (!("source_vod".equals(key) || "source_live".equals(key) || "source_epg".equals(key))
                    || !(value.startsWith("https://") || value.startsWith("http://"))) {
                    respond(out, 400, "application/json; charset=utf-8", "{\\"ok\\":false,\\"message\\":\\"请填写有效的 HTTP/HTTPS 数据源地址\\"}");
                    return;
                }
                listener.onImport(key, value);
                respond(out, 202, "application/json; charset=utf-8", "{\\"ok\\":true,\\"message\\":\\"已发送到电视端，正在验证来源\\"}");
                return;
            }
            respond(out, 404, "text/plain; charset=utf-8", "Not Found");
        } catch (Exception e) {
            try { respond(client.getOutputStream(), 400, "text/plain; charset=utf-8", "Invalid request"); } catch (Exception ignored) { }
        }
    }

    private String readHeader(InputStream in) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        int state = 0;
        while (out.size() < 16384) {
            int b = in.read();
            if (b < 0) break;
            out.write(b);
            if ((state == 0 || state == 2) && b == '\\r') state++;
            else if ((state == 1 || state == 3) && b == '\\n') {
                state++;
                if (state == 4) break;
            } else state = b == '\\r' ? 1 : 0;
        }
        return out.toString("UTF-8");
    }

    private byte[] readBody(InputStream in, int length) throws Exception {
        byte[] body = new byte[length];
        int offset = 0;
        while (offset < length) {
            int n = in.read(body, offset, length - offset);
            if (n < 0) throw new IllegalStateException("incomplete body");
            offset += n;
        }
        return body;
    }

    private void respond(OutputStream out, int status, String type, String body) throws Exception {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        String reason = status == 200 ? "OK" : status == 202 ? "Accepted" : status == 400 ? "Bad Request" : status == 413 ? "Payload Too Large" : "Not Found";
        String headers = "HTTP/1.1 " + status + " " + reason + "\r\n"
            + "Content-Type: " + type + "\r\n"
            + "Content-Length: " + bytes.length + "\r\n"
            + "Cache-Control: no-store\r\n"
            + "Connection: close\r\n\r\n";
        out.write(headers.getBytes(StandardCharsets.US_ASCII));
        out.write(bytes);
        out.flush();
    }

    private String page() {
        return "<!doctype html><html lang='zh-CN'><meta charset='utf-8'><meta name='viewport' content='width=device-width,initial-scale=1'>"
            + "<title>曼婷专享港剧 · 局域网控制</title><style>"
            + "body{margin:0;background:#100d26;color:#f8f3ff;font:16px system-ui;padding:22px}"
            + "main{max-width:680px;margin:auto}h2{font-size:22px}p{color:#cfc3e9;line-height:1.6}"
            + "section{background:#ffffff18;border:1px solid #ffffff40;border-radius:18px;padding:18px;margin:14px 0;backdrop-filter:blur(18px)}"
            + "label{display:block;margin:8px 0;color:#eee4ff}input{box-sizing:border-box;width:100%;padding:14px;border-radius:12px;border:1px solid #ffffff55;background:#17122f;color:white;font-size:15px}"
            + "button{margin-top:12px;padding:13px 18px;border:0;border-radius:12px;background:#8e5be8;color:white;font-weight:700;font-size:15px;width:100%}"
            + "#msg{padding:12px;border-radius:12px;background:#ffffff18;min-height:24px}</style><main>"
            + "<h2>曼婷专享港剧 · 手机局域网控制</h2><p>手机与投影仪连接同一 Wi-Fi，即可把数据源地址发送到电视端。此页面只在当前局域网内提供，不支持上传本地文件。</p>"
            + "<section><label>影视数据源（TVBox JSON 配置地址）</label><input id='vod' placeholder='粘贴 TVBox JSON 配置 URL'><button onclick='send("source_vod","vod")'>发送到电视端</button></section>"
            + "<section><label>电视直播源（M3U 地址）</label><input id='live' placeholder='粘贴 M3U / TXT 地址'><button onclick='send("source_live","live")'>发送到电视端</button></section>"
            + "<section><label>EPG 节目单（XMLTV 地址）</label><input id='epg' placeholder='粘贴 XMLTV 地址'><button onclick='send("source_epg","epg")'>发送到电视端</button></section>"
            + "<p id='msg'>等待操作…</p></main><script>async function send(key,id){const value=document.getElementById(id).value.trim();if(!value){document.getElementById('msg').textContent='请先粘贴数据源地址';return;}try{const r=await fetch('/api/source',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({key,value})});const j=await r.json();document.getElementById('msg').textContent=j.message||'发送完成';}catch(e){document.getElementById('msg').textContent='发送失败，请确认手机和投影仪在同一 Wi-Fi';}}</script></html>";
    }
}
