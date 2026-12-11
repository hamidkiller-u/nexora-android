package ir.nexora.android.core;

/** Clipboard wrappers from messengers must not become part of a URI or its credentials. */
public final class ImportText {
  private ImportText() {}
  public static String clean(String input) {
    if(input==null)return "";
    return input.replaceAll("[\\uFEFF\\u200B\\u200E\\u200F\\u202A-\\u202E\\u2060-\\u2069]", "").replace('\u00a0',' ').trim();
  }
}
