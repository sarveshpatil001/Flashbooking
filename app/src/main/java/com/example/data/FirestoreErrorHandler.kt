package com.example.data

import android.content.Context
import android.util.Log
import com.example.BuildConfig
import com.example.R
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

object FirebaseDatabaseProvider {
    fun getFirestore(context: Context): FirebaseFirestore {
        val databaseId = context.applicationContext.getString(R.string.firestore_database_id)
        return FirebaseFirestore.getInstance(databaseId)
    }
}

fun handleFirestoreError(
    exception: Throwable,
    operationType: OperationType,
    path: String?,
): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val currentUser = try {
        FirebaseAuth.getInstance().currentUser
    } catch (_: Exception) {
        null
    }

    val jsonString = try {
        val code = (rootError as? FirebaseFirestoreException)?.code?.name ?: "UNKNOWN"
        val authInfoJson = JSONObject().apply {
            put("signedIn", currentUser != null)
            put("emailVerified", currentUser?.isEmailVerified ?: false)
        }

        JSONObject().apply {
            put("code", code)
            if (BuildConfig.DEBUG) {
                put("error", rootError.message ?: rootError.javaClass.simpleName)
            } else {
                put("error", rootError.javaClass.simpleName)
            }
            put("operationType", operationType.value)
            put("path", path?.substringBefore("?").orEmpty())
            put("authInfo", authInfoJson)
        }.toString()
    } catch (_: Exception) {
        """{"error":"${rootError.javaClass.simpleName}","operationType":"${operationType.value}","path":"${path.orEmpty()}"}"""
    }

    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

fun friendlyErrorMessage(error: Throwable?, fallback: String = "Something went wrong. Please try again."): String {
    val firestoreError = error?.let {
        generateSequence(it) { t -> t.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
    }
    val raw = (firestoreError ?: error)?.message.orEmpty()
    val isUserValidationError = error is IllegalArgumentException || error is IllegalStateException
    return when {
        raw.contains("PERMISSION_DENIED", ignoreCase = true) ->
            "You do not have permission for this action."
        raw.contains("UNAVAILABLE", ignoreCase = true) ->
            "Service temporarily unavailable. Check your connection and retry."
        raw.contains("Quota exceeded", ignoreCase = true) ->
            "Daily database quota reached. Please try again tomorrow."
        raw.isNotBlank() && firestoreError == null && isUserValidationError -> raw
        else -> fallback
    }
}
