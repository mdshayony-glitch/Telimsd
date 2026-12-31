package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.data.model.AppConfig
import com.example.data.model.CallSignal
import com.example.data.model.IceCandidateDoc
import com.example.data.model.OfficialPostComment
import com.example.data.model.OfficialWorldPost
import com.example.data.model.PaymentRequest
import com.example.data.model.PresenceInfo
import com.example.data.model.SubscriptionPlan
import com.example.data.model.TempQueuePacket
import com.example.data.model.UserPrivateInfo
import com.example.data.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class FirestoreRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("ব্যবহারকারী লগইন করা নেই।")

    private fun logAndRethrowIfCancelled(error: Throwable, op: OperationType, path: String, uid: String): Throwable {
        val fsError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsError == null && error is CancellationException) throw error
        val target = fsError ?: error
        if (auth.currentUser?.uid == uid) {
            handleFirestoreError(target, op, path)
        }
        return target
    }

    // ---- 1. User Profile & Private Account ----

    suspend fun ensureUserProfile(
        uid: String,
        displayName: String,
        photoUrl: String?,
        email: String?,
    ): Result<Unit> = runMutation(OperationType.WRITE, "users/$uid") {
        val currentUid = requireUserId()
        check(currentUid == uid) { "অ্যাকাউন্ট পরিবর্তন হয়েছে।" }
        val userRef = db.collection("users").document(uid)
        val snap = userRef.get().await()
        if (!snap.exists()) {
            val isBootstrappedOwner = email.equals("mdshayony@gmail.com", ignoreCase = true)
            val safeName = displayName.trim().ifBlank { "নতুন সদস্য" }.take(80)
            val payload = mutableMapOf<String, Any>(
                "uid" to uid,
                "displayName" to safeName,
                "bio" to "Teli MS ব্যবহার করছি",
                "role" to if (isBootstrappedOwner) "owner" else "user",
                "badge" to if (isBootstrappedOwner) "owner" else "none",
                "isBanned" to false,
                "privacyLastSeen" to true,
                "privacyOnline" to true,
                "privacyPhoto" to true,
                "privacyReadReceipts" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (!photoUrl.isNullOrBlank()) payload["photoUrl"] = photoUrl.take(1024)
            userRef.set(payload).await()
        }

        // Write PII strictly in private subcollection
        val privRef = userRef.collection("private").document("account")
        val privSnap = privRef.get().await()
        val privPayload = mutableMapOf<String, Any>(
            "userId" to uid,
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        if (!email.isNullOrBlank()) privPayload["email"] = email.take(256)
        if (!privSnap.exists()) {
            privPayload["blockedUsers"] = emptyList<String>()
            privPayload["twoStepEnabled"] = false
            privRef.set(privPayload).await()
        } else if (!email.isNullOrBlank()) {
            privRef.update(mapOf("email" to email.take(256), "updatedAt" to FieldValue.serverTimestamp())).await()
        }
    }

    fun observeMyProfile(uid: String): Flow<UserProfile?> =
        db.collection("users").document(uid)
            .snapshots()
            .map { it.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { throw logAndRethrowIfCancelled(it, OperationType.GET, "users/$uid", uid) }

    fun observeMyPrivateInfo(uid: String): Flow<UserPrivateInfo?> =
        db.collection("users").document(uid).collection("private").document("account")
            .snapshots()
            .map { it.toObject(UserPrivateInfo::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { throw logAndRethrowIfCancelled(it, OperationType.GET, "users/$uid/private/account", uid) }

    fun observeAllUsers(uid: String): Flow<List<UserProfile>> =
        db.collection("users")
            .snapshots()
            .map { snap ->
                snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { throw logAndRethrowIfCancelled(it, OperationType.LIST, "users", uid) }

    suspend fun updateMyProfile(
        uid: String,
        displayName: String,
        bio: String,
        photoUrl: String? = null,
    ): Result<Unit> = runMutation(OperationType.UPDATE, "users/$uid") {
        val currentUid = requireUserId()
        check(currentUid == uid)
        val cleanName = displayName.trim().take(80)
        require(cleanName.isNotEmpty()) { "নাম খালি রাখা যাবে না।" }
        val updates = mutableMapOf<String, Any>(
            "displayName" to cleanName,
            "bio" to bio.trim().take(240),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        if (!photoUrl.isNullOrBlank()) updates["photoUrl"] = photoUrl.take(1024)
        db.collection("users").document(uid).update(updates).await()
    }

    suspend fun updatePrivacy(
        uid: String,
        lastSeen: Boolean,
        online: Boolean,
        photo: Boolean,
        readReceipts: Boolean,
    ): Result<Unit> = runMutation(OperationType.UPDATE, "users/$uid") {
        check(requireUserId() == uid)
        db.collection("users").document(uid).update(
            mapOf(
                "privacyLastSeen" to lastSeen,
                "privacyOnline" to online,
                "privacyPhoto" to photo,
                "privacyReadReceipts" to readReceipts,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
    }

    suspend fun updateBlockedUsers(uid: String, blocked: List<String>): Result<Unit> =
        runMutation(OperationType.UPDATE, "users/$uid/private/account") {
            check(requireUserId() == uid)
            db.collection("users").document(uid).collection("private").document("account")
                .update(
                    mapOf(
                        "blockedUsers" to blocked.distinct().take(200),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
        }

    // ---- 2. Live App Config & Subscription Plans ----

    fun observeAppConfig(uid: String): Flow<AppConfig> =
        db.collection("settings").document("app_config")
            .snapshots()
            .map { snap ->
                if (!snap.exists()) {
                    AppConfig()
                } else {
                    val data = snap.data.orEmpty()
                    val rawFeatures = data["features"] as? Map<*, *>
                    val featureMap = mapOf(
                        "status" to (rawFeatures?.get("status") as? Boolean ?: true),
                        "world" to (rawFeatures?.get("world") as? Boolean ?: true),
                        "calls" to (rawFeatures?.get("calls") as? Boolean ?: true),
                    )
                    AppConfig(
                        appName = (data["appName"] as? String)?.takeIf { it.isNotBlank() } ?: "Teli MS",
                        maintenance = data["maintenance"] as? Boolean ?: false,
                        maintenanceMessage = data["maintenanceMessage"] as? String,
                        bkashNumber = data["bkashNumber"] as? String,
                        nagadNumber = data["nagadNumber"] as? String,
                        supportNote = data["supportNote"] as? String,
                        features = featureMap,
                    )
                }
            }
            .catch { throw logAndRethrowIfCancelled(it, OperationType.GET, "settings/app_config", uid) }

    fun observePlans(uid: String): Flow<List<SubscriptionPlan>> =
        db.collection("plans")
            .snapshots()
            .map { snap ->
                snap.toObjects(SubscriptionPlan::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .filter { it.active }
                    .sortedBy { it.sortOrder }
            }
            .catch { throw logAndRethrowIfCancelled(it, OperationType.LIST, "plans", uid) }

    // ---- 3. Subscription Payments ----

    fun observeMyPayments(uid: String): Flow<List<PaymentRequest>> =
        db.collection("payments")
            .whereEqualTo("userId", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(PaymentRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            }
            .catch { throw logAndRethrowIfCancelled(it, OperationType.LIST, "payments", uid) }

    suspend fun submitPaymentRequest(
        uid: String,
        userName: String,
        planId: String,
        planBadge: String,
        durationDays: Int,
        amount: Double,
        method: String,
        trxId: String,
        senderNumber: String?,
    ): Result<String> = runMutation(OperationType.CREATE, "payments") {
        check(requireUserId() == uid)
        val cleanTrx = trxId.trim().uppercase()
        require(cleanTrx.length in 4..40) { "সঠিক TrxID লিখুন (কমপক্ষে ৪ অক্ষর)।" }
        require(durationDays in setOf(7, 15, 30, 90)) { "বৈধ মেয়াদ নির্বাচন করুন।" }
        require(amount > 0.0) { "অর্থের পরিমাণ বৈধ নয়।" }
        require(method in setOf("bkash", "nagad")) { "পেমেন্ট মাধ্যম নির্বাচন করুন।" }
        val docId = "pay_${UUID.randomUUID().toString().replace("-", "").take(18)}"
        val payload = mutableMapOf<String, Any>(
            "userId" to uid,
            "userName" to userName.trim().ifBlank { "সদস্য" }.take(80),
            "planId" to planId.take(64),
            "planBadge" to planBadge,
            "durationDays" to durationDays,
            "amount" to amount,
            "method" to method,
            "trxId" to cleanTrx,
            "status" to "pending",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        val cleanSender = senderNumber?.trim().orEmpty()
        if (cleanSender.isNotEmpty()) payload["senderNumber"] = cleanSender.take(24)
        db.collection("payments").document(docId).set(payload).await()
        docId
    }

    // ---- 4. Official World Feed Posts ----

    fun observeOfficialPosts(uid: String): Flow<List<OfficialWorldPost>> =
        db.collection("world_official_posts")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(50)
            .snapshots()
            .map { snap ->
                snap.toObjects(OfficialWorldPost::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(
                        compareByDescending<OfficialWorldPost> { it.pinned }
                            .thenByDescending { it.createdAt?.toDate()?.time ?: 0L }
                    )
            }
            .catch { throw logAndRethrowIfCancelled(it, OperationType.LIST, "world_official_posts", uid) }

    suspend fun createOfficialPost(
        me: UserProfile,
        content: String,
        imageBase64: String?,
        pinned: Boolean,
    ): Result<Unit> = runMutation(OperationType.CREATE, "world_official_posts") {
        val uid = requireUserId()
        require(me.isStaff) { "শুধুমাত্র ওনার বা অ্যাডমিন অফিসিয়াল পোস্ট দিতে পারবেন।" }
        val docId = "post_${UUID.randomUUID().toString().replace("-", "").take(18)}"
        val payload = mutableMapOf<String, Any>(
            "authorId" to uid,
            "authorName" to me.displayName.ifBlank { me.userRole.labelBn }.take(80),
            "authorRole" to me.userRole.key,
            "authorBadge" to me.effectiveBadge().key,
            "content" to content.trim().take(3000),
            "pinned" to pinned,
            "likedBy" to emptyList<String>(),
            "likesCount" to 0,
            "commentsCount" to 0,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        if (!me.photoUrl.isNullOrBlank()) payload["authorPhoto"] = me.photoUrl.take(1024)
        if (!imageBase64.isNullOrBlank() && imageBase64.length <= 700_000) payload["imageBase64"] = imageBase64
        db.collection("world_official_posts").document(docId).set(payload).await()
    }

    suspend fun toggleOfficialPostLike(post: OfficialWorldPost, uid: String): Result<Unit> =
        runMutation(OperationType.UPDATE, "world_official_posts/${post.id}") {
            check(requireUserId() == uid)
            val already = uid in post.likedBy
            val nextList = if (already) post.likedBy - uid else (post.likedBy + uid).take(500)
            db.collection("world_official_posts").document(post.id).update(
                mapOf(
                    "likedBy" to nextList,
                    "likesCount" to nextList.size,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        }

    fun observeOfficialComments(postId: String, uid: String): Flow<List<OfficialPostComment>> =
        db.collection("world_official_posts").document(postId).collection("comments")
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .snapshots()
            .map { it.toObjects(OfficialPostComment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { throw logAndRethrowIfCancelled(it, OperationType.LIST, "world_official_posts/$postId/comments", uid) }

    suspend fun addOfficialComment(
        postId: String,
        me: UserProfile,
        text: String,
    ): Result<Unit> = runMutation(OperationType.CREATE, "world_official_posts/$postId/comments") {
        val uid = requireUserId()
        val clean = text.trim().take(500)
        require(clean.isNotEmpty()) { "কমেন্ট লিখুন।" }
        val commentId = "cmt_${UUID.randomUUID().toString().replace("-", "").take(18)}"
        val postRef = db.collection("world_official_posts").document(postId)
        postRef.collection("comments").document(commentId).set(
            mapOf(
                "authorId" to uid,
                "authorName" to me.displayName.ifBlank { "সদস্য" }.take(80),
                "authorBadge" to me.effectiveBadge().key,
                "text" to clean,
                "createdAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        postRef.update(
            mapOf(
                "commentsCount" to FieldValue.increment(1),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
    }

    // ---- 5. Ephemeral Local-First Relay Queue (temp_queue) ----

    fun observeIncomingPackets(uid: String): Flow<List<TempQueuePacket>> =
        db.collection("temp_queue")
            .whereEqualTo("receiverId", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(TempQueuePacket::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.createdAt?.toDate()?.time ?: 0L }
            }
            .catch { throw logAndRethrowIfCancelled(it, OperationType.LIST, "temp_queue", uid) }

    suspend fun sendTempPacket(
        packetType: String,
        receiverId: String,
        messageId: String,
        conversationId: String,
        text: String? = null,
        mediaType: String? = null,
        mediaBase64: String? = null,
        mediaDurationSec: Int? = null,
        replyToId: String? = null,
        replyToText: String? = null,
        reaction: String? = null,
        receiptStatus: String? = null,
        typing: Boolean? = null,
    ): Result<Unit> = runMutation(OperationType.CREATE, "temp_queue") {
        val senderId = requireUserId()
        if (senderId == receiverId) return@runMutation
        val packetId = "pkt_${UUID.randomUUID().toString().replace("-", "").take(20)}"
        val payload = mapOf(
            "packetType" to packetType,
            "senderId" to senderId,
            "receiverId" to receiverId,
            "messageId" to messageId,
            "conversationId" to conversationId,
            "text" to text?.take(4000),
            "mediaType" to mediaType,
            "mediaBase64" to mediaBase64?.takeIf { it.length <= 700_000 },
            "mediaDurationSec" to mediaDurationSec,
            "replyToId" to replyToId?.take(128),
            "replyToText" to replyToText?.take(200),
            "reaction" to reaction?.take(32),
            "receiptStatus" to receiptStatus,
            "typing" to typing,
            "createdAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null }
        db.collection("temp_queue").document(packetId).set(payload).await()
    }

    suspend fun deleteTempPacket(packetId: String): Result<Unit> =
        runMutation(OperationType.DELETE, "temp_queue/$packetId") {
            requireUserId()
            if (packetId.isNotBlank()) {
                db.collection("temp_queue").document(packetId).delete().await()
            }
        }

    // ---- 6. WebRTC Call Signaling (with staff call rule) ----

    fun observeIncomingCalls(uid: String): Flow<List<CallSignal>> =
        db.collection("call_signals")
            .whereEqualTo("receiverId", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(CallSignal::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .filter { it.status == "ringing" || it.status == "answered" }
            }
            .catch { throw logAndRethrowIfCancelled(it, OperationType.LIST, "call_signals", uid) }

    fun observeCallSignal(callId: String, uid: String): Flow<CallSignal?> =
        db.collection("call_signals").document(callId)
            .snapshots()
            .map { it.toObject(CallSignal::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { throw logAndRethrowIfCancelled(it, OperationType.GET, "call_signals/$callId", uid) }

    suspend fun createCallSignal(
        caller: UserProfile,
        receiver: UserProfile,
        callType: String,
    ): Result<String> = runMutation(OperationType.CREATE, "call_signals") {
        val uid = requireUserId()
        check(uid == caller.resolvedUid)
        // CRITICAL CALL RULE enforced client-side too (mirrors firestore.rules)
        require(receiver.canBeCalledBy(caller)) {
            "সাধারণ সদস্যরা ওনার বা অ্যাডমিনকে কল করতে পারবেন না। আপনি মেসেজ পাঠাতে পারেন।"
        }
        val callId = "call_${UUID.randomUUID().toString().replace("-", "").take(18)}"
        val payload = mapOf(
            "callerId" to uid,
            "callerName" to caller.displayName.ifBlank { "সদস্য" }.take(80),
            "callerBadge" to caller.effectiveBadge().key,
            "callerRole" to caller.userRole.key,
            "receiverId" to receiver.resolvedUid,
            "receiverName" to receiver.displayName.ifBlank { "সদস্য" }.take(80),
            "receiverBadge" to receiver.effectiveBadge().key,
            "receiverRole" to receiver.userRole.key,
            "callType" to callType,
            "status" to "ringing",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        db.collection("call_signals").document(callId).set(payload).await()
        callId
    }

    suspend fun updateCallSignal(
        callId: String,
        status: String? = null,
        sdpOffer: String? = null,
        sdpAnswer: String? = null,
    ): Result<Unit> = runMutation(OperationType.UPDATE, "call_signals/$callId") {
        requireUserId()
        val map = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
        if (status != null) map["status"] = status
        if (sdpOffer != null) map["sdpOffer"] = sdpOffer.take(100_000)
        if (sdpAnswer != null) map["sdpAnswer"] = sdpAnswer.take(100_000)
        db.collection("call_signals").document(callId).update(map).await()
    }

    suspend fun addIceCandidate(
        callId: String,
        sdpMid: String,
        sdpMLineIndex: Int,
        candidate: String,
    ): Result<Unit> = runMutation(OperationType.CREATE, "call_signals/$callId/candidates") {
        val uid = requireUserId()
        val candId = "ice_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        db.collection("call_signals").document(callId)
            .collection("candidates").document(candId)
            .set(
                mapOf(
                    "senderId" to uid,
                    "sdpMid" to sdpMid.take(64),
                    "sdpMLineIndex" to sdpMLineIndex,
                    "candidate" to candidate.take(2048),
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
    }

    fun observeIceCandidates(callId: String, uid: String): Flow<List<IceCandidateDoc>> =
        db.collection("call_signals").document(callId).collection("candidates")
            .snapshots()
            .map { snap ->
                snap.toObjects(IceCandidateDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { throw logAndRethrowIfCancelled(it, OperationType.LIST, "call_signals/$callId/candidates", uid) }

    // ---- 7. Presence ----

    fun observePresence(uid: String): Flow<Map<String, PresenceInfo>> =
        db.collection("presence")
            .snapshots()
            .map { snap ->
                snap.toObjects(PresenceInfo::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .associateBy { it.userId.ifBlank { it.id } }
            }
            .catch { throw logAndRethrowIfCancelled(it, OperationType.LIST, "presence", uid) }

    suspend fun setPresence(online: Boolean, typingTo: String? = null): Result<Unit> =
        runMutation(OperationType.WRITE, "presence") {
            val uid = auth.currentUser?.uid ?: return@runMutation
            val payload = mapOf(
                "userId" to uid,
                "online" to online,
                "lastSeen" to FieldValue.serverTimestamp(),
                "typingTo" to typingTo,
            ).filterValues { it != null }
            db.collection("presence").document(uid).set(payload).await()
        }

    // ---- Generic Crash-Safe Mutation Runner ----

    private suspend fun <T> runMutation(
        op: OperationType,
        path: String,
        block: suspend () -> T,
    ): Result<T> {
        return try {
            Result.success(block())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, op, path)
            Result.failure(e)
        }
    }
}
