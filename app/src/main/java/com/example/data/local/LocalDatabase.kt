package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "conversations")
data class LocalConversation(
    @PrimaryKey val peerId: String,
    val peerName: String,
    val peerPhoto: String? = null,
    val peerRole: String = "user",
    val peerBadge: String = "none",
    val lastMessage: String = "",
    val lastMessageTime: Long = 0L,
    val lastSenderId: String = "",
    val lastStatus: String = "sent", // sent, delivered, seen
    val unreadCount: Int = 0,
    val isPinned: Boolean = false,
)

@Entity(tableName = "messages")
data class LocalMessage(
    @PrimaryKey val messageId: String,
    val conversationId: String,
    val senderId: String,
    val receiverId: String,
    val text: String = "",
    val mediaType: String = "none", // none, image, voice
    val mediaBase64: String? = null,
    val mediaDurationSec: Int = 0,
    val replyToId: String? = null,
    val replyToText: String? = null,
    val reaction: String? = null,
    val status: String = "sent", // sent, delivered, seen
    val isEdited: Boolean = false,
    val isDeleted: Boolean = false,
    val timestamp: Long = System.currentTimeMillis(),
)

@Entity(tableName = "statuses")
data class LocalStatus(
    @PrimaryKey val statusId: String,
    val authorId: String,
    val authorName: String,
    val authorBadge: String = "none",
    val text: String = "",
    val imageBase64: String? = null,
    val bgColorHex: String = "#00695C",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val expiresAtMillis: Long = System.currentTimeMillis() + 24L * 60L * 60L * 1000L,
)

@Entity(tableName = "local_world_posts")
data class LocalWorldPost(
    @PrimaryKey val postId: String,
    val authorId: String,
    val authorName: String,
    val authorBadge: String = "none",
    val authorPhoto: String? = null,
    val content: String,
    val imageBase64: String? = null,
    val likesCount: Int = 0,
    val likedByMe: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
)

@Entity(tableName = "local_world_comments")
data class LocalWorldComment(
    @PrimaryKey val commentId: String,
    val postId: String,
    val authorId: String,
    val authorName: String,
    val authorBadge: String = "none",
    val text: String,
    val createdAtMillis: Long = System.currentTimeMillis(),
)

@Entity(tableName = "call_logs")
data class LocalCallLog(
    @PrimaryKey val callId: String,
    val peerId: String,
    val peerName: String,
    val peerBadge: String = "none",
    val peerRole: String = "user",
    val callType: String = "audio", // audio, video
    val direction: String = "outgoing", // outgoing, incoming, missed
    val durationSec: Int = 0,
    val timestamp: Long = System.currentTimeMillis(),
)

@Dao
interface ChatDao {
    @Query("SELECT * FROM conversations ORDER BY isPinned DESC, lastMessageTime DESC")
    fun observeConversations(): Flow<List<LocalConversation>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertConversation(conv: LocalConversation)

    @Query("UPDATE conversations SET unreadCount = 0 WHERE peerId = :peerId")
    suspend fun clearUnread(peerId: String)

    @Query("UPDATE conversations SET isPinned = :pinned WHERE peerId = :peerId")
    suspend fun setPinned(peerId: String, pinned: Boolean)

    @Query("SELECT * FROM messages WHERE conversationId = :conversationId ORDER BY timestamp ASC")
    fun observeMessages(conversationId: String): Flow<List<LocalMessage>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMessage(msg: LocalMessage)

    @Query("SELECT * FROM messages WHERE messageId = :messageId LIMIT 1")
    suspend fun getMessage(messageId: String): LocalMessage?

    @Query("UPDATE messages SET status = :status WHERE messageId = :messageId")
    suspend fun updateMessageStatus(messageId: String, status: String)

    @Query("UPDATE messages SET status = 'seen' WHERE conversationId = :conversationId AND senderId = :myUid AND status != 'seen'")
    suspend fun markConversationSeen(conversationId: String, myUid: String)

    @Query("UPDATE messages SET text = :newText, isEdited = 1 WHERE messageId = :messageId")
    suspend fun editMessage(messageId: String, newText: String)

    @Query("UPDATE messages SET text = 'এই বার্তাটি মুছে ফেলা হয়েছে', mediaType = 'none', mediaBase64 = NULL, isDeleted = 1 WHERE messageId = :messageId")
    suspend fun softDeleteMessage(messageId: String)

    @Query("UPDATE messages SET reaction = :reaction WHERE messageId = :messageId")
    suspend fun setReaction(messageId: String, reaction: String?)

