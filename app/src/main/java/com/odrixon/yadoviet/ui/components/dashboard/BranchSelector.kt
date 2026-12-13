package com.odrixon.yadoviet.ui.components.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
 * Viên chọn chi nhánh trên thẻ doanh thu + dropdown danh sách chi nhánh từ API.
 */
@Composable
fun BranchSelector(
    branches: List<Branch>,
    selected: Branch?,
    loadState: BranchLoadState,
    onSelect: (Branch) -> Unit,
    onRetry: () -> Unit,
    onManageBranches: () -> Unit
) {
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
                .widthIn(max = 168.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color.White.copy(alpha = 0.15f))
                .clickable {
                    when {
                        loadState is BranchLoadState.Failed -> onRetry()
                        branches.isEmpty() && loadState is BranchLoadState.Loaded -> onManageBranches()
                        else -> expanded = true
                    }
                }
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (loadState is BranchLoadState.Loading && selected == null) {
                CircularProgressIndicator(color = Color.White, strokeWidth = 1.5.dp, modifier = Modifier.size(12.dp))
            } else {
                Icon(painterResource(R.drawable.ic_apartment), null, tint = Color.White, modifier = Modifier.size(14.dp))
            }
            Text(
                text = label,
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            Icon(painterResource(R.drawable.ic_expand_more), "Chọn cơ sở", tint = Color.White, modifier = Modifier.size(16.dp))
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier
                .widthIn(min = 240.dp, max = 300.dp)
                .background(Color.White)
        ) {
            Text(
                "Chọn cơ sở",
                color = TextSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
            )
            branches.forEach { branch ->
                BranchMenuItem(
                    branch = branch,
                    isSelected = branch.id == selected?.id,
                    onClick = {
                        expanded = false
                        onSelect(branch)
                    }
                )
            }
            HorizontalDivider(color = Color(0xFFF1F5F9), modifier = Modifier.padding(vertical = 4.dp))
            DropdownMenuItem(
                text = { Text("Quản lý chi nhánh", color = BrandPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium) },
                leadingIcon = {
                    Icon(painterResource(R.drawable.ic_apartment), null, tint = BrandPrimary, modifier = Modifier.size(18.dp))
                },
                onClick = {
                    expanded = false
                    onManageBranches()
                }
            )
        }
    }
}

@Composable
private fun BranchMenuItem(branch: Branch, isSelected: Boolean, onClick: () -> Unit) {
    DropdownMenuItem(
        enabled = branch.selectable,
        onClick = onClick,
        text = {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        branch.name,
                        color = if (branch.selectable) TextPrimary else TextMuted,
                        fontSize = 14.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (branch.isPrimary) {
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "Chính",
                            color = BrandPrimary,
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
                    fontSize = 12.sp
                )
            }
        },
        trailingIcon = {
            if (isSelected) {
                Icon(painterResource(R.drawable.ic_check), "Đang chọn", tint = BrandPrimary, modifier = Modifier.size(18.dp))
            }
        }
    )
}
