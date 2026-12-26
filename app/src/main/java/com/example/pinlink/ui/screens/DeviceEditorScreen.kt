package com.example.pinlink.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.example.pinlink.R
import com.example.pinlink.data.DeviceDef
import com.example.pinlink.data.DeviceKind
import com.example.pinlink.data.ModuleCategory
import com.example.pinlink.data.PinDef
import com.example.pinlink.data.PinOcrParser
import com.example.pinlink.data.PinType
import com.example.pinlink.ui.AppViewModel
import com.example.pinlink.ui.theme.pinTypeColor
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class EditPin(
    val id: String?,
    val name: String,
    val type: PinType,
    val note: String,
)

private data class OcrFeedback(
    val title: String,
    val message: String,
    val canUndo: Boolean = false,
    val previousPins: List<EditPin> = emptyList(),
)

private const val MAX_PIN_COUNT = 48

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeviceEditorScreen(
    viewModel: AppViewModel,
    kind: DeviceKind,
    deviceId: String,
    onBack: () -> Unit,
) {
    val existing = remember(deviceId) {
        if (deviceId == "new") null else viewModel.customDevice(deviceId)
    }
    val initialPins = remember(deviceId) {
        existing?.pins?.map { EditPin(it.id, it.name, it.type, it.note) }
            ?: listOf(EditPin(id = null, name = "", type = PinType.SIGNAL, note = ""))
    }
    val initialCategory = remember(deviceId) {
        existing?.category ?: ModuleCategory.OTHER
    }

    var name by remember(deviceId) { mutableStateOf(existing?.name ?: "") }
    var subtitle by remember(deviceId) { mutableStateOf(existing?.subtitle ?: "") }
    var badge by remember(deviceId) { mutableStateOf(existing?.badge ?: "") }
    var category by remember(deviceId) { mutableStateOf(initialCategory) }
    var pins by remember(deviceId) { mutableStateOf(initialPins) }
    var errorMessage by remember(deviceId) { mutableStateOf<String?>(null) }
    var attempted by remember(deviceId) { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var ocrBusy by remember(deviceId) { mutableStateOf(false) }
    var ocrFeedback by remember(deviceId) { mutableStateOf<OcrFeedback?>(null) }
    var pendingCameraFile by remember(deviceId) { mutableStateOf<File?>(null) }

    val scrollState = rememberScrollState()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    val applyOcrText: (String) -> Unit = { rawText ->
        val recognized = PinOcrParser.parse(rawText)
        val existingFilled = pins.filter { it.name.isNotBlank() }
        val merge = PinOcrParser.mergeRecognizedPins(
            existingNames = existingFilled.map { it.name },
            recognized = recognized,
            maxCount = MAX_PIN_COUNT,
        )
        if (recognized.isEmpty()) {
            val snippet = rawText.trim().replace(Regex("""\s+"""), " ").take(180)
            val detail = if (snippet.isNotEmpty()) "\n\n识别到的文字：$snippet" else ""
            ocrFeedback = OcrFeedback(
                title = "未识别到引脚",
                message = "没有从图片中识别到可用的引脚名称。请确保图片清晰、光线充足，并正对引脚丝印或引脚表拍摄。$detail",
            )
        } else if (merge.added.isEmpty()) {
            val reasons = buildList {
                if (merge.duplicateCount > 0) add("${merge.duplicateCount} 个已存在")
                if (merge.overflowCount > 0) add("${merge.overflowCount} 个超出 $MAX_PIN_COUNT 个上限")
            }
            ocrFeedback = OcrFeedback(
                title = "没有新增引脚",
                message = "识别到 ${recognized.size} 个引脚，但没有可添加的新引脚：${reasons.joinToString("、")}。",
            )
        } else {
            val previous = pins
            val addedPins = merge.added.map { EditPin(id = null, name = it.name, type = it.type, note = "") }
            pins = existingFilled + addedPins
            errorMessage = null
            val skipped = buildList {
                if (merge.duplicateCount > 0) add("${merge.duplicateCount} 个已存在")
                if (merge.overflowCount > 0) add("${merge.overflowCount} 个超出 $MAX_PIN_COUNT 个上限")
            }
            val preview = merge.added.take(10).joinToString("、") { "${it.name}（${it.type.label}）" }
            val list = if (merge.added.size > 10) {
                "$preview 等共 ${merge.added.size} 个引脚"
            } else {
                preview
            }
            val footer = if (skipped.isNotEmpty()) "\n\n已跳过：${skipped.joinToString("、")}。" else ""
            ocrFeedback = OcrFeedback(
                title = "已识别并添加 ${merge.added.size} 个引脚",
                message = "$list$footer\n\n请核对引脚名称与类型，可在下方列表继续修改。",
                canUndo = true,
                previousPins = previous,
            )
        }
    }

    val recognizeImage: (Uri, File?) -> Unit = { uri, tempFile ->
        ocrBusy = true
        scope.launch {
            val image = withContext(Dispatchers.IO) {
                try {
                    InputImage.fromFilePath(context, uri)
                } catch (e: Exception) {
                    null
                }
            }
            if (image == null) {
                ocrBusy = false
                tempFile?.delete()
                ocrFeedback = OcrFeedback(
                    title = "识别失败",
                    message = "无法读取该图片，请重新拍照或选择其他图片。",
                )
            } else {
                val recognizer = TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
                recognizer.process(image)
                    .addOnSuccessListener { result -> applyOcrText(result.text) }
                    .addOnFailureListener {
                        ocrFeedback = OcrFeedback(
                            title = "识别失败",
                            message = "图片识别失败，请检查图片是否清晰后重试。",
                        )
                    }
                    .addOnCompleteListener {
                        ocrBusy = false
                        recognizer.close()
                        tempFile?.delete()
                    }
            }
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        val file = pendingCameraFile
        pendingCameraFile = null
        if (success && file != null && file.exists()) {
            try {
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                recognizeImage(uri, file)
            } catch (e: Exception) {
                file.delete()
                ocrFeedback = OcrFeedback(
                    title = "识别失败",
                    message = "无法读取拍摄的照片，请重试。",
                )
            }
        } else {
            file?.delete()
        }
    }

    val pickImageLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) recognizeImage(uri, null)
    }

    val startCamera: () -> Unit = {
        val dir = File(context.cacheDir, "ocr").apply { mkdirs() }
        val file = File(dir, "ocr_${System.currentTimeMillis()}.jpg")
        try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            pendingCameraFile = file
            takePictureLauncher.launch(uri)
        } catch (e: Exception) {
            pendingCameraFile = null
            file.delete()
            ocrFeedback = OcrFeedback(
                title = "无法打开相机",
                message = "请确认设备已安装相机应用，或改用“相册识别”。",
            )
        }
    }

    val pickFromGallery: () -> Unit = {
        try {
            pickImageLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        } catch (e: Exception) {
            ocrFeedback = OcrFeedback(
                title = "无法打开相册",
                message = "请确认设备有可用的相册或文件选择器后重试。",
            )
        }
    }

    val isDirty = name != (existing?.name ?: "") ||
        subtitle != (existing?.subtitle ?: "") ||
        badge != (existing?.badge ?: "") ||
        (kind == DeviceKind.MODULE && category != initialCategory) ||
        pins != initialPins

    val handleBack = {
        if (isDirty) showDiscardDialog = true else onBack()
    }
    BackHandler(enabled = isDirty) { showDiscardDialog = true }

    val save: () -> Unit = submit@{
        attempted = true
        val trimmedName = name.trim()
        val cleanedPins = pins.map { it.copy(name = it.name.trim(), note = it.note.trim()) }
        val duplicateNames = cleanedPins
            .filter { it.name.isNotEmpty() }
            .groupBy { it.name.lowercase() }
            .filter { it.value.size > 1 }
            .keys
        val firstEmptyIndex = cleanedPins.indexOfFirst { it.name.isEmpty() }
        val error = when {
            trimmedName.isEmpty() -> "请填写器件名称。"
            cleanedPins.isEmpty() -> "至少添加 1 个引脚。"
            firstEmptyIndex >= 0 -> "第 ${firstEmptyIndex + 1} 个引脚还没有填写名称，请补全或删除该行。"
            duplicateNames.isNotEmpty() -> "引脚名称不能重复：${duplicateNames.joinToString("、")}。"
            cleanedPins.size > MAX_PIN_COUNT -> "引脚数量不能超过 $MAX_PIN_COUNT 个。"
            else -> null
        }
        if (error != null) {
            errorMessage = error
            scope.launch { scrollState.animateScrollTo(0) }
            return@submit
        }

        val finalId = existing?.id ?: buildString {
            append("custom-")
            append(if (kind == DeviceKind.CORE) "core-" else "module-")
            append(UUID.randomUUID())
        }
        val finalBadge = badge.trim().uppercase().ifEmpty { deriveBadge(trimmedName) }.take(4)
        val finalPins = cleanedPins.map { pin ->
            PinDef(
                id = pin.id ?: "pin-${UUID.randomUUID()}",
                name = pin.name,
                type = pin.type,
                group = "",
                note = pin.note,
            )
        }
        val device = DeviceDef(
            id = finalId,
            kind = kind,
            name = trimmedName,
            subtitle = subtitle.trim().ifEmpty { "自定义${kind.label}" },
            badge = finalBadge,
            pins = finalPins,
            category = if (kind == DeviceKind.MODULE) category else null,
            builtIn = false,
        )
        errorMessage = null
        viewModel.saveCustomDevice(device)
        onBack()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (existing == null) "新建${kind.label}" else "编辑${kind.label}",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { handleBack() }) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    TextButton(onClick = { save() }) {
                        Text("保存", fontWeight = FontWeight.Bold)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp),
        ) {
            Spacer(Modifier.height(6.dp))

            errorMessage?.let { message ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Warning,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }

            EditorSectionTitle(
                title = "基本信息",
                hint = "名称与标识会显示在器件卡片、连线视图和导出内容中。",
            )
            Spacer(Modifier.height(8.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = {
                            name = it.take(24)
                            if (errorMessage != null) errorMessage = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("名称") },
                        placeholder = {
                            Text(if (kind == DeviceKind.CORE) "例如：STM32F407 核心板" else "例如：光敏传感器模块")
                        },
                        singleLine = true,
                        isError = attempted && name.isBlank(),
                        shape = RoundedCornerShape(12.dp),
                        colors = editorFieldColors(),
                    )
                    OutlinedTextField(
                        value = subtitle,
                        onValueChange = { subtitle = it.take(40) },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("简介（可选）") },
                        placeholder = {
                            Text(if (kind == DeviceKind.CORE) "例如：Cortex-M4 · 3.3V" else "例如：3.3–5V · 模拟输出")
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = editorFieldColors(),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = badge,
                            onValueChange = { badge = it.uppercase().take(4) },
                            modifier = Modifier.weight(1f),
                            label = { Text("卡片标识（≤4 字符）") },
                            placeholder = { Text("留空自动生成") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = editorFieldColors(),
                        )
                    }
                    if (kind == DeviceKind.MODULE) {
                        Text(
                            text = "模块分类",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            ModuleCategory.entries.forEach { option ->
                                FilterChip(
                                    selected = category == option,
                                    onClick = { category = option },
                                    label = { Text(option.label) },
                                    shape = RoundedCornerShape(50),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                    ),
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(18.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    EditorSectionTitle(
                        title = "引脚定义",
                        hint = "名称会直接写入导出的 TXT，例如 PA0、VCC、TRIG。",
                    )
                }
                Spacer(Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Text(
                        text = "${pins.size} 个",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))

            OcrPinImportCard(
                busy = ocrBusy,
                onTakePhoto = startCamera,
                onPickGallery = pickFromGallery,
            )
            Spacer(Modifier.height(10.dp))

            pins.forEachIndexed { index, pin ->
                PinEditorCard(
                    index = index,
                    pin = pin,
                    attempted = attempted,
                    canRemove = pins.size > 1,
                    onChange = { updated ->
                        pins = pins.toMutableList().also { it[index] = updated }
                        if (errorMessage != null) errorMessage = null
                    },
                    onRemove = {
                        pins = pins.filterIndexed { i, _ -> i != index }
                        if (errorMessage != null) errorMessage = null
                    },
                )
                Spacer(Modifier.height(8.dp))
            }

            OutlinedButton(
                onClick = {
                    if (pins.size < MAX_PIN_COUNT) {
                        pins = pins + EditPin(id = null, name = "", type = PinType.SIGNAL, note = "")
                    }
                },
                enabled = pins.size < MAX_PIN_COUNT,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(vertical = 12.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text("添加引脚")
            }

            Spacer(Modifier.height(20.dp))
            Button(
                onClick = { save() },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                contentPadding = PaddingValues(vertical = 14.dp),
            ) {
                Text("保存${kind.label}", fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(28.dp))
        }
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = { Text("放弃修改？") },
            text = { Text("当前填写的内容尚未保存，返回后将丢失。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDiscardDialog = false
                        onBack()
                    },
                ) {
                    Text("放弃", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) {
                    Text("继续编辑")
                }
            },
        )
    }

    ocrFeedback?.let { feedback ->
        AlertDialog(
            onDismissRequest = { ocrFeedback = null },
            title = { Text(feedback.title) },
            text = { Text(feedback.message) },
            confirmButton = {
                TextButton(onClick = { ocrFeedback = null }) {
                    Text(if (feedback.canUndo) "完成" else "知道了")
                }
            },
            dismissButton = if (feedback.canUndo) {
                {
                    TextButton(
                        onClick = {
                            pins = feedback.previousPins
                            ocrFeedback = null
                        },
                    ) {
                        Text("撤销")
                    }
                }
            } else {
                null
            },
        )
    }
}

@Composable
private fun OcrPinImportCard(
    busy: Boolean,
    onTakePhoto: () -> Unit,
    onPickGallery: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Text(
                        text = "OCR",
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "OCR 识别引脚",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "拍下引脚丝印或引脚表，自动提取并添加到下方列表。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (busy) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "正在识别图片中的引脚…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = onTakePhoto,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_ocr_camera),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("拍照识别")
                    }
                    OutlinedButton(
                        onClick = onPickGallery,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_ocr_gallery),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("相册识别")
                    }
                }
            }
        }
    }
}

