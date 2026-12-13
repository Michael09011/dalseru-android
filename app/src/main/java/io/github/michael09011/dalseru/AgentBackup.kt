package io.github.michael09011.dalseru

import android.content.Context
import android.net.Uri
import io.github.michael09011.dalseru.core.*
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

object AgentBackup {
    private val magic="LAENC001".toByteArray()
    private const val MAX=12*1024*1024
    private fun cipher(mode:Int,pass:CharArray,salt:ByteArray,nonce:ByteArray):Cipher {
        val spec=PBEKeySpec(pass,salt,600_000,256)
        val key=try { SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded } finally { spec.clearPassword() }
        return try { Cipher.getInstance("AES/GCM/NoPadding").apply { init(mode, SecretKeySpec(key,"AES"), GCMParameterSpec(128,nonce)); updateAAD(magic) } } finally { key.fill(0) }
    }
    suspend fun save(c:Context,uri:Uri,key:CharArray):Unit=withContext(Dispatchers.IO) {
        require(uri.scheme=="content")
        val s=LocalStore.open(c)
        val data=JSONArray()
        for ((bucket, rows) in listOf("memory" to s.memories(),"message" to s.messages(),"task" to s.tasks(),"activity" to s.activities())) {
            rows.forEach { r -> data.put(JSONObject().put("bucket",bucket).put("kind",r.kind).put("text",r.text).put("created",r.createdAt)
                .put("due",r.dueAt ?: JSONObject.NULL).put("done",r.done)) }
        }
        val raw=data.toString().toByteArray()
        require(raw.size<=MAX-64) { "백업 크기가 한도를 넘었어." }
        val random=SecureRandom()
        val salt=ByteArray(16).also(random::nextBytes); val nonce=ByteArray(12).also(random::nextBytes)
        val encrypted=try { cipher(Cipher.ENCRYPT_MODE,key,salt,nonce).doFinal(raw) } finally { raw.fill(0) }
        val output=c.contentResolver.openOutputStream(uri,"wt") ?: error("백업 파일을 열 수 없어.")
        output.use { it.write(magic);it.write(salt);it.write(nonce);it.write(encrypted) }
        Unit
    }
    suspend fun restore(c:Context,uri:Uri,key:CharArray):Unit=withContext(Dispatchers.IO) {
        require(uri.scheme=="content")
        val input=c.contentResolver.openInputStream(uri) ?: error("백업 파일을 열 수 없어.")
        val bytes=input.use { src ->
            val out=java.io.ByteArrayOutputStream()
            val b=ByteArray(8192)
            while(true) { val n=src.read(b); if(n<0)break; require(out.size()+n<=MAX);out.write(b,0,n) }
            out.toByteArray()
        }
        require(bytes.size>=52 && bytes.copyOfRange(0,8).contentEquals(magic)) { "DALSERU 백업 파일이 아니야." }
        val raw = try { cipher(Cipher.DECRYPT_MODE,key,bytes.copyOfRange(8,24),bytes.copyOfRange(24,36)).doFinal(bytes,36,bytes.size-36) }
            catch (_:javax.crypto.AEADBadTagException) { error("백업 암호가 틀렸거나 파일이 손상됐어.") }
        val data=try { JSONArray(raw.toString(Charsets.UTF_8)) } finally { raw.fill(0) }
        require(data.length()<=1600)
        val rows=buildList {
            for (i in 0 until data.length()) {
                val row=data.getJSONObject(i); val bucket=row.getString("bucket"); val kind=row.getString("kind"); val text=row.getString("text")
                require(bucket in setOf("memory","message","task","activity") && kind.length<=32 && text.isNotBlank() && text.length<=16_384)
                if(bucket=="message") require(kind in setOf("user","assistant"))
                add(bucket to LocalRow(0,kind,text,row.getLong("created"),if(row.isNull("due"))null else row.getLong("due"), row.getBoolean("done")))
            }
        }
        LocalStore.open(c).restoreRecords(rows.sortedBy{it.second.createdAt})
    }
}
