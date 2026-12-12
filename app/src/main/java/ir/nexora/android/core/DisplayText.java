package ir.nexora.android.core;

/** Cleans untrusted display labels only. Never apply this to raw links, passwords or keys. */
public final class DisplayText {
  private DisplayText() {}
  public static String clean(String input) {
    if(input==null)return "";
    String normalized=java.text.Normalizer.normalize(input,java.text.Normalizer.Form.NFKC);
    StringBuilder out=new StringBuilder();int[] chars=normalized.codePoints().toArray();
    for(int i=0;i<chars.length;i++){
      int cp=chars[i];
      // Keep the Persian word joiner only between Arabic-script letters, never inside Latin names.
      if(cp==0x200C){
        int left=i-1,right=i+1;
        while(left>=0&&invisible(chars[left]))left--;
        while(right<chars.length&&invisible(chars[right]))right++;
        if(left>=0&&right<chars.length&&arabic(chars[left])&&arabic(chars[right])&&(out.length()==0||out.charAt(out.length()-1)!='\u200C'))out.append('\u200C');
        continue;
      }
      if(cp==0x200D){
        // Preserve joined emoji while stripping Latin-name obfuscation.
        if(i>0&&i+1<chars.length&&chars[i-1]>=0x1F000&&chars[i+1]>=0x1F000)out.appendCodePoint(cp);
        continue;
      }
      if(invisible(cp)||cp==0x034F||cp==0x180E)continue;
      if(Character.isWhitespace(cp)||Character.isSpaceChar(cp)||Character.isISOControl(cp))out.append(' ');
      else out.appendCodePoint(cp);
    }
    return out.toString().replace('ي','ی').replace('ك','ک').replaceAll("[ ]+"," ").trim();
  }
  private static boolean invisible(int cp){return Character.getType(cp)==Character.FORMAT||cp==0x034F||cp==0x180E;}
  private static boolean arabic(int cp){return cp>=0x0600&&cp<=0x06FF&&Character.isLetter(cp);}
}
