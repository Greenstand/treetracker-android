/*
 * Copyright 2023 Treetracker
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
package org.greenstand.android.TreeTracker.activities

import android.content.Intent
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.ExperimentalComposeApi
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import androidx.navigationevent.setViewTreeNavigationEventDispatcherOwner
import org.greenstand.android.TreeTracker.models.TreeTrackerViewModelFactory
import org.greenstand.android.TreeTracker.models.organization.OrgLinkApplier
import org.greenstand.android.TreeTracker.navigation.parseOrgLink
import org.greenstand.android.TreeTracker.navigation.parseStartRoute
import org.greenstand.android.TreeTracker.root.Root
import org.greenstand.android.TreeTracker.theme.CustomTheme
import org.greenstand.android.TreeTracker.utilities.GpsUtils
import org.greenstand.android.TreeTracker.view.NoGPSDeviceDialog
import org.koin.android.ext.android.inject
import timber.log.Timber

class TreeTrackerActivity : AppCompatActivity() {
    private val viewModelFactory: TreeTrackerViewModelFactory by inject()
    private val gpsUtils: GpsUtils by inject()
    private val orgLinkApplier: OrgLinkApplier by inject()

    @OptIn(ExperimentalComposeApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge(
            statusBarStyle =
                SystemBarStyle.dark(
                    scrim = android.graphics.Color.argb(128, 0, 0, 0), // 50% black scrim
                ),
            navigationBarStyle =
                SystemBarStyle.dark(
                    scrim = android.graphics.Color.argb(128, 0, 0, 0),
                ),
        )

        val startRoute = parseStartRoute(intent)

        setContent {
            CustomTheme {
                if (gpsUtils.hasGPSDevice()) {
                    Root(viewModelFactory, startRoute)
                } else {
                    NoGPSDeviceDialog(onPositiveClick = { finishAndRemoveTask() })
                }
            }
        }

        // AppCompatActivity's setContentView plants only the pre-navigationevent view-tree
        // owners, so Navigation 3's NavDisplay back handling cannot find the dispatcher.
        // Plant it ourselves; ComponentActivity (activity 1.12+) is the owner.
        window.decorView.setViewTreeNavigationEventDispatcherOwner(this)
    }

    /**
     * An org link tapped while the app is running reaches this single-task activity here, not in
     * [onCreate], so the splash screen never sees it (#1481). Apply its org now; the screen the
     * user was on stays, and the next capture setup uses the new org.
     */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val link = parseOrgLink(intent) ?: return
        Timber.tag("OrgLink").i("Org link received while running: orgId=${link.id}, orgName=${link.name}")
        lifecycleScope.launch {
            try {
                orgLinkApplier.applyWhileRunning(link)
            } catch (e: Exception) {
                Timber.tag("OrgLink").e(e, "Could not apply the org link")
            }
        }
    }
}