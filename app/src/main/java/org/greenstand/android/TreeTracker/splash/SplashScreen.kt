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
package org.greenstand.android.TreeTracker.splash

import android.Manifest
import android.os.Build
import android.util.TypedValue
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.lifecycle.viewmodel.compose.viewModel
import org.greenstand.android.TreeTracker.navigation.Navigator
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.greenstand.android.TreeTracker.BuildConfig
import org.greenstand.android.TreeTracker.R
import org.greenstand.android.TreeTracker.navigation.DashboardRoute
import org.greenstand.android.TreeTracker.navigation.LanguageRoute
import org.greenstand.android.TreeTracker.navigation.SplashRoute
import org.greenstand.android.TreeTracker.navigation.LocalNavigator
import org.greenstand.android.TreeTracker.permissions.requestCameraPermissionIfNeeded
import org.greenstand.android.TreeTracker.view.AppColors
import org.greenstand.android.TreeTracker.view.TestTags
import timber.log.Timber

@Composable
fun SplashScreen(
    orgId: String?,
    orgName: String? = null,
    viewModel: SplashScreenViewModel = viewModel(factory = SplashScreenViewModelFactory(orgId, orgName)),
    navigator: Navigator = LocalNavigator.current,
) {
    val permissions =
        mutableListOf(
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.ACCESS_FINE_LOCATION,
        )

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        permissions.add(Manifest.permission.ACTIVITY_RECOGNITION)
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        permissions.add(Manifest.permission.POST_NOTIFICATIONS)
    }

    val scope = rememberCoroutineScope()

    val permissionRequester =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestMultiplePermissions(),
            onResult = { result ->
                // Move on whatever the user answered: a denied permission must not leave the app
                // on the splash image. Screens that need location (capture) ask for it again.
                scope.launch {
                    Timber.tag("BuildVariant").d("build variant: ${BuildConfig.BUILD_TYPE}")

                    viewModel.bootstrap()

                    delay(1000)

                    if (viewModel.isInitialSetupRequired()) {
                        if (isLocationPermissionGranted(result)) {
                            viewModel.handleAction(SplashAction.StartGPSUpdatesForSignup)
                        }
                        navigateToLanguageScreen(navigator)
                    } else {
                        navigateToDashboardScreen(navigator)
                    }
                }
            },
        )

    // The camera is asked for first, on its own: Android handles one request at a time.
    var cameraSkipped by rememberSaveable { mutableStateOf(false) }
    val cameraAnswered = cameraSkipped || requestCameraPermissionIfNeeded(onCancel = { cameraSkipped = true })
    LaunchedEffect(cameraAnswered) {
        if (cameraAnswered) permissionRequester.launch(permissions.toTypedArray())
    }

    Splash()
}

@Composable
fun Splash() {
    val resources = LocalContext.current.resources
    val splashAvailable =
        remember {
            runCatching { resources.getValue(R.drawable.splash, TypedValue(), true) }
                .onFailure { Timber.e(it, "Splash drawable failed to resolve at runtime") }
                .isSuccess
        }

    if (splashAvailable) {
        Image(
            painter = painterResource(id = R.drawable.splash),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().testTag(TestTags.SPLASH),
        )
    } else {
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(AppColors.Gray)
                    .testTag(TestTags.SPLASH),
        )
    }
}

private fun isLocationPermissionGranted(result: Map<String, Boolean>): Boolean =
    result[Manifest.permission.ACCESS_FINE_LOCATION] == true &&
        result[Manifest.permission.ACCESS_COARSE_LOCATION] == true

private fun navigateToLanguageScreen(navigator: Navigator) {
    navigator.navigate(LanguageRoute(isFromTopBar = false)) {
        popUpTo<SplashRoute> { inclusive = true }
        launchSingleTop = true
    }
}

private fun navigateToDashboardScreen(navigator: Navigator) {
    navigator.navigate(DashboardRoute) {
        popUpTo<SplashRoute> { inclusive = true }
        launchSingleTop = true
    }
}