package com.veapt.loader;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.*;

public class MainActivity extends Activity {
  private TextView logv; private ScrollView sv; private boolean busy;
  @Override protected void onCreate(Bundle b) {
    super.onCreate(b); LinearLayout root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL); root.setBackgroundColor(Color.rgb(10, 12, 20)); root.setPadding(40, 30, 40, 30);
    TextView t = new TextView(this); t.setText("VEAPT"); t.setTextSize(44); t.setTypeface(Typeface.MONOSPACE, Typeface.BOLD); t.setTextColor(Color.rgb(0, 229, 255)); root.addView(t);
    TextView s = new TextView(this); s.setText("loader for TheNeverEndingWar v1.9  -  needs root (Singularity)"); s.setTextColor(Color.GRAY); s.setTextSize(16); root.addView(s);
    LinearLayout row = new LinearLayout(this); row.setGravity(Gravity.CENTER_VERTICAL); row.setPadding(0, 24, 0, 24);
    row.addView(btn("Check root", () -> new Injector(this, this::say).checkRoot()));
    row.addView(btn("Inject", () -> new Injector(this, this::say).inject()));
    row.addView(btn("Update", () -> new Injector(this, this::say).selfUpdate(true)));
    row.addView(btn("Show log", () -> new Injector(this, this::say).showLog()));
    row.addView(btn("Sounds", () -> new Injector(this, this::say).sounds()));
    row.addView(btn("Restore original", () -> new Injector(this, this::say).restore()));
    Button launch = new Button(this); launch.setText("Launch game"); launch.setOnClickListener(v -> { Intent i = getPackageManager().getLaunchIntentForPackage(Injector.PKG); if (i != null) startActivity(i); else say("game not installed"); }); row.addView(launch);
    root.addView(row);
    sv = new ScrollView(this); logv = new TextView(this); logv.setTextColor(Color.rgb(225, 232, 245)); logv.setTypeface(Typeface.MONOSPACE); logv.setTextSize(15); sv.addView(logv); root.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1f));
    setContentView(root); new Thread(() -> { try { new Injector(this, this::say).selfUpdate(false); } catch (Throwable e) { say("update check skipped: " + e.getMessage()); } }).start(); say("Ready. Press Check root first. Inject backs up your save, replaces the game with a VEAPT-patched copy, then restores the save.");
  }
  private Button btn(String label, Task task) {
    Button b = new Button(this); b.setText(label); b.setOnClickListener(v -> { if (busy) return; busy = true; new Thread(() -> { try { task.run(); } catch (Throwable e) { say("ERROR: " + e); } finally { busy = false; } }).start(); }); return b;
  }
  interface Task { void run() throws Exception; }
  private void say(String m) { runOnUiThread(() -> { logv.append(m + "\n"); sv.post(() -> sv.fullScroll(ScrollView.FOCUS_DOWN)); }); }
}
