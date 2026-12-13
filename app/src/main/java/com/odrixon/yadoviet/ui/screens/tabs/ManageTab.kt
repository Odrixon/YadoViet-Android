package com.odrixon.yadoviet.ui.screens.tabs

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.odrixon.yadoviet.R
import com.odrixon.yadoviet.ui.components.BlueTabHeader
import com.odrixon.yadoviet.ui.theme.BrandPrimary
import com.odrixon.yadoviet.ui.theme.TextMuted
import com.odrixon.yadoviet.ui.theme.TextPrimary
import com.odrixon.yadoviet.ui.theme.TextSecondary

/** Một mục menu quản lý; path là đường dẫn web /manage/... mở khi bấm (null = xử lý riêng). */
data class ManageMenuItem(@DrawableRes val icon: Int, val label: String, val path: String?)

private val operationItems = listOf(
    ManageMenuItem(R.drawable.ic_apartment, "Chi nhánh & cơ sở", "/manage/branch"),
    ManageMenuItem(R.drawable.ic_person, "Khách thuê & lưu trú", "/manage/tenant"),
    ManageMenuItem(R.drawable.ic_receipt, "Mẫu hợp đồng", "/manage/contract-templates"),
    ManageMenuItem(R.drawable.ic_bank, "Tài khoản ngân hàng nhận tiền", "/manage/bank"),
)

private val accountItems = listOf(
    ManageMenuItem(R.drawable.ic_person, "Thông tin tài khoản", "/manage/profile"),
    ManageMenuItem(R.drawable.ic_lock, "Bảo mật & mật khẩu", "/manage/profile"),
    ManageMenuItem(R.drawable.ic_bell, "Cài đặt thông báo", "/manage/notification"),
    ManageMenuItem(R.drawable.ic_help, "Hỗ trợ & liên hệ", "/support"),
    ManageMenuItem(R.drawable.ic_shield, "Điều khoản & bảo mật", "/terms"),
    ManageMenuItem(R.drawable.ic_logout, "Đăng xuất", null),
)

@Composable
fun ManageTab(
    contentPadding: PaddingValues,
    onItemClick: (ManageMenuItem) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize().background(Color(0xFFF8FAFC))) {
        BlueTabHeader(title = "Quản lý") {
            ProfileHeader()
        }
        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = contentPadding) {
            item { MenuGroup(title = "Vận hành", items = operationItems, onItemClick = onItemClick) }
            item { MenuGroup(title = "Tài khoản", items = accountItems, onItemClick = onItemClick) }
            item {
                Text(
                    "YadoViet v8.10.0",
                    color = TextMuted,
                    fontSize = 12.sp,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
        }
    }
}

private fun initials(name: String?): String =
    name?.split(" ", "@")?.filter { it.isNotBlank() }?.takeLast(2)
        ?.joinToString("") { it.first().uppercase() }?.takeIf { it.isNotEmpty() } ?: "YV"

@Composable
private fun ProfileHeader() {
    val user = com.odrixon.yadoviet.data.AuthRepository.currentUser
    Spacer(Modifier.height(16.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier.size(52.dp).clip(CircleShape).background(Color.White),
            contentAlignment = Alignment.Center
        ) {
            Text(initials(user?.displayName), color = BrandPrimary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(user?.displayName ?: "Chủ trọ", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            Text(
                user?.innName?.takeIf { it.isNotBlank() } ?: "Chủ trọ",
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.White.copy(alpha = 0.18f))
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text("Cơ sở", color = Color.White.copy(alpha = 0.75f), fontSize = 12.sp)
            Text("2", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun MenuGroup(
    title: String,
    items: List<ManageMenuItem>,
    onItemClick: (ManageMenuItem) -> Unit
) {
    Text(
        title,
        color = TextSecondary,
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier.padding(start = 16.dp, top = 18.dp, bottom = 8.dp)
    )
    Column(
        modifier = Modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White)
    ) {
        items.forEachIndexed { index, item ->
            val isLogout = item.path == null
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onItemClick(item) }
                    .padding(horizontal = 16.dp, vertical = 15.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painterResource(item.icon),
                    contentDescription = null,
                    tint = if (isLogout) Color(0xFFE11D48) else BrandPrimary,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(14.dp))
                Text(
                    item.label,
                    color = if (isLogout) Color(0xFFE11D48) else TextPrimary,
                    fontSize = 15.sp,
                    modifier = Modifier.weight(1f)
                )
                if (!isLogout) {
                    Icon(
                        painterResource(R.drawable.ic_chevron_right),
                        contentDescription = null,
                        tint = TextMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            if (index < items.lastIndex) {
                Box(
                    Modifier.padding(start = 52.dp).fillMaxWidth().height(1.dp).background(Color(0xFFF1F5F9))
                )
            }
        }
    }
}
