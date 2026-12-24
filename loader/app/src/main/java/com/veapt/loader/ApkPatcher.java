package com.veapt.loader;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.*;
import java.util.zip.CRC32;

/** Raw zip rewrite: renames lib/arm64-v8a/libmain.so -> libmain_orig.so, adds the VEAPT payload as libmain.so,
 *  drops old v1 signature files, 4-byte aligns stored entries. Data is copied byte-for-byte (fast, exact). */
final class ApkPatcher {
  static final String LIB = "lib/arm64-v8a/libmain.so", LIB_ORIG = "lib/arm64-v8a/libmain_orig.so";
  private static final class E { byte[] cd; String name; int flags, method, time, date, nameLen, extraLen, commentLen; long crc, csize, usize, off; }

  static void patch(File in, File out, byte[] payload) throws IOException {
    try (RandomAccessFile raf = new RandomAccessFile(in, "r"); BufferedOutputStream os = new BufferedOutputStream(new FileOutputStream(out), 1 << 20)) {
      long len = raf.length(); int scan = (int) Math.min(len, 70000); byte[] tail = new byte[scan]; raf.seek(len - scan); raf.readFully(tail);
      int eocd = -1; for (int i = scan - 22; i >= 0; i--) if (le32(tail, i) == 0x06054b50) { eocd = i; break; }
      if (eocd < 0) throw new IOException("not a zip");
      int count = le16(tail, eocd + 10); long cdSize = le32(tail, eocd + 12) & 0xffffffffL, cdOff = le32(tail, eocd + 16) & 0xffffffffL;
      byte[] cd = new byte[(int) cdSize]; raf.seek(cdOff); raf.readFully(cd);
      List<E> es = new ArrayList<>(); int p = 0;
      for (int n = 0; n < count; n++) {
        if (le32(cd, p) != 0x02014b50) throw new IOException("bad central directory");
        E e = new E(); e.flags = le16(cd, p + 8); e.method = le16(cd, p + 10); e.time = le16(cd, p + 12); e.date = le16(cd, p + 14);
        e.crc = le32(cd, p + 16) & 0xffffffffL; e.csize = le32(cd, p + 20) & 0xffffffffL; e.usize = le32(cd, p + 24) & 0xffffffffL;
        e.nameLen = le16(cd, p + 28); e.extraLen = le16(cd, p + 30); e.commentLen = le16(cd, p + 32); e.off = le32(cd, p + 42) & 0xffffffffL;
        e.name = new String(cd, p + 46, e.nameLen, "UTF-8"); int total = 46 + e.nameLen + e.extraLen + e.commentLen; e.cd = Arrays.copyOfRange(cd, p, p + total);
        es.add(e); p += total;
      }
      boolean hasOrig = false; for (E e : es) if (e.name.equals(LIB_ORIG)) hasOrig = true;   // already patched once: keep the real original, replace our old payload
      long pos = 0; List<byte[]> newCd = new ArrayList<>(); boolean sawLib = hasOrig;
      byte[] buf = new byte[1 << 20];
      for (E e : es) {
        String nm = e.name; String up = nm.toUpperCase(Locale.ROOT);
        if (up.startsWith("META-INF/") && (up.endsWith(".SF") || up.endsWith(".RSA") || up.endsWith(".DSA") || up.endsWith(".EC") || up.endsWith("/MANIFEST.MF"))) continue;
        if (nm.equals(LIB)) { if (hasOrig) continue; nm = LIB_ORIG; sawLib = true; }
        raf.seek(e.off); byte[] lh = new byte[30]; raf.readFully(lh); int lNameLen = le16(lh, 26), lExtraLen = le16(lh, 28); long dataStart = e.off + 30 + lNameLen + lExtraLen;
        byte[] nb = nm.getBytes("UTF-8"); int pad = 0;
        if (e.method == 0) pad = (int) ((4 - ((pos + 30 + nb.length) & 3)) & 3);
        pos = writeLocal(os, pos, nb, e.flags & ~8, e.method, e.time, e.date, e.crc, e.csize, e.usize, pad);
        long off = pos - (30 + nb.length + pad);
        raf.seek(dataStart); long left = e.csize; while (left > 0) { int r = raf.read(buf, 0, (int) Math.min(buf.length, left)); if (r < 0) throw new IOException("eof"); os.write(buf, 0, r); left -= r; }
        pos += e.csize;
        newCd.add(rebuildCd(e, nb, e.flags & ~8, off, pad));
      }
      if (!sawLib) throw new IOException("game has no " + LIB + " - unexpected build");
      CRC32 c = new CRC32(); c.update(payload); byte[] nb = LIB.getBytes("UTF-8"); int pad = (int) ((4 - ((pos + 30 + nb.length) & 3)) & 3);
      pos = writeLocal(os, pos, nb, 0, 0, 0, 0x21, c.getValue(), payload.length, payload.length, pad); long off = pos - (30 + nb.length + pad);
      os.write(payload); pos += payload.length;
      E ne = new E(); ne.method = 0; ne.crc = c.getValue(); ne.csize = ne.usize = payload.length; ne.time = 0; ne.date = 0x21; ne.extraLen = 0; ne.commentLen = 0; ne.cd = null;
      newCd.add(newCd(ne, nb, off, pad));
      long cdStart = pos; long cdLen = 0; for (byte[] b : newCd) { os.write(b); cdLen += b.length; }
      ByteBuffer eo = ByteBuffer.allocate(22).order(ByteOrder.LITTLE_ENDIAN); eo.putInt(0x06054b50).putShort((short) 0).putShort((short) 0).putShort((short) newCd.size()).putShort((short) newCd.size()).putInt((int) cdLen).putInt((int) cdStart).putShort((short) 0);
      os.write(eo.array()); os.flush();
    }
  }
  private static long writeLocal(OutputStream os, long pos, byte[] nb, int flags, int method, int time, int date, long crc, long csize, long usize, int pad) throws IOException {
    ByteBuffer b = ByteBuffer.allocate(30 + nb.length + pad).order(ByteOrder.LITTLE_ENDIAN);
    b.putInt(0x04034b50).putShort((short) 20).putShort((short) flags).putShort((short) method).putShort((short) time).putShort((short) date).putInt((int) crc).putInt((int) csize).putInt((int) usize)
        .putShort((short) nb.length).putShort((short) pad).put(nb); b.put(new byte[pad]); os.write(b.array()); return pos + b.capacity();
  }
  private static byte[] rebuildCd(E e, byte[] nb, int flags, long off, int pad) {
    int comment = e.commentLen; ByteBuffer b = ByteBuffer.allocate(46 + nb.length + pad + comment).order(ByteOrder.LITTLE_ENDIAN);
    b.put(e.cd, 0, 46); b.putShort(6, (short) 20); b.putShort(8, (short) flags); b.putShort(28, (short) nb.length); b.putShort(30, (short) pad); b.putInt(42, (int) off); b.position(46); b.put(nb);
    b.put(new byte[pad]); b.put(e.cd, 46 + e.nameLen + e.extraLen, comment); return b.array();
  }
  private static byte[] newCd(E e, byte[] nb, long off, int pad) {
    ByteBuffer b = ByteBuffer.allocate(46 + nb.length + pad).order(ByteOrder.LITTLE_ENDIAN);
    b.putInt(0x02014b50).putShort((short) 0x031e).putShort((short) 20).putShort((short) 0).putShort((short) 0).putShort((short) 0).putShort((short) 0x21).putInt((int) e.crc).putInt((int) e.csize).putInt((int) e.usize)
        .putShort((short) nb.length).putShort((short) pad).putShort((short) 0).putShort((short) 0).putShort((short) 0).putInt(0).putInt((int) off).put(nb); b.put(new byte[pad]); return b.array();
  }
  private static int le16(byte[] b, int o) { return (b[o] & 0xff) | ((b[o + 1] & 0xff) << 8); }
  private static int le32(byte[] b, int o) { return (b[o] & 0xff) | ((b[o + 1] & 0xff) << 8) | ((b[o + 2] & 0xff) << 16) | ((b[o + 3] & 0xff) << 24); }
}
