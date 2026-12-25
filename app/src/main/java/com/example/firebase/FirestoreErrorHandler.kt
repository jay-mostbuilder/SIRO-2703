package com.example.firebase

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write")
}

fun handleFirestoreError(
    error: Throwable,
    operationType: OperationType,
    path: String
) {
    val auth = runCatching { FirebaseAuth.getInstance() }.getOrNull()
    val user = auth?.currentUser
    val payload = JSONObject().apply {
        put("error", error.message ?: error::class.java.simpleName)
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", JSONObject().apply {
            put("userId", user?.uid ?: "")
            put("email", user?.email ?: "")
            put("emailVerified", user?.isEmailVerified ?: false)
        })
    }
    Log.e("FirestoreError", payload.toString(), error)
}
