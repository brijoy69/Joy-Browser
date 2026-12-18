package com.example.firebase

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import java.security.MessageDigest
import java.util.UUID
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

data class JoyCloudUser(
  val uid: String,
  val displayName: String,
  val emailMasked: String,
)

class FirebaseAuthManager(private val context: Context) {

  private val auth: FirebaseAuth by lazy {
    FirebaseInitializer.ensureInitialized(context)
    FirebaseAuth.getInstance()
  }

  private val _currentUser = MutableStateFlow<JoyCloudUser?>(null)
  val currentUser: StateFlow<JoyCloudUser?> = _currentUser.asStateFlow()

  private val _isSigningIn = MutableStateFlow(false)
  val isSigningIn: StateFlow<Boolean> = _isSigningIn.asStateFlow()

  private val authStateListener =
    FirebaseAuth.AuthStateListener { firebaseAuth ->
      _currentUser.value = firebaseAuth.currentUser?.toJoyCloudUser()
    }

  fun startObserving() {
    runCatching {
      auth.removeAuthStateListener(authStateListener)
      auth.addAuthStateListener(authStateListener)
      _currentUser.value = auth.currentUser?.toJoyCloudUser()
    }.onFailure { err ->
      Log.w(TAG, "Unable to attach FirebaseAuth listener", err)
    }
  }

  fun stopObserving() {
    runCatching { auth.removeAuthStateListener(authStateListener) }
  }

  fun currentUidOrNull(): String? = runCatching { auth.currentUser?.uid }.getOrNull()

  fun isSignedIn(): Boolean = currentUidOrNull() != null

  /**
   * Attempts silent Credential Manager Google sign-in if previously authorized.
   * Never forces login or triggers UI prompts during startup.
   */
  suspend fun trySilentRestore(activityContext: Context): Boolean {
    if (isSignedIn()) return true
    val activity = activityContext.findActivity() ?: return false
    val clientId = runCatching { context.getString(R.string.default_web_client_id) }.getOrNull()
    if (clientId.isNullOrBlank()) return false

    return runCatching {
      val cm = CredentialManager.create(activity)
      val googleIdOption = GetGoogleIdOption.Builder()
        .setServerClientId(clientId)
        .setFilterByAuthorizedAccounts(true)
        .setNonce(generateHashedNonce())
        .build()
      val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()
      val result = cm.getCredential(activity, request)
      authenticateWithGoogleCredential(result.credential)
      true
    }.getOrDefault(false)
  }

  /**
   * Explicit interactive Google Sign-In for optional Joy Cloud sync.
   * Strictly optional; basic browsing and Joy Shield work 100% without signing in.
   */
  suspend fun signInWithGoogle(activityContext: Context): Result<JoyCloudUser> {
    val activity = activityContext.findActivity()
      ?: return Result.failure(IllegalStateException("Activity context required for Google Sign-In"))
    val clientId = runCatching { context.getString(R.string.default_web_client_id) }.getOrNull()
    if (clientId.isNullOrBlank()) {
      return Result.failure(IllegalStateException("Missing default_web_client_id configuration"))
    }

    _isSigningIn.value = true
    return try {
      val cm = CredentialManager.create(activity)
      val option = GetSignInWithGoogleOption.Builder(clientId)
        .setNonce(generateHashedNonce())
        .build()
      val request = GetCredentialRequest.Builder()
        .addCredentialOption(option)
        .build()
      val response = cm.getCredential(activity, request)
      val user = authenticateWithGoogleCredential(response.credential)
      Result.success(user)
    } catch (_: GetCredentialCancellationException) {
      Result.failure(CancellationExceptionSilent("Sign-in cancelled"))
    } catch (_: NoCredentialException) {
      Result.failure(IllegalStateException("No Google account available on this device"))
    } catch (e: GetCredentialException) {
      Log.w(TAG, "Credential Manager sign-in error: ${e::class.java.simpleName}")
      Result.failure(e)
    } catch (e: Exception) {
      Log.w(TAG, "Google sign-in failed", e)
      Result.failure(e)
    } finally {
      _isSigningIn.value = false
    }
  }

  suspend fun signOut() {
    withContext(NonCancellable) {
      runCatching { auth.signOut() }
      runCatching {
        CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
      }
      _currentUser.value = null
    }
  }

  private suspend fun authenticateWithGoogleCredential(credential: androidx.credentials.Credential): JoyCloudUser {
    val googleCred =
      if (credential is CustomCredential &&
        credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
      ) {
        GoogleIdTokenCredential.createFrom(credential.data)
      } else {
        throw IllegalStateException("Unsupported credential type returned by Credential Manager")
      }
    val firebaseCred = GoogleAuthProvider.getCredential(googleCred.idToken, null)
    val result = auth.signInWithCredential(firebaseCred).await()
    val user = result.user ?: throw IllegalStateException("Firebase user missing after Google sign-in")
    val mapped = user.toJoyCloudUser()
    _currentUser.value = mapped
    return mapped
  }

  private fun generateHashedNonce(): String {
    val raw = UUID.randomUUID().toString()
    val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray())
    return digest.joinToString("") { "%02x".format(it) }
  }

  private fun FirebaseUser.toJoyCloudUser(): JoyCloudUser {
    val rawEmail = email.orEmpty()
    val masked =
      if (rawEmail.contains("@")) {
        val parts = rawEmail.split("@", limit = 2)
        val prefix = parts[0].take(2)
        "$prefix***@${parts[1]}"
      } else {
        "Joy Cloud Account"
      }
    return JoyCloudUser(
      uid = uid,
      displayName = displayName?.ifBlank { "Joy User" } ?: "Joy User",
      emailMasked = masked,
    )
  }

  class CancellationExceptionSilent(message: String) : Exception(message)

  companion object {
    private const val TAG = "FirebaseAuthManager"
  }
}

tailrec fun Context?.findActivity(): Activity? =
  when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
  }
