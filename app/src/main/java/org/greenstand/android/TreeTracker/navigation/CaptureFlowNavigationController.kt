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
package org.greenstand.android.TreeTracker.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.greenstand.android.TreeTracker.models.DeviceOrientation
import org.greenstand.android.TreeTracker.models.SessionTracker
import org.greenstand.android.TreeTracker.models.StepCounter
import org.greenstand.android.TreeTracker.models.TreeCapturer
import org.greenstand.android.TreeTracker.models.captureflowdata.CaptureFlowScopeManager
import org.greenstand.android.TreeTracker.models.location.LocationDataCapturer
import org.greenstand.android.TreeTracker.models.organization.OrgRepo
import org.greenstand.android.TreeTracker.models.setupflow.CaptureSetupScopeManager
import timber.log.Timber

class CaptureFlowNavigationController(
    orgRepo: OrgRepo,
    private val stepCounter: StepCounter,
    private val sessionTracker: SessionTracker,
    private val locationDataCapturer: LocationDataCapturer,
    private val treeCapturer: TreeCapturer,
    private val deviceOrientation: DeviceOrientation,
) : FlowNavigationController(orgRepo.currentOrg().captureFlow) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var navForwardInProgress = false

    /**
     * Navigate forward in the capture flow. Suspend because at the end of the flow
     * it must save the tree to the database before looping back to capture.
     *
     * A repeat call from the same screen (e.g. a double tap on Next) is dropped, like in
     * [CaptureSetupNavigationController.navForward]. Otherwise it would move the index without
     * moving the screen, and the next photo would be saved without review (#1479).
     */
    suspend fun navForward(navigator: Navigator) {
        if (navForwardInProgress || !navigator.canNavigate) return
        navForwardInProgress = true
        try {
            advance(navigator)
        } finally {
            navForwardInProgress = false
        }
    }

    private suspend fun advance(navigator: Navigator) {
        incrementIndex()

        // If navigating past last screen, save tree then loop back to capture
        if (currentNavPathIndex >= navPath.size) {
            resetIndex()
            val saved = treeCapturer.saveTree()
            if (!saved) {
                Timber.tag("CaptureFlowNav").w("Tree save failed or no tree to save")
            }
            withContext(Dispatchers.Main) {
                navigator.popBackStackTo<TreeCaptureRoute>()
            }
            return
        }

        val destination = navPath[currentNavPathIndex]
        val route = resolveDestinationRoute(destination)
        withContext(Dispatchers.Main) {
            navigator.throttledNavigate(route)
        }
    }

    /** Steps back one screen. Dropped in the same cases as a repeat [navForward]. */
    fun navBackward(navigator: Navigator) {
        if (navForwardInProgress || !navigator.canNavigate) return
        if (!decrementIndex()) {
            goToDashboard(navigator)
            return
        }
        navigator.throttledPopBackStack()
    }

    fun goToDashboard(navigator: Navigator) {
        endSession()
        navigator.throttledNavigate(DashboardRoute) {
            popUpTo<DashboardRoute> { inclusive = true }
            launchSingleTop = true
        }
    }

    fun goToUserSelect(navigator: Navigator) {
        endSession()
        navigator.throttledNavigate(UserSelectRoute) {
            popUpTo<DashboardRoute> { inclusive = true }
            launchSingleTop = true
        }
    }

    /**
     * Picks the capture flow up at [route] after Android killed the app there: points the flow at
     * that step and restarts the session [sessionId] and the sensors that only lived in memory.
     * Returns false, and changes nothing, when [route] isn't in this flow or [sessionId] isn't the
     * session that was interrupted.
     */
    fun resumeAt(
        route: String,
        sessionId: Long,
    ): Boolean {
        val target = RouteRegistry.normalize(route)
        val index = navPath.indexOfFirst { RouteRegistry.normalize(it.route) == target }
        if (index < 0) {
            Timber.tag("CaptureFlowNav").w("$route is not in the capture flow")
            return false
        }
        if (!sessionTracker.resumeInterruptedSession() || sessionTracker.currentSessionId != sessionId) {
            Timber.tag("CaptureFlowNav").w("Session $sessionId was not the interrupted session")
            return false
        }
        currentNavPathIndex = index
        stepCounter.enable()
        deviceOrientation.enable()
        locationDataCapturer.startGpsUpdates()
        return true
    }

    private fun resolveDestinationRoute(destination: org.greenstand.android.TreeTracker.models.organization.Destination): NavKey {
        resolveNoArgDestination(destination)?.let { return it }

        val normalized = RouteRegistry.normalize(destination.route)
        return when {
            normalized.startsWith("tree-image-review") -> {
                TreeImageReviewRoute(photoPath = treeCapturer.currentTree?.photoPath ?: "")
            }
            normalized.startsWith("capture") -> {
                TreeCaptureRoute(profilePicUrl = "")
            }
            else -> error("Unknown capture flow destination: ${destination.route}")
        }
    }

    private fun endSession() {
        treeCapturer.discardPendingTree()
        CaptureFlowScopeManager.close()
        CaptureSetupScopeManager.close()
        scope.launch {
            try {
                sessionTracker.endSession()
                stepCounter.disable()
                deviceOrientation.disable()
                withContext(Dispatchers.Main) {
                    locationDataCapturer.stopGpsUpdates()
                    locationDataCapturer.turnOffTreeCaptureMode()
                }
            } catch (e: Exception) {
                Timber.tag("CaptureFlowNav").e(e, "Error ending session")
            }
        }
    }
}