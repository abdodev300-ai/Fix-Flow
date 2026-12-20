package com.example.cloud

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType {
  CREATE,
  UPDATE,
  DELETE,
  LIST,
  GET,
  WRITE,
}

class FirestoreOperationException(
  val operationType: OperationType,
  val path: String?,
  cause: Throwable,
) : RuntimeException(cause.message ?: "Firestore ${operationType.name} error", cause)

fun handleFirestoreError(
  error: Throwable,
  operationType: OperationType,
  path: String?,
  auth: FirebaseAuth?,
): FirestoreOperationException {
  val currentUser = runCatching { auth?.currentUser }.getOrNull()
  val errPayload = JSONObject().apply {
    put("error", error.message ?: error.javaClass.simpleName)
    put("operationType", operationType.name.lowercase())
    put("path", path ?: JSONObject.NULL)
    put(
      "authInfo",
      JSONObject().apply {
        put("userId", currentUser?.uid ?: JSONObject.NULL)
        put("email", currentUser?.email ?: JSONObject.NULL)
        put("emailVerified", currentUser?.isEmailVerified ?: false)
        put("isAnonymous", currentUser?.isAnonymous ?: false)
        put("tenantId", currentUser?.tenantId ?: JSONObject.NULL)
        val providerArray = JSONArray()
        currentUser?.providerData?.forEach { info ->
          providerArray.put(
            JSONObject().apply {
              put("providerId", info.providerId)
              put("displayName", info.displayName ?: JSONObject.NULL)
              put("email", info.email ?: JSONObject.NULL)
              put("photoUrl", info.photoUrl?.toString() ?: JSONObject.NULL)
            },
          )
        }
        put("providerInfo", providerArray)
      },
    )
  }.toString()
  Log.e("FirestoreError", errPayload, error)
  return FirestoreOperationException(operationType, path, error)
}
