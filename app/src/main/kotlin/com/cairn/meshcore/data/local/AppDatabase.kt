package com.cairn.meshcore.data.local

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

@Entity(tableName = "contacts")
data class ContactEntity(
    @PrimaryKey val publicKeyHex: String,
    val prefixHex: String,
    val name: String,
    val typeCode: Int,
    val flags: Int,
    val outPathLen: Int,
    val outPathHex: String,
    val lastAdvertTimestamp: Long,
    val latitude: Double?,
    val longitude: Double?,
    val lastModified: Long,
    val isBlocked: Boolean = false
)

@Entity(tableName = "channels")
data class ChannelEntity(
    @PrimaryKey val index: Int,
    val name: String,
    val secretHex: String,
    val isMuted: Boolean = false,
    val scopeRegion: String? = null
)

@Entity(tableName = "messages")
data class MessageEntity(
    @PrimaryKey val id: String,
    val conversationKey: String, // contact pubKeyHex (or 12-char prefix) or "ch:<idx>"
    val isChannel: Boolean,
    val senderName: String?,
    val text: String,
    val replyToText: String? = null,
    val reactionsJson: String = "", // format: "👍:2|📡:1"
    val timestampSeconds: Long,
    val isOutgoing: Boolean,
    val deliveryStatus: Int, // 0=pending/retrying, 1=sent, 2=delivered, 3=failed
    val retryLabel: String? = null, // e.g. "retry 2/3" or "flood 1/2"
    val expectedAckHash: Long?,
    val packetHashHex: String? = null,
    val pathHex: String = "",
    val scopeRegion: String? = null,
    val pathHashBytes: Int = 1,
    val heardCount: Int = 0,
    val altPathsCount: Int = 0,
    val altPathsJson: String = "",
    val snrDb: Double? = null,
    val hopCount: Int? = null,
    val isRead: Boolean = false
)

@Entity(tableName = "packet_logs")
data class PacketLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampMs: Long,
    val payloadType: Int,
    val routeType: Int,
    val hopCount: Int,
    val pathHex: String,
    val rssiDbm: Int,
    val snrDb: Double,
    val packetHashHex: String,
    val summary: String
)

@Entity(tableName = "battery_samples")
data class BatterySampleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampMs: Long,
    val millivolts: Int,
    val percent: Int
)

@Dao
interface ContactDao {
    @Query("SELECT * FROM contacts ORDER BY isBlocked ASC, lastAdvertTimestamp DESC")
    fun observeAll(): Flow<List<ContactEntity>>

    @Query("SELECT * FROM contacts WHERE publicKeyHex = :key OR prefixHex = :key LIMIT 1")
    suspend fun findByKeyOrPrefix(key: String): ContactEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(contacts: List<ContactEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(contact: ContactEntity)

    @Query("UPDATE contacts SET flags = :flags WHERE publicKeyHex = :pubKeyHex")
    suspend fun setFlags(pubKeyHex: String, flags: Int)

    @Query("UPDATE contacts SET outPathLen = :outPathLen, outPathHex = :outPathHex WHERE publicKeyHex = :pubKeyHex")
    suspend fun setPath(pubKeyHex: String, outPathLen: Int, outPathHex: String)

    @Query("DELETE FROM contacts WHERE publicKeyHex = :pubKeyHex")
    suspend fun deleteByPubKey(pubKeyHex: String)

    @Query("DELETE FROM contacts")
    suspend fun clearAll()
}

@Dao
interface ChannelDao {
    @Query("SELECT * FROM channels ORDER BY `index` ASC")
    fun observeAll(): Flow<List<ChannelEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(channel: ChannelEntity)

    @Query("UPDATE channels SET isMuted = :muted WHERE `index` = :index")
    suspend fun setMuted(index: Int, muted: Boolean)

    @Query("UPDATE channels SET scopeRegion = :region WHERE `index` = :index")
    suspend fun setScope(index: Int, region: String?)

