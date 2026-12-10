package com.example.data.repository

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write")
}

sealed class FirestoreError(val message: String, val cause: Throwable? = null) {
    class PermissionDenied(message: String, cause: Throwable? = null) :
        FirestoreError(message, cause)

    class Unauthenticated(cause: Throwable? = null) :
        FirestoreError("Please sign in with Google to sync your shop data.", cause)

    class NetworkUnavailable(cause: Throwable? = null) :
        FirestoreError("You appear to be offline. Changes will sync when connection returns.", cause)

    class NotFound(cause: Throwable? = null) :
        FirestoreError("Requested item or shared board could not be found.", cause)

    class QuotaExceeded(cause: Throwable? = null) :
        FirestoreError(
            "Daily free cloud quota reached (resets at midnight Pacific / 1:30 PM IST). Using offline cached data.",
            cause
        )

    class Unknown(detail: String, cause: Throwable? = null) :
        FirestoreError(detail.ifBlank { "An unexpected cloud sync error occurred." }, cause)

    companion object {
        fun logFirestoreError(
            exception: Throwable,
            operationType: OperationType = OperationType.WRITE,
            path: String? = null
        ): String {
            val rootError = unwrapFirestoreException(exception) ?: exception
            val currentUser = runCatching { FirebaseAuth.getInstance().currentUser }.getOrNull()
            val providerInfoList = currentUser?.providerData?.map { provider ->
                JSONObject().apply {
                    put("providerId", provider.providerId)
                    put("email", provider.email)
                }
            } ?: emptyList()

            val authInfoJson = JSONObject().apply {
                put("userId", currentUser?.uid)
                put("email", currentUser?.email)
                put("emailVerified", currentUser?.isEmailVerified)
                put("tenantId", currentUser?.tenantId)
                put("providerInfo", JSONArray(providerInfoList))
            }

            val errorInfoJson = JSONObject().apply {
                put("error", rootError.message ?: rootError.toString())
                put("operationType", operationType.value)
                put("path", path)
                put("authInfo", authInfoJson)
            }

            val jsonString = errorInfoJson.toString()
            runCatching { Log.e("FirestoreError", "Firestore Error: $jsonString") }
            return jsonString
        }

        fun fromThrowable(
            throwable: Throwable,
            operationType: OperationType = OperationType.WRITE,
            path: String? = null
        ): FirestoreError {
            val fsException = unwrapFirestoreException(throwable)
            val currentUser = runCatching { FirebaseAuth.getInstance().currentUser }.getOrNull()

            if (fsException != null && fsException.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                logFirestoreError(throwable, operationType, path)
            }

            return when (fsException?.code) {
                FirebaseFirestoreException.Code.PERMISSION_DENIED -> {
                    if (currentUser == null) {
                        Unauthenticated(throwable)
                    } else {
                        val accountLabel = currentUser.email?.takeIf { it.isNotBlank() } ?: "this account"
                        PermissionDenied(
                            "Permission denied by cloud rules for $accountLabel. Please try again or check access.",
                            throwable
                        )
                    }
                }
                FirebaseFirestoreException.Code.UNAUTHENTICATED -> Unauthenticated(throwable)
                FirebaseFirestoreException.Code.UNAVAILABLE,
                FirebaseFirestoreException.Code.DEADLINE_EXCEEDED -> NetworkUnavailable(throwable)
                FirebaseFirestoreException.Code.NOT_FOUND -> NotFound(throwable)
                FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED -> QuotaExceeded(throwable)
                else -> {
                    val msg = fsException?.localizedMessage ?: throwable.localizedMessage ?: ""
                    when {
                        msg.contains("quota", ignoreCase = true) ||
                            msg.contains("resource_exhausted", ignoreCase = true) -> QuotaExceeded(throwable)
                        currentUser == null &&
                            (msg.contains("signed in", ignoreCase = true) ||
                                msg.contains("authenticated", ignoreCase = true)) -> Unauthenticated(throwable)
                        else -> Unknown(msg, throwable)
                    }
                }
            }
        }

        private fun unwrapFirestoreException(throwable: Throwable): FirebaseFirestoreException? {
            var current: Throwable? = throwable
            while (current != null && current !is CancellationException) {
                if (current is FirebaseFirestoreException) return current
                current = current.cause
            }
            return null
        }
    }
}
