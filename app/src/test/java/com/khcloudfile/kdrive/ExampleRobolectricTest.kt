package com.khcloudfile.kdrive

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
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
    assertEquals("KDrive", appName)
  }

  @Test
  fun `secure session store pin lock and wipe works`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val store = com.khcloudfile.kdrive.data.security.SecureSessionStore(context)
    store.setAppLockPin("1942", enableBiometric = false)
    org.junit.Assert.assertTrue(store.appLockEnabled.value)
    org.junit.Assert.assertTrue(store.verifyPin("1942"))
    org.junit.Assert.assertFalse(store.verifyPin("0000"))

    store.wipeOnLogout()
    org.junit.Assert.assertFalse(store.appLockEnabled.value)
    org.junit.Assert.assertFalse(store.verifyPin("1942"))
  }
}
