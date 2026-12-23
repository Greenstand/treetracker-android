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
package org.greenstand.android.TreeTracker.capture

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.CircularProgressIndicator
import androidx.compose.material.Scaffold
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import kotlinx.coroutines.launch
import org.greenstand.android.TreeTracker.R
import org.greenstand.android.TreeTracker.camera.Camera
import org.greenstand.android.TreeTracker.camera.CameraControl
import org.greenstand.android.TreeTracker.models.FeatureFlags
import org.greenstand.android.TreeTracker.models.PermissionRequest
import org.greenstand.android.TreeTracker.models.captureflowdata.CaptureFlowScopeManager
import org.greenstand.android.TreeTracker.navigation.CaptureFlowNavigationController
import org.greenstand.android.TreeTracker.navigation.LocalNavigator
import org.greenstand.android.TreeTracker.permissions.requestCameraPermissionIfNeeded
import org.greenstand.android.TreeTracker.theme.CustomTheme
import org.greenstand.android.TreeTracker.view.ActionBar
import org.greenstand.android.TreeTracker.view.AppButtonColors
import org.greenstand.android.TreeTracker.view.AppColors
import org.greenstand.android.TreeTracker.view.ArrowButton
import org.greenstand.android.TreeTracker.view.CaptureButton
import org.greenstand.android.TreeTracker.view.InfoButton
import org.greenstand.android.TreeTracker.view.TestTags
import org.greenstand.android.TreeTracker.view.TreeCaptureTutorial
import org.greenstand.android.TreeTracker.view.TreeTrackerButton
import org.greenstand.android.TreeTracker.view.TreeTrackerButtonShape
import org.greenstand.android.TreeTracker.view.UserImageButton
import org.greenstand.android.TreeTracker.view.dialogs.CustomDialog
import org.greenstand.android.TreeTracker.viewmodel.HandleUIEvents

/** Test tag of the debug/beta button that creates fake trees. */
internal const val CREATE_FAKE_TREES_BUTTON_TAG = "CreateFakeTreesButton"

@ExperimentalPermissionsApi
@Composable
fun TreeCaptureScreen(
    profilePicUrl: String,
) {
    val viewModel: TreeCaptureViewModel = viewModel(factory = TreeCaptureViewModelFactory(profilePicUrl))
    val state by viewModel.state.collectAsState()
    val navigator = LocalNavigator.current
    val cameraControl = remember { CameraControl() }
    val scope = rememberCoroutineScope()

    cameraControl.isImageScalingEnabled = state.forceImageScaling
    cameraControl.imageScaleHeight = state.imageScalingHeight

    val cameraAllowed = requestCameraPermissionIfNeeded(onCancel = { navigator.throttledPopBackStack() })
    if (cameraAllowed) PermissionRequest()

    HandleUIEvents(viewModel)

    // Leaving closes the capture scope, but this screen stays tappable while it fades out. Drop
    // the second tap of a double tap, which would find the scope closed and crash.
    val leaveCapture = { leave: CaptureFlowNavigationController.() -> Unit ->
        if (navigator.canNavigate) CaptureFlowScopeManager.nav.leave()
    }

    BackHandler(enabled = true) {
        leaveCapture { goToDashboard(navigator) }
    }

    TreeCapture(
        state = state,
        onBackClicked = {
            leaveCapture { goToDashboard(navigator) }
        },
        onCaptureClicked = {
            viewModel.handleAction(TreeCaptureAction.CaptureLocation)
            scope.launch { cameraControl.captureImage() }
        },
        onInfoClicked = {
            viewModel.handleAction(TreeCaptureAction.UpdateCaptureTutorialDialog(true))
        },
        onBadGpsRetryClicked = {
            viewModel.handleAction(TreeCaptureAction.UpdateBadGpsDialogState(null))
        },
        onBadGpsExitClicked = {
            leaveCapture { goToDashboard(navigator) }
        },
        onTutorialCompleted = {
            viewModel.handleAction(TreeCaptureAction.UpdateCaptureTutorialDialog(false))
        },
        onProfileClicked = {
            leaveCapture { goToUserSelect(navigator) }
        },
        onCreateFakeTreesClicked = {
            viewModel.handleAction(TreeCaptureAction.CreateFakeTrees)
        },
        cameraPreview = { modifier ->
            if (cameraAllowed) {
                Camera(
                    isSelfieMode = false,
                    cameraControl = cameraControl,
                    modifier = modifier,
                    onImageCaptured = {
                        viewModel.handleAction(TreeCaptureAction.OnImageCaptured(it))
                    },
                )
            }
        },
    )
}

/**
 * Stateless tree capture UI. The camera preview is a slot ([cameraPreview]) so the screen
 * can be rendered without CameraX; it receives the modifier that sizes the preview.
 */
