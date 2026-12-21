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

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResult
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.core.app.ActivityOptionsCompat
import io.mockk.coEvery
import io.mockk.mockk
import org.greenstand.android.TreeTracker.camera.SelfieScreen
import org.greenstand.android.TreeTracker.models.UserRepo
import org.greenstand.android.TreeTracker.navigation.DashboardRoute
import org.greenstand.android.TreeTracker.navigation.SelfieRoute
import org.greenstand.android.TreeTracker.signup.SignupViewModel
import org.greenstand.android.TreeTracker.uitest.support.RootScreenUiTest
import org.greenstand.android.TreeTracker.usecases.CheckForInternetUseCase
import org.greenstand.android.TreeTracker.view.TestTags
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.dsl.module
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

/** The selfie screen while the camera is not allowed (#1480), with Android's answers faked. */
class SelfieScreenUiTest : RootScreenUiTest() {
    private val application = RuntimeEnvironment.getApplication()
    private val registry = FakeRegistry()

    @Before
    fun setUp() {
        val userRepo = mockk<UserRepo>(relaxed = true)
        val checkForInternetUseCase = mockk<CheckForInternetUseCase>()
        coEvery { checkForInternetUseCase.execute(Unit) } returns false
        shadowOf(application).denyPermissions(Manifest.permission.CAMERA)
        startKoinWith(module { viewModel { SignupViewModel(userRepo, checkForInternetUseCase) } })
        backStack.add(SelfieRoute)
        setRootContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides registry) { SelfieScreen() }
        }
        composeTestRule.waitForIdle()
    }

    /** Android's answer to the open request: a denial, after which it [canAskAgain] or not. */
    private fun deny(canAskAgain: Boolean) {
        shadowOf(application.packageManager)
            .setShouldShowRequestPermissionRationale(Manifest.permission.CAMERA, canAskAgain)
        composeTestRule.runOnUiThread { registry.answer(false) }
        composeTestRule.waitForIdle()
    }

    private fun clickDialogButton(tag: String) {
        composeTestRule.onNode(hasTestTag(tag) and hasAnyAncestor(isDialog())).performClick()
        composeTestRule.waitForIdle()
    }

    @Test
    fun `opening the screen asks for the camera, with no dialog before the answer`() {
        assertEquals(listOf<Any?>(Manifest.permission.CAMERA), registry.launched)
        composeTestRule.onNodeWithTag(TestTags.CAMERA_RATIONALE_DIALOG).assertDoesNotExist()
        composeTestRule.onNodeWithTag(TestTags.PERMISSION_SETTINGS_DIALOG).assertDoesNotExist()
    }

    @Test
    fun `after a denial the rationale asks again, and a final denial points to the settings`() {
        deny(canAskAgain = true)
        composeTestRule.onNodeWithTag(TestTags.CAMERA_RATIONALE_DIALOG).assertExists()
        composeTestRule.onNodeWithTag(TestTags.PERMISSION_SETTINGS_DIALOG).assertDoesNotExist()

        clickDialogButton(TestTags.DIALOG_POSITIVE_BUTTON)
        assertEquals(List<Any?>(2) { Manifest.permission.CAMERA }, registry.launched)

        deny(canAskAgain = false)
        composeTestRule.onNodeWithTag(TestTags.CAMERA_RATIONALE_DIALOG).assertDoesNotExist()
        composeTestRule.onNodeWithTag(TestTags.PERMISSION_SETTINGS_DIALOG).assertExists()
    }

    @Test
    fun `coming back from the settings asks for the camera again`() {
        deny(canAskAgain = false)

        clickDialogButton(TestTags.DIALOG_POSITIVE_BUTTON)
        assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, (registry.launched.last() as Intent).action)

        composeTestRule.runOnUiThread { registry.answer(ActivityResult(Activity.RESULT_CANCELED, null)) }
        composeTestRule.waitForIdle()

        assertEquals(3, registry.launched.size)
        assertEquals(Manifest.permission.CAMERA, registry.launched.last())
    }

    @Test
    fun `cancel leaves the selfie`() {
        deny(canAskAgain = true)

        clickDialogButton(TestTags.DIALOG_NEGATIVE_BUTTON)

        assertEquals(listOf(DashboardRoute), backStack.toList())
    }

    /** Records what the screen launches and lets the test [answer] the last launch. */
    private class FakeRegistry :
        ActivityResultRegistry(),
        ActivityResultRegistryOwner {
        val launched = mutableListOf<Any?>()
        private var requestCode = 0

        override val activityResultRegistry: ActivityResultRegistry get() = this

        override fun <I, O> onLaunch(
            requestCode: Int,
            contract: ActivityResultContract<I, O>,
            input: I,
            options: ActivityOptionsCompat?,
        ) {
            this.requestCode = requestCode
            launched.add(input)
        }

        fun answer(result: Any) {
            dispatchResult(requestCode, result)
        }
    }
}