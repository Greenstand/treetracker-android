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
package org.greenstand.android.TreeTracker.uitest.capture

import android.Manifest
import android.app.Application
import androidx.compose.animation.togetherWith
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import androidx.test.core.app.ApplicationProvider
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkObject
import org.greenstand.android.TreeTracker.analytics.ExceptionDataCollector
import org.greenstand.android.TreeTracker.capture.TreeCaptureScreen
import org.greenstand.android.TreeTracker.devoptions.Configurator
import org.greenstand.android.TreeTracker.models.DeviceOrientation
import org.greenstand.android.TreeTracker.models.SessionTracker
import org.greenstand.android.TreeTracker.models.StepCounter
import org.greenstand.android.TreeTracker.models.TreeCapturer
import org.greenstand.android.TreeTracker.models.TreeTrackerViewModelFactory
import org.greenstand.android.TreeTracker.models.UserRepo
import org.greenstand.android.TreeTracker.models.captureflowdata.CaptureFlowScope
import org.greenstand.android.TreeTracker.models.captureflowdata.CaptureFlowScopeManager
import org.greenstand.android.TreeTracker.models.location.LocationDataCapturer
import org.greenstand.android.TreeTracker.navigation.AddOrgRoute
import org.greenstand.android.TreeTracker.navigation.CaptureFlowNavigationController
import org.greenstand.android.TreeTracker.navigation.DashboardRoute
import org.greenstand.android.TreeTracker.navigation.FastFadeIn
import org.greenstand.android.TreeTracker.navigation.FastFadeOut
import org.greenstand.android.TreeTracker.navigation.TreeCaptureRoute
import org.greenstand.android.TreeTracker.navigation.UserSelectRoute
import org.greenstand.android.TreeTracker.navigation.destinations
import org.greenstand.android.TreeTracker.navigation.orgRepoWith
import org.greenstand.android.TreeTracker.navigation.rememberScreenTrackingNavEntryDecorator
import org.greenstand.android.TreeTracker.permissions.PermissionViewModel
import org.greenstand.android.TreeTracker.root.LocalViewModelFactory
import org.greenstand.android.TreeTracker.uitest.ComposeUiTest
import org.greenstand.android.TreeTracker.usecases.CreateFakeTreesUseCase
import org.greenstand.android.TreeTracker.view.ARROW_BACK_BUTTON_TAG
import org.greenstand.android.TreeTracker.view.USER_IMAGE_BUTTON_TAG
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import org.robolectric.Shadows.shadowOf

/**
 * Double tapping a button that leaves the capture screen. Leaving pops the back stack, so
 * `NavDisplay` keeps the capture screen on top while it fades out and the second tap lands on it
 * again, after the first one closed the capture scope. It must be dropped, not crash with
 * "CaptureFlowScope not open".
 *
 * Renders the real screen with the same entry decorators and transitions as `Host`.
 */
@OptIn(ExperimentalPermissionsApi::class)
class LeaveCaptureDoubleTapUiTest : ComposeUiTest() {
    private val userRepo = mockk<UserRepo>(relaxed = true)

    @Before
    fun setUp() {
        CaptureFlowScopeManager.close()
        shadowOf(ApplicationProvider.getApplicationContext<Application>()).grantPermissions(
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.CAMERA,
            Manifest.permission.ACTIVITY_RECOGNITION,
        )
        // No camera in Robolectric: the provider never arrives, so the preview stays empty.
        mockkObject(ProcessCameraProvider.Companion)
        every { ProcessCameraProvider.getInstance(any()) } returns mockk(relaxed = true)
        stopKoin()
        startKoin {
            modules(
                module {
                    single<ExceptionDataCollector> { mockk(relaxed = true) }
                    single { userRepo }
                    single<Configurator> { mockk(relaxed = true) }
                    single<SessionTracker> { mockk(relaxed = true) }
                    single<LocationDataCapturer> { mockk(relaxed = true) }
                    single<StepCounter> { mockk(relaxed = true) }
                    single<DeviceOrientation> { mockk(relaxed = true) }
                    single<TreeCapturer> { mockk(relaxed = true) }
                    single<CreateFakeTreesUseCase> { mockk(relaxed = true) }
                    factory { PermissionViewModel(mockk { every { isProviderEnabled(any()) } returns true }, get()) }
                    scope<CaptureFlowScope> {
                        scoped { CaptureFlowScope() }
                        scoped {
                            CaptureFlowNavigationController(
                                orgRepo = orgRepoWith(captureFlow = destinations("capture/{profilePicUrl}")),
                                stepCounter = get(),
                                sessionTracker = get(),
                                locationDataCapturer = get(),
                                treeCapturer = get(),
                                deviceOrientation = get(),
                            )
                        }
                    }
                },
            )
        }
    }

    @After
    fun tearDown() {
        CaptureFlowScopeManager.close()
        unmockkObject(ProcessCameraProvider.Companion)
        stopKoin()
    }

    private fun showCapture() {
        backStack.clear()
        backStack.addAll(listOf(DashboardRoute, UserSelectRoute, AddOrgRoute, TreeCaptureRoute(profilePicUrl = "")))
        setContent(inspectionMode = false) {
            CompositionLocalProvider(LocalViewModelFactory provides TreeTrackerViewModelFactory()) {
                NavDisplay(
                    backStack = backStack,
                    onBack = { navigator.popBackStack() },
                    entryDecorators =
                        listOf(
                            rememberSaveableStateHolderNavEntryDecorator(),
                            rememberViewModelStoreNavEntryDecorator(),
                            rememberScreenTrackingNavEntryDecorator(),
                        ),
                    transitionSpec = { FastFadeIn togetherWith FastFadeOut },
                    popTransitionSpec = { FastFadeIn togetherWith FastFadeOut },
                    entryProvider =
                        entryProvider {
                            entry<DashboardRoute> { BasicText("Dashboard") }
                            entry<UserSelectRoute> { BasicText("User select") }
                            entry<AddOrgRoute> { BasicText("Add org") }
                            entry<TreeCaptureRoute> { route -> TreeCaptureScreen(route.profilePicUrl) }
                        },
                )
            }
        }
        composeTestRule.waitForIdle()
    }

    /** Taps [tag], then taps it again while the capture screen is still fading out. */
    private fun doubleTapWhileLeaving(tag: String) {
        composeTestRule.mainClock.autoAdvance = false
        tap(tag)
        composeTestRule.mainClock.advanceTimeBy(SECOND_TAP_DELAY_MS)
        tap(tag)
        composeTestRule.mainClock.autoAdvance = true
        composeTestRule.waitForIdle()
    }

    private fun tap(tag: String) {
        composeTestRule.onNodeWithTag(tag).performTouchInput {
            down(center)
            up()
        }
    }

    private fun assertBackStack(vararg routes: NavKey) = assertEquals(routes.toList(), backStack.toList())

    @Test
    fun `double tap on the profile icon opens user select once`() {
        showCapture()

        doubleTapWhileLeaving(USER_IMAGE_BUTTON_TAG)

        assertBackStack(DashboardRoute, UserSelectRoute)
    }

    @Test
    fun `double tap on the back arrow returns to the dashboard once`() {
        showCapture()

        doubleTapWhileLeaving(ARROW_BACK_BUTTON_TAG)

        assertBackStack(DashboardRoute)
    }

    private companion object {
        const val SECOND_TAP_DELAY_MS = 120L
    }
}