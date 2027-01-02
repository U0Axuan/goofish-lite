package io.github.u0axuan.goofishlite.ui.screens
import io.github.u0axuan.goofishlite.ui.localized
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.widthIn

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import io.github.u0axuan.goofishlite.data.model.saleCents
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import io.github.u0axuan.goofishlite.data.model.PublishAddress
import io.github.u0axuan.goofishlite.data.model.PublishImageInput
import io.github.u0axuan.goofishlite.data.model.PublishLocation
import io.github.u0axuan.goofishlite.data.repository.GoofishRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.ByteArrayOutputStream
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

@Composable
fun PublishScreen(repository: GoofishRepository, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    val savedDraft = remember { repository.local.publishDraft() }
    var title by remember { mutableStateOf(savedDraft.optString("title")) }
    var description by remember { mutableStateOf(savedDraft.optString("description")) }
    var price by remember { mutableStateOf(savedDraft.optString("price")) }
    var originalPrice by remember { mutableStateOf(savedDraft.optString("originalPrice")) }
    var freeShipping by remember { mutableStateOf(savedDraft.optBoolean("freeShipping", true)) }
    var pickupOnly by remember { mutableStateOf(savedDraft.optBoolean("pickupOnly", false)) }
    var photos by remember { mutableStateOf<List<ListingPhoto>>(emptyList()) }
    val images = remember(photos) { photos.mapIndexed { index, photo ->
        photo.input.copy(fileName = "goofish_${index + 1}.jpg")
    } }
    var address by remember { mutableStateOf<PublishAddress?>(null) }
    var addressLoading by remember { mutableStateOf(false) }
    var publishing by remember { mutableStateOf(false) }
    var selectingImages by remember { mutableStateOf(false) }
    var confirmVisible by remember { mutableStateOf(false) }
    var successUrl by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }

    LaunchedEffect(title, description, price, originalPrice, freeShipping, pickupOnly) {
        repository.local.savePublishDraft(title, description, price, originalPrice, freeShipping, pickupOnly)
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        if (result.values.any { it }) {
            scope.launch {
                addressLoading = true
                error = ""
                runCatching {
                    val location = resolveDeviceLocation(context)
                    repository.api.resolvePublishAddress(PublishLocation(location.longitude, location.latitude))
                }.onSuccess { address = it }
                    .onFailure { error = it.message ?: localized("获取发布地址失败。","Cannot load address.") }
                addressLoading = false
            }
        } else error = localized("需要位置权限才能查询闲鱼常用发布地址；你也可以先在官方闲鱼 App 设置常用地址。","Location permission is needed to find your selling address.")
    }

    fun loadPublishAddress() {
        val permissions = arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION)
        val granted = permissions.any { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }
        if (!granted) {
            permissionLauncher.launch(permissions)
            return
        }
        scope.launch {
            addressLoading = true
            error = ""
            runCatching {
                val location = resolveDeviceLocation(context)
                repository.api.resolvePublishAddress(PublishLocation(location.longitude, location.latitude))
            }.onSuccess { address = it }
                .onFailure { error = it.message ?: localized("获取发布地址失败。","Cannot load address.") }
            addressLoading = false
        }
    }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(9)) { uris ->
        if (uris.isNotEmpty()) {
            val additions = uris.distinct().filterNot { uri -> photos.any { it.source == uri } }
            if (additions.isEmpty()) error = localized("这些图片已添加。","Already added.")
            else if (photos.size + additions.size > 9) {
                error = localized("最多 9 张，还可添加 ${9 - photos.size} 张。","Up to ${9 - photos.size} more photos.")
            } else {
                selectingImages = true
                error = ""
                scope.launch {
                    try {
                        val decoded = readPublishImages(context, additions)
                        check(decoded.size == additions.size)
                        photos = photos + additions.zip(decoded, ::ListingPhoto)
                    } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                    catch (_: Exception) {
                        error = localized("新图片读取失败，原图片未变。请重新选择。","Could not read new photos. Existing photos retained.")
                    } finally { selectingImages = false }
                }
            }
        }
    }
    Dialog(
        onDismissRequest = { if (!publishing) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth().imePadding().padding(horizontal = 12.dp).heightIn(max = 820.dp),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(localized("发布闲置","Sell"), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    TextButton(onClick = onDismiss, enabled = !publishing) { Text(localized("关闭","Close")) }
                }
                Text(localized("商品信息将直接提交到你的闲鱼账号。文字和价格草稿自动保存在本机；图片需在下次打开时重新选择。","Your listing goes directly to Goofish. Text and prices are saved locally."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(shape = MaterialTheme.shapes.medium,
                    enabled = !publishing,
                    value = title,
                    onValueChange = { title = it.take(60) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(localized("商品标题","Title")) },
                    supportingText = { Text("${title.length}/60") },
                    singleLine = true
                )
                OutlinedTextField(shape = MaterialTheme.shapes.medium,
                    enabled = !publishing,
                    value = description,
                    onValueChange = { description = it.take(2000) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(localized("商品描述","Description")) },
                    minLines = 3,
                    maxLines = 6
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(shape = MaterialTheme.shapes.medium,
                        enabled = !publishing,
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal),
                        isError = price.isNotBlank() && saleCents(price) == null,
                        value = price,
                        onValueChange = { value -> price = value },
                        modifier = Modifier.weight(1f),
                        label = { Text(localized("售价（元）","Price (CNY)")) },
                        singleLine = true
                    )
                    OutlinedTextField(shape = MaterialTheme.shapes.medium,
                        enabled = !publishing,
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal),
                        isError = originalPrice.isNotBlank() && saleCents(originalPrice) == null,
                        value = originalPrice,
                        onValueChange = { value -> originalPrice = value },
                        modifier = Modifier.weight(1f),
                        label = { Text(localized("原价（选填）","Original price (optional)")) },
                        singleLine = true
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(shape = MaterialTheme.shapes.medium, onClick = {
                        imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }, enabled = !selectingImages && !publishing && photos.size < 9) { Text(if (photos.isEmpty()) localized("选择商品图片","Choose photos") else localized("追加图片","Add photos")) }
                    Spacer(Modifier.weight(1f))
                    Text("${images.size}/9", style = MaterialTheme.typography.labelMedium)
                }
                if (selectingImages) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                PhotoEditor(photos, !selectingImages && !publishing) { photos = it }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(enabled = !publishing, checked = freeShipping, onCheckedChange = {
                        freeShipping = it
                        if (it) pickupOnly = false
                    })
                    Text(localized("包邮","Free shipping"))
                    Spacer(Modifier.weight(1f))
                    Checkbox(enabled = !publishing, checked = pickupOnly, onCheckedChange = {
                        pickupOnly = it
                        if (it) freeShipping = false
                    })
                    Text(localized("仅自提","Pickup only"))
                }
                OutlinedButton(shape = MaterialTheme.shapes.medium, onClick = { loadPublishAddress() }, modifier = Modifier.fillMaxWidth(), enabled = !addressLoading && !publishing) {
                    if (addressLoading) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    else Text(if (address == null) localized("获取闲鱼发布地址","Get selling address") else localized("重新获取发布地址","Refresh address"))
                }
                if (address != null) {
                    Text(localized("发布地址：${address!!.displayName}","Address: ${address!!.displayName}"), style = MaterialTheme.typography.bodyMedium)
                } else {
                    Text(localized("需要定位权限查询闲鱼账号可用的常用地址。应用不会保存或上传你的实时坐标到自有服务器。","Location permission is needed for your saved addresses."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                Button(shape = MaterialTheme.shapes.medium,
                    onClick = {
                        error = validatePublishForm(title, description, price, originalPrice, images, address)
                        if (error.isBlank()) confirmVisible = true
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !publishing && !selectingImages && !addressLoading
                ) { Text(if (publishing) localized("正在发布…","Publishing…") else localized("预览并确认","Review listing")) }
            }
        }
    }

    if (confirmVisible) {
        AlertDialog(
            onDismissRequest = { confirmVisible = false },
            title = { Text(localized("确认发布闲置？","Publish item?")) },
            text = {
                ListingPreview(title, description, price, originalPrice, photos, address?.displayName.orEmpty(), freeShipping, pickupOnly)
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmVisible = false
                    scope.launch {
                        publishing = true
                        error = ""
                        runCatching {
                            repository.api.publishItem(
                                title = title.trim(),
                                description = description.trim(),
                                priceCents = requireNotNull(saleCents(price)),
                                originalCents = saleCents(originalPrice),
                                freeShipping = freeShipping,
                                pickupOnly = pickupOnly,
                                images = images,
                                address = address!!
                            )
                        }.onSuccess {
                            successUrl = it.itemUrl
                            repository.local.clearPublishDraft()
                        }
                            .onFailure { error = (it.message ?: localized("发布失败。","Publish failed.")) + localized(" 如无法确认是否提交成功，请先到官方闲鱼 App 核对，不要立即重复发布。"," Check the official app before retrying.") }
                        publishing = false
                    }
                }, enabled = !publishing) { Text(localized("提交发布","Publish")) }
            },
            dismissButton = { TextButton(onClick = { confirmVisible = false }) { Text(localized("再检查一下","Review")) } }
        )
    }

    if (successUrl.isNotBlank()) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(localized("发布成功","Published")) },
            text = { Text(localized("闲鱼已返回新商品链接。建议打开官方闲鱼 App 核对商品展示和交易设置。","Open the returned link to verify your listing.")) },
            confirmButton = {
                TextButton(onClick = {
                    runCatching { uriHandler.openUri(successUrl) }
                    onDismiss()
                }) { Text(localized("查看商品","View item")) }
            },
            dismissButton = { TextButton(onClick = onDismiss) { Text(localized("完成","Done")) } }
        )
    }
}