    @Query("SELECT COUNT(*) FROM messages WHERE conversationId = :conversationId AND senderId != :myUid AND status != 'seen'")
    suspend fun countUnread(conversationId: String, myUid: String): Int

    @Query("SELECT * FROM messages WHERE conversationId = :conversationId ORDER BY timestamp DESC LIMIT 1")
    suspend fun getLatestMessage(conversationId: String): LocalMessage?

    @Query("UPDATE conversations SET lastStatus = :status WHERE peerId = :peerId AND lastSenderId = :myUid AND (:status = 'seen' OR lastStatus != 'seen')")
    suspend fun updateConversationLastStatus(peerId: String, myUid: String, status: String)

    @Query("UPDATE conversations SET lastMessage = :lastMessage WHERE peerId = :peerId")
    suspend fun updateConversationLastMessage(peerId: String, lastMessage: String)

    @Query("DELETE FROM messages WHERE mediaBase64 IS NOT NULL AND timestamp < :olderThan")
    suspend fun pruneOldMedia(olderThan: Long)

    @Query("DELETE FROM messages")
    suspend fun clearAllMessages()

    @Query("DELETE FROM conversations")
    suspend fun clearAllConversations()

    @Query("SELECT COALESCE(SUM(LENGTH(COALESCE(text, '')) + LENGTH(COALESCE(mediaBase64, ''))), 0) FROM messages")
    fun observeMessageStorageBytes(): Flow<Long>

    @Query("SELECT COALESCE(SUM(LENGTH(COALESCE(imageBase64, ''))), 0) FROM statuses")
    fun observeStatusStorageBytes(): Flow<Long>

    @Query("SELECT COALESCE(SUM(LENGTH(COALESCE(imageBase64, ''))), 0) FROM local_world_posts")
    fun observeWorldStorageBytes(): Flow<Long>
}

@Dao
interface StatusDao {
    @Query("SELECT * FROM statuses WHERE expiresAtMillis > :nowMillis ORDER BY createdAtMillis DESC")
    fun observeActiveStatuses(nowMillis: Long): Flow<List<LocalStatus>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStatus(status: LocalStatus)

    @Query("DELETE FROM statuses WHERE statusId = :statusId")
    suspend fun deleteStatus(statusId: String)

    @Query("DELETE FROM statuses WHERE expiresAtMillis <= :nowMillis")
    suspend fun deleteExpired(nowMillis: Long)
}

@Dao
interface LocalWorldDao {
    @Query("SELECT * FROM local_world_posts ORDER BY createdAtMillis DESC")
    fun observePosts(): Flow<List<LocalWorldPost>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPost(post: LocalWorldPost)

    @Query("UPDATE local_world_posts SET likedByMe = :liked, likesCount = :count WHERE postId = :postId")
    suspend fun updateLike(postId: String, liked: Boolean, count: Int)

    @Query("DELETE FROM local_world_posts WHERE postId = :postId")
    suspend fun deletePost(postId: String)

    @Query("SELECT * FROM local_world_comments ORDER BY createdAtMillis ASC")
    fun observeAllComments(): Flow<List<LocalWorldComment>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertComment(comment: LocalWorldComment)
}

@Dao
interface CallLogDao {
    @Query("SELECT * FROM call_logs ORDER BY timestamp DESC")
    fun observeLogs(): Flow<List<LocalCallLog>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: LocalCallLog)

    @Query("UPDATE call_logs SET durationSec = :durationSec WHERE callId = :callId")
    suspend fun updateDuration(callId: String, durationSec: Int)

    @Query("UPDATE call_logs SET direction = :direction WHERE callId = :callId")
    suspend fun updateDirection(callId: String, direction: String)

    @Query("DELETE FROM call_logs")
    suspend fun clearLogs()
}

@Database(
    entities = [
        LocalConversation::class,
        LocalMessage::class,
        LocalStatus::class,
        LocalWorldPost::class,
        LocalWorldComment::class,
        LocalCallLog::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class AlapDatabase : RoomDatabase() {
    abstract fun chatDao(): ChatDao
    abstract fun statusDao(): StatusDao
    abstract fun localWorldDao(): LocalWorldDao
    abstract fun callLogDao(): CallLogDao

    companion object {
        @Volatile
        private var INSTANCE: AlapDatabase? = null

        fun getInstance(context: Context): AlapDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AlapDatabase::class.java,
                    "alap_local_first.db",
                ).fallbackToDestructiveMigration(dropAllTables = true).build().also { INSTANCE = it }
            }
        }
    }
}
