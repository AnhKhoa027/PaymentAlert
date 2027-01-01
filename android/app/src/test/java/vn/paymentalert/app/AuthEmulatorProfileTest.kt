package vn.paymentalert.app

import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import vn.paymentalert.app.data.remote.authEmulatorSdkOptions
import vn.paymentalert.app.data.remote.awaitEmulatorIdentityChoice
import vn.paymentalert.app.data.remote.isAuthEmulatorProfile

class AuthEmulatorProfileTest {
    private val apiBaseUrl = "http://10.0.2.2:8787"

    @Test fun `account chooser keeps the first result when callbacks repeat`() = runTest {
        for (first in listOf(0, null)) {
            val selected = awaitEmulatorIdentityChoice { complete ->
                complete(first)
                complete(if (first == null) 1 else null)
                val dismiss = {}
                dismiss
            }
            assertEquals(first, selected)
        }
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    @Test fun `cancelling the account chooser dismisses it and ignores a late selection`() = runTest {
        var onChoice: ((Int?) -> Unit)? = null
        var dismissals = 0
        var result: Int? = null
        val chooser = launch {
            result = awaitEmulatorIdentityChoice { complete ->
                onChoice = complete
                val dismiss = { dismissals++; Unit }
                dismiss
            }
        }
        advanceUntilIdle()
        chooser.cancel()
        advanceUntilIdle()
        checkNotNull(onChoice)(1)
        assertEquals(1, dismissals)
        assertTrue(chooser.isCancelled)
        assertNull(result)
    }

    @Test fun `test identities are only offered in debug with an isolated Firebase project`() {
        assertTrue(isAuthEmulatorProfile(true, true, "demo-paymentalert-local", false, apiBaseUrl))
        assertFalse(isAuthEmulatorProfile(false, true, "demo-paymentalert-local", false, apiBaseUrl))
        assertFalse(isAuthEmulatorProfile(true, false, "demo-paymentalert-local", false, apiBaseUrl))
        assertFalse(isAuthEmulatorProfile(true, true, "paymentalert-dfcad", false, apiBaseUrl))
        assertFalse(isAuthEmulatorProfile(true, true, "demo-", false, apiBaseUrl))
    }

    @Test fun `emulator mode rejects cloud resources and remote API endpoints`() {
        assertTrue(isAuthEmulatorProfile(true, true, "demo-paymentalert-local", false, apiBaseUrl))
        assertFalse(isAuthEmulatorProfile(true, true, "demo-paymentalert-local", true, apiBaseUrl))
        assertFalse(isAuthEmulatorProfile(true, true, "demo-paymentalert-local", false, "https://api.example.invalid"))
    }

    @Test fun `only the isolated emulator supplies its own SDK identifiers`() {
        val projectId = "demo-paymentalert-local"
        val local = checkNotNull(authEmulatorSdkOptions(true, true, projectId, false, apiBaseUrl))
        assertEquals(projectId, local.projectId)
        assertTrue(local.applicationId.isNotBlank())
        assertEquals("demo-key", local.apiKey)
        assertNull(authEmulatorSdkOptions(false, true, projectId, false, apiBaseUrl))
        assertNull(authEmulatorSdkOptions(true, false, projectId, false, apiBaseUrl))
        assertNull(authEmulatorSdkOptions(true, true, projectId, true, apiBaseUrl))
        assertNull(authEmulatorSdkOptions(true, true, "paymentalert-dfcad", false, apiBaseUrl))
        assertNull(authEmulatorSdkOptions(true, true, projectId, false, "https://example.invalid"))
    }

    @Test fun `emulator mode accepts trailing slash and rejects malformed project ids or endpoints`() {
        assertTrue(isAuthEmulatorProfile(true, true, "demo-paymentalert-local", false, "$apiBaseUrl/"))

        val invalidProjectIds = listOf("", "demo-Upper", "demo_local", "demo-a/b", "demo-a b")
        for (projectId in invalidProjectIds) {
            assertFalse("Expected rejection for projectId=$projectId", isAuthEmulatorProfile(true, true, projectId, false, apiBaseUrl))
        }

        val invalidEndpoints = listOf(
            "",
            "http://127.0.0.1:8787",
            "http://10.0.2.2:8080",
            "http://10.0.2.2:8787/v1",
            "http://10.0.2.2:8787?x=1",
            "http://10.0.2.2:8787#frag",
            "https://10.0.2.2:8787",
        )
        for (endpoint in invalidEndpoints) {
            assertFalse("Expected rejection for endpoint=$endpoint", isAuthEmulatorProfile(true, true, "demo-paymentalert-local", false, endpoint))
        }
    }
}
