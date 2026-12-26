package com.example.data

import android.content.Context
import com.example.R
import com.example.data.model.AccountCategory
import com.example.data.model.AccountStatus
import com.example.data.model.ManagedAccount
import com.example.data.model.Workspace
import com.example.data.model.WorkspaceColor
import com.example.data.model.WorkspaceFocus
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

data class AccountInput(
    val label: String,
    val platform: String,
    val category: AccountCategory,
    val handle: String,
    val workspaceId: String?,
    val workspaceName: String?,
    val loginUrl: String,
    val planTier: String,
    val status: AccountStatus,
    val pinned: Boolean,
    val twoFaEnabled: Boolean,
    val notes: String,
)

data class WorkspaceInput(
    val name: String,
    val description: String,
    val color: WorkspaceColor,
    val focus: WorkspaceFocus,
)

class AkunHubRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(expectedUid: String? = null): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("Silakan masuk dengan Google terlebih dahulu.")
        if (uid.isBlank()) {
            throw IllegalStateException("Sesi pengguna tidak valid.")
        }
        if (expectedUid != null && uid != expectedUid) {
            throw IllegalStateException("Sesi akun berubah. Muat ulang halaman.")
        }
        return uid
    }

    private fun normalizeUrl(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        val withScheme = if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            trimmed
        } else {
            "https://$trimmed"
        }
        require(withScheme.length <= 300) { "URL maksimal 300 karakter." }
        require(withScheme.matches(Regex("^https?://.+"))) { "URL harus diawali http:// atau https://" }
        return withScheme
    }

    suspend fun syncUserProfile(
        userId: String,
        displayName: String,
        email: String?,
    ): Result<Unit> {
        val docPath = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val safeName = displayName.trim().ifEmpty { "Pengguna AkunHub" }.take(80)
            val safeEmail = email?.trim()?.take(120)?.takeIf { it.isNotEmpty() }
            val docRef = db.collection("users").document(uid)
            val snapshot = docRef.get().await()
            if (!snapshot.exists()) {
                val payload = buildMap<String, Any> {
                    put("userId", uid)
                    put("displayName", safeName)
                    if (safeEmail != null) put("email", safeEmail)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.set(payload).await()
            } else {
                val updates = buildMap<String, Any> {
                    put("displayName", safeName)
                    if (safeEmail != null) put("email", safeEmail)
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    fun observeAccounts(userId: String): Flow<List<ManagedAccount>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/accounts"
        emitAll(
            db.collection("users").document(uid).collection("accounts")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ManagedAccount::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedWith(
                        compareByDescending<ManagedAccount> { it.pinned }
                            .thenByDescending { it.lastOpenedAt?.seconds ?: 0L }
                            .thenByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeWorkspaces(userId: String): Flow<List<Workspace>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/workspaces"
        emitAll(
            db.collection("users").document(uid).collection("workspaces")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Workspace::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedBy { it.name.lowercase() }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addAccount(userId: String, input: AccountInput): Result<Unit> {
        var docPath = "users/$userId/accounts"
        return try {
            val uid = requireUserId(userId)
            val label = input.label.trim()
            val platform = input.platform.trim()
            val handle = input.handle.trim()
            val url = normalizeUrl(input.loginUrl)
            val planTier = input.planTier.trim().take(30)
            val notes = input.notes.trim().take(500)

            require(label.length in 1..60) { "Nama akun wajib 1–60 karakter." }
            require(platform.length in 1..40) { "Nama platform wajib 1–40 karakter." }
            require(handle.length in 1..120) { "Username/email login wajib 1–120 karakter." }

            val docRef = db.collection("users").document(uid).collection("accounts").document()
            docPath = docRef.path

            val payload = buildMap<String, Any> {
                put("userId", uid)
                put("label", label)
                put("platform", platform)
                put("category", input.category.name)
                put("handle", handle)
                val wsId = input.workspaceId?.trim()?.takeIf { it.isNotEmpty() }
                val wsName = input.workspaceName?.trim()?.take(40)?.takeIf { it.isNotEmpty() }
                if (wsId != null && wsName != null) {
                    put("workspaceId", wsId)
                    put("workspaceName", wsName)
                }
                put("loginUrl", url)
                put("planTier", planTier)
                put("status", input.status.name)
                put("pinned", input.pinned)
                put("twoFaEnabled", input.twoFaEnabled)
                put("notes", notes)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateAccount(
        userId: String,
        accountId: String,
        input: AccountInput,
    ): Result<Unit> {
        var docPath = "users/$userId/accounts/$accountId"
        return try {
            val uid = requireUserId(userId)
            require(accountId.isNotBlank()) { "ID akun tidak valid." }

            val label = input.label.trim()
            val platform = input.platform.trim()
            val handle = input.handle.trim()
            val url = normalizeUrl(input.loginUrl)
            val planTier = input.planTier.trim().take(30)
            val notes = input.notes.trim().take(500)

            require(label.length in 1..60) { "Nama akun wajib 1–60 karakter." }
            require(platform.length in 1..40) { "Nama platform wajib 1–40 karakter." }
            require(handle.length in 1..120) { "Username/email login wajib 1–120 karakter." }

            val docRef = db.collection("users").document(uid).collection("accounts").document(accountId)
            docPath = docRef.path

            val wsId = input.workspaceId?.trim()?.takeIf { it.isNotEmpty() }
            val wsName = input.workspaceName?.trim()?.take(40)?.takeIf { it.isNotEmpty() }

            val updates = mutableMapOf<String, Any>(
                "label" to label,
                "platform" to platform,
                "category" to input.category.name,
                "handle" to handle,
                "loginUrl" to url,
                "planTier" to planTier,
                "status" to input.status.name,
                "pinned" to input.pinned,
                "twoFaEnabled" to input.twoFaEnabled,
                "notes" to notes,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (wsId != null && wsName != null) {
                updates["workspaceId"] = wsId
                updates["workspaceName"] = wsName
            } else {
                updates["workspaceId"] = FieldValue.delete()
                updates["workspaceName"] = FieldValue.delete()
            }

            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun togglePinAccount(
        userId: String,
        accountId: String,
        pinned: Boolean,
    ): Result<Unit> {
        val docPath = "users/$userId/accounts/$accountId"
        return try {
            val uid = requireUserId(userId)
            require(accountId.isNotBlank()) { "ID akun tidak valid." }
            db.collection("users").document(uid).collection("accounts").document(accountId)
                .update(
                    mapOf(
                        "pinned" to pinned,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun markAccountOpened(
        userId: String,
        accountId: String,
    ): Result<Unit> {
        val docPath = "users/$userId/accounts/$accountId"
        return try {
            val uid = requireUserId(userId)
            require(accountId.isNotBlank()) { "ID akun tidak valid." }
            db.collection("users").document(uid).collection("accounts").document(accountId)
                .update(
                    mapOf(
                        "lastOpenedAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteAccount(
        userId: String,
        accountId: String,
    ): Result<Unit> {
        val docPath = "users/$userId/accounts/$accountId"
        return try {
            val uid = requireUserId(userId)
            require(accountId.isNotBlank()) { "ID akun tidak valid." }
            db.collection("users").document(uid).collection("accounts").document(accountId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addWorkspace(userId: String, input: WorkspaceInput): Result<Unit> {
        var docPath = "users/$userId/workspaces"
        return try {
            val uid = requireUserId(userId)
            val name = input.name.trim()
            val description = input.description.trim().take(160)
            require(name.length in 1..40) { "Nama ruang kerja wajib 1–40 karakter." }

            val docRef = db.collection("users").document(uid).collection("workspaces").document()
            docPath = docRef.path
            val payload = mapOf<String, Any>(
                "userId" to uid,
                "name" to name,
                "description" to description,
                "colorKey" to input.color.name,
                "focus" to input.focus.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateWorkspace(
        userId: String,
        workspaceId: String,
        input: WorkspaceInput,
    ): Result<Unit> {
        val docPath = "users/$userId/workspaces/$workspaceId"
        return try {
            val uid = requireUserId(userId)
            require(workspaceId.isNotBlank()) { "ID ruang kerja tidak valid." }
            val name = input.name.trim()
            val description = input.description.trim().take(160)
            require(name.length in 1..40) { "Nama ruang kerja wajib 1–40 karakter." }

            db.collection("users").document(uid).collection("workspaces").document(workspaceId)
                .update(
                    mapOf(
                        "name" to name,
                        "description" to description,
                        "colorKey" to input.color.name,
                        "focus" to input.focus.name,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteWorkspaceAndUnlink(
        userId: String,
        workspaceId: String,
        linkedAccountIds: List<String>,
    ): Result<Unit> {
        val docPath = "users/$userId/workspaces/$workspaceId"
        return try {
            val uid = requireUserId(userId)
            require(workspaceId.isNotBlank()) { "ID ruang kerja tidak valid." }

            val batch = db.batch()
            val userRef = db.collection("users").document(uid)
            linkedAccountIds.forEach { accId ->
                if (accId.isNotBlank()) {
                    batch.update(
                        userRef.collection("accounts").document(accId),
                        mapOf(
                            "workspaceId" to FieldValue.delete(),
                            "workspaceName" to FieldValue.delete(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                }
            }
            batch.delete(userRef.collection("workspaces").document(workspaceId))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
