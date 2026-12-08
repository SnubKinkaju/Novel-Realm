package com.novelrealm.baselineprofile.journey

import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until

private const val PROMPT_TIMEOUT_MS = 3_000L

/**
 * Opens the app once and signs in when it has no session, a fresh install of the benchmark build: the measurements
 * then start from the library. Grants the notification permission first, so that its dialog never covers a screen
 * being measured. Leaves the app on its tabs: each measurement starts it again.
 */
fun signInOnce() {
    val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())

    device.executeShellCommand("pm grant $TARGET_PACKAGE android.permission.POST_NOTIFICATIONS")
    device.executeShellCommand("am start -W -n $TARGET_PACKAGE/com.novelrealm.mobile.MainActivity")
    device.wait(Until.hasObject(By.pkg(TARGET_PACKAGE).depth(0)), CONTENT_TIMEOUT_MS)

    val form = device.wait(Until.findObject(SIGN_IN_BUTTON), PROMPT_TIMEOUT_MS)

    if (form != null) {
        val (email, password) = credentials()
        val fields = device.findObjects(TEXT_FIELD)

        check(fields.size >= 2) { "The sign-in form shows ${fields.size} text fields, not the email and the password" }
        fields[0].text = email
        fields[1].text = password
        device.findObject(SIGN_IN_BUTTON).click()
    }

    device.wait(Until.findObject(NOTIFICATION_ALLOW), PROMPT_TIMEOUT_MS)?.click()
    device.await(PROFILE_TAB, "the tabs after signing in")
}
