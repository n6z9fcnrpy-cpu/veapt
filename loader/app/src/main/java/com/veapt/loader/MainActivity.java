package com.veapt.loader;

import android.app.Activity;
import android.content.ClipData;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Typeface;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipFile;

public class MainActivity extends Activity {
  static final int BG = 0xFF0B0D14, CARD = 0xFF151927, PURPLE = 0xFF7B4CC4, GREEN = 0xFF8DFF3A, TXT = 0xFFE6EBF7, DIM = 0xFF8790A8, RED = 0xFFFF5A5A, CYAN = 0xFF4DE3FF;
  private static final int PICK_SOUNDS = 42;
  private TextView logv, pillLoader, pillGame, pillMod, stepText; private ScrollView sv; private View fill; private FrameLayout track; private boolean busy; private final List<View> buttons = new ArrayList<>();
  private SpannableStringBuilder logText = new SpannableStringBuilder();

  private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density + .5f); }
  private GradientDrawable grad(int c1, int c2, int r) { GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[] {c1, c2}); g.setCornerRadius(dp(r)); return g; }
  private GradientDrawable round(int color, int r) { GradientDrawable g = new GradientDrawable(); g.setColor(color); g.setCornerRadius(dp(r)); return g; }

  @Override protected void onCreate(Bundle b) {
    super.onCreate(b); ScrollView outer = new ScrollView(this); outer.setBackgroundColor(BG); LinearLayout root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL); root.setPadding(dp(28), dp(22), dp(28), dp(22)); outer.addView(root);
    // header: logo + name
    LinearLayout head = new LinearLayout(this); head.setGravity(Gravity.CENTER_VERTICAL); head.setBackground(grad(0xFF3A1F70, 0xFF120A26, 24)); head.setPadding(dp(18), dp(14), dp(18), dp(14)); ImageView logo = new ImageView(this); logo.setImageResource(R.drawable.logo); head.addView(logo, new LinearLayout.LayoutParams(dp(92), dp(92))); ObjectAnimator pulse = ObjectAnimator.ofPropertyValuesHolder(logo, android.animation.PropertyValuesHolder.ofFloat("scaleX", 1f, 1.08f), android.animation.PropertyValuesHolder.ofFloat("scaleY", 1f, 1.08f)); pulse.setDuration(1400); pulse.setRepeatCount(ValueAnimator.INFINITE); pulse.setRepeatMode(ValueAnimator.REVERSE); pulse.start();
    LinearLayout names = new LinearLayout(this); names.setOrientation(LinearLayout.VERTICAL); names.setPadding(dp(18), 0, 0, 0);
    TextView t = new TextView(this); t.setText("VEAPT"); t.setTextSize(46); t.setTypeface(Typeface.create("sans-serif-black", Typeface.BOLD)); t.setTextColor(GREEN); t.setLetterSpacing(0.12f); names.addView(t);
    TextView s = new TextView(this); s.setText("mod loader for TheNeverEndingWar v1.9"); s.setTextColor(DIM); s.setTextSize(15); names.addView(s); head.addView(names); root.addView(head);
    // status pills
    LinearLayout pills = new LinearLayout(this); pills.setPadding(0, dp(16), 0, dp(10)); pillLoader = pill(); pillGame = pill(); pillMod = pill(); pills.addView(pillLoader); pills.addView(pillGame); pills.addView(pillMod); root.addView(pills);
    // progress card
    LinearLayout card = new LinearLayout(this); card.setOrientation(LinearLayout.VERTICAL); card.setBackground(round(CARD, 18)); card.setPadding(dp(18), dp(14), dp(18), dp(16));
    stepText = new TextView(this); stepText.setTextColor(TXT); stepText.setTextSize(16); stepText.setText("Ready  -  press Check root, then Inject"); card.addView(stepText);
    track = new FrameLayout(this); track.setBackground(round(0xFF232A3F, 8)); fill = new View(this); fill.setBackground(round(GREEN, 8)); track.addView(fill, new FrameLayout.LayoutParams(0, dp(12)));
    LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(-1, dp(12)); tl.topMargin = dp(10); card.addView(track, tl); root.addView(card, new LinearLayout.LayoutParams(-1, -2));
    // buttons
    Button inject = button("INJECT  VEAPT INTO THE GAME", GREEN, 0xFF0B0D14, 20, () -> new Injector(this, this::say).inject()); LinearLayout.LayoutParams il = new LinearLayout.LayoutParams(-1, dp(74)); il.topMargin = dp(16); root.addView(inject, il);
    root.addView(row(button("Check root", PURPLE, TXT, 15, () -> new Injector(this, this::say).checkRoot()), button("Launch game", PURPLE, TXT, 15, this::launch), button("Restore original", 0xFF3A2A55, TXT, 15, () -> new Injector(this, this::say).restore())));
    root.addView(row(button("Add sounds", 0xFF232A3F, TXT, 15, this::pickSounds), button("Show log", 0xFF232A3F, TXT, 15, () -> new Injector(this, this::say).showLog()), button("Update", 0xFF232A3F, GREEN, 15, () -> new Injector(this, this::say).selfUpdate(true)), button("Key ID", 0xFF232A3F, TXT, 15, () -> new Injector(this, this::say).keyId())));
    root.addView(row(button("Test: install WITHOUT mods (diagnostic)", 0xFF3A2A55, TXT, 14, () -> new Injector(this, this::say).inject(false))));
    // log
    TextView lh = new TextView(this); lh.setText("LOG"); lh.setTextColor(DIM); lh.setLetterSpacing(0.2f); lh.setTextSize(13); lh.setPadding(dp(4), dp(18), 0, dp(6)); root.addView(lh);
    sv = new ScrollView(this); sv.setBackground(round(CARD, 14)); sv.setPadding(dp(14), dp(12), dp(14), dp(12)); logv = new TextView(this); logv.setTextColor(TXT); logv.setTypeface(Typeface.MONOSPACE); logv.setTextSize(14); sv.addView(logv);
    root.addView(sv, new LinearLayout.LayoutParams(-1, dp(300)));
    setContentView(outer); refreshPills();
    new Thread(() -> { try { new Injector(this, this::say).selfUpdate(false); } catch (Throwable e) { say("update check skipped: " + e.getMessage()); } }).start();
    say("Ready. 1) Check root  2) Inject  3) Launch game  4) hold X + top trigger in-game to open the menu.");
  }
  @Override protected void onResume() { super.onResume(); if (pillLoader != null) refreshPills(); }

  private TextView pill() { TextView p = new TextView(this); p.setTextSize(13); p.setTextColor(TXT); p.setPadding(dp(14), dp(7), dp(14), dp(7)); p.setBackground(round(CARD, 20)); LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-2, -2); l.rightMargin = dp(8); p.setLayoutParams(l); return p; }
  private void refreshPills() {
    String ver = "?"; try { ver = getPackageManager().getPackageInfo(getPackageName(), 0).versionName; } catch (Exception ignored) {}
    pillLoader.setText("loader v" + ver); boolean installed = false, injected = false;
    try { ApplicationInfo ai = getPackageManager().getApplicationInfo(Injector.PKG, 0); installed = true; try (ZipFile z = new ZipFile(ai.sourceDir)) { injected = z.getEntry("lib/arm64-v8a/libmain_orig.so") != null; } } catch (Exception ignored) {}
    pillGame.setText(installed ? "game: installed" : "game: NOT installed"); pillGame.setTextColor(installed ? GREEN : RED);
    pillMod.setText(injected ? "VEAPT: injected" : "VEAPT: not injected"); pillMod.setTextColor(injected ? GREEN : DIM);
  }
  private Button button(String label, int color, int textColor, int size, Task task) {
    Button b = new Button(this); b.setText(label); b.setAllCaps(false); b.setTextSize(size); b.setTextColor(textColor); b.setTypeface(Typeface.DEFAULT_BOLD); b.setBackground(grad(color, shade(color), 16));
    b.setOnClickListener(v -> { if (busy) return; busy = true; setBusy(true); new Thread(() -> { try { task.run(); } catch (Throwable e) { say("ERROR: " + e); } finally { busy = false; runOnUiThread(() -> { setBusy(false); refreshPills(); }); } }).start(); });
    buttons.add(b); return b;
  }
  private int shade(int c) { int r = (c >> 16 & 255) * 70 / 100, g = (c >> 8 & 255) * 70 / 100, bl = (c & 255) * 70 / 100; return 0xFF000000 | r << 16 | g << 8 | bl; }
  private LinearLayout row(View... vs) { LinearLayout r = new LinearLayout(this); r.setPadding(0, dp(10), 0, 0); for (View v : vs) { LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(0, dp(60), 1f); l.rightMargin = dp(6); l.leftMargin = dp(6); r.addView(v, l); } return r; }
  private void setBusy(boolean on) { for (View v : buttons) v.setAlpha(on ? 0.45f : 1f); }
  private void launch() { Intent i = getPackageManager().getLaunchIntentForPackage(Injector.PKG); if (i != null) startActivity(i); else say("ERROR: the game is not installed"); }
  interface Task { void run() throws Exception; }

  private void pickSounds() {
    Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT); i.setType("audio/*"); i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
    i.addCategory(Intent.CATEGORY_OPENABLE); startActivityForResult(i, PICK_SOUNDS); busy = false; setBusy(false);
  }
  @Override protected void onActivityResult(int req, int res, Intent data) {
    if (req != PICK_SOUNDS || res != RESULT_OK || data == null) return;
    busy = true; setBusy(true);
    new Thread(() -> {
      try {
        Injector inj = new Injector(this, this::say);
        if (!inj.checkRoot()) return;
        String dst = "/sdcard/Android/data/" + Injector.PKG + "/files/sounds";
        inj.run("mkdir -p " + dst);
        List<Uri> uris = new ArrayList<>();
        if (data.getClipData() != null) { ClipData cd = data.getClipData(); for (int i = 0; i < cd.getItemCount(); i++) uris.add(cd.getItemAt(i).getUri()); }
        else if (data.getData() != null) uris.add(data.getData());
        int ok = 0;
        for (Uri u : uris) {
          String name = getFileName(u); if (name == null) name = "sound_" + ok;
          say("importing: " + name);
          try {
            String base = name.contains(".") ? name.substring(0, name.lastIndexOf('.')) : name;
            File wav = new File(getFilesDir(), base + ".wav");
            if (name.toLowerCase().endsWith(".wav")) {
              try (InputStream is = getContentResolver().openInputStream(u); OutputStream os = new FileOutputStream(wav)) { byte[] buf = new byte[65536]; int r; while ((r = is.read(buf)) > 0) os.write(buf, 0, r); }
            } else {
              decodeToWav(u, wav);
            }
            inj.run("cp " + wav.getPath() + " " + dst + "/" + base + ".wav && chmod 666 " + dst + "/" + base + ".wav");
            wav.delete(); ok++;
          } catch (Exception e) { say("failed: " + name + " - " + e.getMessage()); }
        }
        say(ok + " sound(s) added. Open the SOUNDS tab in the VEAPT menu.");
      } catch (Throwable e) { say("ERROR: " + e); } finally { busy = false; runOnUiThread(() -> { setBusy(false); refreshPills(); }); }
    }).start();
  }
  private String getFileName(Uri u) {
    try (Cursor c = getContentResolver().query(u, null, null, null, null)) { if (c != null && c.moveToFirst()) { int i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME); if (i >= 0) return c.getString(i); } } catch (Exception ignored) {} return null;
  }
  private void decodeToWav(Uri src, File dst) throws Exception {
    MediaExtractor ext = new MediaExtractor(); ext.setDataSource(this, src, null); ext.selectTrack(0);
    MediaFormat fmt = ext.getTrackFormat(0); String mime = fmt.getString(MediaFormat.KEY_MIME);
    MediaCodec codec = MediaCodec.createDecoderByType(mime); codec.configure(fmt, null, null, 0); codec.start();
    ByteArrayOutputStream pcm = new ByteArrayOutputStream();
    MediaCodec.BufferInfo info = new MediaCodec.BufferInfo(); boolean eos = false;
    while (true) {
      if (!eos) { int idx = codec.dequeueInputBuffer(10000); if (idx >= 0) { ByteBuffer buf = codec.getInputBuffer(idx); int n = ext.readSampleData(buf, 0); if (n < 0) { codec.queueInputBuffer(idx, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM); eos = true; } else { codec.queueInputBuffer(idx, 0, n, ext.getSampleTime(), 0); ext.advance(); } } }
      int idx = codec.dequeueOutputBuffer(info, 10000);
      if (idx >= 0) { ByteBuffer buf = codec.getOutputBuffer(idx); byte[] chunk = new byte[info.size]; buf.get(chunk); pcm.write(chunk); codec.releaseOutputBuffer(idx, false); if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break; }
      else if (idx == MediaCodec.INFO_TRY_AGAIN_LATER && eos) break;
    }
    codec.stop(); codec.release(); ext.release();
    int ch = fmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT) ? fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT) : 2;
    int rate = fmt.containsKey(MediaFormat.KEY_SAMPLE_RATE) ? fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE) : 48000;
    byte[] raw = pcm.toByteArray(); writeWav(dst, raw, ch, rate);
  }
  private void writeWav(File f, byte[] pcm, int ch, int rate) throws IOException {
    int bps = 16, byteRate = rate * ch * bps / 8, block = ch * bps / 8, dataLen = pcm.length;
    try (FileOutputStream o = new FileOutputStream(f)) {
      ByteBuffer h = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN);
      h.put("RIFF".getBytes()); h.putInt(36 + dataLen); h.put("WAVE".getBytes());
      h.put("fmt ".getBytes()); h.putInt(16); h.putShort((short) 1); h.putShort((short) ch); h.putInt(rate); h.putInt(byteRate); h.putShort((short) block); h.putShort((short) bps);
      h.put("data".getBytes()); h.putInt(dataLen); o.write(h.array()); o.write(pcm);
    }
  }

  private void progress(float f, int color, String label) { runOnUiThread(() -> { fill.setBackground(grad(color, shade(color), 8)); int w = (int) (track.getWidth() * f); FrameLayout.LayoutParams p = (FrameLayout.LayoutParams) fill.getLayoutParams(); p.width = w; fill.setLayoutParams(p); if (label != null) stepText.setText(label); }); }
  private void say(String m) {
    int color = TXT; String u = m.toUpperCase();
    if (u.startsWith("ERROR") || u.contains("NO ROOT") || u.contains("FAILED")) { color = RED; progress(1f, RED, "Stopped - see the log"); }
    else if (m.startsWith("DONE") || u.startsWith("ROOT OK") || u.contains("UP TO DATE")) { color = GREEN; if (m.startsWith("DONE")) progress(1f, GREEN, "Done"); }
    else if (m.startsWith("[")) { color = CYAN; try { int n = Integer.parseInt(m.substring(1, m.indexOf('/'))); progress(n / 7f, GREEN, "Step " + m.substring(1, m.indexOf(']'))); } catch (Exception ignored) {} }
    else if (u.contains("UPDATE AVAILABLE")) color = 0xFFFFD25A;
    final int c = color; runOnUiThread(() -> { int st = logText.length(); logText.append(m).append('\n'); logText.setSpan(new ForegroundColorSpan(c), st, logText.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE); logv.setText(logText); sv.post(() -> sv.fullScroll(ScrollView.FOCUS_DOWN)); });
  }
}
