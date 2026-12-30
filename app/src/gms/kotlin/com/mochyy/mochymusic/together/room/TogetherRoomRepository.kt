package com.mochyy.mochymusic.together.room

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.MutableData
import com.google.firebase.database.Transaction
import kotlinx.coroutines.suspendCancellableCoroutine
import java.security.SecureRandom
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

enum class TogetherControlMode { SHARED, HOST_ONLY }

data class TogetherRoom(
    val code: String,
    val hostUid: String,
    val guestUid: String?,
    val controlMode: TogetherControlMode,
    val status: String,
    val createdAt: Long,
) {
    val memberCount: Int get() = 1 + if (guestUid == null) 0 else 1
}

/**
 * Realtime Database room primitives for the GMS build.
 *
 * Rooms have exactly two identity slots (hostUid and guestUid); the room code is a locator,
 * never an identity or an authorization token. Database Rules must be deployed from
 * database.rules.json before enabling this feature for real users.
 */
object TogetherRoomRepository {
    private val rooms get() = FirebaseDatabase.getInstance().getReference("togetherRooms")
    private val random = SecureRandom()

    private fun requireUid(): String =
        FirebaseAuth.getInstance().currentUser?.uid
            ?: throw IllegalStateException("Sign in with Google before creating or joining a room.")

    suspend fun createRoom(): TogetherRoom {
        val uid = requireUid()
        repeat(8) {
            val code = (100000 + random.nextInt(900000)).toString()
            val room = mapOf(
                "hostUid" to uid,
                "guestUid" to "",
                "controlMode" to TogetherControlMode.HOST_ONLY.name,
                "status" to "waiting",
                "createdAt" to System.currentTimeMillis(),
                "playback" to mapOf("isPlaying" to false, "positionMs" to 0L, "updatedAt" to 0L),
            )
            val committed = transact(rooms.child(code)) { current ->
                if (current.value != null) false else {
                    current.value = room
                    true
                }
            }
            if (committed) return readRoom(code) ?: error("Room was created but could not be loaded.")
        }
        error("Could not reserve a room code. Please try again.")
    }

    suspend fun joinRoom(rawCode: String): TogetherRoom {
        val uid = requireUid()
        val code = rawCode.trim()
        require(code.matches(Regex("[0-9]{6}"))) { "Enter the six-digit room code." }
        val committed = transact(rooms.child(code)) { current ->
            val host = current.child("hostUid").value as? String ?: return@transact false
            val guest = current.child("guestUid").value as? String
            if (host == uid) return@transact true
            if (!guest.isNullOrBlank() && guest != uid) return@transact false
            current.child("guestUid").value = uid
            current.child("status").value = "active"
            true
        }
        if (!committed) throw IllegalStateException("Room not found or both places are already occupied.")
        return readRoom(code) ?: error("Joined room could not be loaded.")
    }

    suspend fun setControlMode(code: String, mode: TogetherControlMode) {
        val uid = requireUid()
        val ref = rooms.child(code)
        val host = ref.child("hostUid").get().awaitValue()?.getValue(String::class.java)
        require(host == uid) { "Only the room host can change the control mode." }
        ref.child("controlMode").setValue(mode.name).awaitValue()
    }

    suspend fun updatePlayback(
        code: String,
        isPlaying: Boolean,
        positionMs: Long,
        songId: String?,
    ) {
        requireUid()
        val payload = mutableMapOf<String, Any>(
            "isPlaying" to isPlaying,
            "positionMs" to positionMs.coerceAtLeast(0L),
            "updatedAt" to System.currentTimeMillis(),
        )
        if (!songId.isNullOrBlank()) payload["songId"] = songId
        rooms.child(code).child("playback").updateChildren(payload).awaitValue()
    }

    suspend fun readRoom(code: String): TogetherRoom? {
        val snapshot = rooms.child(code).get().awaitValue() ?: return null
        val host = snapshot.child("hostUid").getValue(String::class.java) ?: return null
        val guest = snapshot.child("guestUid").getValue(String::class.java)?.takeIf { it.isNotBlank() }
        val mode = runCatching {
            TogetherControlMode.valueOf(snapshot.child("controlMode").getValue(String::class.java) ?: "")
        }.getOrDefault(TogetherControlMode.HOST_ONLY)
        return TogetherRoom(
            code = code,
            hostUid = host,
            guestUid = guest,
            controlMode = mode,
            status = snapshot.child("status").getValue(String::class.java) ?: "waiting",
            createdAt = snapshot.child("createdAt").getValue(Long::class.java) ?: 0L,
        )
    }

    private suspend fun transact(
        reference: com.google.firebase.database.DatabaseReference,
        mutate: (MutableData) -> Boolean,
    ): Boolean = suspendCancellableCoroutine { continuation ->
        reference.runTransaction(object : Transaction.Handler {
            override fun doTransaction(currentData: MutableData): Transaction.Result =
                if (mutate(currentData)) Transaction.success(currentData) else Transaction.abort()

            override fun onComplete(
                error: DatabaseError?,
                committed: Boolean,
                currentData: DataSnapshot?,
            ) {
                if (!continuation.isActive) return
                if (error != null) continuation.resumeWithException(error.toException())
                else continuation.resume(committed)
            }
        }, false)
    }

    private suspend fun com.google.firebase.database.DatabaseReference.awaitValue(): DataSnapshot? =
        suspendCancellableCoroutine { continuation ->
            get().addOnSuccessListener { if (continuation.isActive) continuation.resume(it) }
                .addOnFailureListener { if (continuation.isActive) continuation.resumeWithException(it) }
        }

    private suspend fun com.google.firebase.database.DatabaseReference.setValue(value: Any).awaitValue() =
        suspendCancellableCoroutine<Unit> { continuation ->
            setValue(value) { error, _ ->
                if (!continuation.isActive) return@setValue
                if (error != null) continuation.resumeWithException(error.toException())
                else continuation.resume(Unit)
            }
        }

    private suspend fun com.google.firebase.database.DatabaseReference.updateChildren(values: Map<String, Any>).awaitValue() =
        suspendCancellableCoroutine<Unit> { continuation ->
            updateChildren(values) { error, _ ->
                if (!continuation.isActive) return@updateChildren
                if (error != null) continuation.resumeWithException(error.toException())
                else continuation.resume(Unit)
            }
        }
}
