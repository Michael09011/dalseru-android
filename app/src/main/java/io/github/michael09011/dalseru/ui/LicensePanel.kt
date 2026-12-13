package io.github.michael09011.dalseru.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.michael09011.dalseru.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal const val NOTICE_PAGE_CHARS = 7000
internal fun paginateNotice(text:String, size:Int=NOTICE_PAGE_CHARS):List<String> {
    require(size>=2)
    if(text.isEmpty()) return listOf("")
    val out=mutableListOf<String>()
    var start=0
    while(start<text.length) {
        var end=(start+size).coerceAtMost(text.length)
        if(end<text.length && Character.isHighSurrogate(text[end-1]) && Character.isLowSurrogate(text[end])) end--
        out+=text.substring(start,end)
        start=end
    }
    return out
}
private data class Document(val name:String,val file:String)
private val documents=listOf(
    Document("전체 고지 / Third-party notices","THIRD_PARTY_NOTICES.txt"),
    Document("전체 의존성 / Resolved dependencies","DEPENDENCIES.txt"),
    Document("LiteRT-LM 0.16.1 — Native third-party notice","LiteRT-LM-0.16.1-THIRD-PARTY-NOTICE.txt"),
    Document("LiteRT-LM 0.16.1 — LICENSE","LiteRT-LM-0.16.1-LICENSE.txt"),
    Document("javax.annotation-api 1.3.2 — LICENSE","javax.annotation-api-1.3.2-LICENSE.txt"),
    Document("kXML2 2.3.0 — LICENSE","kxml2-2.3.0-LICENSE.txt"),
    Document("Reactive Streams 1.0.4 — MIT-0","reactive-streams-1.0.4-LICENSE.txt"),
    Document("Apache License 2.0","Apache-2.0.txt")
)
@Composable
internal fun LicensePanel(onDismiss:()->Unit) {
    val ctx=LocalContext.current
    var selected by remember { mutableStateOf<Document?>(null) }
    var pages by remember { mutableStateOf<List<String>?>(null) }
    var unavailable by remember { mutableStateOf(false) }
    var page by remember { mutableIntStateOf(0) }
    LaunchedEffect(selected) {
        page=0; pages=null; unavailable=false
        val doc=selected ?: return@LaunchedEffect
        try {
            pages=withContext(Dispatchers.IO) {
                ctx.assets.open("licenses/"+doc.file).bufferedReader(Charsets.UTF_8).use { reader ->
                    val buffer=CharArray(8192)
                    val text=StringBuilder()
                    while(true) {
                        val n=reader.read(buffer); if(n<0) break
                        check(text.length+n<=4_000_000)
                        text.append(buffer,0,n)
                    }
                    paginateNotice(text.toString())
                }
            }
        } catch(e:CancellationException) { throw e }
        catch(_:Exception) { unavailable=true }
    }
    Dialog(onDismissRequest={ if(selected==null) onDismiss() else selected=null },properties=DialogProperties(usePlatformDefaultWidth=false)) {
        Surface(color=MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxSize().safeDrawingPadding().padding(18.dp)) {
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                    Text(stringResource(R.string.open_source_licenses),style=MaterialTheme.typography.titleLarge)
                    TextButton(onClick={ if(selected==null) onDismiss() else selected=null }) {
                        Text(stringResource(if(selected==null) R.string.license_close else R.string.license_back))
                    }
                }
                val doc=selected
                if(doc==null) {
                    LazyColumn(verticalArrangement=Arrangement.spacedBy(10.dp)) { items(documents) { entry ->
                        OutlinedButton(onClick={ selected=entry },modifier=Modifier.fillMaxWidth()) { Text(entry.name) }
                    } }
                } else {
                    Text(doc.name,style=MaterialTheme.typography.titleMedium)
                    val localPages=pages
                    if(unavailable) Text(stringResource(R.string.license_unavailable))
                    else if(localPages==null) CircularProgressIndicator(Modifier.padding(12.dp))
                    else {
                        val current=page.coerceIn(0,localPages.lastIndex)
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                            TextButton(enabled=current>0,onClick={page=current-1}) { Text(stringResource(R.string.license_previous)) }
                            Text(stringResource(R.string.license_page,current+1,localPages.size))
                            TextButton(enabled=current<localPages.lastIndex,onClick={page=current+1}) { Text(stringResource(R.string.license_next)) }
                        }
                        key(current,doc.file) {
                            Text(localPages[current],Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                                fontFamily=FontFamily.Monospace,style=MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}
