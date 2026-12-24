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
  private String run(String cmd) throws IOException, InterruptedException {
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
      try { run("cp " + DIR + "/veapt.key " + kf.getPath() + " && cp " + DIR + "/veapt.crt " + cf.getPath() + " && chmod 666 " + kf.getPath() + " " + cf.getPath()); } catch (Exception ignored) {}
    }
    if (!kf.exists()) {
      KeyPairGenerator g = KeyPairGenerator.getInstance("RSA"); g.initialize(2048); KeyPair kp = g.generateKeyPair(); X500Name n = new X500Name("CN=VEAPT");
      long now = System.currentTimeMillis(); X509Certificate c = new JcaX509CertificateConverter().getCertificate(new JcaX509v3CertificateBuilder(n, BigInteger.valueOf(now), new Date(now - 86400000L), new Date(now + 3650L * 86400000L), n, kp.getPublic()).build(new JcaContentSignerBuilder("SHA256withRSA").build(kp.getPrivate())));
      try (FileOutputStream o = new FileOutputStream(kf)) { o.write(kp.getPrivate().getEncoded()); } try (FileOutputStream o = new FileOutputStream(cf)) { o.write(c.getEncoded()); }
      try { run("mkdir -p " + DIR + " && cp " + kf.getPath() + " " + DIR + "/veapt.key && cp " + cf.getPath() + " " + DIR + "/veapt.crt"); log.say("signing key created (backup in " + DIR + ")"); } catch (Exception e) { log.say("could not back up key to " + DIR); }
    }
    byte[] kb = readAll(kf); key = KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(kb));
    cert = (X509Certificate) java.security.cert.CertificateFactory.getInstance("X.509").generateCertificate(new FileInputStream(cf));
  }
  private static byte[] readAll(File f) throws IOException { try (FileInputStream i = new FileInputStream(f)) { ByteArrayOutputStream b = new ByteArrayOutputStream(); byte[] x = new byte[65536]; int r; while ((r = i.read(x)) > 0) b.write(x, 0, r); return b.toByteArray(); } }

  // ---- inject ----
  void inject() throws Exception {
    if (!checkRoot()) return;
    String src; try { src = ctx.getPackageManager().getApplicationInfo(PKG, 0).sourceDir; } catch (PackageManager.NameNotFoundException e) { log.say("TheNeverEndingWar (" + PKG + ") is not installed."); return; }
    log.say("game apk: " + src); log.say("[1/7] backing up original apk + save data to " + DIR);
    run("mkdir -p " + DIR + "/backup"); String uid = run("stat -c %u /data/data/" + PKG).trim();
    run("[ -f " + DIR + "/original.apk ] || cp " + src + " " + DIR + "/original.apk");
    run("tar -C /data/data -cf " + DIR + "/backup/data.tar " + PKG + " 2>/dev/null || cp -a /data/data/" + PKG + " " + DIR + "/backup/data_dir");
    run("mkdir -p " + DIR + "/backup/ext && { [ -d /sdcard/Android/data/" + PKG + " ] && cp -a /sdcard/Android/data/" + PKG + " " + DIR + "/backup/ext/ || true; }");
    run("[ -s " + DIR + "/backup/data.tar ] || [ -d " + DIR + "/backup/data_dir ]");  // refuse to uninstall without a backup
    log.say("[2/7] reading payload"); byte[] payload; try (InputStream in = ctx.getAssets().open("libmain.so")) { ByteArrayOutputStream b = new ByteArrayOutputStream(); byte[] x = new byte[65536]; int r; while ((r = in.read(x)) > 0) b.write(x, 0, r); payload = b.toByteArray(); }
    File work = new File(ctx.getFilesDir(), "work"); work.mkdirs(); File in = new File(work, "game.apk"), patched = new File(work, "patched.apk"), signed = new File(work, "signed.apk");
    log.say("[3/7] copying game apk (" + new File(src).length() / 1048576 + " MB)"); run("cp " + src + " " + in.getPath() + " && chmod 666 " + in.getPath());
    log.say("[4/7] patching (adds VEAPT payload, no files are touched on the game itself)"); ApkPatcher.patch(in, patched, payload);
    log.say("[5/7] signing with this headset's VEAPT key"); loadKey();
    ApkSigner.SignerConfig sc = new ApkSigner.SignerConfig.Builder("veapt", key, Collections.singletonList(cert)).build();
    new ApkSigner.Builder(Collections.singletonList(sc)).setInputApk(patched).setOutputApk(signed).setV1SigningEnabled(false).setV2SigningEnabled(true).setV3SigningEnabled(true).setMinSdkVersion(24).build().sign();
    log.say("[6/7] replacing the game (save data is restored afterwards)");
    run("cp " + signed.getPath() + " " + TMP + "/veapt.apk && chmod 644 " + TMP + "/veapt.apk"); run("pm uninstall " + PKG);
    String out = run("pm install -r -d " + TMP + "/veapt.apk"); log.say(out.trim());
    log.say("[7/7] restoring save data");
    String nuid = run("stat -c %u /data/data/" + PKG).trim();
    run("[ -f " + DIR + "/backup/data.tar ] && tar -C /data/data -xf " + DIR + "/backup/data.tar || cp -a " + DIR + "/backup/data_dir/. /data/data/" + PKG + "/");
    run("chown -R " + nuid + ":" + nuid + " /data/data/" + PKG + " && restorecon -R /data/data/" + PKG + " || true");
    run("[ -d " + DIR + "/backup/ext/" + PKG + " ] && cp -a " + DIR + "/backup/ext/" + PKG + " /sdcard/Android/data/ || true");
    run("rm -f " + TMP + "/veapt.apk"); log.say("DONE. Launch the game. Hold X + the top (index) trigger to open VEAPT.\nLog: /sdcard/Android/data/" + PKG + "/files/veapt.log");
  }
  void sounds() throws Exception {
    if (!checkRoot()) return; String dst = "/sdcard/Android/data/" + PKG + "/files/sounds";
    run("mkdir -p " + DIR + "/sounds " + dst);
    run("for f in " + DIR + "/sounds/*.wav /sdcard/Download/*.wav; do [ -f \"$f\" ] && cp \"$f\" " + dst + "/; done; chmod 666 " + dst + "/* 2>/dev/null; true");
    String n = run("ls " + dst + "/*.wav 2>/dev/null | wc -l").trim();
    log.say("sounds installed for the game: " + n + "\nPut 16-bit PCM .wav files in " + DIR + "/sounds (or Downloads), press Sounds again, then open the SOUNDS tab in the VEAPT menu.");
  }
  /** Self-update: check GitHub latest, download, install over this app with root. Returns true if an update was started. */
  boolean selfUpdate(boolean install) throws Exception {
    String cur = ctx.getPackageManager().getPackageInfo(ctx.getPackageName(), 0).versionName; log.say("this loader: v" + cur + " - checking GitHub...");
    String[] l = Updater.latest(); if (!Updater.newer(l[0], cur)) { log.say("up to date (latest release is " + l[0] + ")"); return false; }
    log.say("update available: " + l[0]); if (!install) { log.say("press Update to install it"); return true; }
    File f = new File(ctx.getFilesDir(), "update.apk"); log.say("downloading " + l[0] + "..."); Updater.download(l[1], f); log.say("downloaded " + f.length() / 1024 + " KB");
    if (!checkRoot()) { log.say("Root is needed to install the update silently. Nothing was changed."); return true; }
    run("cp " + f.getPath() + " " + TMP + "/veapt_update.apk && chmod 644 " + TMP + "/veapt_update.apk");
    log.say("installing - VEAPT will close. Open it again to use " + l[0] + ".");
    run("(sleep 1; pm install -r -d " + TMP + "/veapt_update.apk; rm -f " + TMP + "/veapt_update.apk) >/dev/null 2>&1 &"); return true;
  }
  private String netCheck() {
    String air = "unknown"; try { air = android.provider.Settings.Global.getInt(ctx.getContentResolver(), android.provider.Settings.Global.AIRPLANE_MODE_ON, 0) == 1 ? "ON" : "off"; } catch (Exception ignored) {}
    String epic; try { java.net.HttpURLConnection c = (java.net.HttpURLConnection) new java.net.URL("https://api.epicgames.dev/").openConnection(); c.setConnectTimeout(6000); c.setReadTimeout(6000); c.setRequestMethod("HEAD"); int rc = c.getResponseCode(); epic = "reachable (answered " + rc + ")"; } catch (Exception e) { epic = "NOT reachable (" + e.getClass().getSimpleName() + ")"; }
    return "airplane mode: " + air + "\n  Epic online services: " + epic;
  }
  void showLog() throws Exception {
    if (!checkRoot()) return;
    String raw = ""; try { raw = run("tail -n 300 /sdcard/Android/data/" + PKG + "/files/veapt.log"); } catch (Exception e) { }
    int ses = raw.lastIndexOf("=== VEAPT payload starting"); if (ses > 0) raw = raw.substring(ses);   // only the latest launch
    boolean running = false; try { running = !run("pidof " + PKG).trim().isEmpty(); } catch (Exception e) { }
    String net = netCheck(); boolean epicOk = net.contains("reachable (answered");
    boolean started = raw.contains("VEAPT payload starting"), classes = raw.contains("game classes ok"), hooks = raw.contains("hooks: tick=1"), firstTick = raw.contains("first tick"), objs = raw.contains("objects created"), placed = raw.contains("panel placed at"), frame = raw.contains("menu frame uploaded") || raw.contains("boot frame uploaded"), tip = raw.contains("finger tip tracked");
    int ticks = -1; double lastT = 0; java.util.regex.Matcher m = java.util.regex.Pattern.compile("\\[\\s*([0-9.]+)s\\] alive ticks=(\\d+)").matcher(raw); while (m.find()) { lastT = Double.parseDouble(m.group(1)); ticks = Integer.parseInt(m.group(2)); }
    String crash = ""; for (String l : raw.split("\n")) if (l.contains("CRASH sig=")) crash = l.substring(l.indexOf("CRASH")).trim(); boolean ours = crash.contains("INSIDE VEAPT");
    String said = ""; try { said = run("logcat -d -t 600 | grep -iE 'EOS|epic|login|auth|timed out|unable to resolve|connection' | tail -n 4").trim(); } catch (Exception e) { }
    StringBuilder sb = new StringBuilder();
    // ---- plain-English verdict ----
    sb.append("WHAT IS GOING ON\n");
    String why, suspect, tryThis;
    if (!crash.isEmpty()) { why = "The game crashed on its last launch" + (ours ? ", and the crash was INSIDE VEAPT." : ", but the crash was in the game or engine, not in the VEAPT code."); suspect = ours ? "A bug in my payload on this build. The line under THE GAME CRASHED says exactly where." : "Possibly caused by VEAPT changing something, or the game itself crashing on the patched copy."; tryThis = "Tell me the REPORT CODE at the top. If the game will not start at all, press Restore original."; }
    else if (raw.isEmpty()) { why = "VEAPT has not run inside the game yet."; suspect = "The game was not launched since Inject, or Inject did not finish."; tryThis = "Press Inject, wait for DONE, launch the game, wait 60 seconds, then press Show log again."; }
    else if (!running) { why = "The game is not running right now, so this log is from an earlier launch."; suspect = "n/a"; tryThis = "Launch the game, wait 60 seconds (or until it gets stuck), then press Show log again."; }
    else if (!started) { why = "The game is running but VEAPT never started inside it."; suspect = "The game launched an unpatched copy, or the install did not take."; tryThis = "Press Inject again and make sure it ends with DONE."; }
    else if (!classes || !hooks) { why = "VEAPT started but could not attach to the game's code."; suspect = "The game build is different from v1.9, or the game had not finished starting."; tryThis = "Send me the PROBLEMS lines below."; }
    else if (!firstTick) { why = "The game is stuck on its loading screen. VEAPT is loaded and waiting, but the game never reached the playable world" + (ticks >= 0 ? " (VEAPT has been waiting about " + (int) lastT + " seconds)." : "."); 
      if (!epicOk) { suspect = "Your headset cannot reach Epic's online services, which the game needs to finish loading. That is the most likely cause."; tryThis = "Turn Wi-Fi on and turn airplane mode OFF, then relaunch the game."; }
      else { suspect = "The headset is online, so it is probably the game rejecting the re-signed copy (login or anti-cheat), or something VEAPT changed while loading."; tryThis = "Press Restore original and launch. If the normal game loads fine, the patched copy is the problem, and you should tell me: 'LOADS WHEN RESTORED'. If the normal game also hangs, it is the network or the game itself."; } }
    else if (!placed) { why = "The game is running and VEAPT is hooked, but the menu has not been opened yet."; suspect = "n/a"; tryThis = "In the game hold X plus the top (index) trigger."; }
    else if (!frame) { why = "The menu was placed but no picture was sent to the screen."; suspect = "The menu texture could not be created."; tryThis = "Send me the PROBLEMS lines below."; }
    else { why = "Everything inside VEAPT worked: the game loaded and the menu picture was drawn."; suspect = "If you still do not see the menu, it may be drawn in the wrong place."; tryThis = "Hold X plus the top trigger, then press the Re-center button inside the menu (SETTINGS tab), and tell me what you see."; }
    String code = "VP-S" + (started ? 1 : 0) + "C" + (classes ? 1 : 0) + "H" + (hooks ? 1 : 0) + "T" + (firstTick ? 1 : 0) + "N" + (epicOk ? 1 : 0) + "B" + (frame ? 1 : 0) + "F" + (tip ? 1 : 0) + "X" + (crash.isEmpty() ? 0 : (ours ? 2 : 1)) + "R" + (running ? 1 : 0);
    sb.append("REPORT CODE: ").append(code).append("   (read this to the developer)\n\n");
    sb.append("  ").append(why).append("\n\nWHAT I SUSPECT\n  ").append(suspect).append("\n\nTRY THIS\n  ").append(tryThis).append("\n\n");
    sb.append("CHECKS\n  game running: ").append(running ? "yes" : "no").append("\n  ").append(net).append('\n');
    String[][] checks = {{"VEAPT payload starting", "VEAPT started inside the game"}, {"game classes ok", "Game code found"}, {"hooks: tick=1", "Per-frame hook installed"}, {"first tick", "Game reached the playable world"}, {"objects created", "Menu objects created"}, {"panel placed at", "Menu placed in front of you"}, {"frame uploaded", "Menu picture drawn"}, {"finger tip tracked", "Finger circle tracked on your hand"}};
    for (String[] c : checks) sb.append(raw.contains(c[0]) ? "  OK       " : "  not yet  ").append(c[1]).append('\n');
    StringBuilder prob = new StringBuilder(); for (String l : raw.split("\n")) { String u = l.toLowerCase(); if (u.contains("fail") || u.contains("not found") || u.contains("missing") || u.contains("exception") || u.contains("no usable")) prob.append("  ! ").append(l.trim()).append('\n'); }
    if (prob.length() > 0) sb.append("\nPROBLEMS\n").append(prob);
    if (!said.isEmpty()) sb.append("\nWHAT THE GAME SAID\n  ").append(said.replace("\n", "\n  ")).append('\n');
    if (!crash.isEmpty()) sb.append("\nTHE GAME CRASHED\n  ").append(crash.replace("\n", "\n  ")).append('\n');
    log.say(sb.toString());
  }
  void restore() throws Exception {
    if (!checkRoot()) return; if (!new File(DIR).exists() && !run("[ -f " + DIR + "/original.apk ] && echo y || echo n").contains("y")) { log.say("no original.apk backup found in " + DIR); return; }
    log.say("restoring the original game"); run("pm uninstall " + PKG); log.say(run("cp " + DIR + "/original.apk " + TMP + "/orig.apk && chmod 644 " + TMP + "/orig.apk && pm install -r -d " + TMP + "/orig.apk").trim());
    String nuid = run("stat -c %u /data/data/" + PKG).trim(); run("[ -f " + DIR + "/backup/data.tar ] && tar -C /data/data -xf " + DIR + "/backup/data.tar || true"); run("chown -R " + nuid + ":" + nuid + " /data/data/" + PKG + " && restorecon -R /data/data/" + PKG + " || true"); run("rm -f " + TMP + "/orig.apk");
    log.say("DONE. Original game restored.");
  }
}
