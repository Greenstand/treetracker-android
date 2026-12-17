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
import org.greenstand.android.TreeTracker.models.organization.OrgLink

internal object OrgAppLink {
    const val SCHEME = "https"
    const val HOST = "app.treetracker.org"
    const val PATH = "/"
    const val ORG_ID_PARAM = "org_id"
    const val ORG_NAME_PARAM = "org_name"
}

/**
 * Parses an org link from the launching intent into the start route. The verified App Link
 * ([OrgAppLink]) is the only link the app accepts. Navigation 3 has no built-in deep
 * link support, so this replaces the Nav2 `navDeepLink` on the splash destination. A link that
 * reaches the running app is handled by `TreeTrackerActivity.onNewIntent` with [parseOrgLink].
 */
fun parseStartRoute(intent: Intent?): SplashRoute {
    val uri = intent?.data ?: return SplashRoute()
    if (!uri.isOrgAppLink()) return SplashRoute()
    return SplashRoute(
        orgId = uri.getQueryParameter(OrgAppLink.ORG_ID_PARAM),
        orgName = uri.getQueryParameter(OrgAppLink.ORG_NAME_PARAM),
    )
}

/**
 * The org of an org link in [intent], or null when [intent] carries no org link or the link has no
 * `org_id`. Used for a link that reaches the running app (`onNewIntent`), where there is no splash
 * screen to read [parseStartRoute]'s route.
 */
fun parseOrgLink(intent: Intent?): OrgLink? {
    val route = parseStartRoute(intent)
    val orgId = route.orgId?.takeIf { it.isNotBlank() } ?: return null
    return OrgLink(orgId, route.orgName.orEmpty())
}

private fun Uri.isOrgAppLink(): Boolean =
    scheme.equals(OrgAppLink.SCHEME, ignoreCase = true) &&
        host.equals(OrgAppLink.HOST, ignoreCase = true) &&
        path == OrgAppLink.PATH