package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.core.PrayerTimeCalculator
import com.example.core.stringsFor
import com.example.data.local.AppLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Upgrading Self", appName)
  }

  @Test
  fun `prayer times and multi-language strings resolve cleanly`() {
    val times = PrayerTimeCalculator.calculate(23.8103, 90.4125, "Dhaka")
    assertTrue(times.fajr.isNotBlank() && times.isha.isNotBlank())
    assertEquals("ড্যাশবোর্ড", stringsFor(AppLanguage.BANGLA).navDashboard)
    assertEquals("کمانڈ", stringsFor(AppLanguage.URDU).navDashboard)
  }
}
