package com.odrixon.yadoviet.ui.screens

import android.widget.Toast
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.saveable.rememberSaveable
import com.odrixon.yadoviet.ui.screens.tabs.ManageTab
import com.odrixon.yadoviet.ui.components.BlueTabHeader
import com.odrixon.yadoviet.ui.components.dashboard.RevenueCard
import com.odrixon.yadoviet.ui.components.dashboard.BranchSelector
import com.odrixon.yadoviet.data.ApiConfig
import com.odrixon.yadoviet.data.BranchLoadState
import com.odrixon.yadoviet.data.BranchRepository
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import android.app.Activity
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.odrixon.yadoviet.R
import com.odrixon.yadoviet.ui.components.AccountingDualIcon
import com.odrixon.yadoviet.ui.components.BankAccountDualIcon
import com.odrixon.yadoviet.ui.components.BranchDualIcon
import com.odrixon.yadoviet.ui.components.ContractDualIcon
import com.odrixon.yadoviet.ui.components.MainBottomNavigation
import com.odrixon.yadoviet.ui.components.BottomNavQrOverhang
import com.odrixon.yadoviet.ui.components.MoreDualIcon
import com.odrixon.yadoviet.ui.components.ReportsDualIcon
import com.odrixon.yadoviet.ui.components.TenantsDualIcon
import com.odrixon.yadoviet.ui.components.UtilityDualIcon
import com.odrixon.yadoviet.ui.theme.BrandPrimary
import com.odrixon.yadoviet.ui.theme.TextMuted
import com.odrixon.yadoviet.ui.theme.TextPrimary
import com.odrixon.yadoviet.ui.theme.TextSecondary

