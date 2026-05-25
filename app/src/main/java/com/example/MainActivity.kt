package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.ui.draw.rotate as modifierRotate
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate as drawScopeRotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.*
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        
        // Setup Room Database & Repository
        val database = MinerDatabase.getDatabase(applicationContext)
        val repository = MinerRepository(database.minerDao())
        val factory = MinerViewModelFactory(application, repository)

        setContent {
            MyApplicationTheme {
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    contentWindowInsets = WindowInsets.safeDrawing
                ) { innerPadding ->
                    val viewModel: MinerViewModel = viewModel(factory = factory)
                    MinerAppScreen(
                        viewModel = viewModel,
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }
    }
}

@Composable
fun MinerAppScreen(
    viewModel: MinerViewModel,
    modifier: Modifier = Modifier
) {
    val walletState by viewModel.walletState.collectAsStateWithLifecycle()
    val transactions by viewModel.transactions.collectAsStateWithLifecycle()
    val nodes by viewModel.nodes.collectAsStateWithLifecycle()
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val withdrawalStatus by viewModel.withdrawalStatus.collectAsStateWithLifecycle()
    val migrationStatus by viewModel.migrationStatus.collectAsStateWithLifecycle()
    val blockProgress by viewModel.blockProgress.collectAsStateWithLifecycle()
    val speedMultiplier by viewModel.speedMultiplier.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableStateOf(0) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(CyberBlackBg)
    ) {
        // Main Screen Scrollable content
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = 12.dp)
        ) {
            // Header
            MinerHeader(
                isMiningActive = walletState?.isMiningActive == true,
                currentHash = walletState?.currentHashRate ?: 0.5
            )

            // Balance Dashboard Header Cards
            BalanceDashboard(
                state = walletState,
                onMigrateClick = { viewModel.executeMigration() },
                migrationStatus = migrationStatus
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Navigation Tab Row
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = CyberBlackBg,
                contentColor = PrimaryCyberGreen,
                indicator = { tabPositions ->
                    TabRowDefaults.SecondaryIndicator(
                        modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                        color = PrimaryCyberGreen
                    )
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Konsol", fontWeight = FontWeight.SemiBold, fontSize = 11.sp) },
                    icon = { Icon(Icons.Default.Home, contentDescription = "Console", modifier = Modifier.size(18.dp)) }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Upgrade", fontWeight = FontWeight.SemiBold, fontSize = 11.sp) },
                    icon = { Icon(Icons.Default.ShoppingCart, contentDescription = "Store", modifier = Modifier.size(18.dp)) }
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("Rujukan", fontWeight = FontWeight.SemiBold, fontSize = 11.sp) },
                    icon = { Icon(Icons.Default.Share, contentDescription = "Referral", modifier = Modifier.size(18.dp)) }
                )
                Tab(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    text = { Text("Tarik", fontWeight = FontWeight.SemiBold, fontSize = 11.sp) },
                    icon = { Icon(Icons.Default.Star, contentDescription = "Withdraw", modifier = Modifier.size(18.dp)) }
                )
                Tab(
                    selected = selectedTab == 4,
                    onClick = { selectedTab = 4 },
                    text = { Text("Riwayat", fontWeight = FontWeight.SemiBold, fontSize = 11.sp) },
                    icon = { Icon(Icons.Default.List, contentDescription = "History", modifier = Modifier.size(18.dp)) }
                )
            }

            // Tab Pages
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                when (selectedTab) {
                    0 -> ConsoleTab(
                        state = walletState,
                        progress = blockProgress,
                        speedMultiplier = speedMultiplier,
                        onSetSpeedMultiplier = { viewModel.setSpeedMultiplier(it) },
                        onToggleMining = { viewModel.toggleMining() }
                    )
                    1 -> UpgradeTab(
                        nodes = nodes,
                        mainBalance = walletState?.mainBalance ?: 0.0,
                        onBuyNode = { node -> viewModel.purchaseNodeUpgrade(node) }
                    )
                    2 -> ReferralTab(
                        state = walletState,
                        onClaimReferral = { code -> viewModel.claimReferral(code) },
                        onSimulateInvite = { viewModel.simulateReferralJoined() }
                    )
                    3 -> WithdrawTab(
                        mainBalance = walletState?.mainBalance ?: 0.0,
                        withdrawalStatus = withdrawalStatus,
                        onSubmitWithdraw = { wallet, phone, amt -> 
                            viewModel.executeWithdrawal(wallet, phone, amt)
                        },
                        onDismissReceipt = { viewModel.dismissReceipt() }
                    )
                    4 -> HistoryTab(
                        transactions = transactions
                    )
                }
            }
        }

        // Overlay 1: Custom real-time sliding Notification Alerts center
        NotificationOverlay(
            notifications = notifications,
            onDismiss = { id -> viewModel.dismissNotification(id) }
        )

        // Overlay 2: Blocking Processing / Loading Screen Dialog Modals
        if (withdrawalStatus is WithdrawalState.Processing) {
            val step = (withdrawalStatus as WithdrawalState.Processing).step
            LoaderOverlay(title = "Transaksi Penarikan Instan", subtitle = step)
        }

        if (migrationStatus is MigrationState.Processing) {
            val step = (migrationStatus as MigrationState.Processing).step
            LoaderOverlay(title = "Proses Migrasi Koin", subtitle = step)
        }
    }
}

