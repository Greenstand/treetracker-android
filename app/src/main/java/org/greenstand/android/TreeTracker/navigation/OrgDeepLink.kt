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

private const val APP_LINK_SCHEME = "https"
private const val APP_LINK_HOST = "app.treetracker.org"
private val APP_LINK_PATHS = setOf("", "/", "/app.html")

/**
 * The verified App Link the admin panel hands out
 * (`https://app.treetracker.org/?org_name={orgName}&org_id={orgId}`), #1468. Links shared before
 * Dec 8 use the `/app.html` path, which is still accepted.
 *
 * Host and paths must match the `autoVerify` intent filter in `AndroidManifest.xml`; change both
 * together. The host is bound to `/.well-known/assetlinks.json` on it, which names this app's
 * package and the Play app-signing key.
 */
internal object OrgAppLink {
    const val SCHEME = "https"
    const val HOST = "app.treetracker.org"
    val PATHS = setOf("/", "/app.html")
    const val ORG_ID_PARAM = "org_id"
    const val ORG_NAME_PARAM = "org_name"
}

/**
 * The custom-scheme link the `app.html` landing page redirects to
 * (`app://mobile.treetracker.org/org?id={orgId}&name={orgName}`). Kept for the browser hop,
 * which older installs and phones that have not verified the App Link still take.
 */
internal object OrgSchemeLink {
    const val SCHEME = "app"
    const val HOST = "mobile.treetracker.org"
    const val PATH_PREFIX = "/org"
    const val ORG_ID_PARAM = "id"
    const val ORG_NAME_PARAM = "name"
}

/**
 * Parses an org link from the launching intent into the start route: the verified App Link
 * ([OrgAppLink]) or the custom-scheme link ([OrgSchemeLink]). Navigation 3 has no built-in deep
 * link support, so this replaces the Nav2 `navDeepLink` on the splash destination. Handled at
 * cold start only, matching the pre-migration behavior.
 */
fun parseStartRoute(intent: Intent?): SplashRoute {
    val uri = intent?.data ?: return SplashRoute()
    return when {
        uri.isOrgAppLink() ->
            SplashRoute(
                orgId = uri.getQueryParameter(OrgAppLink.ORG_ID_PARAM),
                orgName = uri.getQueryParameter(OrgAppLink.ORG_NAME_PARAM),
            )
        uri.isOrgSchemeLink() ->
            SplashRoute(
                orgId = uri.getQueryParameter(OrgSchemeLink.ORG_ID_PARAM),
                orgName = uri.getQueryParameter(OrgSchemeLink.ORG_NAME_PARAM),
            )
        else -> SplashRoute()
    }
}

private fun Uri.isOrgAppLink(): Boolean =
    scheme.equals(OrgAppLink.SCHEME, ignoreCase = true) &&
        host.equals(OrgAppLink.HOST, ignoreCase = true) &&
        path in OrgAppLink.PATHS

private fun Uri.isOrgSchemeLink(): Boolean =
    scheme == OrgSchemeLink.SCHEME &&
        host == OrgSchemeLink.HOST &&
        path?.startsWith(OrgSchemeLink.PATH_PREFIX) == true