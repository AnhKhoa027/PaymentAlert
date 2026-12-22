package vn.paymentalert.app.data.remote

import android.app.Activity
import android.annotation.SuppressLint
import android.content.Context
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.GetCredentialUnknownException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.AuthCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import vn.paymentalert.app.BuildConfig

internal class FirebaseSession(context: Context) {
    private val credentials = CredentialManager.create(context)
    private val resourceOptions = FirebaseOptions.fromResource(context)
    private val serverClientId = googleServerClientId(
        webClientResource(context), BuildConfig.GOOGLE_WEB_CLIENT_ID, resourceOptions != null,
    )
    private val auth = initializeAuth(context)
    private var generation = 0L
    private val _account = MutableStateFlow(auth?.currentUser?.uid?.let { AccountIdentity(it, generation) })
    val account = _account.asStateFlow()
    val uid = account.map { it?.uid }
    val currentAccount: AccountIdentity? get() = updateAccount()
    val currentUid: String? get() = currentAccount?.uid

    fun displayIdentity(uid: String?): Pair<String?, String?> {
        val user = auth?.currentUser?.takeIf { it.uid == uid } ?: return null to null
        return user.displayName to user.email?.takeIf { user.isEmailVerified }
    }

    init {
        auth?.addAuthStateListener { updateAccount() }
    }

    @Synchronized
    private fun updateAccount(forceNew: Boolean = false): AccountIdentity? {
        val firebaseUid = auth?.currentUser?.uid
        if (forceNew || firebaseUid != _account.value?.uid) {
            generation++
            _account.value = firebaseUid?.let { AccountIdentity(it, generation) }
        }
        return _account.value
    }

    suspend fun signIn(activity: Activity, beforeSwitch: suspend (AccountIdentity) -> Unit) {
        val firebaseAuth = auth ?: throw GoogleSignInConfigurationException()
        val credential = googleCredential(activity)
        currentAccount?.let { beforeSwitch(it) }
        firebaseAuth.signInWithCredential(credential).await()
        updateAccount(forceNew = true)
    }

    suspend fun reauthenticate(activity: Activity, uid: String) {
        val user = checkNotNull(auth?.currentUser)
        check(user.uid == uid)
        val credential = googleCredential(activity)
        check(currentUid == uid)
        user.reauthenticate(credential).await()
    }

    private suspend fun googleCredential(activity: Activity): AuthCredential {
        val clientId = serverClientId ?: throw GoogleSignInConfigurationException()
        if (GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(activity) != ConnectionResult.SUCCESS) {
            throw GooglePlayServicesUnavailableException()
        }
        val option = GetSignInWithGoogleOption.Builder(clientId).build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
        val credential = credentials.getCredential(activity, request).credential
        check(credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL)
        val token = GoogleIdTokenCredential.createFrom(credential.data).idToken
        return GoogleAuthProvider.getCredential(token, null)
    }

    fun signOutFirebase() {
        auth?.signOut()
        updateAccount(forceNew = true)
    }

    suspend fun clearCredentialState() {
        credentials.clearCredentialState(ClearCredentialStateRequest())
    }

    suspend fun idTokenFor(uid: String, forceRefresh: Boolean = false): String {
        val user = checkNotNull(auth?.currentUser)
        check(user.uid == uid)
        val token = user.getIdToken(forceRefresh).await().token
        check(currentUid == uid && !token.isNullOrBlank())
        return token
    }

    private fun initializeAuth(context: Context): FirebaseAuth? {
        val options = resourceOptions ?: legacyFirebaseOptions() ?: return null
        if (options.apiKey.isNullOrBlank() || options.projectId.isNullOrBlank()) return null
        val app = FirebaseApp.initializeApp(context, options, "paymentalert")
        return FirebaseAuth.getInstance(app).apply {
            if (BuildConfig.DEBUG && BuildConfig.AUTH_EMULATOR_ENABLED) useEmulator("10.0.2.2", 9099)
        }
    }

    private fun legacyFirebaseOptions(): FirebaseOptions? {
        if (listOf(BuildConfig.FIREBASE_APP_ID, BuildConfig.FIREBASE_API_KEY, BuildConfig.FIREBASE_PROJECT_ID)
                .any(String::isBlank)) return null
        return FirebaseOptions.Builder()
            .setApplicationId(BuildConfig.FIREBASE_APP_ID)
            .setApiKey(BuildConfig.FIREBASE_API_KEY)
            .setProjectId(BuildConfig.FIREBASE_PROJECT_ID)
            .build()
    }
}

// The plugin only generates this string for variants with an OAuth web client.
@SuppressLint("DiscouragedApi")
private fun webClientResource(context: Context): String? {
    val id = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
    return if (id == 0) null else context.getString(id)
}

private val googleClientIdPattern = Regex("[0-9]+-[a-zA-Z0-9_-]+\\.apps\\.googleusercontent\\.com")

internal fun googleServerClientId(resourceId: String?, environmentId: String, hasFirebaseResources: Boolean): String? {
    val clientId = if (hasFirebaseResources) resourceId else environmentId
    return clientId?.takeIf(googleClientIdPattern::matches)
}

internal class GoogleSignInConfigurationException : IllegalStateException()
internal class GooglePlayServicesUnavailableException : IllegalStateException()

internal enum class GoogleSignInError(val messageVi: String?) {
    CANCELLED(null),
    CONFIGURATION("Bản cài này chưa có cấu hình đăng nhập Google hợp lệ."),
    NO_ACCOUNT("Không tìm thấy tài khoản Google có thể sử dụng. Hãy thêm tài khoản trên thiết bị rồi thử lại."),
    PROVIDER("Thiết bị chưa có dịch vụ đăng nhập phù hợp. Hãy kiểm tra và cập nhật Dịch vụ Google Play."),
    NETWORK("Không thể kết nối để đăng nhập. Hãy kiểm tra mạng rồi thử lại."),
    EXPIRED("Phiên đăng nhập hết hiệu lực. Vui lòng chọn lại tài khoản Google."),
    AUTHENTICATION("Google hoặc Firebase không chấp nhận đăng nhập. Vui lòng thử lại."),
}

internal fun googleSignInError(error: Exception, offline: Boolean = false): GoogleSignInError = when (error) {
    is GetCredentialCancellationException -> GoogleSignInError.CANCELLED
    is GoogleSignInConfigurationException -> GoogleSignInError.CONFIGURATION
    is NoCredentialException -> if (offline) GoogleSignInError.NETWORK else GoogleSignInError.NO_ACCOUNT
    is GetCredentialProviderConfigurationException, is GetCredentialUnsupportedException,
    is GooglePlayServicesUnavailableException -> GoogleSignInError.PROVIDER
    is GetCredentialUnknownException -> if (offline) GoogleSignInError.NETWORK else GoogleSignInError.AUTHENTICATION
    is FirebaseNetworkException -> GoogleSignInError.NETWORK
    is FirebaseAuthInvalidUserException -> GoogleSignInError.EXPIRED
    is FirebaseAuthException -> firebaseGoogleSignInError(error.errorCode)
    else -> GoogleSignInError.AUTHENTICATION
}

internal fun firebaseGoogleSignInError(code: String): GoogleSignInError = when (code) {
    "ERROR_OPERATION_NOT_ALLOWED" -> GoogleSignInError.CONFIGURATION
    else -> GoogleSignInError.AUTHENTICATION
}