    @Query("DELETE FROM channels WHERE `index` = :index")
    suspend fun deleteByIndex(index: Int)
}

@Dao
interface MessageDao {
    @Query("SELECT * FROM messages ORDER BY timestampSeconds DESC LIMIT 2000")
    fun observeRecent(): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages WHERE conversationKey = :conversationKey ORDER BY timestampSeconds ASC")
    fun observeConversation(conversationKey: String): Flow<List<MessageEntity>>

    @Query("SELECT COUNT(*) FROM messages WHERE isRead = 0 AND isOutgoing = 0")
    fun observeUnreadCount(): Flow<Int>

    @Query("SELECT * FROM messages WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): MessageEntity?

    @Query("SELECT * FROM messages WHERE expectedAckHash = :ackHash AND isOutgoing = 1 LIMIT 1")
    suspend fun findByAckHash(ackHash: Long): MessageEntity?

    @Query("SELECT * FROM messages WHERE packetHashHex = :packetHashHex LIMIT 1")
    suspend fun findByPacketHash(packetHashHex: String): MessageEntity?

    @Query(
        "SELECT * FROM messages WHERE conversationKey = :conversationKey " +
            "AND isOutgoing = 0 AND timestampSeconds = :timestampSeconds " +
            "AND text = :text LIMIT 1"
    )
    suspend fun findIncomingDuplicate(
        conversationKey: String,
        timestampSeconds: Long,
        text: String
    ): MessageEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(message: MessageEntity)

    @Query("UPDATE messages SET isRead = 1 WHERE conversationKey = :conversationKey")
    suspend fun markConversationRead(conversationKey: String)

    @Query("UPDATE messages SET isRead = 1")
    suspend fun markAllRead()

    @Query("UPDATE messages SET heardCount = heardCount + 1 WHERE id = :id")
    suspend fun incrementHeard(id: String)

    @Query("DELETE FROM messages WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM messages WHERE conversationKey = :conversationKey")
    suspend fun deleteConversation(conversationKey: String)
}

@Dao
interface PacketLogDao {
    @Query("SELECT * FROM packet_logs ORDER BY timestampMs DESC LIMIT 2000")
    fun observeRecent(): Flow<List<PacketLogEntity>>

    @Insert
    suspend fun insert(log: PacketLogEntity)

    @Query("DELETE FROM packet_logs WHERE id NOT IN (SELECT id FROM packet_logs ORDER BY timestampMs DESC LIMIT 2048)")
    suspend fun trimToLimit()
}

@Dao
interface BatteryDao {
    @Query("SELECT * FROM battery_samples ORDER BY timestampMs DESC LIMIT 500")
    fun observeRecent(): Flow<List<BatterySampleEntity>>

    @Insert
    suspend fun insert(sample: BatterySampleEntity)
}

@Database(
    entities = [
        ContactEntity::class,
        ChannelEntity::class,
        MessageEntity::class,
        PacketLogEntity::class,
        BatterySampleEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun contactDao(): ContactDao
    abstract fun channelDao(): ChannelDao
    abstract fun messageDao(): MessageDao
    abstract fun packetLogDao(): PacketLogDao
    abstract fun batteryDao(): BatteryDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        private val MIGRATION_2_3 = object : androidx.room.migration.Migration(2, 3) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE messages ADD COLUMN pathHex TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE messages ADD COLUMN scopeRegion TEXT")
                db.execSQL("ALTER TABLE messages ADD COLUMN pathHashBytes INTEGER NOT NULL DEFAULT 1")
            }
        }

        private val MIGRATION_3_4 = object : androidx.room.migration.Migration(3, 4) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE messages ADD COLUMN altPathsCount INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE messages ADD COLUMN altPathsJson TEXT NOT NULL DEFAULT ''")
            }
        }

        fun getInstance(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "cairn_meshcore.db"
                )
                    .addMigrations(MIGRATION_2_3, MIGRATION_3_4)
                    .fallbackToDestructiveMigrationFrom(1)
                    .build()
                    .also { instance = it }
            }
    }
}
