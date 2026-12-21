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
import org.greenstand.android.TreeTracker.models.organization.OrgFeature
import org.greenstand.android.TreeTracker.navigation.RouteRegistry

/**
 * What a `treetracker-e2e://seed` link asks for: orgs, accounts and trees to create, then the
 * screen to open. See "One link that seeds the app" in e2e/README.md for the parameters.
 *
 * Bad input throws [IllegalArgumentException] with a message for whoever wrote the link.
 */
data class E2eSeed(
    val orgs: List<Org>,
    val users: List<AgentInput.AccountDetails>,
    val trees: List<Trees>,
    val latitude: Double,
    val longitude: Double,
    val note: String?,
    val screen: String,
) {
    /** An org as Remote Config would deliver it. The last org in the link becomes current. */
    data class Org(
        val id: String,
        val name: String,
        val captureSetupFlow: List<Destination>,
        val captureFlow: List<Destination>,
    )

    /** [count] trees for [wallet], or for the admin when [wallet] is null. */
    data class Trees(
        val wallet: String?,
        val count: Int,
    )

    companion object {
        const val DEFAULT_LATITUDE = -3.5
        const val DEFAULT_LONGITUDE = 37.3
        const val DEFAULT_SCREEN = "dashboard"
        val SCREENS = setOf("dashboard", "dev-options", "capture")

        /** Ada Admin, the admin every other e2e fixture uses. */
        val DEFAULT_USER = AgentInput.AccountDetails("Ada", "Admin", "5551230001", null)

        private val SETUP_STEPS =
            mapOf(
                "user-select" to RouteRegistry.ROUTE_USER_SELECT,
                "wallet-select" to RouteRegistry.ROUTE_WALLET_SELECT,
                "session-note" to RouteRegistry.ROUTE_SESSION_NOTE,
                "add-org" to RouteRegistry.ROUTE_ADD_ORG,
            )
        private val CAPTURE_STEPS =
            mapOf(
                "capture" to RouteRegistry.ROUTE_TREE_CAPTURE,
                "review" to RouteRegistry.ROUTE_TREE_IMAGE_REVIEW,
                "tree-height" to RouteRegistry.ROUTE_TREE_HEIGHT,
            )

        // The flows a link-created org gets when the link doesn't name any (OrgRepo.addMinimalOrg).
        private val MINIMAL_SETUP = listOf(Destination(RouteRegistry.ROUTE_USER_SELECT))
        private val MINIMAL_CAPTURE =
            listOf(Destination(RouteRegistry.ROUTE_TREE_CAPTURE), Destination(RouteRegistry.ROUTE_TREE_IMAGE_REVIEW))

        /** Reads a link's query. [params] returns every value of a parameter, as Uri.getQueryParameters does. */
        fun parse(params: (String) -> List<String>): E2eSeed {
            val single = { name: String ->
                val values = params(name)
                require(values.size <= 1) { "Pass '$name' at most once." }
                values.firstOrNull()
            }
            val orgs = parseOrgs(params("org"), single("orgSetup"), single("orgCapture"))
            val users = params("user").map(::parseUser).ifEmpty { listOf(DEFAULT_USER) }
            val center =
                AgentInput.treeCenter(
                    single("lat")?.let { requireNotNull(it.toDoubleOrNull()) { "lat '$it' is not a number." } },
                    single("lon")?.let { requireNotNull(it.toDoubleOrNull()) { "lon '$it' is not a number." } },
                ) ?: (DEFAULT_LATITUDE to DEFAULT_LONGITUDE)
            val screen = single("screen") ?: DEFAULT_SCREEN
            require(screen in SCREENS) { "Unknown screen '$screen', use one of ${SCREENS.joinToString()}." }
            return E2eSeed(
                orgs = orgs,
                users = users,
                trees = params("trees").map(::parseTrees),
                latitude = center.first,
                longitude = center.second,
                note = single("note"),
                screen = screen,
            )
        }

        private fun parseOrgs(
            values: List<String>,
            setup: String?,
            capture: String?,
        ): List<Org> {
            require(values.isNotEmpty() || (setup == null && capture == null)) {
                "orgSetup and orgCapture configure the link's last org. Pass an org too."
            }
            val orgs =
                values.map { value ->
                    val parts = value.split(",", limit = 2).map(String::trim)
                    val id = parts[0]
                    require(id.isNotEmpty()) { "org '$value' needs an id: org=<id>,<name>." }
                    require(id != "-1") { "org id -1 is the built-in Greenstand org." }
                    Org(id, parts.getOrNull(1)?.takeIf(String::isNotEmpty) ?: id, MINIMAL_SETUP, MINIMAL_CAPTURE)
                }
            require(orgs.map { it.id }.distinct().size == orgs.size) { "Each org id may appear once." }
            if (orgs.isEmpty()) return orgs
            val current = orgs.last()
            val configured =
                current.copy(
                    captureSetupFlow = setup?.let { parseSteps("orgSetup", it, SETUP_STEPS) } ?: current.captureSetupFlow,
                    captureFlow = capture?.let { parseSteps("orgCapture", it, CAPTURE_STEPS) } ?: current.captureFlow,
                )
            return orgs.dropLast(1) + configured
        }

        /**
         * "user-select,session-note" or "capture,review:forceNote,tree-height". The app always opens
         * the first of [steps] itself, so a flow that starts elsewhere would silently skip a step.
         */
        private fun parseSteps(
            name: String,
            value: String,
            steps: Map<String, String>,
        ): List<Destination> =
            value
                .split(",")
                .map(String::trim)
                .filter(String::isNotEmpty)
                .map { step ->
                    val parts = step.split(":").map(String::trim)
                    val route =
                        requireNotNull(steps[parts[0]]) {
                            "Unknown $name step '${parts[0]}', use ${steps.keys.joinToString()}."
                        }
                    val features = parts.drop(1)
                    features.forEach { feature ->
                        require(OrgFeature.entries.any { it.key == feature }) {
                            "Unknown feature '$feature', use ${OrgFeature.entries.joinToString { it.key }}."
                        }
                    }
                    Destination(route, features.ifEmpty { null })
                }.also { flow ->
                    val (firstStep, firstRoute) = steps.entries.first()
                    require(flow.firstOrNull()?.route == firstRoute) { "$name must start with $firstStep." }
                }

        /** "First,Last" or "First,Last,<phone or email>". */
        private fun parseUser(value: String): AgentInput.AccountDetails {
            val parts = value.split(",").map(String::trim)
            require(parts.size in 2..3) { "user '$value' must be First,Last or First,Last,<phone or email>." }
            val wallet = parts.getOrNull(2)?.takeIf(String::isNotEmpty)
            val isEmail = wallet != null && '@' in wallet
            return AgentInput.accountDetails(
                firstName = parts[0],
                lastName = parts[1],
                phone = wallet.takeUnless { isEmail },
                email = wallet.takeIf { isEmail },
            )
        }

        /** "N" for the admin, or "<wallet>:N". */
        private fun parseTrees(value: String): Trees {
            val wallet = value.substringBeforeLast(":", "").trim().takeIf(String::isNotEmpty)
            val countText = value.substringAfterLast(":").trim()
            val count = requireNotNull(countText.toIntOrNull()) { "trees '$value' must be N or <wallet>:N." }
            require(count > 0) { "trees '$value' must add at least 1 tree." }
            return Trees(wallet, count)
        }
    }
}