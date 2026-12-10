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
package org.greenstand.android.TreeTracker.di

import android.content.Context
import android.hardware.SensorManager
import android.location.LocationManager
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.WorkManager
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.crashlytics.ktx.crashlytics
import com.google.firebase.ktx.Firebase
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import kotlinx.serialization.json.Json
import org.greenstand.android.TreeTracker.analytics.Analytics
import org.greenstand.android.TreeTracker.analytics.ExceptionDataCollector
import org.greenstand.android.TreeTracker.api.ObjectStorageClient
import org.greenstand.android.TreeTracker.background.SyncNotificationManager
import org.greenstand.android.TreeTracker.capture.TreeImageReviewViewModel
import org.greenstand.android.TreeTracker.dashboard.DashboardViewModel
import org.greenstand.android.TreeTracker.dashboard.TreesToSyncHelper
import org.greenstand.android.TreeTracker.devoptions.Configurator
import org.greenstand.android.TreeTracker.devoptions.DevOptionsViewModel
import org.greenstand.android.TreeTracker.languagepicker.LanguagePickerViewModel
import org.greenstand.android.TreeTracker.map.MapViewModel
import org.greenstand.android.TreeTracker.messages.ChatViewModel
import org.greenstand.android.TreeTracker.messages.announcementmessage.AnnouncementViewModel
import org.greenstand.android.TreeTracker.messages.individualmeassagelist.IndividualMessageListViewModel
import org.greenstand.android.TreeTracker.models.ConvergenceConfiguration
import org.greenstand.android.TreeTracker.models.DeviceConfigUpdater
import org.greenstand.android.TreeTracker.models.DeviceConfigUploader
import org.greenstand.android.TreeTracker.models.DeviceOrientation
import org.greenstand.android.TreeTracker.models.FeatureFlags
import org.greenstand.android.TreeTracker.models.LanguageSwitcher
import org.greenstand.android.TreeTracker.models.PlanterUploader
import org.greenstand.android.TreeTracker.models.PendingTreeStore
import org.greenstand.android.TreeTracker.models.SessionTracker
import org.greenstand.android.TreeTracker.models.SessionUploader
import org.greenstand.android.TreeTracker.models.StepCounter
import org.greenstand.android.TreeTracker.models.TreeCapturer
import org.greenstand.android.TreeTracker.models.TreeTrackerViewModelFactory
import org.greenstand.android.TreeTracker.models.TreeUploader
import org.greenstand.android.TreeTracker.models.UserRepo
import org.greenstand.android.TreeTracker.models.captureflowdata.CaptureFlowData
import org.greenstand.android.TreeTracker.models.captureflowdata.CaptureFlowScope
import org.greenstand.android.TreeTracker.models.captureflowdata.CaptureFlowScopeManager
import org.greenstand.android.TreeTracker.models.location.LocationDataCapturer
import org.greenstand.android.TreeTracker.models.location.LocationUpdateManager
import org.greenstand.android.TreeTracker.models.messages.MessageUploader
import org.greenstand.android.TreeTracker.models.messages.MessagesRepo
import org.greenstand.android.TreeTracker.models.organization.InstallReferrerDataSource
import org.greenstand.android.TreeTracker.models.organization.InstallReferrerOrgProvider
import org.greenstand.android.TreeTracker.models.organization.LinkedOrgIdResolver
import org.greenstand.android.TreeTracker.models.organization.OrgConfigProvider
import org.greenstand.android.TreeTracker.models.organization.PlayInstallReferrerDataSource
import org.greenstand.android.TreeTracker.models.organization.OrgOverrideStore
import org.greenstand.android.TreeTracker.models.organization.OrgRepo
import org.greenstand.android.TreeTracker.models.setupflow.CaptureSetupData
import org.greenstand.android.TreeTracker.models.setupflow.CaptureSetupRestorer
import org.greenstand.android.TreeTracker.models.setupflow.CaptureSetupScope
import org.greenstand.android.TreeTracker.navigation.CaptureFlowNavigationController
import org.greenstand.android.TreeTracker.navigation.CaptureSetupNavigationController
import org.greenstand.android.TreeTracker.navigation.RouteRegistry
import org.greenstand.android.TreeTracker.orgpicker.AddOrgViewModel
import org.greenstand.android.TreeTracker.orgpicker.OrgPickerViewModel
import org.greenstand.android.TreeTracker.overlay.DebugOverlayManager
import org.greenstand.android.TreeTracker.overlay.NoOpSyncProgressTracker
import org.greenstand.android.TreeTracker.overlay.SensorDiagnosticsTracker
import org.greenstand.android.TreeTracker.overlay.SyncProgressTracker
import org.greenstand.android.TreeTracker.permissions.PermissionViewModel
import org.greenstand.android.TreeTracker.preferences.Preferences
import org.greenstand.android.TreeTracker.sessionnote.SessionNoteViewModel
import org.greenstand.android.TreeTracker.settings.SettingsViewModel
import org.greenstand.android.TreeTracker.treeheight.TreeHeightSelectionViewModel
import org.greenstand.android.TreeTracker.usecases.CheckForInternetUseCase
import org.greenstand.android.TreeTracker.usecases.CreateFakeTreesUseCase
import org.greenstand.android.TreeTracker.usecases.CreateLegacyTreeUseCase
import org.greenstand.android.TreeTracker.usecases.CreateTreeRequestUseCase
import org.greenstand.android.TreeTracker.usecases.CreateTreeUseCase
import org.greenstand.android.TreeTracker.usecases.SyncDataUseCase
import org.greenstand.android.TreeTracker.usecases.UploadImageUseCase
import org.greenstand.android.TreeTracker.usecases.UploadLocationDataUseCase
import org.greenstand.android.TreeTracker.userselect.UserSelectViewModel
import org.greenstand.android.TreeTracker.utilities.DeviceUtils
import org.greenstand.android.TreeTracker.utilities.GpsUtils
import org.greenstand.android.TreeTracker.utilities.TimeProvider
import org.greenstand.android.TreeTracker.walletselect.WalletSelectViewModel
import org.greenstand.android.TreeTracker.walletselect.addwallet.AddWalletViewModel
import org.koin.android.ext.koin.androidContext
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.core.component.get
import org.koin.dsl.module

