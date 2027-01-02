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

@Entity(tableName = "contacts", primaryKeys = ["profileId", "publicKeyHex"])
data class ContactEntity(
    val publicKeyHex: String,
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
    val isBlocked: Boolean = false,
    val isLocalOnly: Boolean = false,
    val profileId: String = ""
)

@Entity(tableName = "channels", primaryKeys = ["profileId", "index"])
data class ChannelEntity(
    val index: Int,
    val name: String,
    val secretHex: String,
    val isMuted: Boolean = false,
    val scopeRegion: String? = null,
    val profileId: String = ""
)

@Entity(tableName = "messages", primaryKeys = ["profileId", "id"])
data class MessageEntity(
    val id: String,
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
    val isRead: Boolean = false,
    val profileId: String = ""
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
    val summary: String,
    val profileId: String = ""
)

@Entity(tableName = "battery_samples")
data class BatterySampleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampMs: Long,
    val millivolts: Int,
    val percent: Int,
    val profileId: String = ""
)

@Dao
interface ContactDao {
    @Query("SELECT * FROM contacts WHERE profileId = :profileId ORDER BY isBlocked ASC, lastAdvertTimestamp DESC")
    fun observeAll(profileId: String): Flow<List<ContactEntity>>

    @Query("SELECT * FROM contacts WHERE profileId = :profileId AND (publicKeyHex = :key OR prefixHex = :key) LIMIT 1")
    suspend fun findByKeyOrPrefix(profileId: String, key: String): ContactEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(contacts: List<ContactEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(contact: ContactEntity)

    @Query("UPDATE contacts SET flags = :flags WHERE profileId = :profileId AND publicKeyHex = :pubKeyHex")
    suspend fun setFlags(profileId: String, pubKeyHex: String, flags: Int)

    @Query("UPDATE contacts SET isBlocked = :blocked WHERE profileId = :profileId AND publicKeyHex = :pubKeyHex")
    suspend fun setBlocked(profileId: String, pubKeyHex: String, blocked: Boolean)

    @Query("SELECT publicKeyHex FROM contacts WHERE profileId = :profileId AND isBlocked = 1")
    suspend fun getBlockedPubKeys(profileId: String): List<String>

    @Query("UPDATE contacts SET outPathLen = :outPathLen, outPathHex = :outPathHex WHERE profileId = :profileId AND publicKeyHex = :pubKeyHex")
    suspend fun setPath(profileId: String, pubKeyHex: String, outPathLen: Int, outPathHex: String)

    @Query("DELETE FROM contacts WHERE profileId = :profileId AND publicKeyHex = :pubKeyHex")
    suspend fun deleteByPubKey(profileId: String, pubKeyHex: String)

    @Query("DELETE FROM contacts WHERE profileId = :profileId")
    suspend fun clearAll(profileId: String)

    @Query("UPDATE contacts SET isLocalOnly = 1 WHERE profileId = :profileId")
    suspend fun markAllLocalOnly(profileId: String)

    @Query(
        "DELETE FROM contacts WHERE profileId = :profileId AND isLocalOnly = 1 " +
            "AND (flags & :favFlag) = 0 AND lastAdvertTimestamp < :cutoffEpochSec AND lastModified < :cutoffEpochSec"
    )
    suspend fun pruneExpiredLocalContacts(profileId: String, cutoffEpochSec: Long, favFlag: Int = 1)
}

@Dao
interface ChannelDao {
    @Query("SELECT * FROM channels WHERE profileId = :profileId ORDER BY `index` ASC")
    fun observeAll(profileId: String): Flow<List<ChannelEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(channel: ChannelEntity)

    @Query("UPDATE channels SET isMuted = :muted WHERE profileId = :profileId AND `index` = :index")
    suspend fun setMuted(profileId: String, index: Int, muted: Boolean)

    @Query("UPDATE channels SET scopeRegion = :region WHERE profileId = :profileId AND `index` = :index")
    suspend fun setScope(profileId: String, index: Int, region: String?)

