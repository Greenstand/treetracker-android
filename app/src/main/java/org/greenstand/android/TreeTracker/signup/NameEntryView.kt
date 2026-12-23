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
package org.greenstand.android.TreeTracker.signup

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Scaffold
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import org.greenstand.android.TreeTracker.R
import org.greenstand.android.TreeTracker.view.ActionBar
import org.greenstand.android.TreeTracker.view.ArrowButton
import org.greenstand.android.TreeTracker.view.BorderedTextField
import org.greenstand.android.TreeTracker.view.LanguageButton
import org.greenstand.android.TreeTracker.view.TestTags
import org.greenstand.android.TreeTracker.view.TopBarTitle

@Composable
fun NameEntryView(
    state: SignUpState,
    onHandleAction: (SignupAction) -> Unit = {},
    isFormValid: () -> Boolean = { false },
) {
    val focusManager = LocalFocusManager.current

    BackHandler { onHandleAction(SignupAction.GoToCredentialEntry) }

    Scaffold(
        topBar = {
            ActionBar(
                modifier = Modifier.statusBarsPadding(),
                centerAction = {
                    TopBarTitle()
                },
                rightAction = {
                    LanguageButton()
                },
            )
        },
        bottomBar = {
            ActionBar(
                modifier = Modifier.navigationBarsPadding(),
                leftAction = {
                    ArrowButton(isLeft = true) {
                        onHandleAction(SignupAction.GoToCredentialEntry)
                    }
                },
                rightAction = {
                    ArrowButton(
                        isLeft = false,
                        isEnabled = isFormValid(),
                    ) {
                        onHandleAction(SignupAction.LaunchCamera)
                    }
                },
            )
        },
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.6f)
                    .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            BorderedTextField(
                testTag = TestTags.FIRST_NAME_FIELD,
                value = state.firstName ?: "",
                padding = PaddingValues(4.dp),
                onValueChange = { updatedName -> onHandleAction(SignupAction.UpdateFirstName(updatedName)) },
                placeholder = { Text(text = stringResource(id = R.string.first_name_hint), color = Color.White) },
                keyboardOptions =
                    KeyboardOptions(
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Next,
                        autoCorrect = false,
                    ),
                keyboardActions =
                    KeyboardActions(
                        onGo = {
                            focusManager.moveFocus(FocusDirection.Down)
                        },
                    ),
            )
            state.firstNameError?.let { error ->
                Text(
                    text = error,
                    color = MaterialTheme.colors.error,
                    style = MaterialTheme.typography.caption,
                    modifier = Modifier.padding(start = 8.dp, top = 4.dp).testTag(TestTags.FIRST_NAME_ERROR),
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            BorderedTextField(
                testTag = TestTags.LAST_NAME_FIELD,
                value = state.lastName ?: "",
                padding = PaddingValues(4.dp),
                onValueChange = { updatedName -> onHandleAction(SignupAction.UpdateLastName(updatedName)) },
                placeholder = { Text(text = stringResource(id = R.string.last_name_hint), color = Color.White) },
                keyboardOptions =
                    KeyboardOptions(
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Go,
                        autoCorrect = false,
                    ),
                keyboardActions =
                    KeyboardActions(
                        onGo = {
                            if (!state.firstName.isNullOrBlank() && !state.lastName.isNullOrBlank()) {
                                onHandleAction(SignupAction.LaunchCamera)
                            }
                        },
                    ),
            )
            state.lastNameError?.let { error ->
                Text(
                    text = error,
                    color = MaterialTheme.colors.error,
                    style = MaterialTheme.typography.caption,
                    modifier = Modifier.padding(start = 8.dp, top = 4.dp).testTag(TestTags.LAST_NAME_ERROR),
                )
            }
        }
    }
}