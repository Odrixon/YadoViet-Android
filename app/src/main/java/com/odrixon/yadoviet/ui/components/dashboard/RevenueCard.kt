package com.odrixon.yadoviet.ui.components.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.odrixon.yadoviet.R

private val CardShape = RoundedCornerShape(16.dp)

/**
 * Thẻ doanh thu tháng (theo prototype mobile_design):
 * nền gradient xanh thương hiệu, 2 vòng tròn trang trí, ô chọn cơ sở (slot), số tiền lớn,
 * % tăng/giảm so với tháng trước và nút xem chi tiết.
 */
@Composable
fun RevenueCard(
    month: Int,
    revenue: String,
    growthPercent: Int,
    onClick: () -> Unit,
    branchSelector: @Composable () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 14.dp,
                shape = CardShape,
                ambientColor = Color(0xFF032C95).copy(alpha = 0.25f),
                spotColor = Color(0xFF032C95).copy(alpha = 0.35f)
            )
            .clip(CardShape)
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF1E3E8C), Color(0xFF032C95), Color(0xFF022378))
                )
            )
            .clickable(onClick = onClick)
    ) {
        // Vòng tròn trang trí
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = 32.dp, y = (-40).dp)
                .size(144.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.10f))
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(x = (-40).dp, y = 48.dp)
                .size(112.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.05f))
        )

        Column(modifier = Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Doanh thu tháng $month",
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 14.sp,
                    modifier = Modifier.weight(1f)
                )
                branchSelector()
            }

            Spacer(Modifier.height(8.dp))
            Text(
                text = "${revenue}đ",
                color = Color.White,
                fontSize = 30.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.5).sp
            )

            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                GrowthBadge(percent = growthPercent)
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "${kotlin.math.abs(growthPercent)}% so với tháng trước",
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 13.sp,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_arrow_forward),
                        contentDescription = "Xem chi tiết doanh thu",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

/** Vòng tròn mũi tên: xanh lá khi tăng, đỏ (mũi tên xuống) khi giảm. */
@Composable
private fun GrowthBadge(percent: Int) {
    val up = percent >= 0
    Box(
        modifier = Modifier
            .size(18.dp)
            .clip(CircleShape)
            .background(if (up) Color(0xFF34D399) else Color(0xFFFB7185)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_arrow_upward),
            contentDescription = if (up) "Tăng" else "Giảm",
            tint = Color(0xFF032C95),
            modifier = Modifier
                .size(12.dp)
                .rotate(if (up) 0f else 180f)
        )
    }
}
