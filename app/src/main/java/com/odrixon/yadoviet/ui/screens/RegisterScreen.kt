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
import com.odrixon.yadoviet.ui.components.PrimaryPillButton
import com.odrixon.yadoviet.ui.theme.AppBackground
import com.odrixon.yadoviet.ui.theme.BrandAccent
import com.odrixon.yadoviet.ui.theme.BrandPrimary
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

    fun validateStep1(): String? = when {
        hostelName.trim().length < 2 -> "Tên nhà trọ phải chứa ít nhất 2 ký tự"
        subdomain.isEmpty() -> "Đường dẫn truy cập không được để trống"
        !Regex("^[a-z0-9-]+$").matches(subdomain) -> "Đường dẫn chỉ gồm chữ không dấu, số và dấu gạch ngang"
        managerName.trim().length < 2 -> "Họ và tên phải chứa ít nhất 2 ký tự"
        email.isBlank() -> "Email không được để trống"
        !EMAIL_REGEX.matches(email.trim()) -> "Email không đúng định dạng"
        else -> null
    }

    fun submitRegistration() {
        if (password.length < 6) { errorMessage = "Mật khẩu phải chứa ít nhất 6 ký tự"; return }
        if (password != confirmPassword) { errorMessage = "Mật khẩu xác nhận không trùng khớp"; return }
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
            // Top Navigation & Step Indicator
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
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_arrow_back),
                        contentDescription = "Quay lại",
                        tint = TextPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Step Indicator Badge
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color(0xFFEFF6FF))
                        .border(1.dp, Color(0xFFDBEAFE), CircleShape)
                        .padding(horizontal = 12.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = "BƯỚC $currentStep/3",
                        color = BrandPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.5.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Brand Logo Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    painter = painterResource(id = R.drawable.app_icon),
                    contentDescription = "YadoViet Logo",
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                )
                Spacer(modifier = Modifier.width(10.dp))
                Row(verticalAlignment = Alignment.Top) {
                    Text(
                        text = "YadoViet",
                        color = BrandPrimary,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.5).sp
                    )
                    Text(
                        text = "®",
                        color = BrandAccent,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(start = 2.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            if (currentStep == 1) {
                // ==================== STEP 1: THÔNG TIN NHÀ TRỌ & CÁ NHÂN ====================
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Thông tin nhà trọ & cá nhân",
                        color = TextPrimary,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.5).sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Điền thông tin cơ bản để bắt đầu khởi tạo hệ thống",
                        color = TextSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Tên nhà trọ / Tòa nhà
                Column {
                    Text(
                        text = "Tên nhà trọ / Tòa nhà",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                    AppTextField(
                        value = hostelName,
                        onValueChange = {
                            hostelName = it
                            errorMessage = null
                            if (!subdomainCustomized) subdomain = toDomainSlug(it)
                        },
                        placeholder = "Ví dụ: Căn hộ Anh Bình Cần Thơ",
                        leadingIcon = painterResource(id = R.drawable.ic_apartment)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Đường dẫn truy cập (Subdomain)
                Column {
                    Text(
                        text = "Đường dẫn truy cập",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                    AppTextField(
                        value = subdomain,
                        onValueChange = {
                            subdomainCustomized = true
                            subdomain = toDomainSlug(it)
                            errorMessage = null
                        },
                        placeholder = "anhbinhcantho",
                        leadingIcon = painterResource(id = R.drawable.ic_apartment),
                        trailingIcon = {
                            Text(
                                text = ".yadoviet.io.vn",
                                color = TextSecondary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Họ & tên người quản lý
                Column {
                    Text(
                        text = "Họ & tên người quản lý",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                    AppTextField(
                        value = managerName,
                        onValueChange = { managerName = it; errorMessage = null },
                        placeholder = "Họ và tên",
                        leadingIcon = painterResource(id = R.drawable.ic_person_add)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Email (dùng để đăng nhập và nhận mã xác minh)
                Column {
                    Text(
                        text = "Email",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                    AppTextField(
                        value = email,
                        onValueChange = { email = it.trim(); errorMessage = null },
                        placeholder = "chutro@gmail.com",
                        leadingIcon = painterResource(id = R.drawable.ic_mail),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                errorMessage?.let { RegisterError(it) }

                // Nút Tiếp tục
                PrimaryPillButton(
                    text = "Tiếp tục",
                    onClick = {
                        errorMessage = validateStep1()
                        if (errorMessage != null) return@PrimaryPillButton
                        currentStep = 2
                    }
                )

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
                // ==================== STEP 2: THIẾT LẬP MẬT KHẨU BẢO MẬT ====================
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Thiết lập mật khẩu bảo mật",
                        color = TextPrimary,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.5).sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Tạo mật khẩu an toàn để truy cập vào hệ thống quản lý",
                        color = TextSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Thông tin khởi tạo Card (Summary box)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFFEFF6FF).copy(alpha = 0.8f))
                        .border(1.dp, Color(0xFFDBEAFE), RoundedCornerShape(14.dp))
                        .padding(14.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "THÔNG TIN KHỞI TẠO:",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = BrandPrimary
                            )
                            Text(
                                text = "Sửa",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF2563EB),
                                modifier = Modifier.clickable(enabled = !busy) { errorMessage = null; currentStep = 1 }
                            )
                        }

                        Text(
                            text = "• Tên nhà trọ: $hostelName",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = TextPrimary
                        )
                        Text(
                            text = "• Domain: $subdomain.yadoviet.io.vn",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = BrandPrimary
                        )
                        Text(
                            text = "• Người quản lý: $managerName ($email)",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = TextPrimary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Mật khẩu
                Column {
                    Text(
                        text = "Mật khẩu truy cập",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                    AppTextField(
                        value = password,
                        onValueChange = { password = it; errorMessage = null },
                        placeholder = "Nhập mật khẩu (tối thiểu 6 ký tự)",
                        leadingIcon = painterResource(id = R.drawable.ic_lock),
                        visualTransformation = if (isPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        trailingIcon = {
                            IconButton(
                                onClick = { isPasswordVisible = !isPasswordVisible },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_visibility),
                                    contentDescription = null,
                                    tint = if (isPasswordVisible) BrandPrimary else TextMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Xác nhận mật khẩu
                Column {
                    Text(
                        text = "Xác nhận mật khẩu",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                    AppTextField(
                        value = confirmPassword,
                        onValueChange = { confirmPassword = it; errorMessage = null },
                        placeholder = "Nhập lại mật khẩu",
                        leadingIcon = painterResource(id = R.drawable.ic_shield),
                        visualTransformation = if (isConfirmPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        trailingIcon = {
                            IconButton(
                                onClick = { isConfirmPasswordVisible = !isConfirmPasswordVisible },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_visibility),
                                    contentDescription = null,
                                    tint = if (isConfirmPasswordVisible) BrandPrimary else TextMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                errorMessage?.let { RegisterError(it) }

                // Nút: Quay lại & Hoàn tất đăng ký
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { errorMessage = null; currentStep = 1 },
                        enabled = !busy,
                        shape = CircleShape,
                        border = BorderStroke(1.dp, InputBorder),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = Color.White,
                            contentColor = TextPrimary
                        ),
                        modifier = Modifier
                            .weight(0.35f)
                            .height(50.dp)
                    ) {
                        Text(
                            text = "Quay lại",
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    PrimaryPillButton(
                        text = if (busy) "Đang gửi mã..." else "Hoàn tất đăng ký",
                        enabled = !busy,
                        trailingIcon = if (busy) null else painterResource(id = R.drawable.ic_arrow_forward),
                        onClick = { submitRegistration() },
                        modifier = Modifier.weight(0.65f)
                    )
                }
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