@Composable
fun MainDashboardScreen(
    onNavigateToBranch: () -> Unit = {},
    onNavigateToRooms: () -> Unit = {},
    onNavigateToInvoices: () -> Unit = {},
    onNavigateToProfile: () -> Unit = {},
    onNavigateToWeb: (String, String) -> Unit = { _, _ -> },
    onLogout: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var isScanningQr by remember { mutableStateOf(false) }

    // Chi nhánh: tải từ API khi vào màn chính; lựa chọn đồng bộ sang các trang web
    val scope = rememberCoroutineScope()
    val branches by BranchRepository.branches.collectAsState()
    val selectedBranch by BranchRepository.selected.collectAsState()
    val branchLoadState by BranchRepository.loadState.collectAsState()

    // Đăng nhập / đăng ký / mở lại app mà chưa có cơ sở nào → mở "Danh sách Cơ sở" để tạo cơ sở đầu tiên
    // (trang đó ẩn nút ✕ cho đến khi có cơ sở). Chỉ chạy lại khi kết quả tải thay đổi.
    LaunchedEffect(branchLoadState, branches) {
        if (branchLoadState is BranchLoadState.Loaded && branches.isEmpty())
            onNavigateToWeb("${ApiConfig.WEB_ORIGIN}/manage/branch", "Danh sách Cơ sở")
    }
    // Tải cơ sở khi mở và mỗi lần quay lại trang chủ (vd: vừa tạo cơ sở đầu tiên trên trang web)
    val lifecycleOwner = androidx.compose.ui.platform.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) scope.launch { BranchRepository.load() }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    // Một WebView duy nhất dùng chung cho các tab web (Phòng, Hóa đơn): đổi tab = nạp URL khác.
    // Lưu tab web gần nhất để WebView tiếp tục hiển thị đúng trang khi bị ẩn ở tab native.
    var lastWebTab by remember { mutableStateOf<Int?>(null) }

    // ===== Status bar: trong suốt + icon trắng khi ở đầu trang, nền trắng + icon tối khi cuộn qua banner =====
    val scrollState = rememberScrollState()
    val view = LocalView.current
    val density = LocalDensity.current
    val statusBarHeight = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bannerHeight = 180.dp + statusBarHeight
    val collapseThresholdPx = with(density) { (bannerHeight - statusBarHeight).toPx() }
    val isStatusBarSolid by remember(collapseThresholdPx) {
        derivedStateOf { scrollState.value >= collapseThresholdPx }
    }
    val statusBarBackground by animateColorAsState(
        targetValue = if (isStatusBarSolid) Color.White else Color.White.copy(alpha = 0f),
        label = "statusBarBackground"
    )
    // Tab Trang chủ: theo vị trí cuộn. Các tab khác có header xanh → luôn icon trắng.
    LaunchedEffect(isStatusBarSolid, isScanningQr, selectedTab) {
        if (isScanningQr) return@LaunchedEffect
        val window = (view.context as? Activity)?.window ?: return@LaunchedEffect
        WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = when (selectedTab) {
            0 -> isStatusBarSolid      // Trang chủ: theo vị trí cuộn
            else -> false              // Phòng, Hóa đơn, Quản lý: header native xanh → icon trắng
        }
    }

    // Màn quét QR phủ lên trên, KHÔNG thay thế màn chính → WebView của tab web không bị hủy/tải lại
    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            bottomBar = {
                MainBottomNavigation(
                    selectedTab = selectedTab,
                    onTabSelected = { tabIndex ->
                        // Chuyển tab tại chỗ, bottom bar luôn hiển thị (không mở WebView)
                        selectedTab = tabIndex
                        if (tabIndex in WEB_TABS) lastWebTab = tabIndex
                    },
                    onQrClick = {
                        isScanningQr = true
                    }
                )
            },
            modifier = modifier.fillMaxSize()
        ) { innerPadding ->
          val tabContentPadding = PaddingValues(bottom = innerPadding.calculateBottomPadding())
         Box(modifier = Modifier.fillMaxSize()) {
          when (selectedTab) {
            in WEB_TABS -> Unit // hiển thị bởi WebView nhúng bên dưới
            3 -> ManageTab(
                contentPadding = tabContentPadding,
                onItemClick = { item ->
                    val path = item.path
                    if (path == null) onLogout() else onNavigateToWeb("http://localhost:3000$path", item.label)
                }
            )
            else -> {
          Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFFF8FAFC))
                    .verticalScroll(scrollState)
                    .padding(bottom = innerPadding.calculateBottomPadding())
            ) {
            // ==================== 1. TOP BANNER WALLPAPER (tràn dưới status bar) ====================
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(bannerHeight)
                    .background(Color(0xFF0F172A))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.header_wallpaper),
                    contentDescription = "Header Wallpaper",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                // Lớp tối nhẹ phía trên để icon trắng của status bar luôn dễ đọc trên ảnh sáng
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(statusBarHeight + 28.dp)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = 0.35f), Color.Transparent)
                            )
                        )
                )
            }

            // ==================== 2. MAIN CONTENT ====================
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                // Header Greeting + Search & Notification Icons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Xin chào, ${com.odrixon.yadoviet.data.AuthRepository.currentUser?.displayName ?: "Chủ trọ"} 👋",
                        color = TextPrimary,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.5).sp
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        // Search Button
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .shadow(
                                    elevation = 4.dp,
                                    shape = CircleShape,
                                    ambientColor = Color.Black.copy(alpha = 0.08f),
                                    spotColor = Color.Black.copy(alpha = 0.12f)
                                )
                                .clip(CircleShape)
                                .background(Color.White)
                                .clickable {
                                    Toast.makeText(context, "Tìm kiếm", Toast.LENGTH_SHORT).show()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_search),
                                contentDescription = "Search",
                                tint = Color(0xFF1E293B),
                                modifier = Modifier.size(17.dp)
                            )
                        }

                        // Notification Button with badge
                        // Khung ngoài KHÔNG cắt (clip) → số đỏ nằm đè lên mép nút tròn mà không bị cắt mất
                        Box(modifier = Modifier.size(36.dp)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .shadow(
                                        elevation = 4.dp,
                                        shape = CircleShape,
                                        ambientColor = Color.Black.copy(alpha = 0.08f),
                                        spotColor = Color.Black.copy(alpha = 0.12f)
                                    )
                                    .clip(CircleShape)
                                    .background(Color.White)
                                    .clickable {
                                        // Mở trang Thông báo (web) trong WebView
                                        onNavigateToWeb("${ApiConfig.WEB_ORIGIN}/manage/notification", "Thông báo")
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_bell),
                                    contentDescription = "Notifications",
                                    tint = Color(0xFF1E293B),
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                            // Badge: offset trước rồi mới vẽ nền → cả hình tròn đỏ dịch ra góc, không bị lệch nền/chữ
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(x = 6.dp, y = (-6).dp)
                                    .size(21.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFE11D48))
                                    .border(2.dp, Color.White, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                // Số to, đậm, căn giữa đúng (lineHeight = fontSize để không lệch xuống dưới)
                                Text(
                                    text = "2",
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    lineHeight = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // ==================== 3. REVENUE CARD ====================
                val currentMonth = remember { java.util.Calendar.getInstance().get(java.util.Calendar.MONTH) + 1 }
                // TODO: lấy doanh thu, % tăng trưởng và cơ sở đang chọn từ API
                RevenueCard(
                    month = currentMonth,
                    revenue = "32.890.000",
                    growthPercent = 12,
                    onClick = {
                        Toast.makeText(context, "Chi tiết doanh thu tháng $currentMonth", Toast.LENGTH_SHORT).show()
                    },
                    branchSelector = {
                        BranchSelector(
                            branches = branches,
                            selected = selectedBranch,
                            loadState = branchLoadState,
                            onSelect = { BranchRepository.select(it) },
                            onRetry = { scope.launch { BranchRepository.load() } },
                            onManageBranches = onNavigateToBranch
                        )
                    }
                )

                Spacer(modifier = Modifier.height(18.dp))

                // ==================== 4. QUICK ACTIONS GRID (2x4) ====================
                QuickActionsGrid(
                    onActionClick = { actionName ->
                        when (actionName) {
                            "Hợp đồng" -> onNavigateToWeb("http://localhost:3000/manage/contract", "Hợp đồng")
                            "Tài khoản" -> onNavigateToWeb("http://localhost:3000/manage/bank", "Tài khoản")
                            "Điện nước" -> onNavigateToWeb("http://localhost:3000/manage/utility", "Điện nước")
                            "Lưu trú" -> onNavigateToWeb("http://localhost:3000/manage/tenant", "Lưu trú")
                            "Thu chi" -> onNavigateToWeb("http://localhost:3000/manage/expense", "Thu chi")
                            "Báo cáo" -> onNavigateToWeb("http://localhost:3000/manage/report", "Báo cáo")
                            "Khác" -> onNavigateToProfile()
                            else -> Toast.makeText(context, "Mở mục: $actionName", Toast.LENGTH_SHORT).show()
                        }
                    }
                )

                Spacer(modifier = Modifier.height(18.dp))

                // ==================== 5. ROOM STATUS DONUT CARD ====================
                RoomStatusCard(
                    totalRooms = 24,
                    rented = 18,
                    empty = 4,
                    deposit = 2
                )

                Spacer(modifier = Modifier.height(14.dp))

                // ==================== 6. INVOICES DUE CARD ====================
                InvoicesDueCard(
                    amount = "12.450.000đ",
                    count = 8,
                    onClick = {
                        Toast.makeText(context, "Xem danh sách 8 hóa đơn cần thu", Toast.LENGTH_SHORT).show()
                    }
                )

                Spacer(modifier = Modifier.height(18.dp))
            }
            }

            // Nền status bar: trong suốt ở đầu trang, chuyển trắng khi cuộn xuống
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsTopHeight(WindowInsets.statusBars)
                    .background(statusBarBackground)
            )
          }
            }
          }

          // ===== Tab Phòng / Hóa đơn: WebView nhúng, bottom bar vẫn hiển thị =====
          lastWebTab?.let { webTab ->
              val page = WEB_TABS.getValue(webTab)
              val active = selectedTab in WEB_TABS && !isScanningQr
              Column(
                  modifier = if (active) {
                      // WebView kéo xuống sát thanh trắng (nút QR nổi đè lên) → cảm giác full màn hình
                      Modifier.fillMaxSize().padding(
                          bottom = (innerPadding.calculateBottomPadding() - BottomNavQrOverhang).coerceAtLeast(0.dp)
                      )
                  } else {
                      Modifier.size(0.dp) // ẩn nhưng giữ WebView (không tạo lại)
                  }
              ) {
                  // Header native (web ẩn header của nó khi nằm trong tab app)
                  if (active) BlueTabHeader(title = page.second)
                  WebManageScreen(
                      initialUrl = page.first, // đổi URL → cùng WebView nạp trang mới
                      title = page.second,
                      onCloseClick = { selectedTab = 0 }, // Back ở trang đầu → về Trang chủ
                      embedded = true,
                      active = active,
                      modifier = Modifier.weight(1f)
                  )
              }
          }
         }
        }

        if (isScanningQr) {
            // Chặn chạm xuyên xuống bottom bar / trang bên dưới
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
            ) {
                QrScannerScreen(
                    onQrScanned = { result ->
                        isScanningQr = false
                        Toast.makeText(context, "Đã quét thành công: $result", Toast.LENGTH_LONG).show()
                        if (result.startsWith("http://") || result.startsWith("https://")) {
                            onNavigateToWeb(result, "Chi tiết")
                        }
                    },
                    onClose = {
                        isScanningQr = false
                    }
                )
            }
        }
    }
}

