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

import org.greenstand.android.TreeTracker.appfunctions.AgentInput
import org.greenstand.android.TreeTracker.models.organization.Destination
import org.greenstand.android.TreeTracker.navigation.RouteRegistry
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class E2eSeedTest {
    private fun parse(vararg params: Pair<String, String>): E2eSeed {
        val byName = params.groupBy({ it.first }, { it.second })
        return E2eSeed.parse { byName[it].orEmpty() }
    }

    @Test
    fun `an empty link seeds Ada Admin and opens the dashboard`() {
        val seed = parse()

        assertEquals(emptyList(), seed.orgs)
        assertEquals(listOf(E2eSeed.DEFAULT_USER), seed.users)
        assertEquals(emptyList(), seed.trees)
        assertEquals(E2eSeed.DEFAULT_LATITUDE, seed.latitude)
        assertEquals(E2eSeed.DEFAULT_LONGITUDE, seed.longitude)
        assertNull(seed.note)
        assertEquals("dashboard", seed.screen)
    }

    @Test
    fun `users keep their order and take a phone or an email`() {
        val seed = parse("user" to "Ada,Admin,5551230001", "user" to "Bob,Planter,Bob@Example.com", "user" to "Cy,Smith")

        assertEquals(
            listOf(
                AgentInput.AccountDetails("Ada", "Admin", "5551230001", null),
                AgentInput.AccountDetails("Bob", "Planter", null, "bob@example.com"),
                AgentInput.AccountDetails("Cy", "Smith", null, null),
            ),
            seed.users,
        )
    }

    @Test
    fun `trees go to the admin or to a named wallet`() {
        val seed = parse("trees" to "3", "trees" to "5551230002:2", "trees" to "bob@example.com:1200")

        assertEquals(
            listOf(E2eSeed.Trees(null, 3), E2eSeed.Trees("5551230002", 2), E2eSeed.Trees("bob@example.com", 1200)),
            seed.trees,
        )
    }

    @Test
    fun `orgs get the minimal flows and the last one takes orgSetup and orgCapture`() {
        val seed =
            parse(
                "org" to "e2e-a,Org A",
                "org" to "e2e-b, Org B ",
                "orgSetup" to "user-select,session-note,wallet-select",
                "orgCapture" to "capture,review:forceNote,tree-height",
            )

        val minimalSetup = listOf(Destination(RouteRegistry.ROUTE_USER_SELECT))
        val minimalCapture =
            listOf(Destination(RouteRegistry.ROUTE_TREE_CAPTURE), Destination(RouteRegistry.ROUTE_TREE_IMAGE_REVIEW))
        assertEquals(E2eSeed.Org("e2e-a", "Org A", minimalSetup, minimalCapture), seed.orgs[0])
        assertEquals(
            E2eSeed.Org(
                "e2e-b",
                "Org B",
                listOf(
                    Destination(RouteRegistry.ROUTE_USER_SELECT),
                    Destination(RouteRegistry.ROUTE_SESSION_NOTE),
                    Destination(RouteRegistry.ROUTE_WALLET_SELECT),
                ),
                listOf(
                    Destination(RouteRegistry.ROUTE_TREE_CAPTURE),
                    Destination(RouteRegistry.ROUTE_TREE_IMAGE_REVIEW, listOf("forceNote")),
                    Destination(RouteRegistry.ROUTE_TREE_HEIGHT),
                ),
            ),
            seed.orgs[1],
        )
    }

    @Test
    fun `an org without a name is named by its id`() {
        assertEquals("e2e-a", parse("org" to "e2e-a").orgs.single().name)
    }

    @Test
    fun `location, note and screen are read`() {
        val seed = parse("lat" to "1.5", "lon" to "-20", "note" to "Planting day", "screen" to "capture")

        assertEquals(1.5, seed.latitude)
        assertEquals(-20.0, seed.longitude)
        assertEquals("Planting day", seed.note)
        assertEquals("capture", seed.screen)
    }

    @Test
    fun `bad links are refused with a message`() {
        listOf(
            arrayOf("orgSetup" to "session-note"),
            arrayOf("org" to ",No id"),
            arrayOf("org" to "-1,Greenstand"),
            arrayOf("org" to "a", "org" to "a"),
            arrayOf("org" to "a", "orgSetup" to "user-select,photo"),
            arrayOf("org" to "a", "orgSetup" to "session-note"),
            arrayOf("org" to "a", "orgSetup" to "session-note,user-select"),
            arrayOf("org" to "a", "orgCapture" to "capture,review:blur"),
            arrayOf("org" to "a", "orgCapture" to "review"),
            arrayOf("org" to "a", "orgCapture" to ","),
            arrayOf("user" to "Ada"),
            arrayOf("user" to "Ada,Admin,12"),
            arrayOf("trees" to "0"),
            arrayOf("trees" to "many"),
            arrayOf("lat" to "1"),
            arrayOf("lat" to "x", "lon" to "1"),
            arrayOf("screen" to "settings"),
            arrayOf("screen" to "dashboard", "screen" to "capture"),
        ).forEach { params ->
            assertFailsWith<IllegalArgumentException>(params.joinToString()) { parse(*params) }
        }
    }
}