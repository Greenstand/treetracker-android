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
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.performClick
import io.mockk.coEvery
import io.mockk.mockk
import org.greenstand.android.TreeTracker.camera.SelfieScreen
import org.greenstand.android.TreeTracker.models.UserRepo
import org.greenstand.android.TreeTracker.navigation.DashboardRoute
import org.greenstand.android.TreeTracker.navigation.SelfieRoute
import org.greenstand.android.TreeTracker.signup.SignupViewModel
import org.greenstand.android.TreeTracker.uitest.support.FakeActivityResultRegistry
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
    private val registry = FakeActivityResultRegistry()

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

    @Test
    fun `cancelling the camera dialog leaves the selfie`() {
        composeTestRule.runOnUiThread { registry.answer(false) }
        composeTestRule.waitForIdle()

        composeTestRule
            .onNode(hasTestTag(TestTags.DIALOG_NEGATIVE_BUTTON) and hasAnyAncestor(isDialog()))
            .performClick()
        composeTestRule.waitForIdle()

        assertEquals(listOf(DashboardRoute), backStack.toList())
    }
}