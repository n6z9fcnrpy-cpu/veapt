package com.veapt.loader;

import android.content.Context;
import android.content.pm.PackageManager;
import com.android.apksig.ApkSigner;
import org.bouncycastle.asn1.x500.X500Name;
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter;
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;
import java.io.*;
import java.math.BigInteger;
import java.security.*;
import java.security.cert.X509Certificate;
import java.security.spec.PKCS8EncodedKeySpec;
import java.util.*;

final class Injector {
  static final String PKG = "com.sef.THEWARRR", DIR = "/sdcard/VEAPT", TMP = "/data/local/tmp";
  interface Log { void say(String s); }
  private final Context ctx; private final Log log; private String su;
  Injector(Context c, Log l) { ctx = c; log = l; }

  // ---- root ----
  String run(String cmd) throws IOException, InterruptedException {
    Process p = new ProcessBuilder(su, "-c", cmd).redirectErrorStream(true).start(); StringBuilder sb = new StringBuilder();
    try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()))) { String l; while ((l = r.readLine()) != null) sb.append(l).append('\n'); }
    int rc = p.waitFor(); if (rc != 0) throw new IOException("command failed (" + rc + "): " + cmd + "\n" + sb); return sb.toString();
  }
  boolean checkRoot() {
    String[] c = {"su", "/system/bin/su", "/system/xbin/su", "/sbin/su", "/debug_ramdisk/su", "/data/local/tmp/su", "/su/bin/su"}; StringBuilder tried = new StringBuilder();
    for (String s : c) {
      try { Process p = new ProcessBuilder(s, "-c", "id").redirectErrorStream(true).start(); String o = new BufferedReader(new InputStreamReader(p.getInputStream())).readLine(); p.waitFor();
        if (o != null && o.contains("uid=0")) { su = s; log.say("ROOT OK via " + s + "  (" + o + ")"); return true; } tried.append("\n  ").append(s).append(" -> ").append(o);
      } catch (Exception e) { tried.append("\n  ").append(s).append(" -> ").append(e.getMessage()); }
    }
    log.say("NO ROOT. Nothing was changed.\nRoot with Singularity first (it is lost on every reboot), then press Check root again.\nTried:" + tried); return false;
  }

  // ---- signing key (generated on this headset, never leaves it) ----
  private PrivateKey key; private X509Certificate cert;
  private void loadKey() throws Exception {
    File kf = new File(ctx.getFilesDir(), "veapt.key"), cf = new File(ctx.getFilesDir(), "veapt.crt");
    if (!kf.exists()) {
      if (su != null) try { run("cp " + DIR + "/veapt.key " + kf.getPath() + " && cp " + DIR + "/veapt.crt " + cf.getPath() + " && chmod 666 " + kf.getPath() + " " + cf.getPath()); } catch (Exception ignored) {}
    }
    if (!kf.exists()) {
      KeyPairGenerator g = KeyPairGenerator.getInstance("RSA"); g.initialize(2048); KeyPair kp = g.generateKeyPair(); X500Name n = new X500Name("CN=VEAPT");
      long now = System.currentTimeMillis(); X509Certificate c = new JcaX509CertificateConverter().getCertificate(new JcaX509v3CertificateBuilder(n, BigInteger.valueOf(now), new Date(now - 86400000L), new Date(now + 3650L * 86400000L), n, kp.getPublic()).build(new JcaContentSignerBuilder("SHA256withRSA").build(kp.getPrivate())));
      try (FileOutputStream o = new FileOutputStream(kf)) { o.write(kp.getPrivate().getEncoded()); } try (FileOutputStream o = new FileOutputStream(cf)) { o.write(c.getEncoded()); }
      if (su != null) try { run("mkdir -p " + DIR + " && cp " + kf.getPath() + " " + DIR + "/veapt.key && cp " + cf.getPath() + " " + DIR + "/veapt.crt"); log.say("signing key created (backup in " + DIR + ")"); } catch (Exception e) { log.say("could not back up key to " + DIR); }
    }
    byte[] kb = readAll(kf); key = KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(kb));
    cert = (X509Certificate) java.security.cert.CertificateFactory.getInstance("X.509").generateCertificate(new FileInputStream(cf));
  }
  private static byte[] readAll(File f) throws IOException { try (FileInputStream i = new FileInputStream(f)) { ByteArrayOutputStream b = new ByteArrayOutputStream(); byte[] x = new byte[65536]; int r; while ((r = i.read(x)) > 0) b.write(x, 0, r); return b.toByteArray(); } }

  /** Shows the signing fingerprint of patched copies made on this headset (what the game developer would need to approve). */
  void keyId() throws Exception {
    loadKey(); byte[] d = java.security.MessageDigest.getInstance("SHA-256").digest(cert.getEncoded()); StringBuilder sb = new StringBuilder();
    for (int i = 0; i < d.length; i++) { if (i > 0) sb.append(':'); sb.append(String.format("%02X", d[i])); }
    log.say("VEAPT signing key ID (SHA-256) for this headset:\n" + sb + "\n\nGive this to the game developer if they want to approve VEAPT on their side. It identifies patched copies made by THIS loader on THIS headset only.");
  }
  // ---- inject ----
  void inject() throws Exception { inject(true); }
  /** mods=false: re-sign the untouched original only (diagnostic: does the game load without VEAPT inside it?). */
  void inject(boolean mods) throws Exception {
    if (!checkRoot()) return;
    boolean gameInstalled = true;
    String src; try { src = ctx.getPackageManager().getApplicationInfo(PKG, 0).sourceDir; } catch (PackageManager.NameNotFoundException e) { src = null; gameInstalled = false; }
    if (!gameInstalled) {
      boolean hasBackup = run("[ -f " + DIR + "/original.apk ] && echo y || echo n").trim().contains("y");
      if (!hasBackup) { log.say("TheNeverEndingWar (" + PKG + ") is not installed and no backup exists. Install the game first."); return; }
      log.say("Game not installed but backup found — will patch and install from backup.");
    } else {
      log.say("game apk: " + src);
    }
    log.say("[1/7] backing up original apk + save data to " + DIR);
    run("mkdir -p " + DIR + "/backup");
    if (gameInstalled) {
      String uid = run("stat -c %u /data/data/" + PKG).trim();
      // always update the backup if the installed APK is different (e.g. user upgraded 1.8→2.1)
      run("if [ ! -f " + DIR + "/original.apk ] || ! cmp -s " + src + " " + DIR + "/original.apk; then cp " + src + " " + DIR + "/original.apk; fi");
      run("tar -C /data/data -cf " + DIR + "/backup/data.tar " + PKG + " 2>/dev/null || cp -a /data/data/" + PKG + " " + DIR + "/backup/data_dir");
      run("mkdir -p " + DIR + "/backup/ext && { [ -d /sdcard/Android/data/" + PKG + " ] && cp -a /sdcard/Android/data/" + PKG + " " + DIR + "/backup/ext/ || true; }");
    }
    log.say("[2/7] reading payload"); byte[] payload; try (InputStream in = ctx.getAssets().open("libmain.so")) { ByteArrayOutputStream b = new ByteArrayOutputStream(); byte[] x = new byte[65536]; int r; while ((r = in.read(x)) > 0) b.write(x, 0, r); payload = b.toByteArray(); }
    File work = new File(ctx.getFilesDir(), "work"); work.mkdirs(); File in = new File(work, "game.apk"), patched = new File(work, "patched.apk"), signed = new File(work, "signed.apk");
    boolean hasOrig = run("[ -f " + DIR + "/original.apk ] && echo y || echo n").trim().contains("y");
    String from = hasOrig ? DIR + "/original.apk" : src;
    log.say("[3/7] copying " + (hasOrig ? "original backup" : "installed") + " game apk"); run("cp " + from + " " + in.getPath() + " && chmod 666 " + in.getPath());
    if (mods) { log.say("[4/7] patching (adds VEAPT payload)"); ApkPatcher.patch(in, patched, payload); } else { log.say("[4/7] TEST MODE: no VEAPT inside, original game only"); java.nio.file.Files.copy(in.toPath(), patched.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING); }
    log.say("[5/7] signing with this headset's VEAPT key"); loadKey();
    ApkSigner.SignerConfig sc = new ApkSigner.SignerConfig.Builder("veapt", key, Collections.singletonList(cert)).build();
    new ApkSigner.Builder(Collections.singletonList(sc)).setInputApk(patched).setOutputApk(signed).setV1SigningEnabled(false).setV2SigningEnabled(true).setV3SigningEnabled(true).setMinSdkVersion(24).build().sign();
    log.say("[6/7] replacing the game (save data is restored afterwards)");
    run("cp " + signed.getPath() + " " + TMP + "/veapt.apk && chmod 644 " + TMP + "/veapt.apk"); run("am force-stop " + PKG + " || true"); run("pm uninstall " + PKG + " || true");
    String out; try { out = run("pm install -r -d " + TMP + "/veapt.apk"); } catch (IOException e) { log.say("install-over failed, force removing and retrying..."); run("rm -rf /data/data/" + PKG + " /data/app/*" + PKG + "* || true"); run("pm uninstall " + PKG + " || true"); out = run("pm install " + TMP + "/veapt.apk"); } log.say(out.trim());
    log.say("[7/7] restoring save data");
    boolean hasData = run("[ -s " + DIR + "/backup/data.tar ] || [ -d " + DIR + "/backup/data_dir ] && echo y || echo n").trim().contains("y");
    if (hasData) {
      String nuid = run("stat -c %u /data/data/" + PKG).trim();
      run("[ -f " + DIR + "/backup/data.tar ] && tar -C /data/data -xf " + DIR + "/backup/data.tar || cp -a " + DIR + "/backup/data_dir/. /data/data/" + PKG + "/");
      run("chown -R " + nuid + ":" + nuid + " /data/data/" + PKG + " && restorecon -R /data/data/" + PKG + " || true");
      run("[ -d " + DIR + "/backup/ext/" + PKG + " ] && cp -a " + DIR + "/backup/ext/" + PKG + " /sdcard/Android/data/ || true");
    } else { log.say("no save data to restore (fresh install)"); }
    run("rm -f " + TMP + "/veapt.apk"); log.say(mods ? "DONE. Launch the game. Hold X + the top (index) trigger to open VEAPT." : "DONE (TEST MODE, no mods inside). Launch the game and tell me: does it get past loading? YES or NO.");  log.say("Log: /sdcard/Android/data/" + PKG + "/files/veapt.log");
  }
  void sounds() throws Exception {
    if (!checkRoot()) return; String dst = "/sdcard/Android/data/" + PKG + "/files/sounds";
    run("mkdir -p " + DIR + "/sounds " + dst);
    // convert any MP3/OGG/M4A to 16-bit PCM WAV before copying
    for (String src : new String[]{DIR + "/sounds", "/sdcard/Download"}) {
      try {
        String files = run("ls " + src + "/*.mp3 " + src + "/*.ogg " + src + "/*.m4a " + src + "/*.MP3 2>/dev/null || true").trim();
        for (String f : files.split("\n")) {
          f = f.trim(); if (f.isEmpty() || f.startsWith("ls:")) continue;
          String base = f.substring(f.lastIndexOf('/') + 1).replaceAll("\\.[^.]+$", "");
          String wavOut = dst + "/" + base + ".wav";
          try { convertToWav(f, wavOut); log.say("converted: " + base); } catch (Exception e) { log.say("skip " + base + ": " + e.getMessage()); }
        }
      } catch (Exception ignored) {}
    }
    run("for f in " + DIR + "/sounds/*.wav /sdcard/Download/*.wav; do [ -f \"$f\" ] && cp \"$f\" " + dst + "/; done; chmod 666 " + dst + "/* 2>/dev/null; true");
    String n = run("ls " + dst + "/*.wav 2>/dev/null | wc -l").trim();
    log.say("sounds installed for the game: " + n + "\nPut .wav or .mp3 files in " + DIR + "/sounds (or Downloads), press Sounds again, then open the SOUNDS tab in the VEAPT menu.");
  }
  private void convertToWav(String inPath, String outPath) throws Exception {
    android.media.MediaExtractor ex = new android.media.MediaExtractor();
    ex.setDataSource(inPath);
    int track = -1; android.media.MediaFormat fmt = null;
    for (int i = 0; i < ex.getTrackCount(); i++) { fmt = ex.getTrackFormat(i); if (fmt.getString(android.media.MediaFormat.KEY_MIME).startsWith("audio/")) { track = i; break; } }
    if (track < 0) throw new Exception("no audio track");
    ex.selectTrack(track);
    String mime = fmt.getString(android.media.MediaFormat.KEY_MIME);
    int rate = fmt.getInteger(android.media.MediaFormat.KEY_SAMPLE_RATE);
    int ch = fmt.getInteger(android.media.MediaFormat.KEY_CHANNEL_COUNT);
    android.media.MediaCodec codec = android.media.MediaCodec.createDecoderByType(mime);
    android.media.MediaFormat outFmt = android.media.MediaFormat.createAudioFormat(mime, rate, ch);
    codec.configure(outFmt, null, null, 0); codec.start();
    java.io.ByteArrayOutputStream pcm = new java.io.ByteArrayOutputStream();
    android.media.MediaCodec.BufferInfo info = new android.media.MediaCodec.BufferInfo();
    boolean done = false;
    while (!done) {
      int inIdx = codec.dequeueInputBuffer(10000);
      if (inIdx >= 0) { java.nio.ByteBuffer buf = codec.getInputBuffer(inIdx); int read = ex.readSampleData(buf, 0); if (read < 0) { codec.queueInputBuffer(inIdx, 0, 0, 0, android.media.MediaCodec.BUFFER_FLAG_END_OF_STREAM); } else { codec.queueInputBuffer(inIdx, 0, read, ex.getSampleTime(), 0); ex.advance(); } }
      int outIdx = codec.dequeueOutputBuffer(info, 10000);
      if (outIdx >= 0) { java.nio.ByteBuffer buf = codec.getOutputBuffer(outIdx); byte[] chunk = new byte[info.size]; buf.get(chunk); pcm.write(chunk); codec.releaseOutputBuffer(outIdx, false); if ((info.flags & android.media.MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) done = true; }
    }
    codec.stop(); codec.release(); ex.release();
    byte[] raw = pcm.toByteArray(); int dataLen = raw.length, fileLen = 36 + dataLen;
    try (FileOutputStream out = new FileOutputStream(outPath); java.io.DataOutputStream d = new java.io.DataOutputStream(out)) {
      d.writeBytes("RIFF"); d.writeInt(Integer.reverseBytes(fileLen)); d.writeBytes("WAVE");
      d.writeBytes("fmt "); d.writeInt(Integer.reverseBytes(16)); d.writeShort(Short.reverseBytes((short)1));
      d.writeShort(Short.reverseBytes((short)ch)); d.writeInt(Integer.reverseBytes(rate));
      d.writeInt(Integer.reverseBytes(rate * ch * 2)); d.writeShort(Short.reverseBytes((short)(ch * 2))); d.writeShort(Short.reverseBytes((short)16));
      d.writeBytes("data"); d.writeInt(Integer.reverseBytes(dataLen)); d.write(raw);
    }
  }
  /** Self-update: check GitHub latest, download, install over this app with root. Returns true if an update was started. */
  boolean selfUpdate(boolean install) throws Exception {
    String cur = ctx.getPackageManager().getPackageInfo(ctx.getPackageName(), 0).versionName; log.say("this loader: v" + cur + " - checking GitHub...");
    String[] l = Updater.latest(); if (!Updater.newer(l[0], cur)) { log.say("up to date (latest release is " + l[0] + ")"); return false; }
    log.say("update available: " + l[0]); if (!install) { log.say("press Update to install it"); return true; }
    File f = new File(ctx.getFilesDir(), "update.apk"); log.say("downloading " + l[0] + "..."); Updater.download(l[1], f); log.say("downloaded " + f.length() / 1024 + " KB");
    if (checkRoot()) {
      run("cp " + f.getPath() + " " + TMP + "/veapt_update.apk && chmod 644 " + TMP + "/veapt_update.apk");
      log.say("installing - VEAPT will close. Open it again to use " + l[0] + ".");
      run("(sleep 1; pm install -r -d " + TMP + "/veapt_update.apk; rm -f " + TMP + "/veapt_update.apk) >/dev/null 2>&1 &");
    } else {
      log.say("installing " + l[0] + " via package installer...");
      try {
        android.content.pm.PackageInstaller pi = ctx.getPackageManager().getPackageInstaller();
        android.content.pm.PackageInstaller.SessionParams p = new android.content.pm.PackageInstaller.SessionParams(android.content.pm.PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        p.setSize(f.length());
        int sid = pi.createSession(p);
        android.content.pm.PackageInstaller.Session s = pi.openSession(sid);
        try (InputStream in = new FileInputStream(f); OutputStream out = s.openWrite("veapt", 0, f.length())) {
          byte[] buf = new byte[65536]; int r; while ((r = in.read(buf)) > 0) out.write(buf, 0, r);
        }
        android.content.Intent cb = new android.content.Intent(ctx, ctx.getClass());
        cb.setAction("com.veapt.loader.INSTALL");
        android.app.PendingIntent pi2 = android.app.PendingIntent.getActivity(ctx, 0, cb, android.app.PendingIntent.FLAG_MUTABLE);
        s.commit(pi2.getIntentSender());
        log.say("approve the install prompt to finish updating");
      } catch (Exception e) { log.say("install failed: " + e.getMessage()); }
    }
    return true;
  }
  private String netCheck() {
    String air = "unknown"; try { air = android.provider.Settings.Global.getInt(ctx.getContentResolver(), android.provider.Settings.Global.AIRPLANE_MODE_ON, 0) == 1 ? "ON" : "off"; } catch (Exception ignored) {}
    String epic; try { java.net.HttpURLConnection c = (java.net.HttpURLConnection) new java.net.URL("https://api.epicgames.dev/").openConnection(); c.setConnectTimeout(6000); c.setReadTimeout(6000); c.setRequestMethod("HEAD"); int rc = c.getResponseCode(); epic = "reachable (answered " + rc + ")"; } catch (Exception e) { epic = "NOT reachable (" + e.getClass().getSimpleName() + ")"; }
    return "airplane mode: " + air + "\n  Epic online services: " + epic;
  }
  void showLog() throws Exception {
    if (!checkRoot()) return;
    String raw = ""; try { raw = run("tail -n 300 /sdcard/Android/data/" + PKG + "/files/veapt.log"); } catch (Exception e) { }
    int ses = raw.lastIndexOf("=== VEAPT payload starting"); if (ses > 0) raw = raw.substring(ses);   // latest launch only
    boolean running = false; try { running = !run("pidof " + PKG).trim().isEmpty(); } catch (Exception e) { }
    boolean epicOk = netCheck().contains("reachable (answered");
    boolean crashed = raw.contains("CRASH sig=");
    String[][] q = {
      {"Game is running", running ? "1" : "0"},
      {"Internet reaches Epic", epicOk ? "1" : "0"},
      {"VEAPT started in the game", raw.contains("VEAPT payload starting") ? "1" : "0"},
      {"Found the game code", raw.contains("game classes ok") ? "1" : "0"},
      {"Hook installed", raw.contains("hooks: tick=1") ? "1" : "0"},
      {"Game got into the world", raw.contains("first tick") ? "1" : "0"},
      {"Menu drawn", (raw.contains("frame uploaded")) ? "1" : "0"},
      {"Finger circle tracked", raw.contains("finger tip tracked") ? "1" : "0"},
      {"X button detected (press X in-game first)", raw.contains("X button seen via") ? "1" : "0"},
      {"No crash", crashed ? "0" : "1"},
      {"Safe mode NOT triggered", raw.contains("SAFE MODE") ? "0" : "1"}};
    StringBuilder sb = new StringBuilder(); for (String[] r : q) sb.append(r[1].equals("1") ? "YES  " : "NO   ").append(r[0]).append('\n');
    if (crashed) { String c = ""; for (String l : raw.split("\n")) if (l.contains("CRASH sig=")) c = l.substring(l.indexOf("CRASH")).trim(); sb.append("\n").append(c).append('\n'); }
    if (raw.isEmpty()) sb.append("\n(no log yet - launch the game, wait a minute, press Show log again)\n");
    log.say(sb.toString());
  }
  void restore() throws Exception {
    if (!checkRoot()) return; if (!new File(DIR).exists() && !run("[ -f " + DIR + "/original.apk ] && echo y || echo n").contains("y")) { log.say("no original.apk backup found in " + DIR); return; }
    log.say("restoring the original game"); run("am force-stop " + PKG + " || true"); run("pm uninstall " + PKG); log.say(run("cp " + DIR + "/original.apk " + TMP + "/orig.apk && chmod 644 " + TMP + "/orig.apk && pm install -r -d " + TMP + "/orig.apk").trim());
    String nuid = run("stat -c %u /data/data/" + PKG).trim(); run("[ -f " + DIR + "/backup/data.tar ] && tar -C /data/data -xf " + DIR + "/backup/data.tar || true"); run("chown -R " + nuid + ":" + nuid + " /data/data/" + PKG + " && restorecon -R /data/data/" + PKG + " || true"); run("rm -f " + TMP + "/orig.apk");
    log.say("DONE. Original game restored.");
  }
}