// ---------------- HEADER COMPONENT ----------------
@Composable
fun MinerHeader(
    isMiningActive: Boolean,
    currentHash: Double
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(
                text = "IDR COIN MINER",
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
                fontFamily = FontFamily.Monospace
            )
            Text(
                text = "Secure Mobile Protocol Simulator",
                color = CyberTextMuted,
                fontSize = 11.sp
            )
        }

        // Live Node Pulse tag
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clip(RoundedCornerShape(32.dp))
                .background(if (isMiningActive) Color(0xFF00371C) else Color(0xFF2E1C0A))
                .border(
                    width = 1.dp,
                    color = if (isMiningActive) PrimaryCyberGreen else TertiaryAmberWarning,
                    shape = RoundedCornerShape(32.dp)
                )
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            // Blink pulse animation
            val infiniteTransition = rememberInfiniteTransition(label = "pulse")
            val alpha by infiniteTransition.animateFloat(
                initialValue = 0.3f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(1200, easing = LinearEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "alpha"
            )

            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(
                        (if (isMiningActive) PrimaryCyberGreen else TertiaryAmberWarning)
                            .copy(alpha = alpha)
                    )
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = if (isMiningActive) "ONLINE | %.1f MH/s".format(currentHash) else "OFFLINE",
                color = if (isMiningActive) PrimaryCyberGreen else TertiaryAmberWarning,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}

// ---------------- DASHBOARD: DOUBLE-WALLETS STATUS ----------------
@Composable
fun BalanceDashboard(
    state: WalletState?,
    onMigrateClick: () -> Unit,
    migrationStatus: MigrationState
) {
    val immiBalance = state?.immigrationBalance ?: 0.0
    val mainBalance = state?.mainBalance ?: 0.0

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Left Card: Dompet Imigrasi
            Card(
                modifier = Modifier
                    .weight(1f)
                    .border(1.dp, TertiaryAmberWarning.copy(alpha = 0.3f), RoundedCornerShape(12.dp)),
                colors = CardDefaults.cardColors(containerColor = CyberCardBg)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            Icons.Default.Lock,
                            contentDescription = "Holding Locked",
                            tint = TertiaryAmberWarning,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Dompet Imigrasi",
                            color = TertiaryAmberWarning,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = formatCurrency(immiBalance),
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Penampungan blok (Locked)",
                        color = CyberTextMuted,
                        fontSize = 10.sp
                    )
                }
            }

            // Right Card: Dompet Utama
            Card(
                modifier = Modifier
                    .weight(1f)
                    .border(1.dp, PrimaryCyberGreen.copy(alpha = 0.3f), RoundedCornerShape(12.dp)),
                colors = CardDefaults.cardColors(containerColor = CyberCardBg)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            Icons.Default.Check,
                            contentDescription = "Ready for Transfer",
                            tint = PrimaryCyberGreen,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Dompet Utama",
                            color = PrimaryCyberGreen,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = formatCurrency(mainBalance),
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Siap ditarik ke e-wallet",
                        color = CyberTextMuted,
                        fontSize = 10.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Trigger immigration wallet migration to Main Wallet
        Button(
            onClick = onMigrateClick,
            enabled = immiBalance > 0.0 && migrationStatus !is MigrationState.Processing,
            colors = ButtonDefaults.buttonColors(
                containerColor = TertiaryAmberWarning,
                contentColor = Color.Black,
                disabledContainerColor = CyberCardBg
            ),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp)
                .testTag("migrate_button")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    Icons.Default.Refresh,
                    contentDescription = "Migrasi",
                    tint = if (immiBalance > 0.0) Color.Black else CyberTextMuted,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "MIGRASIKAN KE DOMPET UTAMA",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 0.5.sp,
                    color = if (immiBalance > 0.0) Color.Black else CyberTextMuted
                )
            }
        }
    }
}

