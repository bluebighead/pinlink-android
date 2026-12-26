package com.example.pinlink.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.pinlink.data.CORE_OWNER_ID
import com.example.pinlink.data.Connection
import com.example.pinlink.data.DeviceDef
import com.example.pinlink.data.ModuleInstance
import com.example.pinlink.data.PinDef
import com.example.pinlink.data.PinRef
import com.example.pinlink.data.ResolvedConnection
import com.example.pinlink.data.buildExportContent
import com.example.pinlink.data.defaultLabeled
import com.example.pinlink.data.resolveConnections
import com.example.pinlink.ui.AppViewModel
import com.example.pinlink.ui.SelectedPinUi
import com.example.pinlink.ui.components.DeviceBadge
import com.example.pinlink.ui.components.MessageEffect
import com.example.pinlink.ui.components.deviceAccent
import com.example.pinlink.ui.theme.CoreCardEnd
import com.example.pinlink.ui.theme.CoreCardStart
import com.example.pinlink.ui.theme.CoreTextPrimary
import com.example.pinlink.ui.theme.CoreTextSecondary
import com.example.pinlink.ui.theme.SelectedPinColor
import com.example.pinlink.ui.theme.pinTypeColor
import com.example.pinlink.ui.theme.wireColor
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class PendingExport(val filename: String, val content: String)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkspaceScreen(
    viewModel: AppViewModel,
    onBack: () -> Unit,
) {
    val state = viewModel.uiState
    val core = viewModel.coreDef()
    val instances = viewModel.moduleInstances()
    val connections = state.project.connections
    val resolvedConnections = if (core != null) {
        resolveConnections(connections, core, instances)
    } else {
        emptyList()
    }
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    var showResetDialog by remember { mutableStateOf(false) }
    var showExportSheet by remember { mutableStateOf(false) }
    var pendingExport by remember { mutableStateOf<PendingExport?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain"),
    ) { uri ->
        val pending = pendingExport
        if (uri != null && pending != null) {
            val result = runCatching {
                val stream = context.contentResolver.openOutputStream(uri)
                    ?: error("无法打开输出文件")
                stream.use { it.write(pending.content.toByteArray(Charsets.UTF_8)) }
            }
            viewModel.notify(
                if (result.isSuccess) "已保存：${pending.filename}" else "保存失败，请重试",
            )
        }
        pendingExport = null
    }

    MessageEffect(viewModel, snackbarHostState)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "连线工作台",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "返回",
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
        bottomBar = {
            if (core != null && instances.isNotEmpty()) {
                ExportBottomBar(
                    connectionCount = connections.size,
                    onExport = { showExportSheet = true },
                )
            }
        },
    ) { innerPadding ->
        if (core == null || instances.isEmpty()) {
            EmptyWorkspace(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                onBack = onBack,
            )
        } else {
            val corePinColors = resolvedConnections.associate {
                it.connection.coreRef() to wireColor(it.connection.colorIndex)
            }
            val modulePinColors = resolvedConnections.associate {
                it.connection.moduleRef() to wireColor(it.connection.colorIndex)
            }
            val selectedPinUi = viewModel.selectedPinUi()

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp),
            ) {
                Spacer(Modifier.height(6.dp))
                WiringHint(selected = selectedPinUi, onCancel = viewModel::clearSelection)
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "连接视图",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = "1 核心板 · ${instances.size} 模块 · ${connections.size} 连线",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(8.dp))
                WiringBoard(
                    core = core,
                    instances = instances,
                    connections = connections,
                    corePinColors = corePinColors,
                    modulePinColors = modulePinColors,
                    selectedPin = state.selectedPin,
                    onPinClick = viewModel::onPinClick,
                )
                Spacer(Modifier.height(18.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "连接清单",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = if (connections.isEmpty()) "连接结果会按顺序显示在这里" else "共 ${connections.size} 根 · 导出时按此顺序逐行输出",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (connections.isNotEmpty()) {
                        TextButton(onClick = { showResetDialog = true }) {
                            Text("清空", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                if (resolvedConnections.isEmpty()) {
                    EmptyConnectionsCard()
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        resolvedConnections.forEach { resolved ->
                            ConnectionRow(
                                resolved = resolved,
                                onDelete = { viewModel.removeConnection(resolved.connection) },
                            )
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    if (showResetDialog && core != null) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text("清空全部连线？") },
            text = { Text("将移除全部 ${connections.size} 根连线，核心板与模块选择会保留。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetDialog = false
                        viewModel.clearConnections()
                    },
                ) {
                    Text("清空", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text("取消")
                }
            },
        )
    }

    if (showExportSheet && core != null) {
        ExportSheet(
            core = core,
            instances = instances,
            connections = connections,
            onDismiss = { showExportSheet = false },
            onCopy = { content ->
                val clipboard = context.getSystemService(ClipboardManager::class.java)
                clipboard?.setPrimaryClip(ClipData.newPlainText("接线表", content))
                Toast.makeText(context, "已复制接线表文本", Toast.LENGTH_SHORT).show()
            },
            onSave = { content ->
                val timestamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.getDefault()).format(Date())
                val filename = "接线表_${sanitizeFileName(core.name)}_$timestamp.txt"
                pendingExport = PendingExport(filename, content)
                showExportSheet = false
                exportLauncher.launch(filename)
            },
        )
    }
}

private fun sanitizeFileName(raw: String): String {
    val cleaned = raw.replace(Regex("[\\\\/:*?\"<>|\\s]+"), "_").trim('_', '.')
    return cleaned.ifBlank { "wiring" }.take(20)
}

@Composable
private fun EmptyWorkspace(modifier: Modifier = Modifier, onBack: () -> Unit) {
    Column(
        modifier = modifier.padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = "还没有可连线的器件",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "请先返回选择 1 块核心板和至少 1 个模块。",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(18.dp))
        Button(onClick = onBack, shape = RoundedCornerShape(14.dp)) {
            Text("返回选择器件")
        }
    }
}

@Composable
private fun WiringHint(selected: SelectedPinUi?, onCancel: () -> Unit) {
    val containerColor = if (selected == null) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        SelectedPinColor.copy(alpha = 0.22f)
    }
    val borderColor = if (selected == null) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
    } else {
        SelectedPinColor.copy(alpha = 0.75f)
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 9.dp, bottom = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(
                        if (selected == null) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            pinTypeColor(selected.pin.type)
                        },
                    ),
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                if (selected == null) {
                    Text(
                        text = "点选引脚开始连接",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Text(
                        text = "① 点核心板引脚  →  ② 点模块引脚。已连接的引脚再点一次可改接。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.82f),
                    )
                } else {
                    Text(
                        text = "已选：${selected.pin.name}（${selected.pin.type.label}）",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    val noteSuffix = if (selected.pin.note.isNotBlank()) " · ${selected.pin.note}" else ""
                    Text(
                        text = "${selected.ownerLabel}$noteSuffix · 请点击${if (selected.isCore) "模块" else "核心板"}上的引脚",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (selected != null) {
                TextButton(
                    onClick = onCancel,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text("取消", color = MaterialTheme.colorScheme.onSurface)
                }
            }
        }
    }
}

@Composable
private fun WiringBoard(
    core: DeviceDef,
    instances: List<ModuleInstance>,
    connections: List<Connection>,
    corePinColors: Map<PinRef, Color>,
    modulePinColors: Map<PinRef, Color>,
    selectedPin: PinRef?,
    onPinClick: (PinRef) -> Unit,
) {
    var boardOrigin by remember { mutableStateOf(Offset.Zero) }
    var coreRightRoot by remember { mutableStateOf(0f) }
    val moduleLeftRoot = remember { mutableStateMapOf<String, Float>() }
    val pinCenters = remember { mutableStateMapOf<PinRef, Offset>() }
    val boardBackground = MaterialTheme.colorScheme.surfaceContainerHigh
    val dotColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.30f)

    val onPinPositioned: (PinRef, LayoutCoordinates) -> Unit = { ref, coords ->
        val topLeft = coords.localToRoot(Offset.Zero)
        pinCenters[ref] = Offset(
            x = topLeft.x + coords.size.width / 2f,
            y = topLeft.y + coords.size.height / 2f,
        )
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(boardBackground)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(24.dp))
            .onGloballyPositioned { boardOrigin = it.localToRoot(Offset.Zero) },
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val step = 16.dp.toPx()
            val radius = 1.dp.toPx()
            var y = step / 2f
            while (y < size.height) {
                var x = step / 2f
                while (x < size.width) {
                    drawCircle(color = dotColor, radius = radius, center = Offset(x, y))
                    x += step
                }
                y += step
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            CoreBoardView(
                core = core,
                pinColors = corePinColors,
                selectedPin = selectedPin,
                onPinClick = onPinClick,
                onPinPositioned = onPinPositioned,
                modifier = Modifier
                    .weight(1f)
                    .onGloballyPositioned { coords ->
                        coreRightRoot = coords.localToRoot(Offset.Zero).x + coords.size.width
                    },
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                instances.forEach { instance ->
                    ModuleBoardCard(
                        instance = instance,
                        pinColors = modulePinColors,
                        selectedPin = selectedPin,
                        onPinClick = onPinClick,
                        onPinPositioned = onPinPositioned,
                        modifier = Modifier
                            .fillMaxWidth()
                            .onGloballyPositioned { coords ->
                                moduleLeftRoot[instance.instanceId] = coords.localToRoot(Offset.Zero).x
                            },
                    )
                }
            }
        }

        Canvas(modifier = Modifier.matchParentSize()) {
            val origin = boardOrigin
            val startX = coreRightRoot - origin.x
            if (startX <= 0f) return@Canvas

            val ordered = connections.sortedBy { connection ->
                val active = selectedPin != null &&
                    (selectedPin == connection.coreRef() || selectedPin == connection.moduleRef())
                if (active) 1 else 0
            }
            ordered.forEach { connection ->
                val coreCenter = pinCenters[connection.coreRef()] ?: return@forEach
                val moduleCenter = pinCenters[connection.moduleRef()] ?: return@forEach
                val moduleLeft = moduleLeftRoot[connection.moduleInstanceId] ?: return@forEach
                val endX = moduleLeft - origin.x
                val startY = coreCenter.y - origin.y
                val endY = moduleCenter.y - origin.y
                val color = wireColor(connection.colorIndex)
                val active = selectedPin != null &&
                    (selectedPin == connection.coreRef() || selectedPin == connection.moduleRef())
                val strokeWidth = if (active) 4.dp.toPx() else 2.6.dp.toPx()
                val bend = (endX - startX) * 0.5f
                val path = Path().apply {
                    moveTo(startX, startY)
                    cubicTo(startX + bend, startY, endX - bend, endY, endX, endY)
                }
                if (active) {
                    drawPath(
                        path = path,
                        color = color.copy(alpha = 0.26f),
                        style = Stroke(width = strokeWidth + 6.dp.toPx(), cap = StrokeCap.Round),
                    )
                }
                drawPath(
                    path = path,
                    color = color,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                )
                val anchorRadius = if (active) 4.4.dp.toPx() else 3.2.dp.toPx()
                val haloRadius = anchorRadius + 1.6.dp.toPx()
                listOf(Offset(startX, startY), Offset(endX, endY)).forEach { point ->
                    drawCircle(color = Color.White, radius = haloRadius, center = point)
                    drawCircle(color = color, radius = anchorRadius, center = point)
                }
            }
        }
    }
}

