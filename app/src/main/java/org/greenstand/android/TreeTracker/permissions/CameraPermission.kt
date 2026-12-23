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
package org.greenstand.android.TreeTracker.permissions

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import com.google.accompanist.permissions.shouldShowRationale
import org.greenstand.android.TreeTracker.R
import org.greenstand.android.TreeTracker.view.TestTags
import org.greenstand.android.TreeTracker.view.dialogs.CustomDialog

/**
 * Asks for the camera if it is not allowed and returns whether it is. After a denial it shows a
 * dialog that asks again, or opens the app settings once Android no longer asks. [onCancel] is
 * called when the user cancels that dialog.
 */
@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun requestCameraPermissionIfNeeded(onCancel: () -> Unit): Boolean {
    var answered by rememberSaveable { mutableStateOf(false) }
    val permission = rememberPermissionState(Manifest.permission.CAMERA) { answered = true }
    // Ask again on the way back from the settings: with "Ask every time" picked there, only
    // Android's dialog can allow the camera.
    val settingsLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            permission.launchPermissionRequest()
        }
    val packageName = LocalContext.current.packageName

    LaunchedEffect(Unit) {
        if (!permission.status.isGranted) permission.launchPermissionRequest()
    }

    if (!permission.status.isGranted && answered) {
        if (permission.status.shouldShowRationale) {
            CustomDialog(
                backgroundModifier = Modifier.testTag(TestTags.CAMERA_RATIONALE_DIALOG),
                title = stringResource(R.string.accept_camera_permission_header),
                textContent = stringResource(R.string.accept_camera_permission_message),
                onPositiveClick = { permission.launchPermissionRequest() },
                onNegativeClick = onCancel,
            )
        } else {
            CustomDialog(
                backgroundModifier = Modifier.testTag(TestTags.PERMISSION_SETTINGS_DIALOG),
                title = stringResource(R.string.open_settings_header),
                textContent = stringResource(R.string.open_settings_message),
                onPositiveClick = {
                    settingsLauncher.launch(
                        Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", packageName, null),
                        ),
                    )
                },
                onNegativeClick = onCancel,
            )
        }
    }
    return permission.status.isGranted
}