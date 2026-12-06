package ir.nexora.android.core;

import org.junit.Test;
import static org.junit.Assert.*;

public class ProfileLabelTest {
  @Test public void translationsAreOptionalAndNeverModifyTheOriginal() {
    String name = "🇩🇪 DE Premium Gaming 02";
    assertEquals("ویژه بازی 02", CountryNames.label(name, true, false));
    assertEquals("Premium Gaming 02", CountryNames.label(name, false, false));
    assertEquals("Premium Gaming 02", CountryNames.label(name, true, true));
    assertEquals("DE", CountryNames.country(name));
    assertEquals("🇩🇪 DE Premium Gaming 02", name);
  }
  @Test public void protocolAndProviderIdentifiersArePreserved() {
    assertEquals("MyFastProvider VLESS 123", CountryNames.label("US MyFastProvider VLESS 123", true, false));
    assertEquals("سرور", CountryNames.label("🇺🇸 US", true, false));
    assertEquals("Server", CountryNames.label("🇺🇸 US", true, true));
  }
}