@Composable
private fun EditorSectionTitle(title: String, hint: String) {
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = hint,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun editorFieldColors() = OutlinedTextFieldDefaults.colors(
    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
    focusedContainerColor = MaterialTheme.colorScheme.surface,
)

@Composable
private fun PinEditorCard(
    index: Int,
    pin: EditPin,
    attempted: Boolean,
    canRemove: Boolean,
    onChange: (EditPin) -> Unit,
    onRemove: () -> Unit,
) {
    val blankError = attempted && pin.name.isBlank()
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .border(
                width = if (blankError) 1.5.dp else 1.dp,
                color = if (blankError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outlineVariant,
                shape = shape,
            )
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = (index + 1).toString(),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            OutlinedTextField(
                value = pin.name,
                onValueChange = { onChange(pin.copy(name = it.take(12))) },
                modifier = Modifier.weight(1f),
                label = { Text("引脚名称") },
                placeholder = { Text("如 VCC / TRIG / PA0") },
                singleLine = true,
                isError = blankError,
                shape = RoundedCornerShape(12.dp),
                colors = editorFieldColors(),
            )
            IconButton(onClick = onRemove, enabled = canRemove) {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = "删除第 ${index + 1} 个引脚",
                    tint = if (canRemove) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
                    },
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PinTypeSelector(
                selected = pin.type,
                onSelect = { onChange(pin.copy(type = it)) },
            )
            OutlinedTextField(
                value = pin.note,
                onValueChange = { onChange(pin.copy(note = it.take(24))) },
                modifier = Modifier.weight(1f),
                label = { Text("备注（可选）") },
                placeholder = { Text("如 5V 供电") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = editorFieldColors(),
            )
        }
    }
}

@Composable
private fun PinTypeSelector(
    selected: PinType,
    onSelect: (PinType) -> Unit,
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PinType.entries.forEach { type ->
            val active = type == selected
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (active) pinTypeColor(type) else Color.Transparent)
                    .clickable { onSelect(type) }
                    .padding(horizontal = 7.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = type.label,
                    color = if (active) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 11.sp,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Clip,
                )
            }
        }
    }
}

private fun deriveBadge(name: String): String {
    val ascii = name.filter { it.code < 128 && it.isLetterOrDigit() }.uppercase()
    if (ascii.isNotEmpty()) return ascii.take(4)
    val compact = name.filterNot { it.isWhitespace() }
    return compact.take(2).ifEmpty { "IC" }
}
