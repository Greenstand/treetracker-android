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
package org.greenstand.android.TreeTracker.models.organization

import timber.log.Timber

/**
 * Adds the org of an org link (or install referrer) and makes it the current org: with its full
 * config when Remote Config has one, otherwise as a minimal org with the default flows. Used at
 * cold start (splash) and when a link reaches the app while it is already running.
 */
class OrgLinkApplier(
    private val orgRepo: OrgRepo,
    private val orgConfigProvider: OrgConfigProvider,
) {
    suspend fun apply(link: OrgLink) {
        orgRepo.ensureInitialized()
        val configJson = orgConfigProvider.fetchOrgConfig(link.id)
        if (configJson != null) {
            Timber.tag(ORG_LINK_TAG).i("Remote Config found for org ${link.id}, applying full config")
            orgRepo.addOrgFromRemoteConfig(link.id, link.name, configJson)
        } else {
            Timber.tag(ORG_LINK_TAG).i("No Remote Config for org ${link.id}, creating minimal org with defaults")
            orgRepo.addMinimalOrg(link.id, link.name)
        }
    }

    /**
     * Applies [link] while the app is running (#1481). The org becomes current at once, so a
     * capture setup started right after the tap already uses it: the stored org when it is known,
     * else a minimal org. Then Remote Config is fetched (up to 10 s, or nothing offline) and, when
     * it has the org, its full config replaces that. Unlike [apply], an org already on the device
     * keeps its config when Remote Config can't be reached.
     */
    suspend fun applyWhileRunning(link: OrgLink) {
        orgRepo.ensureInitialized()
        if (orgRepo.getOrgs().any { it.id == link.id }) {
            Timber.tag(ORG_LINK_TAG).i("Org ${link.id} is on the device, making it current")
            orgRepo.useLinkedOrg(link.id)
        } else {
            orgRepo.addMinimalOrg(link.id, link.name)
        }
        val configJson = orgConfigProvider.fetchOrgConfig(link.id) ?: return
        Timber.tag(ORG_LINK_TAG).i("Remote Config found for org ${link.id}, applying full config")
        orgRepo.addOrgFromRemoteConfig(link.id, link.name, configJson)
    }

    private companion object {
        const val ORG_LINK_TAG = "OrgLink"
    }
}