@Composable
private fun CoreBoardView(
    core: DeviceDef,
    pinColors: Map<PinRef, Color>,
    selectedPin: PinRef?,
    onPinClick: (PinRef) -> Unit,
    onPinPositioned: (PinRef, LayoutCoordinates) -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = deviceAccent(core.id)
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(Brush.verticalGradient(listOf(CoreCardStart, CoreCardEnd)))
            .padding(9.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.10f))
                    .padding(horizontal = 7.dp, vertical = 2.dp),
            ) {
                Text(
                    text = "核心板",
                    color = CoreTextSecondary,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Spacer(Modifier.weight(1f))
            Text(
                text = "${core.pins.size} 脚",
                color = CoreTextSecondary,
                fontSize = 9.sp,
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            DeviceBadge(
                text = core.badge,
                size = 33.dp,
                radius = 10.dp,
                background = accent,
            )
            Spacer(Modifier.width(7.dp))
            Text(
                text = core.name,
                modifier = Modifier.weight(1f),
                color = CoreTextPrimary,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 14.sp,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(8.dp))
        HorizontalDivider(color = Color.White.copy(alpha = 0.12f), thickness = 1.dp)
        Spacer(Modifier.height(3.dp))

        val groups = core.pins.groupBy { it.group }
        groups.forEach { (group, pins) ->
            if (group.isNotBlank()) {
                Text(
                    text = group,
                    modifier = Modifier.padding(top = 6.dp, bottom = 3.dp, start = 1.dp),
                    color = CoreTextSecondary,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.4.sp,
                )
            }
            pins.chunked(2).forEach { rowPins ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 1.5.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    rowPins.forEach { pin ->
                        val ref = PinRef(CORE_OWNER_ID, pin.id)
                        CorePinChip(
                            pin = pin,
                            connectedColor = pinColors[ref],
                            selected = selectedPin == ref,
                            onClick = { onPinClick(ref) },
                            onPositioned = { coords -> onPinPositioned(ref, coords) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (rowPins.size == 1) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun CorePinChip(
    pin: PinDef,
    connectedColor: Color?,
    selected: Boolean,
    onClick: () -> Unit,
    onPositioned: (LayoutCoordinates) -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(9.dp)
    val background = when {
        selected -> SelectedPinColor.copy(alpha = 0.26f)
        connectedColor != null -> connectedColor.copy(alpha = 0.28f)
        else -> Color.White.copy(alpha = 0.07f)
    }
    val borderColor = when {
        selected -> SelectedPinColor
        connectedColor != null -> connectedColor
        else -> Color.White.copy(alpha = 0.10f)
    }
    val borderWidth = when {
        selected -> 2.dp
        connectedColor != null -> 1.4.dp
        else -> 0.8.dp
    }
    Row(
        modifier = modifier
            .height(35.dp)
            .clip(shape)
            .background(background)
            .border(borderWidth, borderColor, shape)
            .clickable(onClick = onClick)
            .onGloballyPositioned(onPositioned)
            .padding(horizontal = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(5.dp)
                .clip(CircleShape)
                .background(pinTypeColor(pin.type, onDark = true)),
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = pin.name,
            color = if (selected) SelectedPinColor else CoreTextPrimary,
            fontSize = 10.5.sp,
            fontWeight = if (selected || connectedColor != null) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ModuleBoardCard(
    instance: ModuleInstance,
    pinColors: Map<PinRef, Color>,
    selectedPin: PinRef?,
    onPinClick: (PinRef) -> Unit,
    onPinPositioned: (PinRef, LayoutCoordinates) -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(16.dp)
    val accent = deviceAccent(instance.def.id)
    Column(
        modifier = modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .padding(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            DeviceBadge(
                text = instance.def.badge,
                size = 28.dp,
                radius = 8.dp,
                background = accent,
            )
            Spacer(Modifier.width(6.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = instance.shortName,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 13.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = instance.def.category?.label ?: "模块",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 9.sp,
                    lineHeight = 11.sp,
                    maxLines = 1,
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        instance.def.pins.forEach { pin ->
            val ref = PinRef(instance.instanceId, pin.id)
            ModulePinChip(
                pin = pin,
                connectedColor = pinColors[ref],
                selected = selectedPin == ref,
                onClick = { onPinClick(ref) },
                onPositioned = { coords -> onPinPositioned(ref, coords) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 1.5.dp),
            )
        }
    }
}

@Composable
private fun ModulePinChip(
    pin: PinDef,
    connectedColor: Color?,
    selected: Boolean,
    onClick: () -> Unit,
    onPositioned: (LayoutCoordinates) -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(9.dp)
    val background = when {
        selected -> SelectedPinColor.copy(alpha = 0.28f)
        connectedColor != null -> connectedColor.copy(alpha = 0.16f)
        else -> MaterialTheme.colorScheme.surfaceContainer
    }
    val borderColor = when {
        selected -> SelectedPinColor
        connectedColor != null -> connectedColor
        else -> Color.Transparent
    }
    val borderWidth = when {
        selected -> 2.dp
        connectedColor != null -> 1.4.dp
        else -> 0.dp
    }
    Row(
        modifier = modifier
            .height(34.dp)
            .clip(shape)
            .background(background)
            .border(borderWidth, borderColor, shape)
            .clickable(onClick = onClick)
            .onGloballyPositioned(onPositioned)
            .padding(horizontal = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(5.dp)
                .clip(CircleShape)
                .background(pinTypeColor(pin.type)),
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = pin.name,
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 11.sp,
            fontWeight = if (selected || connectedColor != null) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ConnectionRow(
    resolved: ResolvedConnection,
    onDelete: () -> Unit,
) {
    val color = wireColor(resolved.connection.colorIndex)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(32.dp)
                    .clip(RoundedCornerShape(50))
                    .background(color),
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = resolved.corePin.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "  →  ",
                        style = MaterialTheme.typography.titleSmall,
                        color = color,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = resolved.modulePin.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(Modifier.height(2.dp))
                val noteSuffix = if (resolved.modulePin.note.isNotBlank()) " · ${resolved.modulePin.note}" else ""
                Text(
                    text = "${resolved.instance.shortName}$noteSuffix",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = "删除 ${resolved.corePin.name} 到 ${resolved.modulePin.name} 的连线",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun EmptyConnectionsCard() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "还没有连线",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(5.dp))
            Text(
                text = "在上方依次点选核心板引脚和模块引脚，连接会自动出现在这里。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun ExportBottomBar(
    connectionCount: Int,
    onExport: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 4.dp,
        shadowElevation = 10.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (connectionCount > 0) "已连接 $connectionCount 根线" else "还没有连线",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = if (connectionCount > 0) "可导出为 TXT，保存到文件管理器" else "至少连接 1 根后才能导出",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(12.dp))
            Button(
                onClick = onExport,
                enabled = connectionCount > 0,
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            ) {
                Text("导出 TXT", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExportSheet(
    core: DeviceDef,
    instances: List<ModuleInstance>,
    connections: List<Connection>,
    onDismiss: () -> Unit,
    onCopy: (String) -> Unit,
    onSave: (String) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var labeled by remember { mutableStateOf(defaultLabeled(instances)) }
    val content = buildExportContent(connections, core, instances, labeled)
    val firstToken = instances.firstOrNull()?.exportToken ?: "HC-SR04"
    val labeledExample = "PA0-$firstToken.TRIG"

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = { BottomSheetDefaults.DragHandle() },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 18.dp)
                .navigationBarsPadding(),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "导出接线表",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "${connections.size} 根连线 · TXT 文本",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(imageVector = Icons.Filled.Close, contentDescription = "关闭")
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = "导出格式",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FormatOption(
                    title = "简洁格式",
                    example = "PA0-TRIG",
                    selected = !labeled,
                    onClick = { labeled = false },
                    modifier = Modifier.weight(1f),
                )
                FormatOption(
                    title = "带模块名",
                    example = "PA0-模块.TRIG",
                    selected = labeled,
                    onClick = { labeled = true },
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = if (labeled) {
                    "每行附带模块名称，例如 $labeledExample；同型号有多块时自动加 #1、#2 编号，避免混淆。"
                } else {
                    "每行只保留核心板引脚与模块引脚，例如 PA0-TRIG；使用多个模块时建议改用带模块名格式。"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFF0F1B2D),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 190.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp),
                ) {
                    Text(
                        text = content,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 13.sp,
                        lineHeight = 20.sp,
                        color = Color(0xFFE2ECF7),
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = { onCopy(content) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(vertical = 12.dp),
                ) {
                    Text("复制文本")
                }
                Button(
                    onClick = { onSave(content) },
                    modifier = Modifier.weight(1.35f),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(vertical = 12.dp),
                ) {
                    Text("保存为 TXT", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun FormatOption(
    title: String,
    example: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(
            width = if (selected) 1.6.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        ),
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
                if (selected) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = "当前格式",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            Spacer(Modifier.height(3.dp))
            Text(
                text = example,
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
