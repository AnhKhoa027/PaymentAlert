package vn.paymentalert.app

import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnknownException
import androidx.credentials.exceptions.NoCredentialException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import vn.paymentalert.app.data.remote.GoogleSignInConfigurationException
import vn.paymentalert.app.data.remote.GoogleSignInError
import vn.paymentalert.app.data.remote.firebaseGoogleSignInError
import vn.paymentalert.app.data.remote.googleSignInError

class GoogleSignInErrorTest {
    @Test fun cancellationDoesNotShowAnError() {
        assertNull(googleSignInError(GetCredentialCancellationException()).messageVi)
    }

    @Test fun commonFailuresProduceDistinctSafeCodes() {
        assertEquals(GoogleSignInError.CONFIGURATION, googleSignInError(GoogleSignInConfigurationException()))
        assertEquals(GoogleSignInError.NO_ACCOUNT, googleSignInError(NoCredentialException()))
        assertEquals(GoogleSignInError.PROVIDER, googleSignInError(GetCredentialProviderConfigurationException()))
        val unknown = GetCredentialUnknownException("private SDK detail")
        assertEquals(GoogleSignInError.NETWORK, googleSignInError(unknown, offline = true))
        assertEquals(GoogleSignInError.AUTHENTICATION, googleSignInError(unknown, offline = false))
    }

    @Test fun disabledFirebaseProviderReportsConfigurationError() {
        assertEquals(GoogleSignInError.CONFIGURATION, firebaseGoogleSignInError("ERROR_OPERATION_NOT_ALLOWED"))
        assertEquals(GoogleSignInError.AUTHENTICATION, firebaseGoogleSignInError("ERROR_UNKNOWN"))
    }

    @Test fun missingCredentialWhileOfflineReportsNetworkFailure() {
        assertEquals(GoogleSignInError.NETWORK, googleSignInError(NoCredentialException(), offline = true))
    }
}