    @Query("DELETE FROM channels WHERE profileId = :profileId AND `index` = :index")
    suspend fun deleteByIndex(profileId: String, index: Int)
}

@Dao
interface MessageDao {
    @Query("SELECT * FROM messages WHERE profileId = :profileId ORDER BY timestampSeconds DESC LIMIT 2000")
    fun observeRecent(profileId: String): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages WHERE profileId = :profileId AND conversationKey = :conversationKey ORDER BY timestampSeconds ASC")
    fun observeConversation(profileId: String, conversationKey: String): Flow<List<MessageEntity>>

    @Query("SELECT COUNT(*) FROM messages WHERE profileId = :profileId AND isRead = 0 AND isOutgoing = 0")
    fun observeUnreadCount(profileId: String): Flow<Int>

    @Query("SELECT * FROM messages WHERE profileId = :profileId AND id = :id LIMIT 1")
    suspend fun getById(profileId: String, id: String): MessageEntity?

    @Query("SELECT * FROM messages WHERE profileId = :profileId AND expectedAckHash = :ackHash AND isOutgoing = 1 LIMIT 1")
    suspend fun findByAckHash(profileId: String, ackHash: Long): MessageEntity?

    @Query("SELECT * FROM messages WHERE profileId = :profileId AND packetHashHex = :packetHashHex LIMIT 1")
    suspend fun findByPacketHash(profileId: String, packetHashHex: String): MessageEntity?

    @Query(
        "SELECT * FROM messages WHERE profileId = :profileId AND conversationKey = :conversationKey " +
            "AND isOutgoing = 0 AND timestampSeconds = :timestampSeconds " +
            "AND text = :text LIMIT 1"
    )
    suspend fun findIncomingDuplicate(
        profileId: String,
        conversationKey: String,
        timestampSeconds: Long,
        text: String
    ): MessageEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(message: MessageEntity)

    @Query("UPDATE messages SET isRead = 1 WHERE profileId = :profileId AND conversationKey = :conversationKey")
    suspend fun markConversationRead(profileId: String, conversationKey: String)

    @Query("UPDATE messages SET isRead = 1 WHERE profileId = :profileId")
    suspend fun markAllRead(profileId: String)

    @Query("UPDATE messages SET heardCount = heardCount + 1 WHERE profileId = :profileId AND id = :id")
    suspend fun incrementHeard(profileId: String, id: String)

    @Query("DELETE FROM messages WHERE profileId = :profileId AND id = :id")
    suspend fun deleteById(profileId: String, id: String)

    @Query("DELETE FROM messages WHERE profileId = :profileId AND conversationKey = :conversationKey")
    suspend fun deleteConversation(profileId: String, conversationKey: String)
}

@Dao
interface PacketLogDao {
    @Query("SELECT * FROM packet_logs WHERE profileId = :profileId ORDER BY timestampMs DESC LIMIT 2000")
    fun observeRecent(profileId: String): Flow<List<PacketLogEntity>>

    @Insert
    suspend fun insert(log: PacketLogEntity)

    @Query("DELETE FROM packet_logs WHERE profileId = :profileId AND id NOT IN (SELECT id FROM packet_logs WHERE profileId = :profileId ORDER BY timestampMs DESC LIMIT 2048)")
    suspend fun trimToLimit(profileId: String)
}

@Dao
interface BatteryDao {
    @Query("SELECT * FROM battery_samples WHERE profileId = :profileId ORDER BY timestampMs DESC LIMIT 500")
    fun observeRecent(profileId: String): Flow<List<BatterySampleEntity>>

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
    version = 7,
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

