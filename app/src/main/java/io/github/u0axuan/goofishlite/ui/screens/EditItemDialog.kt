package io.github.u0axuan.goofishlite.ui.screens
import io.github.u0axuan.goofishlite.ui.localized

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import io.github.u0axuan.goofishlite.data.model.EditItemDraft
import io.github.u0axuan.goofishlite.data.repository.GoofishRepository
import kotlinx.coroutines.launch

@Composable
fun EditItemDialog(
    repository: GoofishRepository,
    draft: EditItemDraft,
    onDismiss: () -> Unit,
    onSaved: () -> Unit
) {
    var title by remember(draft.itemId) { mutableStateOf(draft.title) }
    var description by remember(draft.itemId) { mutableStateOf(draft.description) }
    var price by remember(draft.itemId) { mutableStateOf(draft.price) }
    var confirming by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    if (!confirming) {
        AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text(localized("编辑商品","Edit listing")) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 480.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(shape = MaterialTheme.shapes.medium,
                    value = title,
                    onValueChange = { title = it.take(60) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(localized("商品标题","Title")) },
                    supportingText = { Text("${title.length}/60") },
                    singleLine = true,
                    enabled = !saving
                )
                OutlinedTextField(shape = MaterialTheme.shapes.medium,
                    value = description,
                    onValueChange = { description = it.take(2000) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(localized("商品描述","Description")) },
                    minLines = 3,
                    maxLines = 6,
                    enabled = !saving
                )
                OutlinedTextField(shape = MaterialTheme.shapes.medium,
                    value = price,
                    onValueChange = { price = it.filter { char -> char.isDigit() || char == '.' }.take(9) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(localized("售价（元）","Price (CNY)")) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    enabled = !saving
                )
                Text(
                    localized("原图、商品分类、属性、发布地址和运费设置会从闲鱼编辑详情中完整保留；本版只修改标题、描述和售价。","Images, category, attributes, address and delivery settings will be retained."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (draft.originalPrice.isNotBlank()) {
                    Text(localized("原价参考：¥${draft.originalPrice}","Original price: ¥${draft.originalPrice}"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (draft.imageUrls.isNotEmpty()) {
                    Text(localized("已保留 ${draft.imageUrls.size} 张原商品图片","Keeping ${draft.imageUrls.size} original photos"), style = MaterialTheme.typography.labelMedium)
                }
                if (error.isNotBlank()) {
                    Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    error = when {
                        title.isBlank() -> localized("请填写商品标题。","Enter a title.")
                        description.isBlank() -> localized("请填写商品描述。","Enter a description.")
                        price.toDoubleOrNull() == null || price.toDouble() <= 0.0 -> localized("请填写有效的售价。","Enter a valid price.")
                        else -> ""
                    }
                    if (error.isBlank()) confirming = true
                },
                enabled = !saving
            ) { Text(localized("检查并保存","Review and save")) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !saving) { Text(localized("取消","Cancel")) }
        }
        )
    }

    if (confirming) {
        AlertDialog(
            onDismissRequest = { if (!saving) confirming = false },
            title = { Text(localized("确认修改商品？","Update listing?")) },
            text = {
                Text(
                    localized("${title.trim()}\n售价：¥${price.trim()}\n\n确认后将直接修改闲鱼在售商品。若请求超时或结果不明确，请先到官方闲鱼 App 核对，不要连续重复提交。","${title.trim()}\nPrice: ¥${price.trim()}\nThis changes your live listing. Check the official app before retrying.")
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (saving) return@TextButton
                        scope.launch {
                            saving = true
                            error = ""
                            runCatching {
                                repository.api.updateItem(draft, title.trim(), description.trim(), price.toDouble())
                            }.onSuccess {
                                confirming = false
                                onSaved()
                                onDismiss()
                            }.onFailure {
                                error = it.message ?: localized("商品修改失败。请到官方闲鱼 App 核对当前状态后再决定是否重试。","Edit failed. Check the official app before retrying.")
                                confirming = false
                            }
                            saving = false
                        }
                    },
                    enabled = !saving
                ) {
                    if (saving) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp) else Text(localized("确认提交","Confirm"))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirming = false }, enabled = !saving) { Text(localized("返回检查","Review")) }
            }
        )
    }
}
