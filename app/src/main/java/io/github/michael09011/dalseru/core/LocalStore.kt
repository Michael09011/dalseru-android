package io.github.michael09011.dalseru.core
import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.room.*
import java.security.KeyStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

@Entity(tableName = "local_rows", indices = [Index("bucket")])
data class StoredRow(@PrimaryKey(autoGenerate = true) val id: Long = 0, val bucket: String, val kind: String, val payload: ByteArray, val createdAt: Long, val dueAt: Long? = null, val done: Boolean = false)
data class LocalRow(val id: Long, val kind: String, val text: String, val createdAt: Long, val dueAt: Long?, val done: Boolean)
@Dao interface LocalDao {
    @Query("SELECT * FROM local_rows WHERE bucket = :bucket ORDER BY id DESC LIMIT :limit") suspend fun list(bucket: String, limit: Int): List<StoredRow>
    @Insert suspend fun insert(row: StoredRow): Long
    @Query("UPDATE local_rows SET kind = :kind, payload = :payload WHERE id = :id AND bucket = 'memory'") suspend fun editMemory(id: Long, kind: String, payload: ByteArray)
    @Query("DELETE FROM local_rows WHERE id = :id AND bucket = 'memory'") suspend fun deleteMemory(id: Long)
    @Query("UPDATE local_rows SET done = 1 WHERE id = :id AND bucket = 'task'") suspend fun completeTask(id: Long)
    @Query("DELETE FROM local_rows") suspend fun clear()
}
@Database(entities = [StoredRow::class], version = 1, exportSchema = false)
abstract class AgentDatabase : RoomDatabase() { abstract fun dao(): LocalDao }

class LocalStore private constructor(context: Context) {
    private val settings = context.getSharedPreferences("local_agent_privacy", Context.MODE_PRIVATE)
    private val db = Room.databaseBuilder(context, AgentDatabase::class.java, "local-agent.db").build()
    private val dao get() = db.dao()
    var memoryEnabled: Boolean
        get() = settings.getBoolean("memory_enabled", false)
        set(value) { settings.edit().putBoolean("memory_enabled", value).apply() }

    suspend fun addMemory(kind: String, text: String): Long = withContext(Dispatchers.IO) {
        if (!memoryEnabled || text.isBlank()) return@withContext -1L
        val category = kind.trim().take(32)
        val clean = text.trim().take(16_384)
        db.withTransaction {
            dao.list("memory", 1000).firstOrNull {
                it.kind.equals(category, true) && decrypt(it).trim().equals(clean, true)
            }?.id ?: insert("memory", category, clean)
        }
    }
    suspend fun memories(query: String = ""): List<LocalRow> = rows("memory", 1000).filter { query.isBlank() || it.text.contains(query.trim(), true) || it.kind.contains(query.trim(), true) }
    suspend fun updateMemory(id: Long, kind: String, text: String): Unit = withContext(Dispatchers.IO) {
        if (memoryEnabled && text.isNotBlank()) dao.editMemory(id, kind.trim().take(32), seal("memory", text.trim().take(16_384)))
    }
    suspend fun deleteMemory(id: Long) = dao.deleteMemory(id)
    suspend fun addMessage(role: String, text: String): Long = withContext(Dispatchers.IO) { insert("message", if (role == "assistant") "assistant" else "user", text) }
    suspend fun messages(): List<LocalRow> = rows("message", 200).asReversed()
    suspend fun addTask(text: String, dueAt: Long? = null): Long = withContext(Dispatchers.IO) { insert("task", "task", text, dueAt) }
    suspend fun tasks(): List<LocalRow> = rows("task", 200)
    suspend fun completeTask(id: Long) = dao.completeTask(id)
    suspend fun addActivity(event: String, outcome: String): Long = withContext(Dispatchers.IO) { insert("activity", "agent", "${event.take(256)}\n${outcome.take(4096)}") }
    suspend fun activities(): List<LocalRow> = rows("activity", 200)
    suspend fun restoreRecords(items: List<Pair<String, LocalRow>>) = withContext(Dispatchers.IO) {
        db.withTransaction {
            val existing = items.map { it.first }.distinct().associateWith { bucket -> dao.list(bucket,1000).map { Triple(it.kind,it.createdAt,decrypt(it)) }.toMutableSet() }
            for ((bucket, row) in items) {
                if (existing.getValue(bucket).add(Triple(row.kind,row.createdAt,row.text)))
                    dao.insert(StoredRow(bucket=bucket,kind=row.kind,payload=seal(bucket,row.text),createdAt=row.createdAt,dueAt=row.dueAt,done=row.done))
            }
        }
    }
    suspend fun clear() = withContext(Dispatchers.IO) { dao.clear(); memoryEnabled = false }

    private suspend fun insert(bucket: String, kind: String, text: String, dueAt: Long? = null): Long {
        if (text.isBlank()) return -1L
        return dao.insert(StoredRow(bucket = bucket, kind = kind, payload = seal(bucket, text.take(16_384)), createdAt = System.currentTimeMillis(), dueAt = dueAt))
    }
    private suspend fun rows(bucket: String, limit: Int) = withContext(Dispatchers.IO) {
        dao.list(bucket, limit).map { LocalRow(it.id, it.kind, decrypt(it), it.createdAt, it.dueAt, it.done) }
    }
    private fun decrypt(row: StoredRow): String {
        require(row.payload.size >= 28)
        return Cipher.getInstance("AES/GCM/NoPadding").run {
            init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, row.payload, 0, 12))
            updateAAD(row.bucket.toByteArray(Charsets.UTF_8))
            doFinal(row.payload, 12, row.payload.size - 12).toString(Charsets.UTF_8)
        }
    }
    private fun seal(bucket: String, text: String): ByteArray = Cipher.getInstance("AES/GCM/NoPadding").run {
        init(Cipher.ENCRYPT_MODE, key()); require(iv.size == 12)
        updateAAD(bucket.toByteArray(Charsets.UTF_8))
        iv + doFinal(text.toByteArray(Charsets.UTF_8))
    }
    companion object {
        private const val ALIAS = "local_agent_room_v1"
        @Volatile private var instance: LocalStore? = null
        fun open(context: Context): LocalStore = instance ?: synchronized(this) {
            instance ?: LocalStore(context.applicationContext).also { instance = it }
        }
        @Synchronized private fun key(): SecretKey {
            val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
            return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run {
                init(KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256).setRandomizedEncryptionRequired(true).build())
                generateKey()
            }
        }
    }
}
