package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.ui.theme.AppearanceMode
import com.example.ui.theme.CustomThemeConfig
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
    assertTrue("Expected non-blank app_name", appName.isNotBlank())
  }

  @Test
  fun `custom theme config round trips json and handles malformed input`() {
    val original = CustomThemeConfig(
      appearanceMode = AppearanceMode.DARK,
      amoledBlack = true,
      presetId = "emerald",
      primaryArgb = 0xFF6CE5B1L,
      avatarRadiusPercent = 18,
      bubbleRadiusDp = 16,
      fontScale = 1.1f,
    )
    val decoded = CustomThemeConfig.fromJson(original.toJson())
    assertEquals(original, decoded)
    assertEquals(CustomThemeConfig(), CustomThemeConfig.fromJson("{not-valid-json"))
    assertEquals(CustomThemeConfig(), CustomThemeConfig.fromJson(null))
  }
}