private fun validatePublishForm(
    title: String,
    description: String,
    price: String,
    originalPrice: String,
    images: List<PublishImageInput>,
    address: PublishAddress?
): String = when {
    title.isBlank() -> localized("请填写商品标题。","Enter a title.")
    description.isBlank() -> localized("请填写商品描述。","Enter a description.")
    saleCents(price) == null -> localized("售价须大于零，最多两位小数，含小数点共 9 位以内。","Enter a positive price, max 9 characters and 2 decimals.")
    originalPrice.isNotBlank() && (saleCents(originalPrice) ?: 0L) < requireNotNull(saleCents(price)) -> localized("原价必须是有效数字，且不低于售价。","Original price must be at least the selling price.")
    images.isEmpty() -> localized("请至少选择一张商品图片。","Choose at least one image.")
    address == null -> localized("请先获取并确认闲鱼发布地址。","Confirm the address first.")
    else -> ""
}

internal suspend fun readPublishImages(context: Context, uris: List<Uri>): List<PublishImageInput> = withContext(Dispatchers.IO) {
    uris.take(9).mapIndexed { index, uri ->
        val source = android.graphics.ImageDecoder.createSource(context.contentResolver, uri)
        val bitmap = android.graphics.ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            decoder.allocator = android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE
            val w = info.size.width
            val h = info.size.height
            val edge = maxOf(w,h)
            if (edge > 1600) decoder.setTargetSize((w * 1600L / edge).toInt().coerceAtLeast(1),
                (h * 1600L / edge).toInt().coerceAtLeast(1))
        }
        val maxEdge = maxOf(bitmap.width, bitmap.height)
        val scaled = if (maxEdge > 1600) {
            val ratio = 1600f / maxEdge
            Bitmap.createScaledBitmap(bitmap, (bitmap.width * ratio).toInt(), (bitmap.height * ratio).toInt(), true).also {
                if (it !== bitmap) bitmap.recycle()
            }
        } else bitmap
        val output = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 88, output)
        val bytes = output.toByteArray()
        val width = scaled.width
        val height = scaled.height
        scaled.recycle()
        if (bytes.isEmpty()) throw IllegalStateException(localized("图片压缩失败，请换一张图片。","Compression failed. Try another image."))
        PublishImageInput(bytes, "goofish_${index + 1}.jpg", "image/jpeg", width, height)
    }
}

