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
package org.greenstand.android.TreeTracker.e2e

import android.content.Context
import android.content.Intent
import android.location.LocationManager
import android.net.Uri
import android.os.Looper
import android.view.ViewGroup
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.awaitCancellation
import org.greenstand.android.TreeTracker.dashboard.TreesToSyncHelper
import org.greenstand.android.TreeTracker.database.TreeTrackerDAO
import org.greenstand.android.TreeTracker.models.DeviceConfigUpdater
import org.greenstand.android.TreeTracker.models.SessionTracker
import org.greenstand.android.TreeTracker.models.TreeTrackerViewModelFactory
import org.greenstand.android.TreeTracker.models.UserRepo
import org.greenstand.android.TreeTracker.models.location.LocationUpdateManager
import org.greenstand.android.TreeTracker.models.organization.OrgRepo
import org.greenstand.android.TreeTracker.usecases.CreateTreeUseCase
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import java.io.File
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class E2eActivityTest {
    private val orgRepo = mockk<OrgRepo>(relaxed = true)
    private val userRepo = mockk<UserRepo>(relaxed = true)

    @Before
    fun setUp() {
        coEvery { orgRepo.addOrgFromRemoteConfig(any(), any(), any()) } returns true
        coEvery { userRepo.doesUserExists(any()) } returns true
        // The link's own work runs off the main thread. Root's call never returns, so it stays on
        // the splash image and the test needs no screens.
        coEvery { orgRepo.ensureInitialized() } coAnswers {
            if (Looper.myLooper() == Looper.getMainLooper()) awaitCancellation()
        }
        startKoin {
            modules(
                module {
                    single { orgRepo }
                    single { userRepo }
                    single<Context> { mockk(relaxed = true) }
                    single<TreeTrackerDAO> { mockk(relaxed = true) }
                    single<SessionTracker> { mockk(relaxed = true) }
                    single<DeviceConfigUpdater> { mockk(relaxed = true) }
                    single<CreateTreeUseCase> { mockk(relaxed = true) }
                    single<TreesToSyncHelper> { mockk(relaxed = true) }
                    single<LocationUpdateManager> { mockk(relaxed = true) }
                    single<LocationManager> { mockk(relaxed = true) }
                    single<TreeTrackerViewModelFactory> { mockk(relaxed = true) }
                },
            )
        }
    }

    @After
    fun tearDown() {
        stopKoin()
    }

    @Test
    fun `a recreated activity does not seed again`() {
        val link = Intent(Intent.ACTION_VIEW, Uri.parse("treetracker-e2e://seed?org=e2e-a"))
        val controller = Robolectric.buildActivity(E2eActivity::class.java, link).setup()
        val result = File(controller.get().filesDir, E2eActivity.SETUP_RESULT)
        waitFor { result.exists() && controller.get().hasScreen() }

        controller.recreate()
        waitFor { controller.get().hasScreen() }

        assertTrue(!controller.get().isFinishing, result.readText())
        coVerify(exactly = 1) { orgRepo.addOrgFromRemoteConfig("e2e-a", any(), any()) }
    }

    private fun E2eActivity.hasScreen() = isFinishing || findViewById<ViewGroup>(android.R.id.content).childCount > 0

    private fun waitFor(condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 10_000
        while (!condition()) {
            check(System.currentTimeMillis() < deadline) { "Timed out" }
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(10)
        }
    }
}