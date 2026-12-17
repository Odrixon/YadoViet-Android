package com.odrixon.yadoviet.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.odrixon.yadoviet.R
import com.odrixon.yadoviet.data.ApiException
import com.odrixon.yadoviet.data.AuthRepository
import kotlinx.coroutines.launch
import java.text.Normalizer
import com.odrixon.yadoviet.ui.components.AppTextField
import com.odrixon.yadoviet.ui.components.GoogleLoginButton
import com.odrixon.yadoviet.ui.components.PrimaryPillButton
import com.odrixon.yadoviet.ui.theme.AppBackground
import com.odrixon.yadoviet.ui.theme.BrandAccent
import com.odrixon.yadoviet.ui.theme.BrandPrimary
import com.odrixon.yadoviet.ui.theme.DividerColor
import com.odrixon.yadoviet.ui.theme.InputBorder
import com.odrixon.yadoviet.ui.theme.TextMuted
import com.odrixon.yadoviet.ui.theme.TextPrimary
import com.odrixon.yadoviet.ui.theme.TextSecondary

/** Giống web (toDomainSlug): bỏ dấu, chữ thường, chỉ giữ a-z 0-9 và "-". */
private fun toDomainSlug(text: String): String =
    Normalizer.normalize(text, Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "")
        .replace('đ', 'd').replace('Đ', 'D')
        .lowercase()
        .replace(Regex("[^a-z0-9-]"), "")

private val EMAIL_REGEX = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")

/** Phiên đăng ký đang chờ nhập mã email. */
private data class PendingSignup(val id: String, val email: String, val expiresAt: Long, val resendAt: Long)

/** Đăng ký đang chờ nhập mã (từ màn Đăng nhập khi backend báo EMAIL_NOT_VERIFIED). */
data class PendingVerification(val registrationId: String, val email: String, val expiresIn: Int, val resendIn: Int)

private const val RESEND_COOLDOWN_MS = 60_000L

