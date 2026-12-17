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
package org.greenstand.android.TreeTracker.uitest.camera

import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import org.greenstand.android.TreeTracker.camera.SelfieCameraPermissionDialog
import org.greenstand.android.TreeTracker.uitest.ComposeUiTest
import org.greenstand.android.TreeTracker.view.TestTags
import org.junit.Assert.assertEquals
import org.junit.Test

/** The dialog the selfie screen shows while the camera is not allowed (#1480). */
class SelfieCameraPermissionDialogUiTest : ComposeUiTest() {
    private var askAgain = 0
    private var openSettings = 0
    private var cancel = 0

    private fun render(canAskAgain: Boolean) {
        setContent {
            SelfieCameraPermissionDialog(
                canAskAgain = canAskAgain,
                onAskAgain = { askAgain++ },
                onOpenSettings = { openSettings++ },
                onCancel = { cancel++ },
            )
        }
    }

    private fun dialogButton(tag: String) = composeTestRule.onNode(hasTestTag(tag) and hasAnyAncestor(isDialog()))

    @Test
    fun `while Android can still ask, the rationale asks again`() {
        render(canAskAgain = true)

        composeTestRule.onNodeWithTag(TestTags.CAMERA_RATIONALE_DIALOG).assertExists()
        composeTestRule.onNodeWithTag(TestTags.PERMISSION_SETTINGS_DIALOG).assertDoesNotExist()
        dialogButton(TestTags.DIALOG_POSITIVE_BUTTON).performClick()

        assertEquals(listOf(1, 0, 0), listOf(askAgain, openSettings, cancel))
    }

    @Test
    fun `once denied for good, the dialog opens the app settings`() {
        render(canAskAgain = false)

        composeTestRule.onNodeWithTag(TestTags.PERMISSION_SETTINGS_DIALOG).assertExists()
        composeTestRule.onNodeWithTag(TestTags.CAMERA_RATIONALE_DIALOG).assertDoesNotExist()
        dialogButton(TestTags.DIALOG_POSITIVE_BUTTON).performClick()

        assertEquals(listOf(0, 1, 0), listOf(askAgain, openSettings, cancel))
    }

    @Test
    fun `cancel leaves the selfie`() {
        render(canAskAgain = true)

        dialogButton(TestTags.DIALOG_NEGATIVE_BUTTON).performClick()

        assertEquals(listOf(0, 0, 1), listOf(askAgain, openSettings, cancel))
    }
}
