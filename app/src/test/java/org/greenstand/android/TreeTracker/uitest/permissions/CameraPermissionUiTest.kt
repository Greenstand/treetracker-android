/*
 * Copyright 2026 Treetracker
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.greenstand.android.TreeTracker.uitest.permissions

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResult
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import org.greenstand.android.TreeTracker.permissions.requestCameraPermissionIfNeeded
import org.greenstand.android.TreeTracker.uitest.ComposeUiTest
import org.greenstand.android.TreeTracker.uitest.support.FakeActivityResultRegistry
import org.greenstand.android.TreeTracker.view.TestTags
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

/** [requestCameraPermissionIfNeeded] with Android's answers faked. */
class CameraPermissionUiTest : ComposeUiTest() {
    private val application = RuntimeEnvironment.getApplication()
    private val registry = FakeActivityResultRegistry()
    private var allowed = false
    private var cancelled = 0

    private fun render() {
        setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides registry) {
                allowed = requestCameraPermissionIfNeeded(onCancel = { cancelled++ })
            }
        }
        composeTestRule.waitForIdle()
    }

    private fun answer(result: Any) {
        composeTestRule.runOnUiThread { registry.answer(result) }
        composeTestRule.waitForIdle()
    }

    private fun allow() {
        shadowOf(application).grantPermissions(Manifest.permission.CAMERA)
        answer(true)
    }

    private fun deny(canAskAgain: Boolean) {
        shadowOf(application.packageManager)
            .setShouldShowRequestPermissionRationale(Manifest.permission.CAMERA, canAskAgain)
        answer(false)
    }

    private fun clickDialogButton(tag: String) {
        composeTestRule.onNode(hasTestTag(tag) and hasAnyAncestor(isDialog())).performClick()
        composeTestRule.waitForIdle()
    }

    private fun assertDialog(tag: String?) {
        listOf(TestTags.CAMERA_RATIONALE_DIALOG, TestTags.PERMISSION_SETTINGS_DIALOG).forEach {
            val dialog = composeTestRule.onNodeWithTag(it)
            if (it == tag) dialog.assertExists() else dialog.assertDoesNotExist()
        }
    }

    @Test
    fun `an allowed camera is not asked for`() {
        shadowOf(application).grantPermissions(Manifest.permission.CAMERA)

        render()

        assertTrue(allowed)
        assertTrue(registry.launched.isEmpty())
        assertDialog(null)
    }

    @Test
    fun `asks at once, with no dialog before the answer, and returns true once allowed`() {
        render()
        assertEquals(listOf<Any?>(Manifest.permission.CAMERA), registry.launched)
        assertFalse(allowed)
        assertDialog(null)

        allow()

        assertTrue(allowed)
        assertDialog(null)
    }

    @Test
    fun `after a denial the rationale asks again, and a final denial points to the settings`() {
        render()
        deny(canAskAgain = true)
        assertDialog(TestTags.CAMERA_RATIONALE_DIALOG)

        clickDialogButton(TestTags.DIALOG_POSITIVE_BUTTON)
        assertEquals(List<Any?>(2) { Manifest.permission.CAMERA }, registry.launched)

        deny(canAskAgain = false)
        assertDialog(TestTags.PERMISSION_SETTINGS_DIALOG)
        assertFalse(allowed)
    }

    @Test
    fun `the settings dialog opens the app settings, and coming back asks again`() {
        render()
        deny(canAskAgain = false)

        clickDialogButton(TestTags.DIALOG_POSITIVE_BUTTON)
        val settings = registry.launched.last() as Intent
        assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, settings.action)
        assertEquals(Uri.fromParts("package", application.packageName, null), settings.data)

        answer(ActivityResult(Activity.RESULT_CANCELED, null))
        assertEquals(3, registry.launched.size)
        assertEquals(Manifest.permission.CAMERA, registry.launched.last())

        allow()
        assertTrue(allowed)
        assertDialog(null)
    }

    @Test
    fun `cancel is reported from both dialogs`() {
        render()
        deny(canAskAgain = true)
        clickDialogButton(TestTags.DIALOG_NEGATIVE_BUTTON)
        assertEquals(1, cancelled)

        clickDialogButton(TestTags.DIALOG_POSITIVE_BUTTON)
        deny(canAskAgain = false)
        clickDialogButton(TestTags.DIALOG_NEGATIVE_BUTTON)
        assertEquals(2, cancelled)
    }
}