@Composable
fun RegisterScreen(
    onBackClick: () -> Unit,
    onLoginClick: () -> Unit,
    onRegisterSuccess: () -> Unit,
    modifier: Modifier = Modifier,
    // Tiếp tục với Google: dùng chung luồng Google của màn Đăng nhập
    onGoogleClick: () -> Unit = {},
    // Có giá trị → mở thẳng bước 3 (nhập mã xác minh email)
    initialPending: PendingVerification? = null
) {
    val context = LocalContext.current
    var currentStep by remember { mutableIntStateOf(if (initialPending != null) 3 else 1) }

    // Step 1 fields
    var hostelName by remember { mutableStateOf("") }
    var subdomain by remember { mutableStateOf("") }
    var managerName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var subdomainCustomized by remember { mutableStateOf(false) }

    // Step 2 fields
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var isPasswordVisible by remember { mutableStateOf(false) }
    var isConfirmPasswordVisible by remember { mutableStateOf(false) }

    // Gọi API (giống web SignupForm): register → nhập mã email → verify
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var pending by remember {
        mutableStateOf(initialPending?.let {
            val now = System.currentTimeMillis()
            PendingSignup(it.registrationId, it.email, now + it.expiresIn * 1000L, now + it.resendIn * 1000L)
        })
    }

    fun runAction(action: suspend () -> Unit) {
        if (busy) return
        busy = true
        errorMessage = null
        scope.launch {
            try {
                action()
            } catch (e: ApiException) {
                errorMessage = e.message
            } catch (e: Exception) {
                errorMessage = "Không thể tiếp tục đăng ký lúc này. Vui lòng thử lại."
            } finally {
                busy = false
            }
        }
    }

    // Bước 1: thông tin đăng nhập (họ tên, email, mật khẩu)
    fun validateStep1(): String? = when {
        managerName.trim().length < 2 -> "Họ và tên phải chứa ít nhất 2 ký tự"
        email.isBlank() -> "Email không được để trống"
        !EMAIL_REGEX.matches(email.trim()) -> "Email không đúng định dạng"
        password.length < 6 -> "Mật khẩu phải chứa ít nhất 6 ký tự"
        password != confirmPassword -> "Mật khẩu xác nhận không trùng khớp"
        else -> null
    }

    // Bước 2: thông tin nhà trọ → gửi đăng ký
    fun submitRegistration() {
        errorMessage = when {
            hostelName.trim().length < 2 -> "Tên nhà trọ phải chứa ít nhất 2 ký tự"
            subdomain.isEmpty() -> "Đường dẫn truy cập không được để trống"
            !Regex("^[a-z0-9-]+$").matches(subdomain) -> "Đường dẫn chỉ gồm chữ không dấu, số và dấu gạch ngang"
            // Mật khẩu có thể đã bị xóa (sau khi gửi mã rồi quay lại) → về bước 1 nhập lại
            password.length < 6 -> "Vui lòng nhập lại mật khẩu ở bước trước"
            else -> null
        }
        if (errorMessage != null) return
        runAction {
            val address = email.trim()
            val result = AuthRepository.register(address, password, subdomain, managerName, hostelName)
            val now = System.currentTimeMillis()
            pending = PendingSignup(result.registrationId, address, now + result.expiresIn * 1000L, now + RESEND_COOLDOWN_MS)
            password = ""
            confirmPassword = ""
            currentStep = 3
        }
    }

    fun restartSignup() {
        pending = null
        errorMessage = null
        currentStep = 1
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(AppBackground)
    ) {
        // Bottom Background Illustration
        Image(
            painter = painterResource(id = R.drawable.bottom_widget),
            contentDescription = null,
            contentScale = ContentScale.FillWidth,
            alignment = Alignment.BottomCenter,
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
                .align(Alignment.BottomCenter)
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(top = 16.dp, bottom = 24.dp)
        ) {
            // Thanh trên: nút quay lại + bước hiện tại (chữ xám, không badge)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        when {
                            busy -> Unit
                            currentStep == 3 -> restartSignup()
                            currentStep == 2 -> { errorMessage = null; currentStep = 1 }
                            else -> onBackClick()
                        }
                    },
                    modifier = Modifier.size(40.dp).clip(CircleShape)
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_arrow_back),
                        contentDescription = "Quay lại",
                        tint = TextPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Text(text = "Bước $currentStep/3", color = TextMuted, fontSize = 13.sp)
            }

            Spacer(modifier = Modifier.height(32.dp))

            if (currentStep == 1) {
                // ==================== STEP 1: THÔNG TIN ĐĂNG NHẬP ====================
                RegisterHeading("Tạo tài khoản", "Email dùng để đăng nhập và nhận mã xác minh.")

                AppTextField(
                    value = managerName,
                    onValueChange = { managerName = it; errorMessage = null },
                    placeholder = "Họ tên người quản lý"
                )
                Spacer(modifier = Modifier.height(14.dp))
                AppTextField(
                    value = email,
                    onValueChange = { email = it.trim(); errorMessage = null },
                    placeholder = "Email (dùng để đăng nhập)",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
                )
                Spacer(modifier = Modifier.height(14.dp))
                AppTextField(
                    value = password,
                    onValueChange = { password = it; errorMessage = null },
                    placeholder = "Mật khẩu (tối thiểu 6 ký tự)",
                    visualTransformation = if (isPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = { PasswordToggle(isPasswordVisible) { isPasswordVisible = !isPasswordVisible } }
                )
                Spacer(modifier = Modifier.height(14.dp))
                AppTextField(
                    value = confirmPassword,
                    onValueChange = { confirmPassword = it; errorMessage = null },
                    placeholder = "Nhập lại mật khẩu",
                    visualTransformation = if (isConfirmPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = { PasswordToggle(isConfirmPasswordVisible) { isConfirmPasswordVisible = !isConfirmPasswordVisible } }
                )


                Spacer(modifier = Modifier.height(24.dp))
                errorMessage?.let { RegisterError(it) }

                PrimaryPillButton(
                    text = "Tiếp tục",
                    onClick = {
                        errorMessage = validateStep1()
                        if (errorMessage != null) return@PrimaryPillButton
                        currentStep = 2
                    }
                )
                Spacer(modifier = Modifier.height(16.dp))
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    HorizontalDivider(modifier = Modifier.weight(1f), thickness = 1.dp, color = DividerColor)
                    Text(
                        text = "hoặc",
                        color = TextMuted,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                    HorizontalDivider(modifier = Modifier.weight(1f), thickness = 1.dp, color = DividerColor)
                }
                Spacer(modifier = Modifier.height(16.dp))
                GoogleLoginButton(onClick = onGoogleClick, text = "Tiếp tục với Google")

            } else if (currentStep == 3 && pending != null) {
                // ==================== STEP 3: XÁC MINH EMAIL ====================
                val signup = pending!!
                errorMessage?.let { RegisterError(it) }
                RegisterVerifyStep(
                    email = signup.email,
                    expiresAt = signup.expiresAt,
                    resendAt = signup.resendAt,
                    busy = busy,
                    onVerify = { otp ->
                        runAction {
                            AuthRepository.verifyRegistration(signup.id, otp)
                            onRegisterSuccess()
                        }
                    },
                    onResend = {
                        runAction {
                            AuthRepository.resendRegistration(signup.id)
                            pending = signup.copy(resendAt = System.currentTimeMillis() + RESEND_COOLDOWN_MS)
                            Toast.makeText(context, "Đã gửi lại mã xác minh", Toast.LENGTH_SHORT).show()
                        }
                    },
                    onRestart = { restartSignup() }
                )
            } else {
                // ==================== STEP 2: THÔNG TIN NHÀ TRỌ ====================
                RegisterHeading("Thông tin nhà trọ", "Đặt tên và đường dẫn truy cập cho nhà trọ của bạn.")

                // Tóm tắt thông tin bước 1: họ tên + email (khối viền mảnh, có nút Sửa)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .border(1.dp, InputBorder, RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = managerName,
                            color = TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = email,
                            color = TextSecondary,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "Sửa",
                        color = BrandPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.clickable(enabled = !busy) { errorMessage = null; currentStep = 1 }
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))
                AppTextField(
                    value = hostelName,
                    onValueChange = {
                        hostelName = it
                        errorMessage = null
                        if (!subdomainCustomized) subdomain = toDomainSlug(it)
                    },
                    placeholder = "Tên nhà trọ / tòa nhà"
                )
                Spacer(modifier = Modifier.height(14.dp))
                AppTextField(
                    value = subdomain,
                    onValueChange = {
                        subdomainCustomized = true
                        subdomain = toDomainSlug(it)
                        errorMessage = null
                    },
                    placeholder = "Đường dẫn truy cập",
                    trailingIcon = {
                        Text(text = ".yadoviet.io.vn", color = TextSecondary, fontSize = 14.sp)
                    }
                )


                Spacer(modifier = Modifier.height(24.dp))
                errorMessage?.let { RegisterError(it) }

                PrimaryPillButton(
                    text = if (busy) "Đang gửi mã..." else "Tạo tài khoản",
                    enabled = !busy,
                    onClick = { submitRegistration() }
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Link đã có tài khoản
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Đã có tài khoản? ",
                    color = TextSecondary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = "Đăng nhập tại đây",
                    color = BrandPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable { onLoginClick() }
                )
            }

            Spacer(modifier = Modifier.height(30.dp))
        }
    }
}