val appModule =
    module {

        viewModel { SessionNoteViewModel(get()) }

        viewModel { AddWalletViewModel(get()) }

        viewModel { AddOrgViewModel(get(), get(), get()) }

        viewModel { LanguagePickerViewModel(get()) }

        viewModel { DashboardViewModel(get(), get(), get(), get(), get(), get(), get(), get()) }

        viewModel { OrgPickerViewModel(get()) }

        viewModel { UserSelectViewModel(null, get(), get(), get(), get()) }

        viewModel { DevOptionsViewModel(get(), get(), get(), get()) }

        viewModel {
            // After process death Nav3 restores tree height without the in-memory capture scope.
            val restored = CaptureFlowScopeManager.restoreAt(RouteRegistry.ROUTE_TREE_HEIGHT)
            TreeHeightSelectionViewModel(get(), restoredAfterProcessDeath = restored)
        }

        viewModel {
            org.greenstand.android.TreeTracker.signup
                .SignupViewModel(get(), get())
        }

        viewModel { WalletSelectViewModel(get(), get()) }

        viewModel { IndividualMessageListViewModel(get(), get(), get()) }

        viewModel { ChatViewModel(get(), get(), get(), get()) }

        viewModel { AnnouncementViewModel(get(), get()) }

        viewModel {
            // After process death Nav3 restores image review without the in-memory capture scope.
            val restored = CaptureFlowScopeManager.restoreAt(RouteRegistry.ROUTE_TREE_IMAGE_REVIEW)
            TreeImageReviewViewModel(get(), get(), get(), restoredAfterProcessDeath = restored)
        }

        viewModel { PermissionViewModel(get(), get()) }

        viewModel { SettingsViewModel(get()) }

        viewModel { MapViewModel(get()) }

        single { UserRepo(get(), get(), get(), get(), get(), get()) }

        factory { PendingTreeStore(get()) }

        factory<TreeCapturer> { CaptureFlowScopeManager.getData().get() }

        single { Configurator(get()) }

        single { DeviceConfigUpdater(get(), get()) }

        single { OrgOverrideStore(get(), get()) }

        single { OrgRepo(get(), get(), get(), get()) }

        single<InstallReferrerDataSource> { PlayInstallReferrerDataSource(androidContext()) }

        single { InstallReferrerOrgProvider(get(), get()) }

        factory { LinkedOrgIdResolver(get(), get()) }

        single {
            org.greenstand.android.TreeTracker.models.organization
                .FeatureResolver(get())
        }

        single { WorkManager.getInstance(get()) }

        single { FirebaseAnalytics.getInstance(get()) }

        single { Analytics(get(), get()) }

        single { DeviceUtils }

        single { GpsUtils(get()) }

        single { SyncNotificationManager(get()) }

        single { androidContext().getSharedPreferences("org.greenstand.android", Context.MODE_PRIVATE) }

        single { androidContext().getSystemService(Context.LOCATION_SERVICE) as LocationManager }

        single { androidContext().resources }

        single { MessagesRepo(get(), get(), get(), get(), get()) }

        factory { MessageUploader(get(), get(), get()) }

        single { LocationUpdateManager(get(), get(), get()) }

        single { ObjectStorageClient.instance() }

        single { NotificationManagerCompat.from(get()) }

        single {
            LocationDataCapturer(
                get(),
                get(),
                get(),
                get(),
                get(),
                get(),
            )
        }

        single { Preferences(get()) }

        single {
            ContextCompat.getSystemService(androidContext(), SensorManager::class.java) as SensorManager
        }

        single { SessionTracker(get(), get(), get(), get(), get(), get()) }

        single { StepCounter(get(), get()) }

        single { DeviceOrientation(get()) }

        single { ConvergenceConfiguration(get()) }

        single {
            Json {
                explicitNulls = true
                ignoreUnknownKeys = true
                encodeDefaults = true
            }
        }

        single { TreeTrackerViewModelFactory() }

        single<SyncProgressTracker> {
            if (FeatureFlags.DEBUG_ENABLED) SyncProgressTracker() else NoOpSyncProgressTracker()
        }

        single { DebugOverlayManager() }

        single { SensorDiagnosticsTracker(get(), get(), get(), get(), get()) }

        single { ExceptionDataCollector(get()) }

        factory { TimeProvider(get()) }

        factory { TreesToSyncHelper(get(), get()) }

        factory { PlanterUploader(get(), get(), get(), get(), get()) }

        factory { SessionUploader(get(), get(), get()) }

        factory { DeviceConfigUploader(get(), get(), get()) }

        factory { LanguageSwitcher(get()) }

        factory { UploadImageUseCase(get()) }

        factory { UploadLocationDataUseCase(get(), get()) }

        factory { CreateTreeUseCase(get(), get(), get()) }

        factory { CreateLegacyTreeUseCase(get(), get()) }

        factory { CreateFakeTreesUseCase(get(), get(), get(), get(), get(), get(), get()) }

        factory { CheckForInternetUseCase() }

        factory { CreateTreeRequestUseCase(get()) }

        factory { TreeUploader(get(), get(), get(), get(), get()) }

        factory { SyncDataUseCase(get(), get(), get(), get(), get(), get(), get(), get()) }

        factory { Firebase.crashlytics }

        single { FirebaseRemoteConfig.getInstance() }

        single { OrgConfigProvider(get()) }

        factory { CaptureSetupRestorer(get(), get()) }

        scope<CaptureSetupScope> {
            scoped { CaptureSetupData(get()) }
            scoped { CaptureSetupNavigationController(get(), get(), get(), get(), get()) }
        }

        scope<CaptureFlowScope> {
            scoped { CaptureFlowData() }
            scoped { CaptureFlowNavigationController(get(), get(), get(), get(), get(), get()) }
            scoped { TreeCapturer(get(), get(), get(), get(), get(), get()) }
        }
    }