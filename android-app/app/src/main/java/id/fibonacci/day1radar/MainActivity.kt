package id.fibonacci.day1radar

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import kotlinx.coroutines.launch

private val DarkBg = Color(0xFF0F1117)
private val CardBg = Color(0xFF1A1D26)
private val AccentGreen = Color(0xFF10B981)
private val AccentBlue = Color(0xFF3B82F6)
private val AccentOrange = Color(0xFFF59E0B)
private val TextMuted = Color(0xFF9CA3AF)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        RadarNotificationWorker.jadwalkanRadarOtomatis(this)

        setContent {
            val darkScheme = darkColorScheme(
                primary = AccentGreen,
                background = DarkBg,
                surface = CardBg,
                onBackground = Color.White,
                onSurface = Color.White
            )
            MaterialTheme(colorScheme = darkScheme) {
                Day1RadarApp()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Day1RadarApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)

    var selectedMainCategory by remember { mutableStateOf("game") } // "game" atau "aplikasi"
    var selectedSubTab by remember { mutableIntStateOf(0) } // 0: Baru Rilis, 1: Pre-Register, 2: Early Access

    var radarData by remember { mutableStateOf(RadarDatabase()) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    fun loadData() {
        scope.launch {
            isLoading = true
            errorMessage = null
            try {
                radarData = GitHubRadarClient.api.getLatestItems()
            } catch (e: Exception) {
                errorMessage = "Gagal memuat data dari GitHub: ${e.localizedMessage ?: "Periksa koneksi internet"}"
            } finally {
                isLoading = false
            }
        }
    }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        loadData()
    }

    val activeGroup = if (selectedMainCategory == "game") radarData.game else radarData.aplikasi
    val subTabs = listOf(
        "Baru Rilis (${activeGroup.baruRilis.size})",
        "Pre-Register (${activeGroup.preRegister.size})",
        "Early Access (${activeGroup.earlyAccess.size})"
    )
    val currentItems = when (selectedSubTab) {
        0 -> activeGroup.baruRilis
        1 -> activeGroup.preRegister
        else -> activeGroup.earlyAccess
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(drawerContainerColor = CardBg) {
                Spacer(Modifier.height(20.dp))
                Row(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Radar, contentDescription = null, tint = AccentGreen, modifier = Modifier.size(30.dp))
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("Day-1 Radar", fontWeight = FontWeight.Bold, fontSize = 20.sp, color = Color.White)
                        Text("Play Store Tracker • ID", fontSize = 12.sp, color = TextMuted)
                    }
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 16.dp), color = Color(0xFF2B303E))

                NavigationDrawerItem(
                    icon = { Icon(Icons.Default.SportsEsports, contentDescription = null) },
                    label = { Text("Game", fontWeight = FontWeight.SemiBold) },
                    selected = selectedMainCategory == "game",
                    onClick = {
                        selectedMainCategory = "game"
                        scope.launch { drawerState.close() }
                    },
                    modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                )
                NavigationDrawerItem(
                    icon = { Icon(Icons.Default.Apps, contentDescription = null) },
                    label = { Text("Aplikasi", fontWeight = FontWeight.SemiBold) },
                    selected = selectedMainCategory == "aplikasi",
                    onClick = {
                        selectedMainCategory = "aplikasi"
                        scope.launch { drawerState.close() }
                    },
                    modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                )

                Spacer(Modifier.weight(1f))
                if (radarData.lastUpdated.isNotEmpty()) {
                    Text(
                        text = "Update Server:\n${radarData.lastUpdated}",
                        fontSize = 12.sp,
                        color = TextMuted,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            }
        }
    ) {
        Scaffold(
            containerColor = DarkBg,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = DarkBg),
                    navigationIcon = {
                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                            Icon(Icons.Default.Menu, contentDescription = "Menu", tint = Color.White)
                        }
                    },
                    title = {
                        Column {
                            Text(
                                text = if (selectedMainCategory == "game") "🎮 Radar Game" else "📱 Radar Aplikasi",
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp
                            )
                            if (radarData.lastUpdated.isNotEmpty()) {
                                Text("Sync: ${radarData.lastUpdated}", fontSize = 11.sp, color = TextMuted)
                            }
                        }
                    },
                    actions = {
                        IconButton(onClick = { loadData() }) {
                            Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = AccentGreen)
                        }
                    }
                )
            }
        ) { paddingValues ->
            Column(modifier = Modifier.padding(paddingValues).fillMaxSize()) {
                ScrollableTabRow(
                    selectedTabIndex = selectedSubTab,
                    containerColor = DarkBg,
                    contentColor = Color.White,
                    edgePadding = 12.dp
                ) {
                    subTabs.forEachIndexed { index, title ->
                        Tab(
                            selected = selectedSubTab == index,
                            onClick = { selectedSubTab = index },
                            text = {
                                Text(
                                    text = title,
                                    fontWeight = if (selectedSubTab == index) FontWeight.Bold else FontWeight.Normal,
                                    color = if (selectedSubTab == index) AccentGreen else TextMuted
                                )
                            }
                        )
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    when {
                        isLoading -> {
                            CircularProgressIndicator(
                                color = AccentGreen,
                                modifier = Modifier.align(Alignment.Center)
                            )
                        }
                        errorMessage != null -> {
                            Column(
                                modifier = Modifier.align(Alignment.Center).padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(errorMessage!!, color = Color(0xFFF87171), fontSize = 14.sp)
                                Spacer(Modifier.height(12.dp))
                                Button(onClick = { loadData() }) {
                                    Text("Coba Lagi")
                                }
                            }
                        }
                        currentItems.isEmpty() -> {
                            Text(
                                text = "Belum ada temuan pada kategori ini.\nRadar otomatis memindai setiap 30 menit.",
                                color = TextMuted,
                                fontSize = 14.sp,
                                modifier = Modifier.align(Alignment.Center).padding(24.dp)
                            )
                        }
                        else -> {
                            LazyColumn(
                                contentPadding = PaddingValues(12.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(currentItems, key = { "${selectedMainCategory}_${selectedSubTab}_${it.appId}" }) { item ->
                                    RadarExpandableCard(item = item, subTabIndex = selectedSubTab)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RadarExpandableCard(item: RadarItem, subTabIndex: Int) {
    val context = LocalContext.current
    var expanded by remember { mutableStateOf(false) }

    val badgeColor = when (subTabIndex) {
        0 -> AccentGreen
        1 -> AccentBlue
        else -> AccentOrange
    }

    fun bukaUrl(url: String) {
        if (url.isNotBlank()) {
            try {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            } catch (_: Exception) { }
        }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = CardBg),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { expanded = !expanded }
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AsyncImage(
                    model = item.icon,
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(60.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF282C37))
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.title,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${item.developer} • ${item.genre}",
                        fontSize = 12.sp,
                        color = TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            color = badgeColor.copy(alpha = 0.18f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "Rilis: ${item.releasedDate}",
                                color = badgeColor,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(item.score, fontSize = 12.sp, color = AccentOrange, fontWeight = FontWeight.Medium)
                    }
                }
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = null,
                    tint = TextMuted
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(modifier = Modifier.padding(top = 14.dp)) {
                    HorizontalDivider(color = Color(0xFF2B303E))
                    Spacer(Modifier.height(10.dp))

                    if (item.summary.isNotBlank()) {
                        Text(item.summary, fontSize = 13.sp, color = Color(0xFFD1D5DB))
                        Spacer(Modifier.height(10.dp))
                    }

                    InfoRow("Terdeteksi Radar", item.detectedAt)
                    InfoRow("Open Beta", item.openBeta)
                    InfoRow("Closed Beta", item.closedBeta)

                    if (item.media.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        Text("Galeri Media & Preview", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = TextMuted)
                        Spacer(Modifier.height(6.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(item.media) { media ->
                                Box(
                                    modifier = Modifier
                                        .width(170.dp)
                                        .height(100.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color(0xFF282C37))
                                        .clickable { bukaUrl(media.url) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    AsyncImage(
                                        model = media.thumbnail.ifBlank { media.url },
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    if (media.type == "video") {
                                        Surface(
                                            color = Color.Black.copy(alpha = 0.65f),
                                            shape = CircleShape
                                        ) {
                                            Icon(
                                                Icons.Default.PlayArrow,
                                                contentDescription = "Putar Video",
                                                tint = Color.White,
                                                modifier = Modifier.padding(8.dp).size(28.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { bukaUrl(item.playstoreUrl) },
                            colors = ButtonDefaults.buttonColors(containerColor = AccentGreen),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Shop, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Play Store", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.Black)
                        }
                        if (item.discordUrl.isNotBlank()) {
                            OutlinedButton(onClick = { bukaUrl(item.discordUrl) }) {
                                Text("Discord", fontSize = 12.sp)
                            }
                        }
                        if (item.facebookUrl.isNotBlank()) {
                            OutlinedButton(onClick = { bukaUrl(item.facebookUrl) }) {
                                Text("FB", fontSize = 12.sp)
                            }
                        }
                        if (item.websiteUrl.isNotBlank()) {
                            OutlinedButton(onClick = { bukaUrl(item.websiteUrl) }) {
                                Text("Web", fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, fontSize = 12.sp, color = TextMuted)
        Text(value, fontSize = 12.sp, color = Color.White, fontWeight = FontWeight.Medium)
    }
}