@SuppressLint("MissingPermission")
private suspend fun resolveDeviceLocation(context: Context): Location = withContext(Dispatchers.Main.immediate) {
    val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    val providers = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER)
    val lastKnown = providers.mapNotNull { provider -> runCatching { manager.getLastKnownLocation(provider) }.getOrNull() }
        .maxByOrNull { it.time }
    if (lastKnown != null && System.currentTimeMillis() - lastKnown.time < 15 * 60 * 1000L) return@withContext lastKnown

    withTimeoutOrNull(12_000) {
        suspendCancellableCoroutine { continuation ->
            val listener = object : LocationListener {
                override fun onLocationChanged(location: Location) {
                    if (continuation.isActive) continuation.resume(location)
                    runCatching { manager.removeUpdates(this) }
                }
                @Suppress("DEPRECATION")
                override fun onStatusChanged(provider: String?, status: Int, extras: android.os.Bundle?) = Unit
                override fun onProviderEnabled(provider: String) = Unit
                override fun onProviderDisabled(provider: String) = Unit
            }
            continuation.invokeOnCancellation { runCatching { manager.removeUpdates(listener) } }
            var requested = false
            providers.forEach { provider ->
                runCatching {
                    if (manager.isProviderEnabled(provider)) {
                        manager.requestLocationUpdates(provider, 0L, 0f, listener, Looper.getMainLooper())
                        requested = true
                    }
                }
            }
            if (!requested && continuation.isActive) continuation.resumeWithException(IllegalStateException(localized("设备定位不可用，请开启系统定位服务。","Turn on location services.")))
        }
    } ?: throw IllegalStateException(localized("获取定位超时，请确认系统定位已开启后重试。","Location timed out. Try again."))
}


