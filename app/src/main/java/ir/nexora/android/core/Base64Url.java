package ir.nexora.android.core;

import java.io.ByteArrayOutputStream;

/** Unpadded RFC 4648 URL alphabet, compatible with Android 7 and plain JVM tests. */
public final class Base64Url {
  private static final String ALPHABET =
      "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_";

  public static byte[] decode(String value) {
    if (value.length() % 4 == 1) throw new IllegalArgumentException("INVALID_BASE64");
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    int bits = 0, buffer = 0;
    for (int i = 0; i < value.length(); i++) {
      int n = ALPHABET.indexOf(value.charAt(i));
      if (n < 0) throw new IllegalArgumentException("INVALID_BASE64");
      buffer = (buffer << 6) | n;
      bits += 6;
      if (bits >= 8) {
        bits -= 8;
        out.write((buffer >> bits) & 255);
      }
    }
    if (bits > 0 && (buffer & ((1 << bits) - 1)) != 0)
      throw new IllegalArgumentException("INVALID_BASE64");
    return out.toByteArray();
  }

  public static String encode(byte[] value) {
    StringBuilder out = new StringBuilder();
    int bits = 0, buffer = 0;
    for (byte b : value) {
      buffer = (buffer << 8) | (b & 255);
      bits += 8;
      while (bits >= 6) {
        bits -= 6;
        out.append(ALPHABET.charAt((buffer >> bits) & 63));
      }
    }
    if (bits > 0) out.append(ALPHABET.charAt((buffer << (6 - bits)) & 63));
    return out.toString();
  }
}
