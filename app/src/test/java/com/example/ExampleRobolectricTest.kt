package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.TelecomOperator
import com.example.util.AppLanguage
import com.example.util.AppPreferences
import com.example.util.AppThemeMode
import com.example.util.LocationHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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
    fun `detect WE operator accurately without false Arabic matches`() {
        assertEquals(TelecomOperator.WE, TelecomOperator.detectFromText("موقع وي مدينة نصر"))
        assertEquals(TelecomOperator.WE, TelecomOperator.detectFromText("WE-1024 Cairo"))
        assertEquals(TelecomOperator.WE, TelecomOperator.detectFromText("TE_445"))
        assertEquals(TelecomOperator.WE, TelecomOperator.detectFromText("المصرية للاتصالات سنترال رمسيس"))
        assertEquals(TelecomOperator.WE, TelecomOperator.detectFromText("Telecom Egypt branch"))
        assertEquals(TelecomOperator.WE, TelecomOperator.fromId("WE"))
        assertNull(TelecomOperator.detectFromText("برج طويل شبكة قوية"))
        assertNotNull(TelecomOperator.detectFromText("Vodafone VF102"))
    }

    @Test
    fun `persist theme mode and language preferences`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        AppPreferences.setThemeMode(context, AppThemeMode.DARK)
        AppPreferences.setLanguage(context, AppLanguage.EN)

        assertEquals(AppThemeMode.DARK, AppPreferences.getThemeMode(context))
        assertEquals(AppLanguage.EN, AppPreferences.getLanguage(context))

        val enCtx = AppPreferences.createLocalizedContext(context, AppLanguage.EN)
        assertEquals("Telecom Sites", enCtx.getString(R.string.app_name))
        assertEquals("WE", enCtx.getString(R.string.operator_we))
        assertEquals("500 m", LocationHelper.formatDistance(500.0, isEnglish = true))
        assertEquals("500 م", LocationHelper.formatDistance(500.0, isEnglish = false))
    }
}
