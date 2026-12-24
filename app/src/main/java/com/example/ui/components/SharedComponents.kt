package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.model.PreviewBackdrop
import com.example.ui.theme.StudioTheme

@Composable
fun CheckerboardBackground(
    modifier: Modifier = Modifier,
    backdrop: PreviewBackdrop = PreviewBackdrop.CHECKER,
    cellSize: Dp = 10.dp
) {
    val extras = StudioTheme.extras
    val mintColor = MaterialTheme.colorScheme.primary
    val bgLight = extras.checkerLightA
    val bgLightAlt = extras.checkerLightB
    val bgDark = extras.checkerA
    val bgDarkAlt = extras.checkerB

    Canvas(modifier = modifier) {
        when (backdrop) {
            PreviewBackdrop.CHECKER -> {
                val cellPx = cellSize.toPx().coerceAtLeast(4f)
                val cols = (size.width / cellPx).toInt() + 1
                val rows = (size.height / cellPx).toInt() + 1
                for (r in 0..rows) {
                    for (c in 0..cols) {
                        val isEven = (r + c) % 2 == 0
                        drawRect(
                            color = if (isEven) bgDark else bgDarkAlt,
                            topLeft = Offset(c * cellPx, r * cellPx),
                            size = Size(cellPx + 0.5f, cellPx + 0.5f)
                        )
                    }
                }
            }

            PreviewBackdrop.DARK -> {
                drawRect(color = extras.surfaceDeep)
            }

            PreviewBackdrop.LIGHT -> {
                val cellPx = cellSize.toPx().coerceAtLeast(4f)
                val cols = (size.width / cellPx).toInt() + 1
                val rows = (size.height / cellPx).toInt() + 1
                for (r in 0..rows) {
                    for (c in 0..cols) {
                        val isEven = (r + c) % 2 == 0
                        drawRect(
                            color = if (isEven) bgLight else bgLightAlt,
                            topLeft = Offset(c * cellPx, r * cellPx),
                            size = Size(cellPx + 0.5f, cellPx + 0.5f)
                        )
                    }
                }
            }

            PreviewBackdrop.MINT_TEST -> {
                drawRect(color = mintColor.copy(alpha = 0.28f))
            }
        }
    }
}

@Composable
fun StudioTag(
    text: String,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    containerColor: Color = accentColor.copy(alpha = 0.14f),
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = containerColor,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(0.5.dp, accentColor.copy(alpha = 0.35f))
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = accentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun CredentialStatusBanner(
    onConfigureClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val tertiary = MaterialTheme.colorScheme.primary
    Surface(
        onClick = onConfigureClick,
        modifier = modifier
            .fillMaxWidth()
            .testTag("credential_status_banner"),
        color = StudioTheme.extras.amberSoft,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, tertiary.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Key,
                contentDescription = null,
                tint = tertiary,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(20.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Configure os segredos do Cloudflare",
                    style = MaterialTheme.typography.titleSmall,
                    color = tertiary
                )
                Text(
                    text = "Toque aqui para informar seu CLOUDFLARE_ACCOUNT_ID e CLOUDFLARE_API_TOKEN direto no app e ativar o FLUX.2 Klein 4B (~380 sprites/dia grátis).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.9f)
                )
            }
        }
    }
}

@Composable
fun SynthesisLoadingCard(
    elapsedSeconds: Int,
    statusLabel: String,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "synthesis_shimmer")
    val shift by transition.animateFloat(
        initialValue = -300f,
        targetValue = 900f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_shift"
    )
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val base = MaterialTheme.colorScheme.surfaceContainerHigh

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("synthesis_loading_card"),
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, secondary.copy(alpha = 0.45f)),
        color = base
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(260.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            base,
                            secondary.copy(alpha = 0.22f),
                            primary.copy(alpha = 0.16f),
                            base
                        ),
                        start = Offset(shift, 0f),
                        end = Offset(shift + 420f, 360f)
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(24.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        color = primary,
                        trackColor = secondary.copy(alpha = 0.25f),
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(56.dp)
                    )
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
                StudioTag(
                    text = "${elapsedSeconds}s decorridos · FLUX.2 Klein 4B",
                    accentColor = secondary
                )
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedButton(
                    onClick = onCancel,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.testTag("cancel_generation_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Cancelar")
                }
            }
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    trailing: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        trailing?.invoke()
    }
}

@Composable
fun ErrorCallout(
    message: String,
    onRetry: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val err = MaterialTheme.colorScheme.error
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = StudioTheme.extras.coralSoft,
        border = BorderStroke(1.dp, err.copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
            if (onRetry != null) {
                OutlinedButton(
                    onClick = onRetry,
                    border = BorderStroke(1.dp, err.copy(alpha = 0.6f)),
                    modifier = Modifier.testTag("retry_button")
                ) {
                    Text("Tentar novamente", color = err)
                }
            }
        }
    }
}