        private val MIGRATION_4_5 = object : androidx.room.migration.Migration(4, 5) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `contacts_new` (`publicKeyHex` TEXT NOT NULL, `prefixHex` TEXT NOT NULL, `name` TEXT NOT NULL, `typeCode` INTEGER NOT NULL, `flags` INTEGER NOT NULL, `outPathLen` INTEGER NOT NULL, `outPathHex` TEXT NOT NULL, `lastAdvertTimestamp` INTEGER NOT NULL, `latitude` REAL, `longitude` REAL, `lastModified` INTEGER NOT NULL, `isBlocked` INTEGER NOT NULL, `profileId` TEXT NOT NULL DEFAULT '', PRIMARY KEY(`profileId`, `publicKeyHex`))"
                )
                db.execSQL("INSERT INTO `contacts_new` (`publicKeyHex`, `prefixHex`, `name`, `typeCode`, `flags`, `outPathLen`, `outPathHex`, `lastAdvertTimestamp`, `latitude`, `longitude`, `lastModified`, `isBlocked`, `profileId`) SELECT `publicKeyHex`, `prefixHex`, `name`, `typeCode`, `flags`, `outPathLen`, `outPathHex`, `lastAdvertTimestamp`, `latitude`, `longitude`, `lastModified`, `isBlocked`, '' FROM `contacts`")
                db.execSQL("DROP TABLE `contacts`")
                db.execSQL("ALTER TABLE `contacts_new` RENAME TO `contacts`")

                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `channels_new` (`index` INTEGER NOT NULL, `name` TEXT NOT NULL, `secretHex` TEXT NOT NULL, `isMuted` INTEGER NOT NULL, `scopeRegion` TEXT, `profileId` TEXT NOT NULL DEFAULT '', PRIMARY KEY(`profileId`, `index`))"
                )
                db.execSQL("INSERT INTO `channels_new` (`index`, `name`, `secretHex`, `isMuted`, `scopeRegion`, `profileId`) SELECT `index`, `name`, `secretHex`, `isMuted`, `scopeRegion`, '' FROM `channels`")
                db.execSQL("DROP TABLE `channels`")
                db.execSQL("ALTER TABLE `channels_new` RENAME TO `channels`")

                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `messages_new` (`id` TEXT NOT NULL, `conversationKey` TEXT NOT NULL, `isChannel` INTEGER NOT NULL, `senderName` TEXT, `text` TEXT NOT NULL, `replyToText` TEXT, `reactionsJson` TEXT NOT NULL, `timestampSeconds` INTEGER NOT NULL, `isOutgoing` INTEGER NOT NULL, `deliveryStatus` INTEGER NOT NULL, `retryLabel` TEXT, `expectedAckHash` INTEGER, `packetHashHex` TEXT, `pathHex` TEXT NOT NULL, `scopeRegion` TEXT, `pathHashBytes` INTEGER NOT NULL, `heardCount` INTEGER NOT NULL, `altPathsCount` INTEGER NOT NULL, `altPathsJson` TEXT NOT NULL, `snrDb` REAL, `hopCount` INTEGER, `isRead` INTEGER NOT NULL, `profileId` TEXT NOT NULL DEFAULT '', PRIMARY KEY(`profileId`, `id`))"
                )
                db.execSQL("INSERT INTO `messages_new` (`id`, `conversationKey`, `isChannel`, `senderName`, `text`, `replyToText`, `reactionsJson`, `timestampSeconds`, `isOutgoing`, `deliveryStatus`, `retryLabel`, `expectedAckHash`, `packetHashHex`, `pathHex`, `scopeRegion`, `pathHashBytes`, `heardCount`, `altPathsCount`, `altPathsJson`, `snrDb`, `hopCount`, `isRead`, `profileId`) SELECT `id`, `conversationKey`, `isChannel`, `senderName`, `text`, `replyToText`, `reactionsJson`, `timestampSeconds`, `isOutgoing`, `deliveryStatus`, `retryLabel`, `expectedAckHash`, `packetHashHex`, `pathHex`, `scopeRegion`, `pathHashBytes`, `heardCount`, `altPathsCount`, `altPathsJson`, `snrDb`, `hopCount`, `isRead`, '' FROM `messages`")
                db.execSQL("DROP TABLE `messages`")
                db.execSQL("ALTER TABLE `messages_new` RENAME TO `messages`")

                db.execSQL("ALTER TABLE packet_logs ADD COLUMN profileId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE battery_samples ADD COLUMN profileId TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_5_6 = object : androidx.room.migration.Migration(5, 6) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("UPDATE messages SET scopeRegion = NULL WHERE isOutgoing = 0")
            }
        }

        private val MIGRATION_6_7 = object : androidx.room.migration.Migration(6, 7) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE contacts ADD COLUMN isLocalOnly INTEGER NOT NULL DEFAULT 0")
            }
        }

        fun getInstance(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "cairn_meshcore.db"
                )
                    .addMigrations(MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7)
                    .fallbackToDestructiveMigrationFrom(1)
                    .build()
                    .also { instance = it }
            }
    }
}
