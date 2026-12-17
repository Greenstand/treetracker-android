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

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.greenstand.android.TreeTracker.database.TreeTrackerDAO
import org.greenstand.android.TreeTracker.database.entity.OrganizationEntity
import org.greenstand.android.TreeTracker.navigation.RouteRegistry
import org.greenstand.android.TreeTracker.preferences.PrefKey
import org.greenstand.android.TreeTracker.preferences.PrefKeys
import org.greenstand.android.TreeTracker.preferences.Preferences
import timber.log.Timber

// TEST ORG LINK: https://app.treetracker.org/?org_id=109288091&org_name=Kasiki%20Hai

class OrgRepo(
    private val dao: TreeTrackerDAO,
    private val prefs: Preferences,
    private val json: Json,
    private val overrideStore: OrgOverrideStore? = null,
) {
    private var currentOrg: Org? = null

    // Root's gate and an org link reaching a freshly recreated activity can both call
    // ensureInitialized at once; one init at a time, so the second sees the first's result instead
    // of overwriting the linked org later.
    private val initMutex = Mutex()

    suspend fun init() {
        dao.insertOrg(defaultOrgEntity())
        val currentOrgId = prefs.getString(CURRENT_ORG_ID_KEY, DEFAULT_ORG_ID)
        currentOrg = dao.getOrg(currentOrgId)?.toOrg()
        if (currentOrg == null) {
            Timber.tag("OrgRepo").w("Stored org ID '$currentOrgId' not found, falling back to default")
            currentOrg = dao.getOrg(DEFAULT_ORG_ID)?.toOrg()
        }
        Timber.tag("OrgRepo").d("Org set to: ${currentOrg?.name}")
        Timber.tag("OrgRepo").d("Org settings: $currentOrg")
    }

    /**
     * Re-hydrate [currentOrg] from persisted state if it is missing.
     *
     * [currentOrg] lives only in memory, so it is lost on process death. When the OS
     * restores the app into a deep screen (e.g. mid capture-setup flow) the splash
     * screen — and therefore [init] — is bypassed, leaving [currentOrg] null. Calling
     * this before the capture-setup flow is used reloads the org from the DB/prefs so
     * [currentOrg] does not throw. No-op when already initialized.
     */
    suspend fun ensureInitialized() {
        initMutex.withLock {
            if (currentOrg == null) {
                init()
            }
        }
    }

    private fun defaultOrgEntity() =
        OrganizationEntity(
            id = DEFAULT_ORG_ID,
            version = 1,
            name = "Greenstand",
            walletId = "",
            captureSetupFlowJson =
                json.encodeToString(
                    listOf(
                        Destination(RouteRegistry.ROUTE_USER_SELECT),
//              Destination(RouteRegistry.ROUTE_WALLET_SELECT),
                        Destination(RouteRegistry.ROUTE_ADD_ORG),
                    ),
                ),
            captureFlowJson =
                json.encodeToString(
                    listOf(
                        Destination(RouteRegistry.ROUTE_TREE_CAPTURE),
                        // Uncomment this to test out forcing the note taking feature
//              Destination(RouteRegistry.ROUTE_TREE_IMAGE_REVIEW, listOf(OrgFeature.FORCE_NOTE.key)),
                        Destination(RouteRegistry.ROUTE_TREE_IMAGE_REVIEW),
                        // For Kasiki Hai
//              Destination(RouteRegistry.ROUTE_TREE_HEIGHT),
                    ),
                ),
        )

    suspend fun getOrgs(): List<Org> = dao.getAllOrgs().map { it.toOrg() }

    suspend fun setOrg(orgId: String) {
        prefs.edit().putString(CURRENT_ORG_ID_KEY, orgId).commit()
        currentOrg = dao.getOrg(orgId)?.toOrg()
        if (currentOrg == null) {
            Timber.tag("OrgRepo").w("Org '$orgId' not found after setOrg, falling back to default")
            currentOrg = dao.getOrg(DEFAULT_ORG_ID)?.toOrg()
        }
        Timber.tag("OrgRepo").d("Org set to: ${currentOrg?.name}")
        Timber.tag("OrgRepo").d("Org settings: $currentOrg")
    }

    /**
     * The current org with any dev options overrides (debug builds only) applied on top.
     * Everything that runs the org's flows, features or wallet reads it through here.
     */
    fun currentOrg(): Org {
        val org = baseCurrentOrg()
        return overrideStore?.active?.applyTo(org) ?: org
    }

    /** The current org exactly as its org link (or the default org) configured it. */
    fun baseCurrentOrg(): Org =
        currentOrg ?: error(
            "OrgRepo not initialized. Call init() before accessing currentOrg().",
        )

    /**
     * The org id a planter binds to at signup, or null when nothing should bind.
     *
     * Only an org an install link brought in binds. Picking a different org in the
     * picker drops the id, so the planter arrives unbound and is bound by hand.
     * Whether the id names a real organization is the transformer's call, not ours.
     */
    fun bindableOrgId(): Int? {
        val linkedOrgId = prefs.getString(LINKED_ORG_ID_KEY) ?: return null
        if (baseCurrentOrg().id != linkedOrgId) return null
        return linkedOrgId.toIntOrNull()
    }

    /** Makes the stored org [orgId] current as an org link's org, keeping its stored config. */
    suspend fun useLinkedOrg(orgId: String) {
        setOrg(orgId)
        rememberLinkedOrg(orgId)
    }

    /** Records that this org arrived from an install link, not from the picker. */
    private fun rememberLinkedOrg(orgId: String) {
        prefs.edit().putString(LINKED_ORG_ID_KEY, orgId).commit()
    }

    suspend fun addOrgFromRemoteConfig(
        orgId: String,
        orgName: String,
        configJson: String,
    ): Boolean =
        try {
            Timber.tag(ORG_LINK_TAG).d("Parsing Remote Config for org $orgId ('$orgName')")
            val configObj = Json.parseToJsonElement(configJson).jsonObject
            val walletId = configObj[OrgJsonKeys.V1.WALLET_ID]?.jsonPrimitive?.content ?: ""
            val setupFlowJson = configObj[OrgJsonKeys.V1.CAPTURE_SETUP_FLOW]?.jsonArray
            val captureFlowJson = configObj[OrgJsonKeys.V1.CAPTURE_FLOW]?.jsonArray
            Timber.tag(ORG_LINK_TAG).d(
                "Parsed config: walletId=$walletId, setupFlow=${setupFlowJson?.size ?: 0} steps, captureFlow=${captureFlowJson?.size ?: 0} steps",
            )
            val orgEntity =
                OrganizationEntity(
                    id = orgId,
                    version = configObj[OrgJsonKeys.V1.VERSION]?.jsonPrimitive?.content?.toIntOrNull() ?: 1,
                    name = orgName,
                    walletId = walletId,
                    captureSetupFlowJson = setupFlowJson.toString(),
                    captureFlowJson = captureFlowJson.toString(),
                )
            val validatedEntity = validateOrgRoutes(orgEntity)
            dao.insertOrg(validatedEntity)
            setOrg(validatedEntity.id)
            rememberLinkedOrg(validatedEntity.id)
            Timber.tag(ORG_LINK_TAG).i("Org '$orgName' ($orgId) loaded from Remote Config")
            true
        } catch (e: Exception) {
            Timber.tag(ORG_LINK_TAG).e(e, "Failed to parse Remote Config for org $orgId, falling back to minimal org")
            addMinimalOrg(orgId, orgName)
        }

    suspend fun addMinimalOrg(
        orgId: String,
        orgName: String,
    ): Boolean =
        try {
            Timber.tag(ORG_LINK_TAG).d("Creating minimal org: id=$orgId, name='$orgName'")
            val orgEntity =
                OrganizationEntity(
                    id = orgId,
                    version = 1,
                    name = orgName,
                    walletId = "",
                    captureSetupFlowJson =
                        json.encodeToString(
                            listOf(
                                Destination(RouteRegistry.ROUTE_USER_SELECT),
                            ),
                        ),
                    captureFlowJson =
                        json.encodeToString(
                            listOf(
                                Destination(RouteRegistry.ROUTE_TREE_CAPTURE),
                                Destination(RouteRegistry.ROUTE_TREE_IMAGE_REVIEW),
                            ),
                        ),
                )
            dao.insertOrg(orgEntity)
            setOrg(orgEntity.id)
            rememberLinkedOrg(orgEntity.id)
            Timber.tag(ORG_LINK_TAG).i("Minimal org '$orgName' ($orgId) created with default flows")
            true
        } catch (e: Exception) {
            Timber.tag(ORG_LINK_TAG).e(e, "Failed to create minimal org for $orgId")
            false
        }

    private fun validateOrgRoutes(entity: OrganizationEntity): OrganizationEntity {
        val setupFlow = json.decodeFromString<List<Destination>>(entity.captureSetupFlowJson)
        val captureFlow = json.decodeFromString<List<Destination>>(entity.captureFlowJson)
        val invalidSetup = setupFlow.filter { !RouteRegistry.isValidRoute(it.route) }
        val invalidCapture = captureFlow.filter { !RouteRegistry.isValidRoute(it.route) }
        if (invalidSetup.isNotEmpty()) {
            Timber.tag(ORG_LINK_TAG).w("Dropping unknown setup flow routes: ${invalidSetup.map { it.route }}")
        }
        if (invalidCapture.isNotEmpty()) {
            Timber.tag(ORG_LINK_TAG).w("Dropping unknown capture flow routes: ${invalidCapture.map { it.route }}")
        }
        val validSetup = setupFlow.filter { RouteRegistry.isValidRoute(it.route) }
        val validCapture = captureFlow.filter { RouteRegistry.isValidRoute(it.route) }
        Timber.tag(ORG_LINK_TAG).d(
            "Validated routes: setupFlow=${validSetup.map { it.route }}, captureFlow=${validCapture.map { it.route }}",
        )
        return entity.copy(
            captureSetupFlowJson = json.encodeToString(validSetup),
            captureFlowJson = json.encodeToString(validCapture),
        )
    }

    private fun OrganizationEntity.toOrg(): Org {
        val captureSetupDestinations = json.decodeFromString<List<Destination>>(captureSetupFlowJson)
        val captureDestinations = json.decodeFromString<List<Destination>>(captureFlowJson)
        return Org(
            id = id,
            name = name,
            walletId = walletId,
            logoPath = "",
            captureSetupFlow = captureSetupDestinations,
            captureFlow = captureDestinations,
        )
    }

    companion object {
        const val DEFAULT_ORG_ID = "-1"
        private const val ORG_LINK_TAG = "OrgLink"
        private val CURRENT_ORG_ID_KEY = PrefKeys.SYSTEM_SETTINGS + PrefKey("current-org")
        private val LINKED_ORG_ID_KEY = PrefKeys.SYSTEM_SETTINGS + PrefKey("linked-org")
    }
}