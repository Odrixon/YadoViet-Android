package com.odrixon.yadoviet.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.odrixon.yadoviet.ui.components.PrimaryPillButton
import com.odrixon.yadoviet.ui.theme.BrandPrimary
import com.odrixon.yadoviet.ui.theme.InputBorder
import com.odrixon.yadoviet.ui.theme.TextPrimary
import com.odrixon.yadoviet.ui.theme.TextSecondary
import kotlinx.coroutines.delay

/**
 * Bước 3 đăng ký (giống web SignupVerifyEmail): nhập mã 6 số gửi về email.
 * Đủ 6 số → tự gửi xác minh. Gửi lại mã sau [resendAt]; "Sửa thông tin" quay về bước 1.
 */
@Composable
fun RegisterVerifyStep(
    email: String,
    expiresAt: Long,
    resendAt: Long,
    busy: Boolean,
    onVerify: (String) -> Unit,
    onResend: () -> Unit,
    onRestart: () -> Unit
) {
    var otp by remember { mutableStateOf("") }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
        while (true) {
            delay(1000)
            now = System.currentTimeMillis()
        }
    }

    val expired = now >= expiresAt
    val resendIn = ((resendAt - now) / 1000).coerceAtLeast(0)

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "Xác minh email",
            color = TextPrimary,
            fontSize = 22.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = (-0.5).sp
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Nhập mã 6 số đã gửi đến $email",
            color = TextSecondary,
            fontSize = 13.sp
        )

        Spacer(modifier = Modifier.height(20.dp))

        // Ô nhập ẩn + 6 ô hiển thị
        Box(modifier = Modifier.fillMaxWidth().clickable { focusRequester.requestFocus() }) {
            BasicTextField(
                value = otp,
                onValueChange = { value ->
                    if (value.length <= 6 && value.all(Char::isDigit)) {
                        otp = value
                        if (value.length == 6 && !busy && !expired) onVerify(value)
                    }
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                modifier = Modifier.focusRequester(focusRequester).size(1.dp)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                for (i in 0 until 6) {
                    val focused = i == otp.length
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White)
                            .border(if (focused) 2.dp else 1.dp, if (focused) BrandPrimary else InputBorder, RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = otp.getOrNull(i)?.toString() ?: "",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = when {
                    expired -> "Mã đã hết hạn"
                    else -> "Mã hết hạn sau ${(expiresAt - now) / 60000}:${"%02d".format(((expiresAt - now) / 1000) % 60)}"
                },
                color = if (expired) Color(0xFFE11D48) else TextSecondary,
                fontSize = 12.sp
            )
            Text(
                text = if (resendIn > 0) "Gửi lại sau ${resendIn}s" else "Gửi lại mã",
                color = if (resendIn > 0 || busy) TextSecondary else BrandPrimary,
                fontSize = 12.sp,
                fontWeight = if (resendIn > 0) FontWeight.Normal else FontWeight.Bold,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(enabled = resendIn <= 0L && !busy) { otp = ""; onResend() }
                    .padding(4.dp)
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        PrimaryPillButton(
            text = if (busy) "Đang xác minh..." else "Xác minh",
            enabled = !busy && otp.length == 6 && !expired,
            trailingIcon = null,
            onClick = { onVerify(otp) }
        )

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = "Sửa thông tin đăng ký",
            color = TextSecondary,
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = !busy) { onRestart() }
                .padding(8.dp)
        )
    }
}
