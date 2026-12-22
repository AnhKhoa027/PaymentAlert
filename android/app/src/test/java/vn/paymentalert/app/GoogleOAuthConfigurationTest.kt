package vn.paymentalert.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import vn.paymentalert.app.data.remote.googleServerClientId

class GoogleOAuthConfigurationTest {
    @Test fun resourceClientTakesPrecedenceOverEnvironment() {
        assertEquals(
            "123-resource.apps.googleusercontent.com",
            googleServerClientId("123-resource.apps.googleusercontent.com", "456-env.apps.googleusercontent.com", true),
        )
    }

    @Test fun configuredJsonWithoutWebClientDoesNotMixProjects() {
        assertNull(googleServerClientId(null, "456-env.apps.googleusercontent.com", true))
    }

    @Test fun priorBuildConfigurationStillWorksWithoutJson() {
        assertEquals(
            "456-env.apps.googleusercontent.com",
            googleServerClientId(null, "456-env.apps.googleusercontent.com", false),
        )
        assertNull(googleServerClientId(null, "invalid", false))
    }
}
