package vn.paymentalert.app.data.remote

import android.app.Activity
import android.content.Context
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.AuthCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import vn.paymentalert.app.BuildConfig

internal class FirebaseSession(context: Context) {
    private val credentials = CredentialManager.create(context)
    private val auth = initializeAuth(context)
    private val _uid = MutableStateFlow(auth?.currentUser?.uid)
    val uid = _uid.asStateFlow()
    val currentUid: String? get() = auth?.currentUser?.uid

    init {
        auth?.addAuthStateListener { _uid.value = it.currentUser?.uid }
    }

    suspend fun signIn(activity: Activity) {
        val firebaseAuth = checkNotNull(auth)
        firebaseAuth.signInWithCredential(googleCredential(activity)).await()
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
        val credential = credentials.getCredential(activity, request).credential
        check(credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL)
        val token = GoogleIdTokenCredential.createFrom(credential.data).idToken
        return GoogleAuthProvider.getCredential(token, null)
    }

    suspend fun signOut() {
        auth?.signOut()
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
