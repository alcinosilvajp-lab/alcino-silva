package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.data.model.AllowedRomEntry
import com.example.data.model.ArcadeLobby
import com.example.data.model.ArcadeSystem
import com.example.data.model.ControlLayoutStyle
import com.example.data.model.ControlProfile
import com.example.data.model.LobbyMessage
import com.example.data.model.LobbyStatus
import com.example.data.model.MatchLog
import com.example.data.model.MatchResultType
import com.example.data.model.RomEntry
import com.example.data.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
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

class ArcadeRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) : LobbyDataSource, AllowedRomDataSource, ControlProfileDataSource {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Usuário precisa estar autenticado com Google.")
    }

    private fun handleStreamError(
        error: Throwable,
        operationType: OperationType,
        path: String,
        expectedUid: String?
    ): Nothing {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && (expectedUid == null || auth.currentUser?.uid == expectedUid)) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
        throw error
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        require(userId.isNotBlank()) { "userId inválido" }
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error -> handleStreamError(error, OperationType.GET, path, userId) }
        )
    }

    override fun observePublicLobbies(): Flow<List<ArcadeLobby>> = flow {
        val uid = requireUserId()
        val path = "lobbies"
        emitAll(
            db.collection("lobbies")
                .whereEqualTo("visibility", "public")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(ArcadeLobby::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error -> handleStreamError(error, OperationType.LIST, path, uid) }
        )
    }

    override fun observeLobbyMessages(lobbyId: String): Flow<List<LobbyMessage>> = flow {
        val uid = requireUserId()
        require(lobbyId.isNotBlank()) { "lobbyId inválido" }
        val path = "lobbies/$lobbyId/messages"
        emitAll(
            db.collection("lobbies").document(lobbyId)
                .collection("messages")
                .whereEqualTo("lobbyVisibility", "public")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(LobbyMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error -> handleStreamError(error, OperationType.LIST, path, uid) }
        )
    }

    fun observeRomLibrary(userId: String): Flow<List<RomEntry>> = flow {
        require(userId.isNotBlank()) { "userId inválido" }
        val path = "users/$userId/romLibrary"
        emitAll(
            db.collection("users").document(userId).collection("romLibrary")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(RomEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareByDescending<RomEntry> { it.favorite }
                                .thenByDescending { it.createdAt ?: Timestamp(0, 0) }
                        )
                }
                .catch { error -> handleStreamError(error, OperationType.LIST, path, userId) }
        )
    }

    override fun observeAllowedRoms(): Flow<List<AllowedRomEntry>> = flow {
        val uid = requireUserId()
        val path = "allowed_roms"
        emitAll(
            db.collection("allowed_roms")
                .whereEqualTo("enabled", true)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(AllowedRomEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.title }
                }
                .catch { error -> handleStreamError(error, OperationType.LIST, path, uid) }
        )
    }

    override suspend fun findAllowedRomBySha256(sha256: String): Result<AllowedRomEntry?> {
        val normalized = sha256.trim().lowercase()
        val path = "allowed_roms/$normalized"
        return try {
            requireUserId()
            require(normalized.matches(Regex("^[a-f0-9]{64}$"))) { "SHA-256 inválido" }

            val directSnap = db.collection("allowed_roms").document(normalized).get().await()
            if (directSnap.exists()) {
                val entry = directSnap.toObject(
                    AllowedRomEntry::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                return Result.success(entry)
            }

            val querySnap = db.collection("allowed_roms")
                .whereEqualTo("enabled", true)
                .whereEqualTo("sha256", normalized)
                .limit(1)
                .get()
                .await()
            val queried = querySnap.documents.firstOrNull()?.toObject(
                AllowedRomEntry::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
            Result.success(queried)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    override fun observeControlProfiles(userId: String): Flow<List<ControlProfile>> = flow {
        require(userId.isNotBlank()) { "userId inválido" }
        val path = "users/$userId/controlProfiles"
        emitAll(
            db.collection("users").document(userId).collection("controlProfiles")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(ControlProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.active }
                }
                .catch { error -> handleStreamError(error, OperationType.LIST, path, userId) }
        )
    }

    fun observeMatchLogs(userId: String): Flow<List<MatchLog>> = flow {
        require(userId.isNotBlank()) { "userId inválido" }
        val path = "users/$userId/matchLogs"
        emitAll(
            db.collection("users").document(userId).collection("matchLogs")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(MatchLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error -> handleStreamError(error, OperationType.LIST, path, userId) }
        )
    }

    suspend fun ensureUserProfile(
        defaultTag: String,
        googlePhotoUrl: String? = null
    ): Result<UserProfile> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Não autenticado"))
        val path = "users/$uid"
        val safeAvatar = googlePhotoUrl?.trim()?.take(500).orEmpty()
        return try {
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            if (snap.exists()) {
                val existing = snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                if (existing != null) {
                    if (existing.avatarUrl.isBlank() && safeAvatar.isNotEmpty()) {
                        docRef.update(
                            mapOf(
                                "avatarUrl" to safeAvatar,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                        return Result.success(existing.copy(avatarUrl = safeAvatar))
                    }
                    return Result.success(existing)
                }
            }
            val safeTag = sanitizeGamerTag(defaultTag)
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "gamerTag" to safeTag,
                "region" to "SA-East",
                "favoriteSystem" to ArcadeSystem.NEOGEO.code,
                "bio" to "Pronto para desafios em Rollback Netcode.",
                "eloRating" to 1200L,
                "wins" to 0L,
                "losses" to 0L,
                "preferredDelay" to 2L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (safeAvatar.isNotEmpty()) {
                payload["avatarUrl"] = safeAvatar
            }
            docRef.set(payload).await()
            Result.success(
                UserProfile(
                    id = uid,
                    userId = uid,
                    gamerTag = safeTag,
                    region = "SA-East",
                    favoriteSystem = ArcadeSystem.NEOGEO.code,
                    bio = "Pronto para desafios em Rollback Netcode.",
                    avatarUrl = safeAvatar
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateUserProfile(
        gamerTag: String,
        region: String,
        favoriteSystem: ArcadeSystem,
        bio: String,
        preferredDelay: Int
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Não autenticado"))
        val path = "users/$uid"
        return try {
            val safeTag = sanitizeGamerTag(gamerTag)
            val safeRegion = region.trim().take(20).ifBlank { "SA-East" }
            val safeBio = bio.trim().take(200)
            val safeDelay = preferredDelay.coerceIn(0, 8).toLong()
            db.collection("users").document(uid).update(
                mapOf(
                    "gamerTag" to safeTag,
                    "region" to safeRegion,
                    "favoriteSystem" to favoriteSystem.code,
                    "bio" to safeBio,
                    "preferredDelay" to safeDelay,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun createLobby(
        hostTag: String,
        gameTitle: String,
        system: ArcadeSystem,
        region: String,
        rollbackFrames: Int,
        maxPingMs: Int,
        notes: String
    ): Result<String> {
        var path = "lobbies"
        return try {
            val uid = requireUserId()
            val safeTitle = gameTitle.trim().take(80)
            require(safeTitle.length >= 2) { "Nome do jogo deve ter ao menos 2 caracteres." }
            val docRef = db.collection("lobbies").document()
            path = docRef.path
            val safeTag = sanitizeGamerTag(hostTag)
            val safeNotes = notes.trim().take(160)
            val payload = mutableMapOf<String, Any>(
                "hostId" to uid,
                "hostTag" to safeTag,
                "gameTitle" to safeTitle,
                "system" to system.code,
                "region" to region.trim().take(20).ifBlank { "SA-East" },
                "visibility" to "public",
                "status" to LobbyStatus.OPEN.code,
                "rollbackFrames" to rollbackFrames.coerceIn(0, 8).toLong(),
                "maxPingMs" to maxPingMs.coerceIn(20, 500).toLong(),
                "spectatorCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (safeNotes.isNotEmpty()) {
                payload["notes"] = safeNotes
            }
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun joinLobbyAsChallenger(lobbyId: String, challengerTag: String): Result<Unit> {
        val path = "lobbies/$lobbyId"
        return try {
            val uid = requireUserId()
            require(lobbyId.isNotBlank()) { "Sala inválida" }
            val safeTag = sanitizeGamerTag(challengerTag)
            db.collection("lobbies").document(lobbyId).update(
                mapOf(
                    "challengerId" to uid,
                    "challengerTag" to safeTag,
                    "status" to LobbyStatus.CHALLENGED.code,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateLobbyMatchState(
        lobbyId: String,
        newStatus: LobbyStatus,
        winnerTag: String?,
        clearChallenger: Boolean
    ): Result<Unit> {
        val path = "lobbies/$lobbyId"
        return try {
            requireUserId()
            require(lobbyId.isNotBlank()) { "Sala inválida" }
            val updates = mutableMapOf<String, Any>(
                "status" to newStatus.code,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!winnerTag.isNullOrBlank()) {
                updates["winnerTag"] = sanitizeGamerTag(winnerTag)
            }
            if (clearChallenger) {
                updates["challengerId"] = ""
                updates["challengerTag"] = ""
            }
            db.collection("lobbies").document(lobbyId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateSpectatorCount(lobbyId: String, newCount: Long): Result<Unit> {
        val path = "lobbies/$lobbyId"
        return try {
            requireUserId()
            require(lobbyId.isNotBlank()) { "Sala inválida" }
            db.collection("lobbies").document(lobbyId).update(
                mapOf(
                    "spectatorCount" to newCount.coerceIn(0L, 500L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteLobby(lobbyId: String): Result<Unit> {
        val path = "lobbies/$lobbyId"
        return try {
            requireUserId()
            require(lobbyId.isNotBlank()) { "Sala inválida" }
            db.collection("lobbies").document(lobbyId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override suspend fun sendLobbyMessage(
        lobbyId: String,
        lobbyVisibility: String,
        senderTag: String,
        text: String,
        messageType: String
    ): Result<Unit> {
        var path = "lobbies/$lobbyId/messages"
        return try {
            val uid = requireUserId()
            require(lobbyId.isNotBlank()) { "Sala inválida" }
            val safeText = text.trim().take(300)
            require(safeText.isNotEmpty()) { "Mensagem vazia" }
            val safeType = if (messageType in listOf("chat", "challenge", "system")) messageType else "chat"
            val msgRef = db.collection("lobbies").document(lobbyId).collection("messages").document()
            path = msgRef.path
            val payload = mapOf(
                "lobbyId" to lobbyId,
                "lobbyVisibility" to lobbyVisibility,
                "senderId" to uid,
                "senderTag" to sanitizeGamerTag(senderTag),
                "text" to safeText,
                "messageType" to safeType,
                "createdAt" to FieldValue.serverTimestamp()
            )
            msgRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun addRomEntry(
        title: String,
        fileName: String,
        system: ArcadeSystem,
        crc32: String,
        sha1: String,
        sha256: String,
        sizeBytes: Long,
        verified: Boolean,
        notes: String = ""
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/romLibrary"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("romLibrary").document()
            path = docRef.path
            val safeNotes = notes.trim().take(200)
            val safeSha256 = sha256.trim().lowercase().take(64)
            require(safeSha256.matches(Regex("^[a-f0-9]{64}$"))) { "SHA-256 inválido" }
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "title" to title.trim().take(80).ifBlank { "Arcade ROM" },
                "fileName" to fileName.trim().take(120).ifBlank { "rom.zip" },
                "system" to system.code,
                "crc32" to crc32.trim().take(16).ifBlank { "00000000" },
                "sha1" to sha1.trim().take(64).ifBlank { "0" },
                "sha256" to safeSha256,
                "sizeBytes" to sizeBytes.coerceIn(0L, Int.MAX_VALUE.toLong()),
                "verified" to verified,
                "favorite" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (safeNotes.isNotEmpty()) {
                payload["notes"] = safeNotes
            }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleRomFavorite(romId: String, favorite: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Não autenticado"))
        val path = "users/$uid/romLibrary/$romId"
        return try {
            require(romId.isNotBlank()) { "ROM inválida" }
            db.collection("users").document(uid).collection("romLibrary").document(romId)
                .update(
                    mapOf(
                        "favorite" to favorite,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteRomEntry(romId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Não autenticado"))
        val path = "users/$uid/romLibrary/$romId"
        return try {
            require(romId.isNotBlank()) { "ROM inválida" }
            db.collection("users").document(uid).collection("romLibrary").document(romId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override suspend fun saveControlProfile(
        name: String,
        system: ArcadeSystem,
        layoutStyle: ControlLayoutStyle,
        buttonScale: Double,
        stickOpacity: Double,
        deadzone: Double,
        hapticsEnabled: Boolean,
        buttonMappings: Map<String, Int>
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/controlProfiles"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("controlProfiles").document()
            path = docRef.path
            val safeMappings = buttonMappings.entries
                .take(16)
                .associate { (cmd, keyCode) -> cmd.take(16) to keyCode.toLong() }
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "name" to name.trim().take(40).ifBlank { "Perfil Arcade" },
                "system" to system.code,
                "layoutStyle" to layoutStyle.code,
                "buttonScale" to buttonScale.coerceIn(0.6, 1.6),
                "stickOpacity" to stickOpacity.coerceIn(0.2, 1.0),
                "deadzone" to deadzone.coerceIn(0.05, 0.45),
                "hapticsEnabled" to hapticsEnabled,
                "active" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (safeMappings.isNotEmpty()) {
                payload["buttonMappings"] = safeMappings
            }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteControlProfile(profileId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Não autenticado"))
        val path = "users/$uid/controlProfiles/$profileId"
        return try {
            require(profileId.isNotBlank()) { "Perfil inválido" }
            db.collection("users").document(uid).collection("controlProfiles").document(profileId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun recordMatchLog(
        opponentTag: String,
        gameTitle: String,
        system: ArcadeSystem,
        result: MatchResultType,
        avgPingMs: Int,
        rollbackFrames: Int,
        jitterMs: Int,
        currentProfile: UserProfile?
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/matchLogs"
        return try {
            val uid = requireUserId()
            val matchRef = db.collection("users").document(uid).collection("matchLogs").document()
            path = matchRef.path
            val payload = mapOf(
                "userId" to uid,
                "opponentTag" to opponentTag.trim().take(30).ifBlank { "Oponente" },
                "gameTitle" to gameTitle.trim().take(80).ifBlank { "Partida Arcade" },
                "system" to system.code,
                "result" to result.code,
                "avgPingMs" to avgPingMs.coerceIn(0, 1000).toLong(),
                "rollbackFrames" to rollbackFrames.coerceIn(0, 10).toLong(),
                "jitterMs" to jitterMs.coerceIn(0, 500).toLong(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            matchRef.set(payload).await()

            if (currentProfile != null) {
                val eloDelta = when (result) {
                    MatchResultType.WIN -> 18L
                    MatchResultType.LOSS -> -14L
                    MatchResultType.DRAW -> 2L
                }
                val newElo = (currentProfile.eloRating + eloDelta).coerceIn(100L, 4000L)
                val newWins = currentProfile.wins + if (result == MatchResultType.WIN) 1L else 0L
                val newLosses = currentProfile.losses + if (result == MatchResultType.LOSS) 1L else 0L
                db.collection("users").document(uid).update(
                    mapOf(
                        "eloRating" to newElo,
                        "wins" to newWins.coerceAtMost(100000L),
                        "losses" to newLosses.coerceAtMost(100000L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    private fun sanitizeGamerTag(raw: String): String {
        val cleaned = raw.trim().replace(Regex("\\s+"), " ").take(24)
        return if (cleaned.length >= 2) cleaned else "Jogador1"
    }
}
