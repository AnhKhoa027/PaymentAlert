package vn.paymentalert.app.data.remote

import android.app.Activity
import android.content.Context
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.AuthCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import vn.paymentalert.app.BuildConfig

internal class FirebaseSession(context: Context) {
    private val credentials = CredentialManager.create(context)
    private val auth = initializeAuth(context)
    private var generation = 0L
    private val _account = MutableStateFlow(auth?.currentUser?.uid?.let { AccountIdentity(it, generation) })
    val account = _account.asStateFlow()
    val uid = account.map { it?.uid }
    val currentAccount: AccountIdentity? get() = updateAccount()
    val currentUid: String? get() = currentAccount?.uid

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
        val firebaseAuth = checkNotNull(auth)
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
        check(BuildConfig.GOOGLE_WEB_CLIENT_ID.isNotBlank())
        val option = GetSignInWithGoogleOption.Builder(BuildConfig.GOOGLE_WEB_CLIENT_ID).build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
        val credential = try {
            credentials.getCredential(activity, request).credential
        } catch (missing: NoCredentialException) {
            throw NoGoogleCredentialException(missing)
        }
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
        if (listOf(BuildConfig.FIREBASE_APP_ID, BuildConfig.FIREBASE_API_KEY, BuildConfig.FIREBASE_PROJECT_ID)
                .any(String::isBlank)) return null
        val options = FirebaseOptions.Builder()
            .setApplicationId(BuildConfig.FIREBASE_APP_ID)
            .setApiKey(BuildConfig.FIREBASE_API_KEY)
            .setProjectId(BuildConfig.FIREBASE_PROJECT_ID)
            .build()
        val app = FirebaseApp.initializeApp(context, options, "paymentalert")
        return FirebaseAuth.getInstance(app).apply {
            if (BuildConfig.DEBUG && BuildConfig.AUTH_EMULATOR_ENABLED) useEmulator("10.0.2.2", 9099)
        }
    }
}

internal class NoGoogleCredentialException(cause: NoCredentialException) : IllegalStateException(cause)
