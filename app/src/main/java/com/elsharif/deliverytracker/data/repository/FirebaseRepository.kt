package com.elsharif.deliverytracker.data.repository

import com.elsharif.deliverytracker.domain.model.ChatMessage
import com.elsharif.deliverytracker.domain.model.Community
import com.elsharif.deliverytracker.domain.model.MemberLocation
import com.elsharif.deliverytracker.domain.model.UserProfile
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.GeoPoint
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

class FirebaseRepository {

    private val auth = FirebaseAuth.getInstance()
    private val db   = FirebaseFirestore.getInstance()

    val currentUser get() = auth.currentUser

    // ── Auth ──────────────────────────────────────────────────────────────────

    suspend fun signInWithGoogle(idToken: String): Result<UserProfile> = runCatching {
        val credential = GoogleAuthProvider.getCredential(idToken, null)
        val result     = auth.signInWithCredential(credential).await()
        val fireUser   = result.user ?: error("No user after sign-in")
        val profile = UserProfile(
            uid       = fireUser.uid,
            name      = fireUser.displayName.orEmpty(),
            email     = fireUser.email.orEmpty(),
            photoUrl  = fireUser.photoUrl?.toString().orEmpty(),
            createdAt = Timestamp.now(),
            isOnline  = true
        )
        db.collection("users").document(fireUser.uid).set(profile.toMap()).await()
        profile
    }

    suspend fun signOut() {
        auth.currentUser?.uid?.let { uid ->
            db.collection("users").document(uid).update("isOnline", false).await()
        }
        auth.signOut()
    }

    suspend fun fetchUserProfile(uid: String): UserProfile? {
        val snap = db.collection("users").document(uid).get().await()
        return snap.toObject(UserProfile::class.java)
    }

    // ── Communities ───────────────────────────────────────────────────────────

    suspend fun createCommunity(name: String): Result<Community> = runCatching {
        val uid       = requireCurrentUid()
        val user      = runCatching { fetchUserProfile(uid) }.getOrNull()
        val code      = generateUniqueCode()
        val docRef    = db.collection("communities").document()
        val community = Community(
            id          = docRef.id,
            name        = name,
            code        = code,
            createdBy   = uid,
            members     = listOf(uid),
            memberNames = mapOf(uid to (user?.name ?: "You")),
            createdAt   = Timestamp.now()
        )
        docRef.set(community.toMap()).await()
        community
    }

    suspend fun joinCommunity(code: String): Result<Community> = runCatching {
        val uid  = requireCurrentUid()
        val user = runCatching { fetchUserProfile(uid) }.getOrNull()
        val query = db.collection("communities")
            .whereEqualTo("code", code.uppercase())
            .limit(1).get().await()
        if (query.isEmpty) error("Community with code \"$code\" not found.")
        val doc  = query.documents.first()
        val comm = doc.toObject(Community::class.java) ?: error("Could not parse community.")
        if (uid in comm.members) return@runCatching comm
        doc.reference.update(
            "members", FieldValue.arrayUnion(uid),
            "memberNames.$uid", user?.name ?: "Unknown"
        ).await()
        comm.copy(
            members     = comm.members + uid,
            memberNames = comm.memberNames + (uid to (user?.name ?: "Unknown"))
        )
    }

    fun observeUserCommunities(): Flow<List<Community>> = callbackFlow {
        val uid = auth.currentUser?.uid ?: run { trySend(emptyList()); close(); return@callbackFlow }
        val reg: ListenerRegistration = db.collection("communities")
            .whereArrayContains("members", uid)
            .addSnapshotListener { snap, _ ->
                val list = snap?.documents?.mapNotNull { it.toObject(Community::class.java) } ?: emptyList()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    suspend fun fetchCommunity(communityId: String): Community? {
        val snap = db.collection("communities").document(communityId).get().await()
        return snap.toObject(Community::class.java)
    }

    // ── Meeting Point ─────────────────────────────────────────────────────────

    suspend fun setMeetingPoint(communityId: String, lat: Double, lng: Double) {
        db.collection("communities").document(communityId)
            .update("meetingPoint", GeoPoint(lat, lng)).await()
    }

    fun observeMeetingPoint(communityId: String): Flow<GeoPoint?> = callbackFlow {
        val reg = db.collection("communities").document(communityId)
            .addSnapshotListener { snap, _ -> trySend(snap?.getGeoPoint("meetingPoint")) }
        awaitClose { reg.remove() }
    }

    // ── Chat ──────────────────────────────────────────────────────────────────

    suspend fun sendMessage(communityId: String, text: String) {
        val uid  = requireCurrentUid()
        val user = runCatching { fetchUserProfile(uid) }.getOrNull()
        val msg  = ChatMessage(
            senderId       = uid,
            senderName     = user?.name ?: "Unknown",
            senderPhotoUrl = user?.photoUrl ?: "",
            text           = text,
            timestamp      = Timestamp.now(),
            type           = "TEXT"
        )
        db.collection("communities").document(communityId)
            .collection("messages").add(msg.toMap()).await()
    }

    fun observeMessages(communityId: String): Flow<List<ChatMessage>> = callbackFlow {
        val reg: ListenerRegistration = db
            .collection("communities").document(communityId)
            .collection("messages")
            .orderBy("timestamp", Query.Direction.ASCENDING)
            .limitToLast(100)
            .addSnapshotListener { snap, _ ->
                val msgs = snap?.documents?.mapNotNull { doc ->
                    doc.toObject(ChatMessage::class.java)?.copy(id = doc.id)
                } ?: emptyList()
                trySend(msgs)
            }
        awaitClose { reg.remove() }
    }

    // ── Location Sharing ──────────────────────────────────────────────────────

    suspend fun pushLocation(communityId: String, location: MemberLocation) {
        val uid = requireCurrentUid()
        db.collection("communities").document(communityId)
            .collection("locations").document(uid)
            .set(location.toMap()).await()
    }

    fun observeMemberLocations(communityId: String): Flow<List<MemberLocation>> = callbackFlow {
        val uid = auth.currentUser?.uid
        val reg: ListenerRegistration = db
            .collection("communities").document(communityId)
            .collection("locations")
            .addSnapshotListener { snap, _ ->
                val locs = snap?.documents
                    ?.mapNotNull { it.toObject(MemberLocation::class.java) }
                    ?.filter { it.userId != uid }
                    ?: emptyList()
                trySend(locs)
            }
        awaitClose { reg.remove() }
    }

    suspend fun stopSharingLocation(communityId: String) {
        val uid = auth.currentUser?.uid ?: return
        db.collection("communities").document(communityId)
            .collection("locations").document(uid)
            .update("isTracking", false).await()
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private fun requireCurrentUid(): String =
        auth.currentUser?.uid ?: error("User is not authenticated.")

    private fun generateUniqueCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return (1..6).map { chars[Random.nextInt(chars.length)] }.joinToString("")
    }
}
