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

            if (throwable is SecurityException && fsException == null) {
                logFirestoreError(throwable, operationType, path)
                val msg = throwable.message?.takeIf { it.isNotBlank() }
                    ?: "Permission denied for ${currentUser?.email ?: "this account"}."
                return PermissionDenied(msg, throwable)
            }

            if (fsException != null && fsException.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                logFirestoreError(throwable, operationType, path)
            }

            return when (fsException?.code) {
                FirebaseFirestoreException.Code.PERMISSION_DENIED -> {
                    if (currentUser == null) {
                        Unauthenticated(throwable)
                    } else {
                        val accountLabel = currentUser.email?.takeIf { it.isNotBlank() } ?: "this account"
                        val scopeHint = describePermissionScope(path)
                        val scopeText = if (scopeHint != null) " ($scopeHint)" else ""
                        PermissionDenied(
                            "Permission denied by cloud rules for $accountLabel$scopeText. Please check access or board permissions.",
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
                        msg.contains("permission_denied", ignoreCase = true) ||
                            msg.contains("Missing or insufficient permissions", ignoreCase = true) -> {
                            if (currentUser == null) {
                                Unauthenticated(throwable)
                            } else {
                                logFirestoreError(throwable, operationType, path)
                                val accountLabel = currentUser.email?.takeIf { it.isNotBlank() } ?: "this account"
                                val scopeHint = describePermissionScope(path)
                                val scopeText = if (scopeHint != null) " ($scopeHint)" else ""
                                PermissionDenied(
                                    "Permission denied by cloud rules for $accountLabel$scopeText. Please check access or board permissions.",
                                    throwable
                                )
                            }
                        }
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

        private fun describePermissionScope(rawPath: String?): String? {
            val clean = rawPath?.trim()?.takeIf { it.isNotEmpty() } ?: return null
            return when {
                clean.startsWith("shared_checklists", ignoreCase = true) ->
                    clean.removePrefix("shared_checklists/").substringBefore("/").let { code ->
                        if (code.isNotBlank()) "Shared Board $code" else "Shared Board"
                    }
                clean.startsWith("shared_bills", ignoreCase = true) ->
                    "Shared Bills"
                clean.contains("/photos", ignoreCase = true) ->
                    "Shop Photos"
                clean.contains("/checklist_items", ignoreCase = true) ->
                    "Stock Checklist"
                clean.contains("/checklist_categories", ignoreCase = true) ->
                    "Checklist Categories"
                clean.contains("/bill_categories", ignoreCase = true) ->
                    "Bill Categories"
                clean.contains("/bills", ignoreCase = true) ->
                    "Bills"
                clean.contains("/tasks", ignoreCase = true) ->
                    "Shop Notes"
                clean.contains("/areas", ignoreCase = true) ->
                    "Shop Zones"
                else -> clean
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
