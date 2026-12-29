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
    val conversationKey: String, // contact pubKeyHex or "ch:<idx>"
    val isChannel: Boolean,
    val senderName: String?,
    val text: String,
    val timestampSeconds: Long,
    val isOutgoing: Boolean,
    val deliveryStatus: Int, // 0=pending, 1=sent, 2=delivered, 3=failed
    val expectedAckHash: Long?,
    val heardCount: Int = 0,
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

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(contacts: List<ContactEntity>)

    @Query("DELETE FROM contacts")
    suspend fun clearAll()
}

@Dao
interface ChannelDao {
    @Query("SELECT * FROM channels ORDER BY `index` ASC")
    fun observeAll(): Flow<List<ChannelEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(channel: ChannelEntity)
}

@Dao
interface MessageDao {
    @Query("SELECT * FROM messages ORDER BY timestampSeconds DESC LIMIT 200")
    fun observeRecent(): Flow<List<MessageEntity>>

    @Query("SELECT COUNT(*) FROM messages WHERE isRead = 0 AND isOutgoing = 0")
    fun observeUnreadCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(message: MessageEntity)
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
    version = 1,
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

        fun getInstance(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "cairn_meshcore.db"
                ).build().also { instance = it }
            }
    }
}
