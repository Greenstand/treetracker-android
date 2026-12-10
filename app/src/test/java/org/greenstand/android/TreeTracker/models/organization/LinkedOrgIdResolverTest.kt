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
package org.greenstand.android.TreeTracker.models.organization

import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.Instant
import org.greenstand.android.TreeTracker.database.TreeTrackerDAO
import org.greenstand.android.TreeTracker.database.entity.SessionEntity
import org.greenstand.android.TreeTracker.database.entity.UserEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class LinkedOrgIdResolverTest {
    private val dao = mockk<TreeTrackerDAO>()
    private val orgRepo = mockk<OrgRepo>(relaxed = true)
    private val resolver = LinkedOrgIdResolver(dao, orgRepo)

    private val user =
        UserEntity(
            uuid = "user-uuid",
            wallet = "wallet-1",
            firstName = "Jane",
            lastName = "Doe",
            phone = null,
            email = null,
            latitude = 0.0,
            longitude = 0.0,
            createdAt = Instant.parse("2026-01-01T00:00:00Z"),
            photoPath = "/photo.jpg",
            photoUrl = null,
            powerUser = true,
        )

    @Before
    fun setUp() {
        every { orgRepo.linkedOrg() } returns OrgLink("42", "Acme")
        every { orgRepo.baseCurrentOrg() } returns org("42", "Acme")
        coEvery { dao.getSessionsByUserWallet("wallet-1") } returns emptyList()
    }

    @Test
    fun `no org link sends no id`() =
        runTest {
            every { orgRepo.linkedOrg() } returns null

            assertNull(resolver.organizationIdFor(user))
        }

    @Test
    fun `a non numeric link id sends no id`() =
        runTest {
            every { orgRepo.linkedOrg() } returns OrgLink("a1b2-uuid", "Acme")
            every { orgRepo.baseCurrentOrg() } returns org("a1b2-uuid", "Acme")

            assertNull(resolver.organizationIdFor(user))
        }

    @Test
    fun `no sessions and the linked org is current sends the link id`() =
        runTest {
            assertEquals(42, resolver.organizationIdFor(user))
        }

    @Test
    fun `no sessions and the user switched to another org sends no id`() =
        runTest {
            every { orgRepo.baseCurrentOrg() } returns org(OrgRepo.DEFAULT_ORG_ID, "Greenstand")

            assertNull(resolver.organizationIdFor(user))
        }

    @Test
    fun `every session for the linked org sends the link id`() =
        runTest {
            coEvery { dao.getSessionsByUserWallet("wallet-1") } returns listOf(session("Acme"), session(" Acme "))

            assertEquals(42, resolver.organizationIdFor(user))
        }

    @Test
    fun `a session for another org name drops the id`() =
        runTest {
            coEvery { dao.getSessionsByUserWallet("wallet-1") } returns listOf(session("Acme"), session("Other Trees"))

            assertNull(resolver.organizationIdFor(user))
        }

    @Test
    fun `sessions decide even when the device is now on another org`() =
        runTest {
            every { orgRepo.baseCurrentOrg() } returns org(OrgRepo.DEFAULT_ORG_ID, "Greenstand")
            coEvery { dao.getSessionsByUserWallet("wallet-1") } returns listOf(session("Acme"))

            assertEquals(42, resolver.organizationIdFor(user))
        }

    private fun org(
        id: String,
        name: String,
    ) = Org(id = id, name = name, walletId = "", logoPath = "", captureSetupFlow = emptyList(), captureFlow = emptyList())

    private fun session(orgName: String?) =
        SessionEntity(
            uuid = "s-$orgName",
            originUserId = "user-uuid",
            originWallet = "wallet-1",
            destinationWallet = "wallet-1",
            startTime = Instant.parse("2026-01-01T00:00:00Z"),
            organization = orgName,
            isUploaded = false,
        )
}
