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

import org.greenstand.android.TreeTracker.database.TreeTrackerDAO
import org.greenstand.android.TreeTracker.database.entity.UserEntity
import timber.log.Timber

/**
 * Decides which org id a planter's wallet registration carries, so the backend can bind the
 * planter to the org they were invited to (issue Greenstand/treetracker#21).
 *
 * Interim rule agreed for this release: send the id from the org link, and drop it when the
 * planter worked for another org. With no org link, or a non-numeric id, nothing is sent.
 * - Planter has sessions: every session must be for the linked org (its name). A session
 *   with any other org name, typed or picked, drops the id.
 * - Planter has no sessions yet: the device's current org must be the linked org.
 */
class LinkedOrgIdResolver(
    private val dao: TreeTrackerDAO,
    private val orgRepo: OrgRepo,
) {
    suspend fun organizationIdFor(user: UserEntity): Int? {
        val link = orgRepo.linkedOrg() ?: return null
        val linkedId = link.id.toIntOrNull()
        if (linkedId == null) {
            Timber.tag(TAG).w("Linked org id '${link.id}' is not numeric, not sending it")
            return null
        }

        val sessionOrgs = dao.getSessionsByUserWallet(user.wallet).map { it.organization.orEmpty() }
        val worksForLinkedOrg =
            if (sessionOrgs.isEmpty()) {
                orgRepo.ensureInitialized()
                orgRepo.baseCurrentOrg().id == link.id
            } else {
                sessionOrgs.all { it.trim() == link.name.trim() }
            }

        if (!worksForLinkedOrg) {
            Timber.tag(TAG).i("Planter ${user.wallet} worked for another org, dropping org id $linkedId")
            return null
        }
        return linkedId
    }

    private companion object {
        const val TAG = "OrgLink"
    }
}
