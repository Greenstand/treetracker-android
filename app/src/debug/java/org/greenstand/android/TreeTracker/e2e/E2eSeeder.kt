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

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.put
import org.greenstand.android.TreeTracker.appfunctions.AgentAccountCreator
import org.greenstand.android.TreeTracker.appfunctions.AgentInput
import org.greenstand.android.TreeTracker.appfunctions.AgentTreeCapturer
import org.greenstand.android.TreeTracker.models.UserRepo
import org.greenstand.android.TreeTracker.models.organization.OrgJsonKeys
import org.greenstand.android.TreeTracker.models.organization.OrgRepo

/**
 * Applies an [E2eSeed] through the app's own code paths: orgs arrive as an org link with Remote
 * Config would bring them, accounts as sign-up makes them, trees as AgentTreeCapturer saves them.
 *
 * Orgs come first, so accounts are created under the current org as a planter who followed the
 * link would be. An account whose wallet already exists is kept, so opening the same link twice
 * doesn't fail; trees are added each time.
 */
class E2eSeeder(
    private val orgRepo: OrgRepo,
    private val userRepo: UserRepo,
    private val accountCreator: AgentAccountCreator,
    private val treeCapturer: AgentTreeCapturer,
) {
    suspend fun seed(seed: E2eSeed) {
        orgRepo.ensureInitialized()
        seed.orgs.forEach { org ->
            val config =
                buildJsonObject {
                    put(OrgJsonKeys.V1.WALLET_ID, "")
                    put(OrgJsonKeys.V1.CAPTURE_SETUP_FLOW, Json.encodeToJsonElement(org.captureSetupFlow))
                    put(OrgJsonKeys.V1.CAPTURE_FLOW, Json.encodeToJsonElement(org.captureFlow))
                }
            check(orgRepo.addOrgFromRemoteConfig(org.id, org.name, config.toString())) { "Could not add org '${org.id}'." }
        }
        seed.users.forEach { user ->
            val wallet = user.email ?: user.phone
            if (wallet != null && userRepo.doesUserExists(wallet)) return@forEach
            accountCreator.createAccount(user.firstName, user.lastName, user.phone, user.email)
        }
        seed.trees.forEach { trees ->
            var remaining = trees.count
            while (remaining > 0) {
                val batch = minOf(remaining, AgentInput.MAX_TREES)
                treeCapturer.captureTrees(batch, trees.wallet, seed.latitude, seed.longitude, seed.note)
                remaining -= batch
            }
        }
    }
}