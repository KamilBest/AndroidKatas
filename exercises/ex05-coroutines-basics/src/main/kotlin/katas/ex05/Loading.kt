package katas.ex05

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.withTimeoutOrNull

// GIVEN: model and API
data class Profile(val name: String)
data class Policy(val id: String, val product: String)
data class Dashboard(val profile: Profile, val policies: List<String>, val claims: List<String>)

interface InsuranceApi {
    suspend fun profile(): Profile
    suspend fun policyIds(): List<String>
    suspend fun claims(): List<String>
    suspend fun policy(id: String): Policy
}

class Loader(private val api: InsuranceApi, private val cache: Map<String, Policy> = emptyMap()) {

    suspend fun loadDashboard(): Dashboard = coroutineScope {
        val profile = async {
            api.profile()
        }

        val policies = async {
            api.policyIds()
        }

        val claims = async {
            api.claims()
        }

        Dashboard(profile = profile.await(), policies = policies.await(), claims = claims.await())
    }

    /** Any error of a single policy becomes its `Result.failure`, so catching `Exception` here is on purpose. */
    @Suppress("TooGenericExceptionCaught")
    suspend fun loadPolicies(ids: List<String>): Map<String, Result<Policy>> = supervisorScope {
        val deferredPolicies = ids.associateWith { id ->
            async {
                api.policy(id)
            }
        }
        deferredPolicies.mapValues { (_, deferred) ->
            try {
                Result.success(deferred.await())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    suspend fun policyOrCached(id: String, timeoutMs: Long): Policy? =
        withTimeoutOrNull(timeoutMs) { api.policy(id) } ?: cache[id]
}
