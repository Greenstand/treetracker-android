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
package org.greenstand.android.TreeTracker.camera

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import com.google.accompanist.permissions.shouldShowRationale
import org.greenstand.android.TreeTracker.R
import androidx.compose.ui.unit.dp
import org.greenstand.android.TreeTracker.navigation.ImageReviewRoute
import org.greenstand.android.TreeTracker.navigation.LocalNavigator
import org.greenstand.android.TreeTracker.signup.SignupAction
import org.greenstand.android.TreeTracker.signup.SignupViewModel
import org.greenstand.android.TreeTracker.view.ActionBar
import org.greenstand.android.TreeTracker.view.CaptureButton
import org.greenstand.android.TreeTracker.view.InfoButton
import org.greenstand.android.TreeTracker.view.SelfieTutorial
import org.greenstand.android.TreeTracker.view.TestTags
import org.greenstand.android.TreeTracker.view.TopBarTitle
import org.greenstand.android.TreeTracker.view.dialogs.CustomDialog
import org.koin.androidx.compose.getViewModel

@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun SelfieScreen() {
    val navigator = LocalNavigator.current
    val activity = LocalActivity.current
    val context = LocalContext.current
    val cameraControl = remember { CameraControl() }
    val viewModel = getViewModel<SignupViewModel>()
    val state by viewModel.state.collectAsState()

    // The selfie needs the camera, and the splash screen's request may have been denied (#1480).
    // Ask again here, and once Android answered, explain or point to the app settings instead of
    // leaving a black preview and a capture button that does nothing.
    var cameraRequestAnswered by rememberSaveable { mutableStateOf(false) }
    val cameraPermission =
        rememberPermissionState(Manifest.permission.CAMERA) { cameraRequestAnswered = true }
    val cameraGranted = cameraPermission.status.isGranted
    // Ask again on the way back from the settings: with "Ask every time" picked there, only Android's
    // dialog can allow the camera. If the camera is allowed or still blocked, no dialog shows.
    val settingsLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            cameraPermission.launchPermissionRequest()
        }
    LaunchedEffect(Unit) {
        if (!cameraPermission.status.isGranted) cameraPermission.launchPermissionRequest()
    }

    if (!cameraGranted && cameraRequestAnswered) {
        SelfieCameraPermissionDialog(
            canAskAgain = cameraPermission.status.shouldShowRationale,
            onAskAgain = { cameraPermission.launchPermissionRequest() },
            onOpenSettings = {
                settingsLauncher.launch(
                    Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", context.packageName, null),
                    ),
                )
            },
            onCancel = { if (!navigator.popBackStack()) activity?.finish() },
        )
    }

    Selfie(
        showSelfieTutorial = state.showSelfieTutorial == true,
        onInfoClicked = {
            viewModel.handleAction(SignupAction.UpdateSelfieTutorialDialog(true))
        },
        onCaptureClicked = {
            if (cameraGranted) {
                cameraControl.captureImage()
            } else {
                cameraPermission.launchPermissionRequest()
            }
        },
        onTutorialCompleted = {
            viewModel.handleAction(SignupAction.UpdateSelfieTutorialDialog(false))
        },
        cameraPreview = { modifier ->
            // CameraX binds when the preview enters the composition, so it only enters once the
            // camera is allowed (also when that happens later, from the dialog or the settings).
            if (cameraGranted) {
                Camera(
                    isSelfieMode = true,
                    cameraControl = cameraControl,
                    modifier = modifier,
                    onImageCaptured = {
                        navigator.navigate(ImageReviewRoute(photoPath = it.path))
                    },
                )
            }
        },
    )
}

/**
 * Shown on the selfie screen while the camera is not allowed. [canAskAgain] is true when Android
 * will still show its permission dialog; otherwise only the app settings can allow the camera.
 * [onCancel] leaves the selfie screen.
 */
@Composable
fun SelfieCameraPermissionDialog(
    canAskAgain: Boolean,
    onAskAgain: () -> Unit,
    onOpenSettings: () -> Unit,
    onCancel: () -> Unit,
) {
    if (canAskAgain) {
        CustomDialog(
            backgroundModifier = Modifier.testTag(TestTags.CAMERA_RATIONALE_DIALOG),
            title = stringResource(R.string.accept_camera_permission_header),
            textContent = stringResource(R.string.accept_camera_permission_message),
            onPositiveClick = onAskAgain,
            onNegativeClick = onCancel,
        )
    } else {
        CustomDialog(
            backgroundModifier = Modifier.testTag(TestTags.PERMISSION_SETTINGS_DIALOG),
            title = stringResource(R.string.open_settings_header),
            textContent = stringResource(R.string.open_settings_message),
            onPositiveClick = onOpenSettings,
            onNegativeClick = onCancel,
        )
    }
}

/**
 * Stateless selfie UI. The camera preview is a slot ([cameraPreview]) so the screen can be
 * rendered without CameraX; it receives the modifier that sizes the preview.
 */
@Composable
fun Selfie(
    showSelfieTutorial: Boolean,
    onInfoClicked: () -> Unit = {},
    onCaptureClicked: () -> Unit = {},
    onTutorialCompleted: () -> Unit = {},
    cameraPreview: @Composable (Modifier) -> Unit = {},
) {
    Scaffold(
        topBar = {
            ActionBar(
                modifier = Modifier.statusBarsPadding(),
                centerAction = {
                    TopBarTitle()
                },
            )
        },
        bottomBar = {
            ActionBar(
                modifier = Modifier.navigationBarsPadding(),
                rightAction = {
                    InfoButton(
                        modifier = Modifier.align(Alignment.Center),
                        onClick = onInfoClicked,
                    )
                },
                centerAction = {
                    CaptureButton(
                        modifier = Modifier.align(Alignment.Center),
                        onClick = onCaptureClicked,
                        isEnabled = true,
                    )
                },
            )
        },
    ) { padding ->
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentAlignment = Alignment.TopCenter,
        ) {
            cameraPreview(Modifier.size(minOf(maxWidth, maxHeight)))
        }
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(bottom = 10.dp),
            contentAlignment = Alignment.BottomCenter,
        ) {
            if (showSelfieTutorial) {
                SelfieTutorial(
                    onCompleteClick = onTutorialCompleted,
                )
            }
        }
    }
}