// ---------------- HELPERS / REUSABLES FOR TICKER ----------------
@Composable
fun formatCountdown(endTime: Long, isMining: Boolean): String {
    if (!isMining || endTime == 0L) return "24:00:00"
    val now = System.currentTimeMillis()
    if (now >= endTime) return "00:00:00"

    var remainingMs by remember(endTime) { mutableStateOf(maxOf(0L, endTime - now)) }

    LaunchedEffect(endTime, isMining) {
        while (remainingMs > 0 && isMining) {
            delay(1000L)
            remainingMs = maxOf(0L, endTime - System.currentTimeMillis())
        }
    }

    val totalSeconds = remainingMs / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60

    return "%02d:%02d:%02d".format(hours, minutes, seconds)
}

// ---------------- TAB 0: CONSOLE PENAMBANGAN ----------------
@Composable
fun ConsoleTab(
    state: WalletState?,
    progress: Float,
    speedMultiplier: Int,
    onSetSpeedMultiplier: (Int) -> Unit,
    onToggleMining: () -> Unit
) {
    val totalMined = state?.totalMined ?: 0.0
    val speed = state?.currentHashRate ?: 0.5
    val isMining = state?.isMiningActive == true
    val endTime = state?.miningSessionEndTime ?: 0L

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Upper stats block
        Card(
            colors = CardDefaults.cardColors(containerColor = CyberCardBg),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, CardBorderColor, RoundedCornerShape(12.dp))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceAround
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Total Hasil Tambang", color = CyberTextMuted, fontSize = 11.sp)
                    Text(
                        formatCurrency(totalMined),
                        color = PrimaryCyberGreen,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(30.dp)
                        .background(CardBorderColor)
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Kekuatan Jaringan", color = CyberTextMuted, fontSize = 11.sp)
                    Text(
                        "%.1f MH/s".format(speed),
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Simulator Speed Accel Row
        Card(
            colors = CardDefaults.cardColors(containerColor = CyberCardBg.copy(alpha = 0.7f)),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, CardBorderColor.copy(alpha = 0.8f), RoundedCornerShape(10.dp))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "VIRTUAL CLOCK MULTIPLIER (AKSELERASI SIMULASI)",
                    color = CyberTextMuted,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.padding(bottom = 6.dp)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val presets = listOf(
                        1 to "1x (Normal)",
                        60 to "60x (Cepat)",
                        3600 to "3600x (Instan)"
                    )
                    presets.forEach { (mult, label) ->
                        val isSelected = speedMultiplier == mult
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (isSelected) PrimaryCyberGreen else CardBorderColor)
                                .clickable { onSetSpeedMultiplier(mult) }
                                .padding(vertical = 8.dp)
                        ) {
                            Text(
                                text = label,
                                color = if (isSelected) Color.Black else Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Middle circular Hologram visual and animated vector progress
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(220.dp)
        ) {
            // Glowing background concentric circles or radial strokes
            val infiniteTransition = rememberInfiniteTransition(label = "hologram")
            
            val pulseScale by infiniteTransition.animateFloat(
                initialValue = 0.85f,
                targetValue = 1.05f,
                animationSpec = infiniteRepeatable(
                    animation = tween(1800, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "pulseScale"
            )

            val rotateAngle by infiniteTransition.animateFloat(
                initialValue = 0f,
                targetValue = 360f,
                animationSpec = infiniteRepeatable(
                    animation = tween(12000, easing = LinearEasing)
                ),
                label = "rotation"
            )

            // Canvas Drawing for complex graphic depth
            Canvas(modifier = Modifier.fillMaxSize()) {
                val centerOffset = size.minDimension / 2
                val mainRadius = centerOffset - 16.dp.toPx()
                
                // Pulsating glow ring
                if (isMining) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                PrimaryCyberGreen.copy(alpha = 0.15f * pulseScale),
                                Color.Transparent
                            )
                        ),
                        radius = mainRadius * 1.3f
                    )
                }

                // Outer dotted dashboard indicator
                drawCircle(
                    color = if (isMining) PrimaryCyberGreen.copy(alpha = 0.15f) else LightGridLine.copy(alpha = 0.4f),
                    radius = mainRadius + 8.dp.toPx(),
                    style = Stroke(
                        width = 1.dp.toPx(),
                        pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(
                            floatArrayOf(10f, 15f), 0f
                        )
                    )
                )

                // Outer rotating ring dials
                drawScopeRotate(rotateAngle) {
                    drawCircle(
                        color = if (isMining) PrimaryCyberGreen.copy(alpha = 0.4f) else LightGridLine.copy(alpha = 0.3f),
                        radius = mainRadius,
                        style = Stroke(
                            width = 2.0.dp.toPx(),
                            pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(
                                floatArrayOf(80f, 350f), 0f
                            )
                        )
                    )
                }

                // Inner block progress arc representing continuous 24h completion progress
                drawArc(
                    color = if (isMining) PrimaryCyberGreen else LightGridLine,
                    startAngle = -90f,
                    sweepAngle = progress * 360f,
                    useCenter = false,
                    topLeft = androidx.compose.ui.geometry.Offset(centerOffset - mainRadius, centerOffset - mainRadius),
                    size = androidx.compose.ui.geometry.Size(mainRadius * 2, mainRadius * 2),
                    style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            // Central Ring Core with Logo, Status Or Interactive countdown countdown timer
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .size(136.dp)
                    .clip(CircleShape)
                    .background(CyberBlackBg)
                    .border(2.dp, if (isMining) PrimaryCyberGreen.copy(alpha = 0.6f) else CardBorderColor, CircleShape)
                    .shadow(12.dp, CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = "Gear",
                    tint = if (isMining) PrimaryCyberGreen else CyberTextMuted,
                    modifier = Modifier
                        .size(34.dp)
                        .modifierRotate(if (isMining) rotateAngle * 2.5f else 0f)
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (isMining) "SISA WAKTU" else "OFFLINE",
                    color = if (isMining) PrimaryCyberGreen else CyberTextMuted,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 1.sp
                )
                Text(
                    text = formatCountdown(endTime, isMining),
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
                if (isMining) {
                    Text(
                        text = "Progres: %.1f%%".format(progress * 100f),
                        color = CyberTextMuted,
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Quick Information Protocol Card to assist new users
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, LightGridLine.copy(alpha = 0.2f), RoundedCornerShape(10.dp)),
            colors = CardDefaults.cardColors(containerColor = CyberCardBg.copy(alpha = 0.5f))
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = "Info",
                    tint = PrimaryCyberGreen,
                    modifier = Modifier.size(18.dp)
                )
                Column {
                    Text(
                        text = "Protokol Cloud Aktif 1x24 Jam",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Ketika penambangan dinyalakan, koin IDR terus ditambang di cloud selama 24 jam meskipun aplikasi ditutup. Migrasikan saldo koin Anda setelah selesai.",
                        color = CyberTextMuted,
                        fontSize = 10.sp,
                        lineHeight = 14.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Activation Trigger button
        Button(
            onClick = onToggleMining,
            colors = ButtonDefaults.buttonColors(
                containerColor = if (isMining) Color(0xFFD32F2F) else PrimaryCyberGreen,
                contentColor = if (isMining) Color.White else Color.Black
            ),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("mining_toggle_button")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (isMining) Icons.Default.Close else Icons.Default.PlayArrow,
                    contentDescription = if (isMining) "Stop" else "Start",
                    tint = if (isMining) Color.White else Color.Black
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isMining) "HENTIKAN AKTIVITAS TAMBANG" else "MULAI TAMBANG 1X24 JAM",
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 0.5.sp
                )
            }
        }
    }
}

// ---------------- TAB 1: UPGRADE NODE (TOKO) ----------------
@Composable
fun UpgradeTab(
    nodes: List<MinerNode>,
    mainBalance: Double,
    onBuyNode: (MinerNode) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Text(
            text = "Kompilasi Node Tambang",
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 2.dp)
        )
        Text(
            text = "Beli node menggunakan saldo Dompet Utama untuk meningkatkan hashrate.",
            color = CyberTextMuted,
            fontSize = 11.sp,
            modifier = Modifier.padding(bottom = 12.dp)
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(nodes) { node ->
                val icon = when (node.id) {
                    "CPU_BASIC" -> Icons.Default.Settings
                    "GPU_GTX" -> Icons.Default.Home
                    "ASIC_S19" -> Icons.Default.Build
                    else -> Icons.Default.Star
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = CyberCardBg),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, CardBorderColor, RoundedCornerShape(12.dp))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        // Left Node Details
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xFF1E293B)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = node.name,
                                    tint = PrimaryCyberGreen,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = node.name,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                                Text(
                                    text = "+%.1f MH/s per unit".format(node.hashRatePower),
                                    color = PrimaryCyberGreen,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "Harga: Rp%,.0f".format(node.cost),
                                    color = CyberTextMuted,
                                    fontSize = 10.sp
                                )
                            }
                        }

                        // Right Status & Purchase count toggle
                        Column(
                            horizontalAlignment = Alignment.End
                        ) {
                            Text(
                                text = "Milik: ${node.count}",
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = FontFamily.Monospace,
                                modifier = Modifier.padding(bottom = 4.dp)
                            )

                            Button(
                                onClick = { onBuyNode(node) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (mainBalance >= node.cost) PrimaryCyberGreen else CyberCardBg,
                                    contentColor = if (mainBalance >= node.cost) Color.Black else CyberTextMuted
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier
                                    .height(28.dp)
                                    .border(
                                        width = 1.dp,
                                        color = if (mainBalance >= node.cost) PrimaryCyberGreen else CardBorderColor,
                                        shape = RoundedCornerShape(6.dp)
                                    )
                                    .testTag("buy_node_${node.id}")
                            ) {
                                Text(
                                    text = "UPGRADE",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---------------- TAB 2: SYSTEM PENARIKAN INSTAN ----------------
@Composable
fun WithdrawTab(
    mainBalance: Double,
    withdrawalStatus: WithdrawalState,
    onSubmitWithdraw: (String, String, String) -> Unit,
    onDismissReceipt: () -> Unit
) {
    var selectedWallet by remember { mutableStateOf("DANA") }
    var phoneNumber by remember { mutableStateOf("") }
    var withdrawAmountText by remember { mutableStateOf("") }
    
    val wallets = listOf("DANA", "OVO", "GoPay", "ShopeePay", "LinkAja")

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            // Title
            Text(
                text = "Tarik Saldo Instan ke Dompet Digital",
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 2.dp)
            )
            Text(
                text = "Kirim IDR langsung ke e-wallet pilihan Anda tanpa biaya admin.",
                color = CyberTextMuted,
                fontSize = 11.sp,
                modifier = Modifier.padding(bottom = 12.dp)
            )

            // Dynamic Form
            Card(
                colors = CardDefaults.cardColors(containerColor = CyberCardBg),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, CardBorderColor, RoundedCornerShape(12.dp))
                    .padding(12.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    // Gateway choice Header
                    Text("Pilih Dompet Digital:", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    
                    // Row Grid list items
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        wallets.take(3).forEach { wallet ->
                            val isSelected = selectedWallet == wallet
                            val color = when (wallet) {
                                "DANA" -> Color(0xFF007DFE)
                                "OVO" -> Color(0xFF4C2A86)
                                else -> Color(0xFF00C65A) // GoPay
                            }
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isSelected) color else Color(0xFF1E293B))
                                    .border(
                                        width = 1.dp,
                                        color = if (isSelected) Color.White else Color.Transparent,
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                    .clickable { selectedWallet = wallet }
                                    .padding(vertical = 10.dp)
                            ) {
                                Text(
                                    text = wallet,
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        wallets.drop(3).forEach { wallet ->
                            val isSelected = selectedWallet == wallet
                            val color = when (wallet) {
                                "ShopeePay" -> Color(0xFFFD5E30)
                                else -> Color(0xFFFF1744) // LinkAja
                            }
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isSelected) color else Color(0xFF1E293B))
                                    .border(
                                        width = 1.dp,
                                        color = if (isSelected) Color.White else Color.Transparent,
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                    .clickable { selectedWallet = wallet }
                                    .padding(vertical = 10.dp)
                            ) {
                                Text(
                                    text = wallet,
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    Divider(color = CardBorderColor, modifier = Modifier.padding(vertical = 4.dp))

                    // Account Number Input TextField
                    OutlinedTextField(
                        value = phoneNumber,
                        onValueChange = { if (it.length <= 15) phoneNumber = it },
                        label = { Text("Nomor Ponsel E-Wallet") },
                        placeholder = { Text("Contoh: 081234567890") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PrimaryCyberGreen,
                            unfocusedBorderColor = CardBorderColor,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            unfocusedLabelColor = CyberTextMuted,
                            focusedLabelColor = PrimaryCyberGreen
                        ),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("withdraw_phone_number")
                    )

                    // Amount Input TextField
                    OutlinedTextField(
                        value = withdrawAmountText,
                        onValueChange = { withdrawAmountText = it },
                        label = { Text("Nomor Nominal Penarikan (Rp)") },
                        placeholder = { Text("Contoh: 50.000") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PrimaryCyberGreen,
                            unfocusedBorderColor = CardBorderColor,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            unfocusedLabelColor = CyberTextMuted,
                            focusedLabelColor = PrimaryCyberGreen
                        ),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("withdraw_amount_input")
                    )

                    // Quick Chips presets Row selections
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("20.000", "50.000", "100.000", "250.000").forEach { amountPreset ->
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(0xFF1E293B))
                                    .clickable { withdrawAmountText = amountPreset }
                                    .padding(vertical = 8.dp)
                            ) {
                                Text(
                                    text = "Rp $amountPreset",
                                    color = Color.White,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }

                    // Bottom execute
                    Button(
                        onClick = { onSubmitWithdraw(selectedWallet, phoneNumber, withdrawAmountText) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PrimaryCyberGreen,
                            contentColor = Color.Black
                        ),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .testTag("confirm_withdraw_button")
                    ) {
                        Text(
                            text = "TARIK SALDO INSTAN SECARA AMAN",
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 0.5.sp
                        )
                    }
                }
            }
        }

        // Overlay: Show beautiful digital receipt if success with custom background card dims
        if (withdrawalStatus is WithdrawalState.Success) {
            val receipt = (withdrawalStatus as WithdrawalState.Success).receipt
            ReceiptDialog(receipt = receipt, onDismiss = onDismissReceipt)
        }
    }
}

// ---------------- TAB 3: RIWAYAT TRANSAKSI ----------------
@Composable
fun HistoryTab(
    transactions: List<MiningTransaction>
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Text(
            text = "Riwayat Aktivitas Tambang",
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 2.dp)
        )
        Text(
            text = "Catatan rekaman aktivitas penambangan, migrasi, dan penarikan.",
            color = CyberTextMuted,
            fontSize = 11.sp,
            modifier = Modifier.padding(bottom = 12.dp)
        )

        if (transactions.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Default.List,
                        contentDescription = "Empty",
                        tint = CardBorderColor,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Belum Ada Riwayat",
                        color = CyberTextMuted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Aktifkan mesin penambangan Anda sekarang.",
                        color = CyberTextMuted,
                        fontSize = 10.sp
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(transactions) { tx ->
                    val color = when (tx.type) {
                        "MINING" -> PrimaryCyberGreen
                        "MIGRATION" -> TertiaryAmberWarning
                        "UPGRADE" -> SecondaryCyberPurple
                        else -> Color(0xFFFF4D4D) // WITHDRAWAL
                    }

                    val prefix = when (tx.type) {
                        "MINING" -> "+"
                        "MIGRATION" -> "⇄"
                        "UPGRADE" -> "-"
                        else -> "-"
                    }

                    Card(
                        colors = CardDefaults.cardColors(containerColor = CyberCardBg),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, CardBorderColor, RoundedCornerShape(10.dp))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = tx.label,
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = tx.details,
                                    color = CyberTextMuted,
                                    fontSize = 10.sp
                                )
                                Text(
                                    text = formatTime(tx.timestamp),
                                    color = CyberTextMuted,
                                    fontSize = 9.sp
                                )
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "$prefix " + formatCurrency(tx.amount),
                                    color = color,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace
                                )
                                Box(
                                    modifier = Modifier
                                        .padding(top = 4.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(color.copy(alpha = 0.15f))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = tx.status,
                                        color = color,
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---------------- OVERLAY: REAL-TIME NOTIFICATION BANNER CARDS ----------------
@Composable
fun NotificationOverlay(
    notifications: List<LiveNotification>,
    onDismiss: (Long) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(14.dp)
            .statusBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AnimatedVisibility(
            visible = notifications.isNotEmpty(),
            enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                notifications.forEach { item ->
                    val color = when (item.type) {
                        "MINING" -> PrimaryCyberGreen
                        "MIGRATION" -> TertiaryAmberWarning
                        "UPGRADE" -> SecondaryCyberPurple
                        else -> Color(0xFFFF5252) // WITHDRAWAL
                    }

                    val icon = when (item.type) {
                        "MINING" -> Icons.Default.Settings
                        "MIGRATION" -> Icons.Default.Refresh
                        "UPGRADE" -> Icons.Default.ShoppingCart
                        else -> Icons.Default.Warning
                    }

                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xF3131A26)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .shadow(8.dp, RoundedCornerShape(12.dp))
                            .border(width = 1.dp, color = color.copy(alpha = 0.5f), shape = RoundedCornerShape(12.dp))
                            .clickable { onDismiss(item.id) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = "Alert",
                                tint = color,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                                Text(
                                    text = item.message,
                                    color = CyberTextMuted,
                                    fontSize = 11.sp
                                )
                            }
                            IconButton(
                                onClick = { onDismiss(item.id) },
                                modifier = Modifier.size(20.dp)
                            ) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "Close notifications banner",
                                    tint = CyberTextMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---------------- OVERLAY: PROCESSING MODAL SCREEN ----------------
@Composable
fun LoaderOverlay(
    title: String,
    subtitle: String
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.85f)),
        contentAlignment = Alignment.Center
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = CyberCardBg),
            modifier = Modifier
                .width(280.dp)
                .border(1.dp, CardBorderColor, RoundedCornerShape(16.dp))
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                CircularProgressIndicator(
                    color = PrimaryCyberGreen,
                    strokeWidth = 3.dp,
                    modifier = Modifier.size(48.dp)
                )

                Text(
                    text = title,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    fontFamily = FontFamily.Monospace,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = subtitle,
                    color = PrimaryCyberGreen,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

// ---------------- RECEIPT: INSTANT DIALOG SHEET ----------------
@Composable
fun ReceiptDialog(
    receipt: InstantReceipt,
    onDismiss: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.9f)),
        contentAlignment = Alignment.Center
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = CyberCardBg),
            modifier = Modifier
                .width(320.dp)
                .border(2.dp, PrimaryCyberGreen.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Success Big Check representation
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF00371C)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.Check,
                        contentDescription = "Success Receipt check",
                        tint = PrimaryCyberGreen,
                        modifier = Modifier.size(28.dp)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "STRUK PENARIKAN INSTAN",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = "IDR Coin Mining Protocol",
                    color = CyberTextMuted,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(bottom = 12.dp)
                )

                Divider(color = CardBorderColor, modifier = Modifier.padding(vertical = 4.dp))

                // Detail logs
                ReceiptItem(label = "Nomor ID Transaksi", value = "#IDR-${receipt.txId}")
                ReceiptItem(label = "Tujuan Dompet", value = receipt.phoneNumber)
                ReceiptItem(label = "Dompet Digital", value = receipt.gateway)
                ReceiptItem(label = "Waktu Transfer", value = formatTime(receipt.timestamp))
                ReceiptItem(label = "Kategori Transaksi", value = "Sistem Instan Otomatis")

                Divider(color = CardBorderColor, modifier = Modifier.padding(vertical = 4.dp))

                ReceiptItem(label = "Jumlah Tarik", value = formatCurrency(receipt.amount), valueColor = PrimaryCyberGreen)
                ReceiptItem(label = "Biaya Layanan", value = "Rp 0 (BEBAS BIAYA)", valueColor = Color.LightGray)

                Divider(color = CardBorderColor, modifier = Modifier.padding(vertical = 4.dp))

                Box(
                    modifier = Modifier
                        .padding(vertical = 8.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xFF00371C))
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "STATUS : TRANSAKSI SUKSES",
                        color = PrimaryCyberGreen,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryCyberGreen),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(38.dp)
                ) {
                    Text(
                        text = "SELESAI",
                        color = Color.Black,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}

@Composable
fun ReceiptItem(
    label: String,
    value: String,
    valueColor: Color = Color.White
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, color = CyberTextMuted, fontSize = 11.sp)
        Text(
            text = value,
            color = valueColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace
        )
    }
}