/** Tiêu đề lớn + mô tả ngắn của mỗi bước. */
@Composable
internal fun RegisterHeading(title: String, subtitle: String) {
    Text(
        text = title,
        color = TextPrimary,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.4).sp
    )
    Spacer(modifier = Modifier.height(6.dp))
    Text(text = subtitle, color = TextSecondary, fontSize = 14.sp, lineHeight = 20.sp)
    Spacer(modifier = Modifier.height(24.dp))
}

/** Nút ẩn/hiện mật khẩu: ô vuông bo góc nền xám nhạt. */
@Composable
internal fun PasswordToggle(visible: Boolean, onToggle: () -> Unit) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFFF1F5F9))
            .clickable { onToggle() },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(id = R.drawable.ic_visibility),
            contentDescription = if (visible) "Ẩn mật khẩu" else "Hiện mật khẩu",
            tint = if (visible) BrandPrimary else TextSecondary,
            modifier = Modifier.size(18.dp)
        )
    }
}

/** Hộp báo lỗi (giống màn Đăng nhập). */
@Composable
private fun RegisterError(message: String) {
    Text(
        text = message,
        color = Color(0xFFE11D48),
        fontSize = 13.sp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFFFFF1F2))
            .padding(horizontal = 12.dp, vertical = 10.dp)
    )
    Spacer(modifier = Modifier.height(12.dp))
}
