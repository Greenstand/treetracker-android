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

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.coVerifyOrder
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Test

class OrgLinkApplierTest {
    private val orgRepo = mockk<OrgRepo>(relaxed = true)
    private val orgConfigProvider = mockk<OrgConfigProvider>()
    private val applier = OrgLinkApplier(orgRepo, orgConfigProvider)

    @Test
    fun `an org with a Remote Config is added with that config`() =
        runTest {
            coEvery { orgConfigProvider.fetchOrgConfig("42") } returns "{config}"

            applier.apply(OrgLink("42", "Acme"))

            coVerifyOrder {
                orgRepo.ensureInitialized()
                orgRepo.addOrgFromRemoteConfig("42", "Acme", "{config}")
            }
            coVerify(exactly = 0) { orgRepo.addMinimalOrg(any(), any()) }
        }

    @Test
    fun `an org without a Remote Config is added with the default flows`() =
        runTest {
            coEvery { orgConfigProvider.fetchOrgConfig("42") } returns null

            applier.apply(OrgLink("42", "Acme"))

            coVerify(exactly = 1) { orgRepo.addMinimalOrg("42", "Acme") }
            coVerify(exactly = 0) { orgRepo.addOrgFromRemoteConfig(any(), any(), any()) }
        }

    // --- applyWhileRunning (#1481) ---

    private fun storedOrg(id: String) = Org(id, "Stored", "", "", emptyList(), emptyList())

    @Test
    fun `a new org from a link while running is current before Remote Config answers`() =
        runTest {
            coEvery { orgRepo.getOrgs() } returns emptyList()
            coEvery { orgConfigProvider.fetchOrgConfig("42") } returns null

            applier.applyWhileRunning(OrgLink("42", "Acme"))

            coVerifyOrder {
                orgRepo.addMinimalOrg("42", "Acme")
                orgConfigProvider.fetchOrgConfig("42")
            }
            coVerify(exactly = 0) { orgRepo.addOrgFromRemoteConfig(any(), any(), any()) }
        }

    @Test
    fun `a new org from a link while running gets its Remote Config when there is one`() =
        runTest {
            coEvery { orgRepo.getOrgs() } returns emptyList()
            coEvery { orgConfigProvider.fetchOrgConfig("42") } returns "{config}"

            applier.applyWhileRunning(OrgLink("42", "Acme"))

            coVerifyOrder {
                orgRepo.addMinimalOrg("42", "Acme")
                orgRepo.addOrgFromRemoteConfig("42", "Acme", "{config}")
            }
        }

    @Test
    fun `a stored org from a link while running is made current and keeps its config offline`() =
        runTest {
            coEvery { orgRepo.getOrgs() } returns listOf(storedOrg("42"))
            coEvery { orgConfigProvider.fetchOrgConfig("42") } returns null

            applier.applyWhileRunning(OrgLink("42", "Acme"))

            coVerify(exactly = 1) { orgRepo.useLinkedOrg("42") }
            coVerify(exactly = 0) { orgRepo.addMinimalOrg(any(), any()) }
            coVerify(exactly = 0) { orgRepo.addOrgFromRemoteConfig(any(), any(), any()) }
        }

    @Test
    fun `a stored org from a link while running gets its Remote Config when there is one`() =
        runTest {
            coEvery { orgRepo.getOrgs() } returns listOf(storedOrg("42"))
            coEvery { orgConfigProvider.fetchOrgConfig("42") } returns "{config}"

            applier.applyWhileRunning(OrgLink("42", "Acme"))

            coVerifyOrder {
                orgRepo.ensureInitialized()
                orgRepo.useLinkedOrg("42")
                orgRepo.addOrgFromRemoteConfig("42", "Acme", "{config}")
            }
        }
}