@Composable
private fun QuickActionsGrid(
    onActionClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val items = listOf<Pair<String, @Composable () -> Unit>>(
        "Hợp đồng" to { ContractDualIcon(modifier = Modifier.size(24.dp)) },
        "Tài khoản" to { BankAccountDualIcon(modifier = Modifier.size(24.dp)) },
        "Điện nước" to { UtilityDualIcon(modifier = Modifier.size(24.dp)) },
        "Lưu trú" to { TenantsDualIcon(modifier = Modifier.size(24.dp)) },
        "Thu chi" to { AccountingDualIcon(modifier = Modifier.size(24.dp)) },
        "Báo cáo" to { ReportsDualIcon(modifier = Modifier.size(24.dp)) },
        "Khác" to { MoreDualIcon(modifier = Modifier.size(24.dp)) }
    )

    Column(modifier = modifier.fillMaxWidth()) {
        for (rowItems in items.chunked(4)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                for (item in rowItems) {
                    val isOther = item.first == "Khác"
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onActionClick(item.first) }
                            .padding(vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .shadow(
                                    elevation = 5.dp,
                                    shape = RoundedCornerShape(10.dp),
                                    ambientColor = Color(0xFF032C95).copy(alpha = 0.12f),
                                    spotColor = Color.Black.copy(alpha = 0.18f)
                                )
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isOther) Color(0xFFF8FAFC) else Color.White),
                            contentAlignment = Alignment.Center
                        ) {
                            item.second()
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = item.first,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isOther) Color(0xFF64748B) else Color(0xFF334155)
                        )
                    }
                }
                // Hàng cuối thiếu ô → chừa chỗ trống để các ô giữ đúng cột
                repeat(4 - rowItems.size) { Spacer(modifier = Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun RoomStatusCard(
    totalRooms: Int,
    rented: Int,
    empty: Int,
    deposit: Int,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 4.dp,
                shape = RoundedCornerShape(12.dp),
                ambientColor = Color.Black.copy(alpha = 0.06f),
                spotColor = Color.Black.copy(alpha = 0.10f)
            )
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White)
            .padding(16.dp)
    ) {
        Column {
            Text(
                text = "Tình trạng phòng",
                color = TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.3).sp
            )

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Donut Chart with white inner hole
                Box(
                    modifier = Modifier.size(104.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val stroke = 21.dp.toPx()
                        val rentedSweep = 360f * (rented.toFloat() / totalRooms)
                        val emptySweep = 360f * (empty.toFloat() / totalRooms)
                        val depositSweep = 360f * (deposit.toFloat() / totalRooms)

                        // Segment 1: Rented (Blue #0284C7)
                        drawArc(
                            color = Color(0xFF0284C7),
                            startAngle = -90f,
                            sweepAngle = rentedSweep,
                            useCenter = false,
                            style = Stroke(stroke)
                        )
                        // Segment 2: Empty (Amber #F59E0B)
                        drawArc(
                            color = Color(0xFFF59E0B),
                            startAngle = -90f + rentedSweep,
                            sweepAngle = emptySweep,
                            useCenter = false,
                            style = Stroke(stroke)
                        )
                        // Segment 3: Deposit (Slate #CBD5E1)
                        drawArc(
                            color = Color(0xFFCBD5E1),
                            startAngle = -90f + rentedSweep + emptySweep,
                            sweepAngle = depositSweep,
                            useCenter = false,
                            style = Stroke(stroke)
                        )
                    }

                    // White Donut Hole (like HTML donut-hole)
                    Box(
                        modifier = Modifier
                            .size(62.dp)
                            .shadow(2.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.08f))
                            .clip(CircleShape)
                            .background(Color.White),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "$rented/$totalRooms",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = TextPrimary
                        )
                    }
                }

                Spacer(modifier = Modifier.width(20.dp))

                // Legends
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LegendRow(label = "Đã thuê", count = rented, color = Color(0xFF0284C7))
                    LegendRow(label = "Trống", count = empty, color = Color(0xFFF59E0B))
                    LegendRow(label = "Đang cọc", count = deposit, color = Color(0xFFCBD5E1))
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Divider & Footer (matching HTML)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Tổng $totalRooms phòng",
                    color = Color(0xFF64748B),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun LegendRow(label: String, count: Int, color: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(color)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = label,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = Color(0xFF475569)
            )
        }
        Text(
            text = count.toString(),
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = TextPrimary
        )
    }
}

@Composable
private fun InvoicesDueCard(
    amount: String,
    count: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 4.dp,
                shape = RoundedCornerShape(12.dp),
                ambientColor = Color.Black.copy(alpha = 0.06f),
                spotColor = Color.Black.copy(alpha = 0.10f)
            )
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White)
            .clickable { onClick() }
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Hóa đơn cần thu",
                    color = Color(0xFF1E293B),
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = amount,
                    color = BrandPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-0.3).sp
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "$count hóa đơn chưa thanh toán",
                    color = Color(0xFF94A3B8),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFDDE1FF).copy(alpha = 0.6f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_arrow_forward),
                    contentDescription = null,
                    tint = BrandPrimary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

/** Tab hiển thị trang web quản lý: index tab → (URL, tiêu đề). */
private val WEB_TABS = mapOf(
    1 to ("http://localhost:3000/manage/room" to "Quản lý Phòng trọ"),
    2 to ("http://localhost:3000/manage/invoice" to "Hóa đơn"),
)