data class ListingPhoto(val source: Uri, val input: PublishImageInput)

@Composable
fun PhotoEditor(photos: List<ListingPhoto>, enabled: Boolean, update: (List<ListingPhoto>) -> Unit) {
    if (photos.isEmpty()) return
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        photos.forEachIndexed { index, photo ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                AsyncImage(model = photo.input.bytes, contentDescription = localized("商品图片","Photo ") + (index + 1),
                    modifier = Modifier.size(104.dp).clip(MaterialTheme.shapes.medium))
                TextButton(enabled = enabled && index > 0, onClick = {
                    update(listOf(photo) + photos.filterIndexed { i, _ -> i != index })
                }) { Text(if (index == 0) localized("封面","Cover") else localized("设为封面","Set cover")) }
                TextButton(enabled = enabled, onClick = {
                    update(photos.filterIndexed { i, _ -> i != index })
                }) { Text(localized("移除","Remove")) }
            }
        }
    }
}

@Composable
fun ListingPreview(title: String, description: String, price: String, original: String, photos: List<ListingPhoto>,
                   address: String, freeShipping: Boolean, pickupOnly: Boolean) {
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title.trim(), style = MaterialTheme.typography.titleMedium)
        Text("¥" + price.trim(), style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
        if (original.isNotBlank()) Text(localized("原价 ¥","Original ¥") + original.trim())
        Text(when {
            pickupOnly -> localized("仅自提","Pickup only")
            freeShipping -> localized("包邮","Free shipping")
            else -> localized("不包邮","Shipping extra")
        })
        Text(address)
        Text(localized("图片 ${photos.size} 张 · 首张为封面","Photos: ${photos.size} · First is cover"), style = MaterialTheme.typography.labelMedium)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            photos.forEach { photo ->
                AsyncImage(photo.input.bytes, localized("待发布图片","Photo"), Modifier.size(100.dp).clip(MaterialTheme.shapes.medium))
            }
        }
        Text(description.trim())
        Text(localized("点「提交发布」后商品将提交到闲鱼。","Publishing submits this listing to Goofish."), style = MaterialTheme.typography.bodySmall)
    }
}
