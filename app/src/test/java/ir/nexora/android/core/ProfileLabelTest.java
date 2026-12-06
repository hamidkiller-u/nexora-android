package ir.nexora.android.core;

import org.junit.Test;
import static org.junit.Assert.*;

public class ProfileLabelTest {
  @Test public void translationsAreOptionalAndNeverModifyTheOriginal() {
    String name = "🇩🇪 DE Premium Gaming 02";
    assertEquals("🇩🇪 آلمان ویژه بازی 02", CountryNames.label(name, true, false));
    assertEquals(name, CountryNames.label(name, false, false));
    assertEquals("🇩🇪 Germany Premium Gaming 02", CountryNames.label(name, true, true));
    assertEquals("DE", CountryNames.country(name));
    assertEquals("🇩🇪 DE Premium Gaming 02", name);
  }
  @Test public void protocolAndProviderIdentifiersArePreserved() {
    assertEquals("ایالات متحده MyFastProvider VLESS 123", CountryNames.label("US MyFastProvider VLESS 123", true, false));
    assertEquals("🇺🇸 ایالات متحده", CountryNames.label("🇺🇸 US", true, false));
    assertEquals("🇺🇸 United States", CountryNames.label("🇺🇸 US", true, true));
  }
  @Test public void translatesCountryAndPlanInTheActualTitle() {
    assertEquals("🇩🇪 آلمان 1 نیم‌بها", CountryNames.label("🇩🇪 Germany 1 half-price", true, false));
    assertEquals("MyProvider in 1", CountryNames.label("MyProvider in 1", true, false));
    assertEquals("🇩🇪 آلمان ۱ نیم‌بها", CountryNames.label("🇩🇪 آلمان ۱ نیم‌بها", true, false));
  }
}
