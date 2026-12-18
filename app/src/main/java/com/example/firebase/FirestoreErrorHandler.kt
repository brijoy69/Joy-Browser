package com.example.firebase

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

enum class OperationType {
  CREATE,
  UPDATE,
  DELETE,
  LIST,
  GET,
  WRITE,
}

@Serializable
data class FirestoreErrorInfo(
  val error: String,
  val operationType: OperationType,
  val path: String?,
  val isAuthenticated: Boolean,
  val uidMasked: String?,
)

object FirestoreErrorHandler {
  private const val TAG = "FirestoreError"
  private val json = Json { prettyPrint = false }

  fun handleFirestoreError(
    error: Exception,
    operationType: OperationType,
    path: String?,
  ): Exception {
    val auth = runCatching { FirebaseAuth.getInstance() }.getOrNull()
    val uid = auth?.currentUser?.uid
    val maskedUid = uid?.take(6)?.plus("***")
    val info =
      FirestoreErrorInfo(
        error = error.message ?: error::class.java.simpleName,
        operationType = operationType,
        path = path,
        isAuthenticated = uid != null,
        uidMasked = maskedUid,
      )
    val serialized = runCatching { json.encodeToString(info) }.getOrDefault(info.error)
    Log.e(TAG, "Firestore Failure: $serialized")
    return RuntimeException(serialized, error)
  }
}
