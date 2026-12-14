package com.example

import com.example.core.PrayerTimeCalculator
import com.example.core.stringsFor
import com.example.data.local.AppLanguage
import com.example.data.local.LifePillarKey
import org.junit.Assert.*
import org.junit.Test

/**
 * Example local unit test, which will execute on the development machine (host).
 *
 * See [testing documentation](http://d.android.com/tools/testing).
 */
class ExampleUnitTest {
  @Test
  fun addition_isCorrect() {
    assertEquals(4, 2 + 2)
  }

  @Test
  fun prayerTimeCalculator_computesValidDailyTimes() {
    val times = PrayerTimeCalculator.calculate(23.8103, 90.4125, "Dhaka")
    assertTrue(times.fajr.isNotBlank())
    assertTrue(times.dhuhr.isNotBlank())
    assertTrue(times.asr.isNotBlank())
    assertTrue(times.maghrib.isNotBlank())
    assertTrue(times.isha.isNotBlank())
  }

  @Test
  fun localization_supportsEnglishBanglaAndUrdu() {
    assertEquals("Command", stringsFor(AppLanguage.ENGLISH).navDashboard)
    assertEquals("ড্যাশবোর্ড", stringsFor(AppLanguage.BANGLA).navDashboard)
    assertEquals("کمانڈ", stringsFor(AppLanguage.URDU).navDashboard)
    assertTrue(AppLanguage.URDU.isRtl)
  }

  @Test
  fun lifePillarKey_resolvesKnownAndFallbackKeys() {
    assertEquals(LifePillarKey.FINANCE, LifePillarKey.fromKey("FINANCE"))
    assertEquals(LifePillarKey.MIND, LifePillarKey.fromKey("UNKNOWN"))
  }
}
