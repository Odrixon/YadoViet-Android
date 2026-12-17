package com.odrixon.yadoviet.ui.components.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.odrixon.yadoviet.R
import com.odrixon.yadoviet.data.Branch
import com.odrixon.yadoviet.data.BranchLoadState
import com.odrixon.yadoviet.ui.theme.BrandPrimary
import com.odrixon.yadoviet.ui.theme.TextMuted
import com.odrixon.yadoviet.ui.theme.TextPrimary
import com.odrixon.yadoviet.ui.theme.TextSecondary

/**
 * Nút chọn chi nhánh + bảng trượt từ dưới lên liệt kê chi nhánh từ API.
 * prominent = true: kiểu tiêu đề trên nền sáng (đầu màn hình chính, thay lời chào);
 * false: viên nhỏ chữ trắng trên nền xanh (thẻ doanh thu).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BranchSelector(
    branches: List<Branch>,
    selected: Branch?,
    loadState: BranchLoadState,
    onSelect: (Branch) -> Unit,
    onRetry: () -> Unit,
    onManageBranches: () -> Unit,
    prominent: Boolean = false
) {
    val contentColor = if (prominent) TextPrimary else Color.White
    val iconColor = if (prominent) BrandPrimary else Color.White
    var expanded by remember { mutableStateOf(false) }
    val label = when {
        selected != null -> selected.name
        loadState is BranchLoadState.Loading -> "Đang tải..."
        loadState is BranchLoadState.Failed -> "Thử lại"
        branches.isEmpty() && loadState is BranchLoadState.Loaded -> "Chưa có cơ sở"
        else -> "Chọn cơ sở"
    }

    Box {
        Row(
            modifier = Modifier
                .widthIn(max = if (prominent) 260.dp else 168.dp)
                .clip(RoundedCornerShape(8.dp))
                // prominent: không nền (chữ + icon trực tiếp trên nền màn hình)
                .background(if (prominent) Color.Transparent else Color.White.copy(alpha = 0.15f))
                .clickable {
                    when {
                        loadState is BranchLoadState.Failed -> onRetry()
                        branches.isEmpty() && loadState is BranchLoadState.Loaded -> onManageBranches()
                        else -> expanded = true
                    }
                }
                .padding(horizontal = if (prominent) 2.dp else 8.dp, vertical = if (prominent) 6.dp else 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (prominent) 6.dp else 4.dp)
        ) {
            if (loadState is BranchLoadState.Loading && selected == null) {
                CircularProgressIndicator(color = iconColor, strokeWidth = 1.5.dp, modifier = Modifier.size(if (prominent) 16.dp else 12.dp))
            } else if (!prominent) {
                // Đầu màn hình chính (prominent): chỉ chữ + mũi tên, không icon tòa nhà
                Icon(painterResource(R.drawable.ic_apartment), null, tint = iconColor, modifier = Modifier.size(14.dp))
            }
            Text(
                text = label,
                color = contentColor,
                fontSize = if (prominent) 15.sp else 12.sp,
                fontWeight = if (prominent) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            Icon(painterResource(R.drawable.ic_expand_more), "Chọn cơ sở", tint = contentColor, modifier = Modifier.size(if (prominent) 18.dp else 16.dp))
        }

        // Danh sách chi nhánh: bảng trượt từ dưới lên (kiểu chọn "Thời gian" của Zalo)
        if (expanded) {
            ModalBottomSheet(
                onDismissRequest = { expanded = false },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp),
                containerColor = Color(0xFFFFFFFF),
                tonalElevation = 0.dp, // tắt lớp phủ màu của Material → nền trắng tinh #FFFFFF
                dragHandle = null
            ) {
                Column(modifier = Modifier.navigationBarsPadding().padding(bottom = 8.dp)) {
                    Text(
                        "Chọn cơ sở",
                        color = TextPrimary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 4.dp)
                    )
                    Column(modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                        branches.forEach { branch ->
                            BranchSheetItem(
                                branch = branch,
                                isSelected = branch.id == selected?.id,
                                onClick = {
                                    expanded = false
                                    onSelect(branch)
                                }
                            )
                            // Gạch ngang giữa các dòng: thụt trái theo chữ, chạy hết mép phải (kiểu KiotViet)
                            HorizontalDivider(thickness = 1.dp, color = Color(0xFFE2E8F0), modifier = Modifier.padding(start = 16.dp))
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                expanded = false
                                onManageBranches()
                            }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Quản lý chi nhánh", color = TextPrimary, fontSize = 16.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun BranchSheetItem(branch: Branch, isSelected: Boolean, onClick: () -> Unit) {
    // Một hàng chữ như KiotViet: tên (+ nhãn Chính) — số phòng xám — dấu ✓ khi đang chọn
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = branch.selectable, onClick = onClick)
            .padding(start = 16.dp, end = 16.dp, top = 15.dp, bottom = 15.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
      // Tên + nhãn chiếm phần còn lại; tên dài thì cắt "…" để số phòng và ✓ luôn hiện
      Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
        Text(
            branch.name,
            color = if (branch.selectable) TextPrimary else TextMuted,
            fontSize = 16.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
        if (branch.isPrimary) {
            Spacer(Modifier.width(6.dp))
            Text(
                "Chính",
                color = TextPrimary,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(BrandPrimary.copy(alpha = 0.08f))
                    .padding(horizontal = 5.dp, vertical = 1.dp)
            )
        }
      }
        Text(
            if (branch.selectable) "${branch.roomCount} phòng" else "Không khả dụng",
            color = TextMuted,
            fontSize = 13.sp,
            modifier = Modifier.padding(start = 8.dp)
        )
        Box(modifier = Modifier.padding(start = 10.dp).size(20.dp), contentAlignment = Alignment.Center) {
            if (isSelected) {
                Icon(painterResource(R.drawable.ic_check), "Đang chọn", tint = BrandPrimary, modifier = Modifier.size(20.dp))
            }
        }
    }
}
