package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.BodyFontFamily
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoyalIndigo

@Composable
fun TelegramStyleButton(
    text: String,
    onClick: () -> Unit,
    emojiOrIcon: String = "",
    isFullWidth: Boolean = false,
    gradientColors: List<Color>,
    borderColor: Color,
    cornerRadius: Dp = 12.dp,
    height: Dp = 44.dp,
    textSize: TextUnit = 12.sp,
    horizontalPadding: Dp = 8.dp,
    modifier: Modifier = Modifier
) {
    val safeColors = when {
        gradientColors.size >= 2 -> gradientColors
        gradientColors.size == 1 -> listOf(gradientColors[0], gradientColors[0])
        else -> listOf(ElectricBlue, RoyalIndigo)
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(cornerRadius),
        color = Color.Transparent,
        border = BorderStroke(1.dp, borderColor),
        modifier = (if (isFullWidth) Modifier.fillMaxWidth() else Modifier)
            .then(modifier)
            .height(height)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.horizontalGradient(colors = safeColors))
                .padding(horizontal = horizontalPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (emojiOrIcon.isNotBlank()) {
                Text(
                    text = emojiOrIcon,
                    fontSize = textSize,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.width(4.dp))
            }
            Text(
                text = text,
                color = PureWhite,
                fontFamily = BodyFontFamily,
                fontSize = textSize,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