@Composable
fun TreeCapture(
    state: TreeCaptureState,
    onBackClicked: () -> Unit = {},
    onCaptureClicked: () -> Unit = {},
    onInfoClicked: () -> Unit = {},
    onBadGpsRetryClicked: () -> Unit = {},
    onBadGpsExitClicked: () -> Unit = {},
    onTutorialCompleted: () -> Unit = {},
    onProfileClicked: () -> Unit = {},
    onCreateFakeTreesClicked: () -> Unit = {},
    cameraPreview: @Composable (Modifier) -> Unit = {},
) {
    Scaffold(
        backgroundColor = AppColors.Gray,
        bottomBar = {
            ActionBar(
                modifier =
                    Modifier
                        .navigationBarsPadding()
                        .background(color = AppColors.Gray),
                leftAction = {
                    ArrowButton(
                        isLeft = true,
                        onClick = onBackClicked,
                    )
                },
                centerAction = {
                    CaptureButton(
                        modifier =
                            Modifier
                                .align(Alignment.Center),
                        onClick = onCaptureClicked,
                        isEnabled = !state.isGettingLocation,
                    )
                },
                rightAction = {
                    InfoButton(
                        modifier = Modifier.align(Alignment.Center),
                        onClick = onInfoClicked,
                    )
                },
            )
        },
    ) { padding ->
        if (state.isLocationAvailable == false) {
            CustomDialog(
                dialogIcon = painterResource(id = R.drawable.error_outline),
                backgroundModifier = Modifier.testTag(TestTags.BAD_GPS_DIALOG),
                title = stringResource(R.string.poor_gps_header),
                textContent = stringResource(R.string.poor_gps_message),
                onPositiveClick = onBadGpsRetryClicked,
                onNegativeClick = onBadGpsExitClicked,
            )
        }
        if (state.showCaptureTutorial == true) {
            TreeCaptureTutorial(
                onCompleteClick = onTutorialCompleted,
            )
        }

        cameraPreview(
            Modifier
                .fillMaxSize()
                .padding(padding),
        )
        ActionBar(
            modifier = Modifier.background(Color.Black).statusBarsPadding(),
            leftAction = {
                UserImageButton(
                    onClick = onProfileClicked,
                    imagePath = state.profilePicUrl,
                )
            },
            rightAction = {
                if (FeatureFlags.DEBUG_ENABLED || FeatureFlags.BETA) {
                    TreeTrackerButton(
                        modifier =
                            Modifier
                                .size(height = 70.dp, width = 70.dp)
                                .align(Alignment.Center)
                                .testTag(CREATE_FAKE_TREES_BUTTON_TAG),
                        isEnabled = !state.isCreatingFakeTrees,
                        onClick = onCreateFakeTreesClicked,
                        colors = AppButtonColors.ProgressGreen,
                        shape = TreeTrackerButtonShape.Circle,
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.yellow_leafs_placeholder),
                            contentDescription = null,
                            modifier =
                                Modifier
                                    .align(Alignment.Center)
                                    .size(30.dp, 30.dp),
                            colorFilter = ColorFilter.tint(Color.Black),
                        )
                    }
                }
            },
        )
        CaptureCustomLoading(isLoading = state.isGettingLocation || state.isCreatingFakeTrees, progress = state.convergencePercentage)
    }
}

@Composable
fun CaptureCustomLoading(
    modifier: Modifier = Modifier,
    isLoading: Boolean,
    progress: Float,
) {
    if (isLoading) {
        Box(
            modifier =
                modifier
                    .padding(bottom = 90.dp)
                    .fillMaxSize(),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Column(
                modifier =
                    Modifier
                        .testTag(TestTags.CAPTURE_PROGRESS)
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .wrapContentHeight()
                        .padding(20.dp)
                        .background(color = AppColors.Gray, shape = RoundedCornerShape(percent = 10))
                        .alpha(0.7f)
                        .border(1.dp, color = AppColors.Green, shape = RoundedCornerShape(percent = 10))
                        .padding(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom,
            ) {
                Text(
                    text = stringResource(R.string.tracking_progress_header),
                    color = CustomTheme.textColors.primaryText,
                    style = CustomTheme.typography.medium,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.height(15.dp))

                Text(
                    text = stringResource(R.string.tracking_progress_message),
                    color = CustomTheme.textColors.primaryText,
                    style = CustomTheme.typography.medium,
                )
                Spacer(modifier = Modifier.height(15.dp))
                CircularProgressIndicator(
                    modifier =
                        Modifier
                            .size(height = 80.dp, width = 80.dp)
                            .padding(top = 10.dp),
                    color = AppColors.Green,
                )
                Spacer(modifier = Modifier.height(15.dp))
                Text(
                    text = "${progress.times(100).toInt()} ${"%"}",
                    color = CustomTheme.textColors.primaryText,
                    style = CustomTheme.typography.medium,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}