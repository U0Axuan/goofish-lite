package io.github.u0axuan.goofishlite.ui.screens
import io.github.u0axuan.goofishlite.ui.localized

import android.content.Context
import androidx.compose.runtime.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.u0axuan.goofishlite.data.WatchWorker
import io.github.u0axuan.goofishlite.data.model.*
import kotlinx.coroutines.*

@Composable
fun PreferencesPanel(account:String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var enabled by remember(account) { mutableStateOf(WatchWorker.enabled(context,account)) }
    var monitor by remember(account, enabled) { mutableStateOf(WatchWorker.monitoring(context, account)) }
    var denied by remember { mutableStateOf(false) }
    fun enable() {
        if (!context.getSystemService(android.app.NotificationManager::class.java).areNotificationsEnabled()) {
            denied=true
            return
        }
        denied=false
        WatchWorker.schedule(context,account)
        enabled=true
    }
    val ask = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { if(it) enable() else denied=true }
    var license by remember { mutableStateOf("") }
    var sale by remember { mutableStateOf(false) }
    val prefs = remember { context.getSharedPreferences("sale_samples",0) }
    Card(Modifier.fillMaxWidth(),shape=MaterialTheme.shapes.large,
        colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
            Text(localized("订阅与成交记录","Alerts & sales"),style=MaterialTheme.typography.titleMedium)
            Text(localized("登录后可每小时轮查一组本机订阅，实际时间由系统调度。","When signed in, check one saved search per hour, subject to system scheduling."),style=MaterialTheme.typography.bodySmall)
            TextButton(enabled=account.isNotBlank(),onClick={
                if(enabled) { WatchWorker.schedule(context,"");enabled=false }
                else if(android.os.Build.VERSION.SDK_INT >= 33) ask.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                else enable()
            }) { Text(if(enabled) localized("关闭订阅提醒","Disable alerts") else localized("开启订阅提醒","Enable alerts")) }
            if (enabled) {
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Text(localized("监测本机收藏降价","Watch local price drops"), Modifier.weight(1f))
                    Switch(checked = monitor, onCheckedChange = {
                        WatchWorker.monitor(context, account, it)
                        monitor = it
                    })
                }
                Text(localized("每轮额外查询一件本机收藏的挂牌价。关闭订阅提醒或退出账号会清空提醒中心。","Checks one saved listing per cycle. Disabling alerts or signing out clears the inbox."), style = MaterialTheme.typography.bodySmall)
            }
            if(denied) Text(localized("请在系统设置中允许通知。","Allow notifications in system settings."))
            TextButton(onClick={sale=true}) { Text(localized("我的成交价统计","My sale prices")) }
            Text(localized("CC BY-NC-SA 4.0 · 署名、非商业性使用、相同方式共享。分享时请注明修改。协议不强制提供源码。","CC BY-NC-SA 4.0 · Credit the authors, use noncommercially, indicate changes and share alike. Source disclosure is not required."),style=MaterialTheme.typography.bodySmall)
            TextButton(onClick={license="LICENSE"}) { Text(localized("许可与源码","License & source")) }
        }
    }
    if(license.isNotEmpty()) {
        val page = remember(license) { context.assets.open(license).bufferedReader().use { it.readText() } }
        val uri = androidx.compose.ui.platform.LocalUriHandler.current
        AlertDialog(onDismissRequest={license=""},title={Text(localized("许可与源码","License & source"))},text={
            key(license) { Column(Modifier.verticalScroll(rememberScrollState())) {
                TextButton(onClick={uri.openUri("https://github.com/U0Axuan/goofish-lite/tree/v0.10.0")}) { Text(localized("查看对应源码","View source")) }
                TextButton(onClick={license="THIRD_PARTY_NOTICES.md"}) { Text(localized("第三方声明","Third-party notices")) }
                TextButton(onClick={license="Apache-2.0.txt"}) { Text("Apache 2.0") }
                Text("© 2026 U0Axuan & contributors")
                TextButton(onClick={uri.openUri("https://creativecommons.org/licenses/by-nc-sa/4.0/")}) { Text("CC BY-NC-SA 4.0") }
                Text(page,style=MaterialTheme.typography.bodySmall)
            } }
        },confirmButton={TextButton(onClick={license=""}) { Text(localized("关闭","Close")) }})
    }
    if(sale) {
        var raw by remember { mutableStateOf(prefs.getString("csv","").orEmpty()) }
        var note by remember { mutableStateOf("") }
        val pick = androidx.activity.compose.rememberLauncherForActivityResult(
            androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { uri ->
            if(uri!=null) scope.launch {
                runCatching { withContext(Dispatchers.IO) {
                    val data = checkNotNull(context.contentResolver.openInputStream(uri)).bufferedReader().use { it.readTextBounded() }
                    Receipts.parse(data)
                    data
                } }.onSuccess { raw=it; note="" }.onFailure { note=localized("文件格式不正确，请核对日期、型号和金额。","Check dates, models and amounts.") }
            }
        }
        val rows = remember(raw) { runCatching { Receipts.parse(raw) }.getOrNull() }
        AlertDialog(onDismissRequest={sale=false},title={Text(localized("我的成交价统计","My sale prices"))},text={
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(localized("仅统计自己导入的成交记录，不代表平台行情。请勿填写订单号或个人信息。每行示例：2026-01-01,型号,899.00","Your own records only, not market data. Omit order IDs and personal details. Example: 2026-01-01,Model,899.00"))
                TextButton(onClick={pick.launch(arrayOf("text/*","application/csv","application/vnd.ms-excel"))}) { Text(localized("导入 CSV（不含表头）","Import CSV without header")) }
                OutlinedTextField(raw,{raw=it.take(100000)},maxLines=4,label={Text(localized("日期,型号,成交价（元）","Date,model,price (CNY)"))})
                if(raw.isNotBlank() && rows==null) Text(localized("请检查格式，限 1000 条。","Check formatting. Maximum 1,000 rows."))
                if(note.isNotBlank()) Text(note)
                rows?.groupBy { it.model }?.forEach { (name,list) ->
                    Text(name + " · " + list.size + localized(" 笔 · 中位价 "," sales · median ") + Receipts.median(list))
                }
                TextButton(onClick={raw="";note=""}) { Text(localized("清空草稿","Clear draft")) }
            }
        },confirmButton={TextButton(enabled=rows!=null || raw.isEmpty(),onClick={
            prefs.edit().putString("csv",raw).apply()
            sale=false
        }) { Text(localized("覆盖保存到本机","Replace local data")) }},dismissButton={TextButton(onClick={sale=false}) { Text(localized("取消","Cancel")) }})
    }
}
private fun java.io.Reader.readTextBounded():String {
    val buffer = CharArray(100001)
    var count = 0
    while (count < buffer.size) {
        val n = read(buffer,count,buffer.size-count)
        if(n<0) break
        count += n
    }
    require(count < buffer.size)
    return String(buffer,0,count)
}
