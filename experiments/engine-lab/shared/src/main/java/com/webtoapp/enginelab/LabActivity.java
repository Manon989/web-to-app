package com.webtoapp.enginelab;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;

public abstract class LabActivity extends Activity {
    protected interface Engine {
        View view();
        void load(String url);
        void html(String html);
        boolean canBack();
        void back();
        void reload();
        void close();
        default void pause() {}
        default void resume() {}
        default void activityResult(int req, int result, Intent data) {}
        default void permissions(int req, String[] permissions, int[] results) {}
    }
    private Engine engine;
    private EditText address;
    protected abstract Engine createEngine();
    protected abstract String engineName();
    private int dp(int n) { return Math.round(n * getResources().getDisplayMetrics().density); }
    private void button(LinearLayout bar, String label, Runnable action) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setOnClickListener(v -> action.run());
        bar.addView(b, new LinearLayout.LayoutParams(0, dp(46), 1));
    }
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.WHITE);
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
        TextView title = new TextView(this);
        title.setText(engineName() + "  ·  内核实验");
        title.setTextSize(16);
        title.setTextColor(Color.BLACK);
        title.setPadding(dp(12), dp(8), dp(12), dp(3));
        root.addView(title);
        address = new EditText(this);
        address.setText("http://127.0.0.1:8000");
        address.setSingleLine(true);
        address.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_URI);
        address.setSelectAllOnFocus(true);
        root.addView(address, new LinearLayout.LayoutParams(-1, dp(48)));
        LinearLayout bar = new LinearLayout(this);
        button(bar, "打开酒馆", this::openAddress);
        button(bar, "测试页", this::openFixture);
        button(bar, "返回", () -> { if (engine != null && engine.canBack()) engine.back(); });
        button(bar, "刷新", () -> { if (engine != null) engine.reload(); });
        root.addView(bar);
        FrameLayout surface = new FrameLayout(this);
        root.addView(surface, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
        root.requestApplyInsets();
        try {
            engine = createEngine();
            View view = engine.view();
            if (view.getParent() instanceof ViewGroup) ((ViewGroup) view.getParent()).removeView(view);
            surface.addView(view, new FrameLayout.LayoutParams(-1, -1));
            openFixture();
        } catch (RuntimeException | LinkageError e) {
            TextView error = new TextView(this);
            error.setText("内核初始化失败：" + e.getClass().getSimpleName() + "\n" + e.getMessage());
            error.setTextColor(Color.BLACK);
            error.setPadding(dp(16), dp(16), dp(16), dp(16));
            surface.addView(error);
        }
    }
    private void openAddress() {
        if (engine == null) return;
        String value = address.getText().toString().trim();
        Uri uri = Uri.parse(value);
        String host = uri.getHost(), scheme = uri.getScheme();
        boolean local = "localhost".equalsIgnoreCase(host) || "127.0.0.1".equals(host) || "[::1]".equals(host) || "::1".equals(host);
        if (host == null || uri.getUserInfo() != null || !("https".equalsIgnoreCase(scheme) || ("http".equalsIgnoreCase(scheme) && local))) {
            Toast.makeText(this, "请输入 HTTPS 或本机 HTTP 地址", Toast.LENGTH_SHORT).show();
            return;
        }
        ((InputMethodManager)getSystemService(Context.INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(address.getWindowToken(), 0);
        address.clearFocus();
        engine.load(value);
    }
    private void openFixture() {
        if (engine == null) return;
        try (java.io.InputStream input = getAssets().open("fixture.html")) {
            java.io.ByteArrayOutputStream output = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192]; int n;
            while ((n = input.read(buf)) != -1) output.write(buf, 0, n);
            engine.html(output.toString("UTF-8"));
        } catch (java.io.IOException e) {
            Toast.makeText(this, "无法读取测试页", Toast.LENGTH_SHORT).show();
        }
    }
    @Override public void onBackPressed() {
        if (engine != null && engine.canBack()) engine.back(); else super.onBackPressed();
    }
    @Override protected void onResume() { super.onResume(); if (engine != null) engine.resume(); }
    @Override protected void onPause() { if (engine != null) engine.pause(); super.onPause(); }
    @Override protected void onDestroy() { if (engine != null) { engine.close(); engine=null; } super.onDestroy(); }
    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (engine != null) engine.activityResult(request, result, data);
    }
    @Override public void onRequestPermissionsResult(int req, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(req, permissions, results);
        if (engine != null) engine.permissions(req, permissions, results);
    }
}
