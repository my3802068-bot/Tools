package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoyalIndigo

@Composable
fun TelegramStyleButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    emojiOrIcon: String = "⚡",
    isFullWidth: Boolean = false,
    gradientColors: List<Color> = listOf(ElectricBlue, RoyalIndigo),
    containerColor: Color = Color.Unspecified,
    borderColor: Color = Color.White.copy(alpha = 0.15f),
    cornerRadius: Dp = 14.dp,
    height: Dp = 52.dp,
    textSize: TextUnit = 13.5.sp,
    horizontalPadding: Dp = 14.dp,
    enabled: Boolean = true
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.97f else 1f,
        animationSpec = tween(durationMillis = 110),
        label = "telegram_btn_scale"
    )

    val backgroundModifier = if (containerColor != Color.Unspecified) {
        Modifier.background(containerColor, RoundedCornerShape(cornerRadius))
    } else {
        Modifier.background(
            brush = Brush.horizontalGradient(gradientColors),
            shape = RoundedCornerShape(cornerRadius)
        )
    }

    Surface(
        modifier = modifier
            .then(if (isFullWidth) Modifier.fillMaxWidth() else Modifier)
            .height(height)
            .scale(scale)
            .clip(RoundedCornerShape(cornerRadius)),
        shape = RoundedCornerShape(cornerRadius),
        color = Color.Transparent,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = if (enabled) 6.dp else 0.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(backgroundModifier)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    enabled = enabled,
                    onClick = onClick
                )
                .padding(horizontal = horizontalPadding),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (emojiOrIcon.isNotBlank()) {
                    Text(
                        text = emojiOrIcon,
                        fontSize = 15.sp,
                        modifier = Modifier.padding(end = 5.dp)
                    )
                }
                Text(
                    text = text,
                    color = PureWhite,
                    fontFamily = DisplayFontFamily,
                    fontSize = textSize,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
