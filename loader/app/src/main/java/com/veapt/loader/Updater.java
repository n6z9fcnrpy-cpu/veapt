package com.veapt.loader;

import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import org.json.JSONArray;
import org.json.JSONObject;

/** Checks the GitHub "latest" release and downloads its VEAPT-Loader.apk. */
final class Updater {
  static final String API = "https://api.github.com/repos/n6z9fcnrpy-cpu/veapt/releases/latest";
  static String[] latest() throws Exception {  // {tag, apkUrl}
    HttpURLConnection c = (HttpURLConnection) new URL(API).openConnection(); c.setRequestProperty("Accept", "application/vnd.github+json"); c.setConnectTimeout(15000); c.setReadTimeout(20000);
    if (c.getResponseCode() != 200) throw new IOException("GitHub answered " + c.getResponseCode());
    ByteArrayOutputStream b = new ByteArrayOutputStream(); try (InputStream in = c.getInputStream()) { byte[] x = new byte[8192]; int r; while ((r = in.read(x)) > 0) b.write(x, 0, r); }
    JSONObject o = new JSONObject(b.toString("UTF-8")); JSONArray as = o.getJSONArray("assets"); String url = null;
    for (int i = 0; i < as.length(); i++) if (as.getJSONObject(i).getString("name").equals("VEAPT-Loader.apk")) url = as.getJSONObject(i).getString("browser_download_url");
    if (url == null) throw new IOException("latest release has no VEAPT-Loader.apk"); return new String[] {o.getString("tag_name"), url};
  }
  static boolean newer(String tag, String cur) {
    String[] a = tag.replaceAll("[^0-9.]", "").split("\\."), b = cur.replaceAll("[^0-9.]", "").split("\\.");
    for (int i = 0; i < Math.max(a.length, b.length); i++) { int x = i < a.length && !a[i].isEmpty() ? Integer.parseInt(a[i]) : 0, y = i < b.length && !b[i].isEmpty() ? Integer.parseInt(b[i]) : 0; if (x != y) return x > y; }
    return false;
  }
  static void download(String url, File to) throws IOException {
    HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection(); c.setConnectTimeout(15000); c.setReadTimeout(60000); c.setInstanceFollowRedirects(true);
    if (c.getResponseCode() != 200) throw new IOException("download answered " + c.getResponseCode());
    try (InputStream in = c.getInputStream(); FileOutputStream o = new FileOutputStream(to)) { byte[] x = new byte[65536]; int r; while ((r = in.read(x)) > 0) o.write(x, 0, r); }
  }
}
