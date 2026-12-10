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
package org.greenstand.android.TreeTracker.devoptions

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.Checkbox
import androidx.compose.material.Divider
import androidx.compose.material.Scaffold
import androidx.compose.material.Switch
import androidx.compose.material.SwitchDefaults
import androidx.compose.material.Text
import androidx.compose.material.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.flow.MutableStateFlow
import org.greenstand.android.TreeTracker.overlay.DebugOverlayManager
import org.greenstand.android.TreeTracker.root.LocalViewModelFactory
import org.greenstand.android.TreeTracker.view.ActionBar
import org.greenstand.android.TreeTracker.view.AppColors
import org.greenstand.android.TreeTracker.view.ArrowButton
import org.greenstand.android.TreeTracker.view.TestTags
import org.greenstand.android.TreeTracker.view.TreeTrackerTheme
import org.greenstand.android.TreeTracker.viewmodel.HandleUIEvents
import org.koin.compose.koinInject

@Composable
fun DevOptionsRoot() {
    val viewModel: DevOptionsViewModel = viewModel(factory = LocalViewModelFactory.current)
    val state by viewModel.state.collectAsState()
    val overlayManager: DebugOverlayManager = koinInject()

    HandleUIEvents(viewModel)

    DevOptionsScreen(
        state = state,
        overlayManager = overlayManager,
        onHandleAction = viewModel::handleAction,
    )
}

@Composable
fun DevOptionsScreen(
    state: DevOptionsState,
    overlayManager: DebugOverlayManager? = null,
    onHandleAction: (DevOptionsAction) -> Unit = {},
) {
    val showSyncOverlay by (overlayManager?.showSyncOverlay ?: MutableStateFlow(false)).collectAsState()
    val showSensorOverlay by (overlayManager?.showSensorOverlay ?: MutableStateFlow(false)).collectAsState()

    TreeTrackerTheme {
        Scaffold(
            bottomBar = {
                ActionBar(
                    modifier = Modifier.navigationBarsPadding(),
                    leftAction = {
                        ArrowButton(isLeft = true) {
                            onHandleAction(DevOptionsAction.NavigateBack)
                        }
                    },
                )
            },
        ) {
            LazyColumn(modifier = Modifier.statusBarsPadding().padding(it)) {
                state.orgLink?.let { orgLink ->
                    item {
                        Text(
                            text = "Current Org",
                            modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 4.dp),
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = AppColors.SkyBlue,
                        )
                    }
                    item { CurrentOrgRow("Org ID", orgLink.orgId, TestTags.CURRENT_ORG_ID) }
                    item { CurrentOrgRow("Org name", orgLink.orgName, TestTags.CURRENT_ORG_NAME) }
                    item {
                        Divider(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            color = AppColors.DeepGray,
                        )
                    }
                }
                item {
                    Text(
                        text = "Debug Overlays",
                        modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 4.dp),
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = AppColors.SkyBlue,
                    )
                }
                item {
                    OverlayToggleItem(
                        label = "Show Sync Overlay",
                        testTag = TestTags.SYNC_OVERLAY_SWITCH,
                        checked = showSyncOverlay,
                        onToggle = { overlayManager?.setSyncOverlay(it) },
                    )
                }
                item {
                    OverlayToggleItem(
                        label = "Show Sensor Overlay",
                        testTag = TestTags.SENSOR_OVERLAY_SWITCH,
                        checked = showSensorOverlay,
                        onToggle = { overlayManager?.setSensorOverlay(it) },
                    )
                }
                item {
                    Divider(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        color = AppColors.DeepGray,
                    )
                }
                items(state.params) { param ->
                    ParamListItem(param) { newValue ->
                        onHandleAction(DevOptionsAction.UpdateParam(param, newValue))
                    }
                }
                // Below the params, so the screen still opens on the overlay toggles and params.
                state.orgLink?.let { orgLink ->
                    orgLinkOverridesSection(orgLink, onHandleAction)
                }
            }
        }
    }
}

@Composable
private fun CurrentOrgRow(
    label: String,
    value: String,
    testTag: String,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            modifier = Modifier.testTag(testTag),
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun OverlayToggleItem(
    label: String,
    testTag: String,
    checked: Boolean,
    onToggle: (Boolean) -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            modifier = Modifier.weight(1f),
        )
        Switch(
            checked = checked,
            onCheckedChange = onToggle,
            modifier = Modifier.testTag(testTag),
            colors =
                SwitchDefaults.colors(
                    checkedThumbColor = AppColors.Green,
                    checkedTrackColor = AppColors.GreenShadow,
                ),
        )
    }
}

@Composable
private fun ParamListItem(
    config: Config,
    onClicked: (Any) -> Unit,
) {
    when (config) {
        is BooleanConfig ->
            BooleanParamListItem(
                config = config,
                onClicked = { onClicked(it) },
            )
        is IntConfig ->
            IntParamListItem(
                config = config,
                onTextUpdated = { onClicked(it) },
            )
        is FloatConfig ->
            FloatParamListItem(
                config = config,
                onTextUpdated = { onClicked(it) },
            )
    }
}

@Composable
private fun BooleanParamListItem(
    config: BooleanConfig,
    onClicked: (Boolean) -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = config.name,
            modifier = Modifier.weight(1f),
        )
        Checkbox(
            checked = config.defaultValue,
            onCheckedChange = onClicked,
            modifier = Modifier.testTag(TestTags.devParam(config.name)),
        )
    }
}

@Composable
private fun IntParamListItem(
    config: IntConfig,
    onTextUpdated: (Int) -> Unit,
) {
    var text: String by remember { mutableStateOf(config.defaultValue.toString()) }

    Column(modifier = Modifier.padding(16.dp)) {
        Text(text = config.name)
        TextField(
            modifier = Modifier.testTag(TestTags.devParam(config.name)),
            value = text,
            onValueChange = {
                text = it
                text.toIntOrNull()?.let { value ->
                    onTextUpdated(value)
                }
            },
            keyboardOptions =
                KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                ),
        )
    }
}

@Composable
private fun FloatParamListItem(
    config: FloatConfig,
    onTextUpdated: (Float) -> Unit,
) {
    var text: String by remember { mutableStateOf(config.defaultValue.toString()) }

    Column(modifier = Modifier.padding(16.dp)) {
        Text(text = config.name)
        TextField(
            modifier = Modifier.testTag(TestTags.devParam(config.name)),
            value = text,
            onValueChange = {
                text = it
                text.toFloatOrNull()?.let { value ->
                    onTextUpdated(value)
                }
            },
            keyboardOptions =
                KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                ),
        )
    }
}