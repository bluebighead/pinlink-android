package com.example.pinlink.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.pinlink.ui.AppViewModel

private val BadgePalette = listOf(
    Color(0xFF0B6B74),
    Color(0xFF3451B2),
    Color(0xFF7C3AED),
    Color(0xFFB45309),
    Color(0xFF0F766E),
    Color(0xFFBE185D),
    Color(0xFF475569),
)

fun deviceAccent(id: String): Color = BadgePalette[Math.floorMod(id.hashCode(), BadgePalette.size)]

@Composable
fun DeviceBadge(
    text: String,
    modifier: Modifier = Modifier,
    size: Dp = 42.dp,
    background: Color = Color(0xFF0B6B74),
    radius: Dp = size * 0.3f,
) {
    val fontSize: TextUnit = when {
        text.length <= 2 -> (size.value * 0.34f).sp
        text.length <= 4 -> (size.value * 0.27f).sp
        else -> (size.value * 0.21f).sp
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(radius))
            .background(background),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = Color.White,
            fontSize = fontSize,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            textAlign = TextAlign.Center,
            letterSpacing = 0.2.sp,
        )
    }
}

@Composable
fun MessageEffect(viewModel: AppViewModel, snackbarHostState: SnackbarHostState) {
    val message = viewModel.uiState.message
    LaunchedEffect(message?.id) {
        if (message != null) {
            snackbarHostState.showSnackbar(
                message = message.text,
                withDismissAction = true,
                duration = SnackbarDuration.Short,
            )
            viewModel.consumeMessage(message.id)
        }
    }
}