// Custom Helpers
fun formatTime(timestamp: Long): String {
    val sdf = SimpleDateFormat("dd MMM yyyy, HH:mm:ss", Locale.getDefault())
    return sdf.format(Date(timestamp))
}

fun formatCurrency(amount: Double): String {
    return "Rp %,.0f".format(amount).replace(",", ".")
}

// ---------------- TAB 2: REFERRAL (RUJUKAN) ----------------
@Composable
fun ReferralTab(
    state: WalletState?,
    onClaimReferral: (String) -> Unit,
    onSimulateInvite: () -> Unit
) {
    var codeInput by remember { mutableStateOf("") }
    val ownCode = state?.referralCode ?: "IDR-MINER"
    val referredBy = state?.referredBy ?: ""
    val referralCount = state?.referralCount ?: 0
    val totalReferralBonus = state?.referralBonusEarned ?: 0.0

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column {
                Text(
                    text = "Program Afiliasi Tambang",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 2.dp)
                )
                Text(
                    text = "Ajak rekan Anda menambang bersama dan dapatkan bonus saldo instan secara mutualisme.",
                    color = CyberTextMuted,
                    fontSize = 11.sp
                )
            }
        }

        // Card 1: Bagikan Kode Rujukan Anda
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, CardBorderColor.copy(alpha = 0.5f), RoundedCornerShape(12.dp)),
                colors = CardDefaults.cardColors(containerColor = CyberCardBg)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "KODE RUJUKAN ANDA",
                        color = CyberTextMuted,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF1E293B))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = ownCode,
                            color = PrimaryCyberGreen,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 1.5.sp
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.clickable {
                                onSimulateInvite()
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = "Share",
                                tint = PrimaryCyberGreen,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Bagikan",
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Bagikan kode rujukan Anda. Ketika teman bergabung, Anda mendapatkan Rp 20.000 saldo gratis!",
                        color = CyberTextMuted,
                        fontSize = 10.sp,
                        lineHeight = 14.sp
                    )
                }
            }
        }

        // Card 2: Klaim Kode Rujukan Teman Anda
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, CardBorderColor.copy(alpha = 0.5f), RoundedCornerShape(12.dp)),
                colors = CardDefaults.cardColors(containerColor = CyberCardBg)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "GUNAKAN RUJUKAN TEMAN",
                        color = CyberTextMuted,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )

                    if (referredBy.isNotEmpty()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF1B3B2B))
                                .padding(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = "Selesai",
                                tint = PrimaryCyberGreen,
                                modifier = Modifier.size(20.dp)
                            )
                            Column {
                                Text(
                                    text = "Rujukan Terpakai",
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Menggunakan pengundang: $referredBy",
                                    color = CyberTextMuted,
                                    fontSize = 10.sp
                                )
                            }
                        }
                    } else {
                        OutlinedTextField(
                            value = codeInput,
                            onValueChange = { if (it.length <= 15) codeInput = it },
                            placeholder = { Text("Masukkan kode rujukan (cth: IDR-XYZ)") },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = PrimaryCyberGreen,
                                unfocusedBorderColor = CardBorderColor,
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                cursorColor = PrimaryCyberGreen
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                        
                        Spacer(modifier = Modifier.height(10.dp))
                        
                        Button(
                            onClick = { onClaimReferral(codeInput) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PrimaryCyberGreen,
                                contentColor = Color.Black
                            ),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.fillMaxWidth().height(42.dp)
                        ) {
                            Text(
                                text = "KLAIM BONUS Rp 15.000 + 0.2 MH/s",
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }
            }
        }

        // Card 3: Statistik Keuntungan Rujukan
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, CardBorderColor.copy(alpha = 0.5f), RoundedCornerShape(12.dp)),
                colors = CardDefaults.cardColors(containerColor = CyberCardBg)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "STATISTIK AFILIASI ANDA",
                        color = CyberTextMuted,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )
                    
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Total referees
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF1E293B))
                                .padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("Total Teman", color = CyberTextMuted, fontSize = 10.sp)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "$referralCount orang",
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        
                        // Total bonus
                        Column(
                            modifier = Modifier
                                .weight(1.2f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF1E293B))
                                .padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("Bonus Didapatkan", color = CyberTextMuted, fontSize = 10.sp)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = formatCurrency(totalReferralBonus),
                                color = PrimaryCyberGreen,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }
            }
        }

        // Premium simulated button to show friend registration
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, PrimaryCyberGreen.copy(alpha = 0.3f), RoundedCornerShape(12.dp)),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF0F1B15))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "ZONA UJI COBA SIMULATOR",
                        color = PrimaryCyberGreen,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                    Text(
                        text = "Gunakan tombol uji coba rujukan di bawah ini untuk mensimulasikan teman mendaftar menggunakan kode Anda, lalu lihat bertambahnya saldo Dompet Utama Anda secara real-time!",
                        color = CyberTextMuted,
                        fontSize = 10.sp,
                        textAlign = TextAlign.Center,
                        lineHeight = 14.sp,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )
                    
                    Button(
                        onClick = onSimulateInvite,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF1A3F2C),
                            contentColor = PrimaryCyberGreen
                        ),
                        border = androidx.compose.foundation.BorderStroke(1.dp, PrimaryCyberGreen.copy(alpha = 0.7f)),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth().height(38.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Simulate invite",
                            tint = PrimaryCyberGreen,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "SIMULASI TEMAN JOIN KODE ANDA",
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }
        }
    }
}
