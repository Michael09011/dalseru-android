package io.github.michael09011.dalseru.inference

import android.app.ActivityManager
import android.content.Context
import android.net.Uri
import android.os.Debug
import android.os.PowerManager
import android.os.SystemClock
import android.provider.OpenableColumns
import com.google.ai.edge.litertlm.*
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private const val MIB = 1024L * 1024
private const val MAX_MODEL = 3L * 1024 * MIB
private val MODEL_MAGIC = "LITERTLM".toByteArray(Charsets.US_ASCII)
const val OFFICIAL_MODEL_ID = "gemma4-e2b"
private const val MODEL_SIZE = 2588147712L
private const val MODEL_SHA = "181938105e0eefd105961417e8da75903eacda102c4fce9ce90f50b97139a63c"
private const val MODEL_URL = "https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm/resolve/6e5c4f1e395deb959c494953478fa5cec4b8008f/gemma-4-E2B-it.litertlm"
data class InferenceConfig(val maxTokens: Int = 1024, val useGpu: Boolean = false, val maxMs: Long = 120_000)
data class InferenceStats(val backend: String, val elapsedMs: Long, val responseChars: Int, val processPssKiB: Long) {
    val charsPerSecond: Double get() = responseChars * 1000.0 / elapsedMs.coerceAtLeast(1)
}
class ModelStore(context: Context) {
    private val app = context.applicationContext
    private val folder = File(app.noBackupFilesDir, "models").apply { mkdirs() }
    fun list(): List<File> = folder.listFiles().orEmpty().filter { owns(it) }.sortedByDescending { it.lastModified() }
    fun delete(file: File): Boolean = owns(file) && file.delete()
    internal fun owns(file: File): Boolean = file.isFile && file.extension == "litertlm" && file.canonicalFile.parentFile == folder.canonicalFile && file.length() in 9..MAX_MODEL
    suspend fun import(uri: Uri): File = withContext(Dispatchers.IO) {
        require(uri.scheme == "content") { "파일 선택기에서 모델을 골라줘." }
        val meta = app.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
            ?.use { if (it.moveToFirst()) it.getString(0) to (if (it.isNull(1)) null else it.getLong(1)) else null }
        val name = (meta?.first ?: "model").substringBeforeLast('.').take(48).replace(Regex("[^a-zA-Z0-9가-힣_.-]"), "_").trim('.', '_').ifBlank { "model" }
        val id = UUID.randomUUID().toString()
        val input = app.contentResolver.openInputStream(uri) ?: throw IOException("모델 파일을 열 수 없어.")
        input.use { store(it, "$name-${id.take(8)}.litertlm", meta?.second?.takeIf { n -> n >= 0 }, null) }
    }
    suspend fun downloadOfficial(allowed: () -> Boolean, progress: (Int) -> Unit): File = withContext(Dispatchers.IO) {
        check(allowed()) { "설정에서 모델 다운로드를 허용해줘." }
        val allowedHosts = setOf("huggingface.co","us.aws.cdn.hf.co","cdn-lfs.huggingface.co","cdn-lfs-us-1.huggingface.co","cdn-lfs-eu-1.huggingface.co","cas-bridge.xethub.hf.co","cas-bridge.xethub.huggingface.co")
        var url = URL(MODEL_URL)
        check(folder.usableSpace >= MODEL_SIZE + 64 * MIB) { "저장 공간이 부족해." }
        repeat(6) {
            check(allowed() && url.protocol == "https" && url.host in allowedHosts && url.userInfo == null && url.port in setOf(-1,443))
            val c = (url.openConnection() as HttpURLConnection).apply { instanceFollowRedirects=false; connectTimeout=15_000; readTimeout=20_000 }
            try {
                when (val code = c.responseCode) {
                    200 -> return@withContext c.inputStream.use { store(it, "gemma-4-E2B-it.litertlm", MODEL_SIZE, MODEL_SHA, allowed, progress) }
                    301,302,303,307,308 -> url = URL(url,c.getHeaderField("Location") ?: error("다운로드 위치가 없어."))
                    else -> throw IOException("모델 서버 응답: HTTP $code")
                }
            } finally { c.disconnect() }
        }
        error("다운로드 연결이 너무 많이 이동했어.")
    }
    private suspend fun store(input: java.io.InputStream, name: String, size: Long?, sha: String?, allowed: () -> Boolean = {true}, progress: (Int) -> Unit = {}): File {
        if (size != null) require(size in 9..MAX_MODEL && folder.usableSpace >= size + 64 * MIB) { "모델 크기 또는 저장 공간 한도를 확인해줘." }
        val target = File(folder, name)
        val temp = File(folder, "${UUID.randomUUID()}.part")
        val digest = MessageDigest.getInstance("SHA-256")
        try {
            val src = input.buffered()
            val head = ByteArray(MODEL_MAGIC.size)
            for (i in head.indices) { val b = src.read(); require(b >= 0); head[i] = b.toByte() }
            require(head.contentEquals(MODEL_MAGIC)) { "LiteRT-LM 모델 파일이 아니야." }
            var total = head.size.toLong()
            var pct = -1
            temp.outputStream().buffered().use { out ->
                out.write(head); digest.update(head)
                val buf = ByteArray(128 * 1024)
                while (true) {
                    currentCoroutineContext().ensureActive()
                    check(allowed()) { "네트워크 권한이 꺼졌어." }
                    val n = src.read(buf); if (n < 0) break
                    total += n
                    require(total <= (size ?: MAX_MODEL) && folder.usableSpace >= 64 * MIB) { "모델 크기 또는 저장 공간 한도를 넘었어." }
                    out.write(buf,0,n); digest.update(buf,0,n)
                    if (size != null) { val next = (100 * total / size).toInt(); if (next != pct) { pct=next; progress(next) } }
                }
            }
            require(total > head.size && (size == null || total == size)) { "모델 파일이 잘렸어." }
            require(sha == null || digest.digest().joinToString("") { "%02x".format(it) } == sha) { "SHA-256이 일치하지 않아." }
            currentCoroutineContext().ensureActive()
            if (!temp.renameTo(target)) throw IOException("모델 저장을 마칠 수 없어.")
            return target
        } finally { temp.delete() }
    }
}
class LocalInference(context: Context) {
    private val app = context.applicationContext
    val models = ModelStore(app)
    private val lock = Mutex()
    private val active = AtomicReference<Job?>(null)
    private val _stats = MutableStateFlow<InferenceStats?>(null)
    val stats = _stats.asStateFlow()
    fun cancel() { active.get()?.cancel(CancellationException("추론 중단")) }
    suspend fun close() { cancel(); lock.withLock { } }
    suspend fun <T> exclusively(model: File, task: suspend () -> T): T {
        require(models.owns(model))
        check(lock.tryLock()) { "이미 추론 중이야." }
        try {
            active.set(currentCoroutineContext().job)
            val memory=ActivityManager.MemoryInfo().also { app.getSystemService(ActivityManager::class.java).getMemoryInfo(it) }
            val pm=app.getSystemService(PowerManager::class.java)
            check(!memory.lowMemory && memory.availMem > model.length() + 256 * MIB) { "가용 메모리가 부족해. 작은 모델을 선택해줘." }
            check(android.os.Build.VERSION.SDK_INT < 29 || pm.currentThermalStatus < PowerManager.THERMAL_STATUS_SEVERE) { "기기가 뜨거워서 추론하지 않았어." }
            return task()
        } finally { active.set(null); lock.unlock() }
    }
    fun stream(prompt: String, model: File, config: InferenceConfig = InferenceConfig()): Flow<String> = channelFlow {
        require(prompt.isNotBlank() && prompt.length <= 6000) { "입력은 6,000자 이하로 작성해줘." }
        require(config.maxTokens in 256..4096)
        check(lock.tryLock()) { "이미 추론 중이야." }
        try {
            active.set(currentCoroutineContext().job); _stats.value = null
            require(models.owns(model)) { "먼저 모델을 가져와줘." }
            val memory = ActivityManager.MemoryInfo().also { app.getSystemService(ActivityManager::class.java).getMemoryInfo(it) }
            check(!memory.lowMemory && memory.availMem > model.length() + 256 * MIB) { "가용 메모리가 부족해. 작은 모델을 선택해줘." }
            val power = app.getSystemService(PowerManager::class.java)
            fun hot() = android.os.Build.VERSION.SDK_INT >= 29 && power.currentThermalStatus >= PowerManager.THERMAL_STATUS_SEVERE
            check(!hot()) { "기기가 뜨거워서 추론하지 않았어." }
            withTimeout(config.maxMs) {
                var chars = 0
                var gpuFailure: Exception? = null
                val started = SystemClock.elapsedRealtime()
                for (gpu in if (config.useGpu) listOf(true,false) else listOf(false)) {
                    try {
                        Engine(EngineConfig(modelPath=model.absolutePath,backend=if (gpu) Backend.GPU() else Backend.CPU(threadCount=2),maxNumTokens=config.maxTokens,cacheDir=":nocache")).use { engine ->
                            engine.initialize()
                            currentCoroutineContext().ensureActive()
                            engine.createConversation(ConversationConfig(automaticToolCalling=false)).use { conv ->
                                try {
                                    conv.sendMessageAsync(prompt,maxOutputToken=(config.maxTokens/3).coerceIn(32,384)).collect { msg ->
                                        if (hot()) throw IOException("과열로 추론을 중단했어.")
                                        val part=msg.toString(); if (part.isNotEmpty()) { chars += part.length; send(part) }
                                    }
                                } finally { if (conv.isAlive) runCatching { conv.cancelProcess() } }
                            }
                        }
                        _stats.value=InferenceStats(if (gpu) "GPU" else "CPU",SystemClock.elapsedRealtime()-started,chars,Debug.getPss())
                        break
                    } catch(e: CancellationException) { throw e }
                    catch(e: Exception) { if (gpu && chars==0 && !hot()) gpuFailure=e else { gpuFailure?.let { e.addSuppressed(it) }; throw e } }
                }
            }
        } finally { active.set(null); lock.unlock() }
    }.flowOn(Dispatchers.IO)
}
