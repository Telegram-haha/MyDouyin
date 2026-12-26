package com.manting.drama;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONObject;

import java.util.List;

/** On-device controls for opt-in text memory. No cloud sync is implemented here. */
public final class MemoryCenterActivity extends Activity {
    private ConversationMemoryStore store;
    private LinearLayout results;
    private TextView status;
    private EditText query;
    private int dp(float n) { return (int)(n * getResources().getDisplayMetrics().density + 0.5f); }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        store = new ConversationMemoryStore(this);
        build();
        renderStatus();
    }

    private TextView text(String value, int size, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value); t.setTextSize(size); t.setTextColor(Color.WHITE);
        if (bold) t.setTypeface(null, android.graphics.Typeface.BOLD);
        t.setGravity(Gravity.CENTER_VERTICAL);
        return t;
    }

    private void build() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(16), dp(20), dp(16));
        root.setBackgroundColor(Color.rgb(7,16,31));

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = text("长期记忆中心", 24, true);
        top.addView(title, new LinearLayout.LayoutParams(0, dp(48), 1));
        Button back = new Button(this); back.setText("返回"); back.setOnClickListener(v -> finish());
        top.addView(back); root.addView(top);

        status = text("", 14, false);
        status.setTextColor(Color.rgb(170,190,215));
        root.addView(status, new LinearLayout.LayoutParams(-1, dp(62)));

        Button toggle = new Button(this);
        toggle.setText("开启 / 关闭长期记忆");
        toggle.setOnClickListener(v -> toggleMemory());
        root.addView(toggle, new LinearLayout.LayoutParams(-1, dp(48)));

        TextView note = text("仅保存文字，不保存原始录音；默认关闭。开启后记录的数据只保存在本机，此版本尚未启用云端同步。", 12, false);
        note.setTextColor(Color.rgb(170,190,215));
        root.addView(note, new LinearLayout.LayoutParams(-1, dp(58)));

        query = new EditText(this);
        query.setSingleLine(true);
        query.setHint("搜索已保存的对话文字");
        root.addView(query, new LinearLayout.LayoutParams(-1, dp(48)));

        LinearLayout actions = new LinearLayout(this);
        Button search = new Button(this); search.setText("搜索");
        search.setOnClickListener(v -> search());
        Button export = new Button(this); export.setText("导出记录");
        export.setOnClickListener(v -> export());
        Button clear = new Button(this); clear.setText("清空全部");
        clear.setOnClickListener(v -> confirmClear());
        actions.addView(search, new LinearLayout.LayoutParams(0, dp(48), 1));
        actions.addView(export, new LinearLayout.LayoutParams(0, dp(48), 1));
        actions.addView(clear, new LinearLayout.LayoutParams(0, dp(48), 1));
        root.addView(actions);

        ScrollView scroll = new ScrollView(this);
        results = new LinearLayout(this); results.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(results);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
    }

    private void renderStatus() {
        boolean enabled = ConversationMemoryStore.isEnabled(this);
        status.setText("记忆状态："+(enabled ? "已开启" : "已关闭")+
                "\n本地记录；默认不上传，不保存音频。");
    }

    private void toggleMemory() {
        boolean enabled = ConversationMemoryStore.isEnabled(this);
        if (enabled) {
            new AlertDialog.Builder(this).setTitle("关闭长期记忆")
                    .setMessage("关闭后将停止保存新的对话文字。已有记录仍保留，可在本页查看或清空。")
                    .setNegativeButton("取消", null)
                    .setPositiveButton("关闭", (d,w) -> {
                        ConversationMemoryStore.setEnabled(this, false);
                        renderStatus();
                    }).show();
        } else {
            new AlertDialog.Builder(this).setTitle("开启长期记忆")
                    .setMessage("开启后，APP 将保存你与助手的文字对话和偏好，便于以后回忆。不会保存原始录音；当前版本只保存在本机。你可以随时关闭、导出或清空。是否开启？")
                    .setNegativeButton("暂不开启", null)
                    .setPositiveButton("同意并开启", (d,w) -> {
                        ConversationMemoryStore.setEnabled(this, true);
                        renderStatus();
                    }).show();
        }
    }

    private void search() {
        results.removeAllViews();
        if (!ConversationMemoryStore.isEnabled(this)) {
            addResult("请先开启长期记忆。");
            return;
        }
        final String term = query.getText().toString().trim();
        if (term.isEmpty()) { addResult("请输入要搜索的词语。"); return; }
        new Thread(() -> {
            List<ConversationMemoryStore.Message> rows = store.searchMessages(term, 60);
            runOnUiThread(() -> {
                if (rows.isEmpty()) addResult("没有找到已保存的对话。");
                for (ConversationMemoryStore.Message row : rows) {
                    addResult((row.role.equals("user") ? "你：" : "助手：") + row.text);
                }
            });
        }).start();
    }

    private void export() {
        if (!ConversationMemoryStore.isEnabled(this)) {
            new AlertDialog.Builder(this).setMessage("长期记忆尚未开启。").setPositiveButton("知道了", null).show();
            return;
        }
        new Thread(() -> {
            try {
                JSONObject data = store.exportJson();
                runOnUiThread(() -> {
                    Intent share = new Intent(Intent.ACTION_SEND);
                    share.setType("application/json");
                    share.putExtra(Intent.EXTRA_TEXT, data.toString());
                    startActivity(Intent.createChooser(share, "导出曼婷专享港剧记忆"));
                });
            } catch (Exception e) {
                runOnUiThread(() -> new AlertDialog.Builder(this)
                        .setMessage("导出失败，请稍后重试。").setPositiveButton("知道了", null).show());
            }
        }).start();
    }

    private void confirmClear() {
        new AlertDialog.Builder(this).setTitle("清空全部记忆")
                .setMessage("这会删除本机保存的所有对话和偏好，并关闭长期记忆。此操作无法撤销。")
                .setNegativeButton("取消", null)
                .setPositiveButton("确认清空", (d,w) -> new Thread(() -> {
                    store.clearAllMemory(this);
                    runOnUiThread(() -> { results.removeAllViews(); renderStatus(); addResult("本机记忆已清空。"); });
                }).start()).show();
    }

    private void addResult(String value) {
        TextView row = text(value, 13, false);
        row.setPadding(dp(12), dp(10), dp(12), dp(10));
        row.setBackgroundColor(Color.rgb(18,37,66));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(6);
        results.addView(row, lp);
    }

    @Override protected void onDestroy() {
        if (store != null) store.close();
        super.onDestroy();
    }
}
