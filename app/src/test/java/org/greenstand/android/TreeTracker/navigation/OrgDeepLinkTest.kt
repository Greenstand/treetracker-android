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
package org.greenstand.android.TreeTracker.navigation

import android.content.Intent
import android.net.Uri
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE)
class OrgDeepLinkTest {
    private fun viewIntent(uri: String) = Intent(Intent.ACTION_VIEW, Uri.parse(uri))

    @Test
    fun `null intent yields empty splash route`() {
        assertEquals(SplashRoute(), parseStartRoute(null))
    }

    @Test
    fun `intent without data yields empty splash route`() {
        assertEquals(SplashRoute(), parseStartRoute(Intent(Intent.ACTION_VIEW)))
    }

    @Test
    fun `valid org link maps id and name`() {
        val route = parseStartRoute(viewIntent("app://mobile.treetracker.org/org?id=abc&name=Acme"))

        assertEquals(SplashRoute(orgId = "abc", orgName = "Acme"), route)
    }

    @Test
    fun `org link with only id leaves name null`() {
        val route = parseStartRoute(viewIntent("app://mobile.treetracker.org/org?id=abc"))

        assertEquals("abc", route.orgId)
        assertNull(route.orgName)
    }

    @Test
    fun `org link without query params yields null args`() {
        val route = parseStartRoute(viewIntent("app://mobile.treetracker.org/org"))

        assertNull(route.orgId)
        assertNull(route.orgName)
    }

    @Test
    fun `name with url-encoded spaces is decoded`() {
        val route = parseStartRoute(viewIntent("app://mobile.treetracker.org/org?id=abc&name=Green%20Trees"))

        assertEquals("Green Trees", route.orgName)
    }

    @Test
    fun `wrong host is ignored`() {
        val route = parseStartRoute(viewIntent("app://evil.example.com/org?id=abc&name=Acme"))

        assertEquals(SplashRoute(), route)
    }

    @Test
    fun `wrong scheme is ignored`() {
        val route = parseStartRoute(viewIntent("https://mobile.treetracker.org/org?id=abc&name=Acme"))

        assertEquals(SplashRoute(), route)
    }

    @Test
    fun `wrong path is ignored`() {
        val route = parseStartRoute(viewIntent("app://mobile.treetracker.org/other?id=abc&name=Acme"))

        assertEquals(SplashRoute(), route)
    }

    @Test
    fun `path prefixed with org still matches`() {
        val route = parseStartRoute(viewIntent("app://mobile.treetracker.org/organization?id=abc"))

        assertEquals("abc", route.orgId)
    }

    @Test
    fun `org link with only name leaves id null`() {
        val route = parseStartRoute(viewIntent("app://mobile.treetracker.org/org?name=Acme"))

        assertNull(route.orgId)
        assertEquals("Acme", route.orgName)
    }

    @Test
    fun `unknown query params are ignored`() {
        val route = parseStartRoute(viewIntent("app://mobile.treetracker.org/org?id=abc&name=Acme&utm_source=mail"))

        assertEquals(SplashRoute(orgId = "abc", orgName = "Acme"), route)
    }

    @Test
    fun `link without a path is ignored`() {
        val route = parseStartRoute(viewIntent("app://mobile.treetracker.org?id=abc"))

        assertEquals(SplashRoute(), route)
    }

    @Test
    fun `intent action does not matter`() {
        val intent = Intent(Intent.ACTION_MAIN, Uri.parse("app://mobile.treetracker.org/org?id=abc"))

        assertEquals("abc", parseStartRoute(intent).orgId)
    }

    @Test
    fun `numeric id is kept as a string`() {
        val route = parseStartRoute(viewIntent("app://mobile.treetracker.org/org?id=109288091&name=Kasiki%20Hai"))

        assertEquals(SplashRoute(orgId = "109288091", orgName = "Kasiki Hai"), route)
    }

    @Test
    fun `app link maps org_id and org_name`() {
        val route = parseStartRoute(viewIntent("https://app.treetracker.org/app.html?org_name=Acme&org_id=42"))

        assertEquals(SplashRoute(orgId = "42", orgName = "Acme"), route)
    }

    @Test
    fun `app link on the root path maps org_id and org_name`() {
        val route = parseStartRoute(viewIntent("https://app.treetracker.org/?org_name=Acme&org_id=42"))

        assertEquals(SplashRoute(orgId = "42", orgName = "Acme"), route)
    }

    @Test
    fun `app link name with url-encoded spaces is decoded`() {
        val route =
            parseStartRoute(viewIntent("https://app.treetracker.org/app.html?org_name=Kasiki%20Hai&org_id=109288091"))

        assertEquals(SplashRoute(orgId = "109288091", orgName = "Kasiki Hai"), route)
    }

    @Test
    fun `app link with only org_id leaves name null`() {
        val route = parseStartRoute(viewIntent("https://app.treetracker.org/app.html?org_id=42"))

        assertEquals("42", route.orgId)
        assertNull(route.orgName)
    }

    @Test
    fun `app link host is matched case-insensitively`() {
        val route = parseStartRoute(viewIntent("HTTPS://App.TreeTracker.org/app.html?org_id=42"))

        assertEquals("42", route.orgId)
    }

    @Test
    fun `app link ignores the custom-scheme id and name params`() {
        val route = parseStartRoute(viewIntent("https://app.treetracker.org/app.html?id=42&name=Acme"))

        assertEquals(SplashRoute(), route)
    }

    @Test
    fun `app link on another path is ignored`() {
        val route = parseStartRoute(viewIntent("https://app.treetracker.org/other.html?org_id=42&org_name=Acme"))

        assertEquals(SplashRoute(), route)
    }

    @Test
    fun `app link over http is ignored`() {
        val route = parseStartRoute(viewIntent("http://app.treetracker.org/app.html?org_id=42&org_name=Acme"))

        assertEquals(SplashRoute(), route)
    }

    @Test
    fun `app link on another host is ignored`() {
        val route = parseStartRoute(viewIntent("https://beta-admin.treetracker.org/app.html?org_id=42&org_name=Acme"))

        assertEquals(SplashRoute(), route)
    }

    @Test
    fun `app link on a look-alike host is ignored`() {
        val route = parseStartRoute(viewIntent("https://app.treetracker.org.example.com/app.html?org_id=42"))

        assertEquals(SplashRoute(), route)
    }
}