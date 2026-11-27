package com.m00seInc.devToggle

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.database.ContentObserver
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import android.content.ComponentName
import android.os.Build
import android.service.quicksettings.TileService
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts

class MainActivity : ComponentActivity() {

    private val prefsName = "devToggle_prefs"
    private val keyScreenOffToggle = "screen_off_toggle"
    private val keyLocationScreenOffToggle = "location_screen_off_toggle"
    private val keyLowPowerDataSaverToggle = "low_power_data_saver_toggle"
    private var hasRequiredPermissions by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            DevToggleApp()
        }
    }

    override fun onResume() {
        super.onResume()
        hasRequiredPermissions = checkAllPermissionsGranted()
    }

    private fun checkAllPermissionsGranted(): Boolean {
        val secureGranted = checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED
        val notificationGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        return secureGranted && notificationGranted
    }

    @Composable
    fun DevToggleApp() {
        val context = this
        val sharedPrefs = remember { context.getSharedPreferences(prefsName, Context.MODE_PRIVATE) }

        val notificationPermissionLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestPermission()
        ) { _ ->
            hasRequiredPermissions = checkAllPermissionsGranted()
        }

        var isDevEnabled by remember { mutableStateOf(getDevelopmentSettingsState()) }
        var isScreenOffTrackingEnabled by remember {
            mutableStateOf(sharedPrefs.getBoolean(keyScreenOffToggle, false))
        }
        var isLocationTrackingEnabled by remember {
            mutableStateOf(sharedPrefs.getBoolean(keyLocationScreenOffToggle, false))
        }
        var isLowPowerDataSaverTrackingEnabled by remember {
            mutableStateOf(sharedPrefs.getBoolean(keyLowPowerDataSaverToggle, false))
        }

        val configuration = LocalConfiguration.current
        val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

        // Unified Background Service Lifecycle Controller
        LaunchedEffect(isScreenOffTrackingEnabled, isLocationTrackingEnabled, isLowPowerDataSaverTrackingEnabled) {
            val intent = Intent(context, ScreenOffService::class.java)
            if (isScreenOffTrackingEnabled || isLocationTrackingEnabled || isLowPowerDataSaverTrackingEnabled) {
                context.startService(intent)
            } else {
                context.stopService(intent)
            }
        }

        // Active permission polling mechanism for seamless live ADB grants
        LaunchedEffect(hasRequiredPermissions) {
            while (!hasRequiredPermissions) {
                delay(1000)
                hasRequiredPermissions = context.checkAllPermissionsGranted()
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .padding(horizontal = 24.dp, vertical = if (isLandscape) 16.dp else 32.dp)
        ) {
            // Branding Header Matrix
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .align(Alignment.TopStart)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "D E V T O G G L E",
                        color = Color.White,
                        fontSize = 16.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                    Text(
                        text = "SYS.LOC",
                        color = Color(0xFF444444),
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = if (isLandscape) 10.dp else 0.dp)
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(Color(0xFF1A1A1A))
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "v1.1.2 / STABLE",
                    color = Color.Gray,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 0.5.sp
                )
            }

            if (hasRequiredPermissions) {
                DisposableEffect(Unit) {
                    val resolver = context.contentResolver
                    val uri = Settings.Global.getUriFor(Settings.Global.DEVELOPMENT_SETTINGS_ENABLED)
                    val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
                        override fun onChange(selfChange: Boolean, uri: Uri?) {
                            super.onChange(selfChange, uri)
                            isDevEnabled = getDevelopmentSettingsState()

                            // FIX: Update System UI Quick Settings tile cache immediately
                            TileService.requestListeningState(
                                context,
                                ComponentName(context, DeveloperTileService::class.java)
                            )
                        }
                    }
                    resolver.registerContentObserver(uri, false, observer)
                    onDispose {
                        resolver.unregisterContentObserver(observer)
                    }
                }

                // Dynamic Orientation Dashboard Split Matrix
                if (isLandscape) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(BiasAlignment(0f, 0.45f))
                            // THE FIX: Forces the Row's height to strictly match the total height of its tallest child (the right column)
                            .height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Left Pane Half: DEV Master Switch Target
                        val buttonBgColor = if (isDevEnabled) Color.White else Color(0xFF0A0A0A)
                        val buttonTextColor = if (isDevEnabled) Color.Black else Color.White
                        val buttonBorderColor = if (isDevEnabled) Color.White else Color(0xFF222222)

                        Box(
                            modifier = Modifier
                                .weight(1.3f)
                                // THE FIX: Fills the exact vertical distance calculated by the parent intrinsic layout bounds
                                .fillMaxHeight()
                                .background(buttonBgColor, shape = RoundedCornerShape(20.dp))
                                .border(BorderStroke(1.dp, buttonBorderColor), RoundedCornerShape(20.dp))
                                .clickable {
                                    val nextState = if (isDevEnabled) 0 else 1
                                    try {
                                        Settings.Global.putInt(
                                            context.contentResolver,
                                            Settings.Global.DEVELOPMENT_SETTINGS_ENABLED,
                                            nextState
                                        )
                                        isDevEnabled = nextState == 1

                                        // FIX: Push fresh state to the tile cache instantly on click
                                        TileService.requestListeningState(
                                            context,
                                            ComponentName(context, DeveloperTileService::class.java)
                                        )
                                    } catch (_: SecurityException) {}
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "DEV",
                                    color = buttonTextColor,
                                    fontSize = 32.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 4.sp
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = if (isDevEnabled) "• ACTIVE •" else "I N A C T I V E",
                                    color = if (isDevEnabled) Color.Black.copy(alpha = 0.6f) else Color(0xFF555555),
                                    fontSize = 9.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp
                                )
                            }
                        }

                        // Right Pane Half: Stacked Automation Cards (Dictates the height of the Row)
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            ScreenOffToggleCard(
                                title = "DEVELOP  TOGGLE",
                                activeSubText = "SCREEN_OFF_AUTO_FORCE_ON_ENABLED",
                                inactiveSubText = "SCREEN_OFF_AUTO_FORCE_ON_DISABLED",
                                isEnabled = isScreenOffTrackingEnabled,
                                onToggleChange = { nextState ->
                                    sharedPrefs.edit().putBoolean(keyScreenOffToggle, nextState).apply()
                                    isScreenOffTrackingEnabled = nextState
                                }
                            )
                            ScreenOffToggleCard(
                                title = "LOCATION TOGGLE",
                                activeSubText = "SCREEN_OFF_AUTO_FORCE_OFF_ENABLED",
                                inactiveSubText = "SCREEN_OFF_AUTO_FORCE_OFF_DISABLED",
                                isEnabled = isLocationTrackingEnabled,
                                onToggleChange = { nextState ->
                                    sharedPrefs.edit().putBoolean(keyLocationScreenOffToggle, nextState).apply()
                                    isLocationTrackingEnabled = nextState
                                }
                            )
                            ScreenOffToggleCard(
                                title = "LOW-POWER DATA-SAVER TOGGLE",
                                activeSubText = "SCREEN_OFF_LP_DATA_SAVER_ENABLED",
                                inactiveSubText = "SCREEN_OFF_LP_DATA_SAVER_DISABLED",
                                isEnabled = isLowPowerDataSaverTrackingEnabled,
                                onToggleChange = { nextState ->
                                    sharedPrefs.edit().putBoolean(keyLowPowerDataSaverToggle, nextState).apply()
                                    isLowPowerDataSaverTrackingEnabled = nextState
                                }
                            )
                        }
                    }
                } else {
                    // Portrait Control Flow Structure
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        val buttonBgColor = if (isDevEnabled) Color.White else Color(0xFF0A0A0A)
                        val buttonTextColor = if (isDevEnabled) Color.Black else Color.White
                        val buttonBorderColor = if (isDevEnabled) Color.White else Color(0xFF222222)

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1.7f)
                                .background(buttonBgColor, shape = RoundedCornerShape(20.dp))
                                .border(BorderStroke(1.dp, buttonBorderColor), RoundedCornerShape(20.dp))
                                .clickable {
                                    val nextState = if (isDevEnabled) 0 else 1
                                    try {
                                        Settings.Global.putInt(
                                            context.contentResolver,
                                            Settings.Global.DEVELOPMENT_SETTINGS_ENABLED,
                                            nextState
                                        )
                                        isDevEnabled = nextState == 1

                                        // FIX: Push fresh state to the tile cache instantly on click
                                        TileService.requestListeningState(
                                            context,
                                            ComponentName(context, DeveloperTileService::class.java)
                                        )
                                    } catch (_: SecurityException) {}
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "DEV",
                                    color = buttonTextColor,
                                    fontSize = 36.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 4.sp
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = if (isDevEnabled) "• ACTIVE •" else "I N A C T I V E",
                                    color = if (isDevEnabled) Color.Black.copy(alpha = 0.6f) else Color(0xFF555555),
                                    fontSize = 9.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(bottom = 12.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            ScreenOffToggleCard(
                                title = "DEVELOP  TOGGLE",
                                activeSubText = "SCREEN_OFF_AUTO_FORCE_ON_ENABLED",
                                inactiveSubText = "SCREEN_OFF_AUTO_FORCE_ON_DISABLED",
                                isEnabled = isScreenOffTrackingEnabled,
                                onToggleChange = { nextState ->
                                    sharedPrefs.edit().putBoolean(keyScreenOffToggle, nextState).apply()
                                    isScreenOffTrackingEnabled = nextState
                                }
                            )
                            ScreenOffToggleCard(
                                title = "LOCATION TOGGLE",
                                activeSubText = "SCREEN_OFF_AUTO_FORCE_OFF_ENABLED",
                                inactiveSubText = "SCREEN_OFF_AUTO_FORCE_OFF_DISABLED",
                                isEnabled = isLocationTrackingEnabled,
                                onToggleChange = { nextState ->
                                    sharedPrefs.edit().putBoolean(keyLocationScreenOffToggle, nextState).apply()
                                    isLocationTrackingEnabled = nextState
                                }
                            )
                            ScreenOffToggleCard(
                                title = "LOW-POWER DATA-SAVER TOGGLE",
                                activeSubText = "SCREEN_OFF_LP_DATA_SAVER_ENABLED",
                                inactiveSubText = "SCREEN_OFF_LP_DATA_SAVER_DISABLED",
                                isEnabled = isLowPowerDataSaverTrackingEnabled,
                                onToggleChange = { nextState ->
                                    sharedPrefs.edit().putBoolean(keyLowPowerDataSaverToggle, nextState).apply()
                                    isLowPowerDataSaverTrackingEnabled = nextState
                                }
                            )
                        }
                    }
                }
            } else {
                InitializationPermissionScreen(
                    isLandscape = isLandscape,
                    onTriggerNotificationRequest = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                )
            }
        }
    }

    @Composable
    private fun BoxScope.InitializationPermissionScreen(
        isLandscape: Boolean,
        onTriggerNotificationRequest: () -> Unit
    ) {
        val context = this@MainActivity
        val adbCommand = "adb shell pm grant com.m00seInc.devToggle android.permission.WRITE_SECURE_SETTINGS"
        var isCopied by remember { mutableStateOf(false) }

        val missingSecureWrite = context.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) != PackageManager.PERMISSION_GRANTED
        val missingNotification = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED

        LaunchedEffect(isCopied) {
            if (isCopied) {
                delay(2000)
                isCopied = false
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth(if (isLandscape) 0.85f else 1.0f)
                .align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "SYSTEM ACCESS INITIALIZATION",
                color = Color.White,
                fontSize = if (isLandscape) 13.sp else 14.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
                textAlign = TextAlign.Center
            )

            Text(
                text = "Elevated profile configurations are required to maintain foreground operations and modify hardware subsystem variables cleanly.",
                color = Color.Gray,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                textAlign = TextAlign.Center,
                lineHeight = 16.sp,
                modifier = Modifier.padding(horizontal = 12.dp)
            )

            Spacer(modifier = Modifier.height(4.dp))

            if (missingNotification) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF070707), shape = RoundedCornerShape(14.dp))
                        .border(BorderStroke(1.dp, Color(0xFF161616)), shape = RoundedCornerShape(14.dp))
                        .clickable { onTriggerNotificationRequest() }
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "POST_NOTIFICATIONS STATUS: [ ACCESS_DENIED ]",
                        color = Color(0xFFFF5555),
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Start
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Required by the OS to deploy the background automation channel notification panel and preserve hardware handshake limits.",
                        color = Color.DarkGray,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Start,
                        lineHeight = 14.sp
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF161616)))
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "TAP CONTAINER TO GRANT RUNTIME ACCESS",
                        color = Color.White,
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                }
            }

            if (missingSecureWrite) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF070707), shape = RoundedCornerShape(14.dp))
                        .border(BorderStroke(1.dp, Color(0xFF161616)), shape = RoundedCornerShape(14.dp))
                        .clickable {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            val clip = ClipData.newPlainText("adb_command", adbCommand)
                            clipboard.setPrimaryClip(clip)
                            isCopied = true
                        }
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = adbCommand,
                        color = Color(0xFF999999),
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        textAlign = TextAlign.Start,
                        lineHeight = 15.sp,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF161616)))
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = if (isCopied) "• COPIED TO TERMINAL CLI •" else "TAP CONTAINER TO COPY ADB DELEGATION COMMAND",
                        color = if (isCopied) Color.White else Color(0xFF555555),
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                }
            }
        }
    }

    @Composable
    private fun ScreenOffToggleCard(
        title: String,
        activeSubText: String,
        inactiveSubText: String,
        isEnabled: Boolean,
        onToggleChange: (Boolean) -> Unit
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF070707), shape = RoundedCornerShape(16.dp))
                .border(BorderStroke(1.dp, Color(0xFF141414)), shape = RoundedCornerShape(16.dp))
                .padding(vertical = 16.dp, horizontal = 20.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = title,
                    color = if (isEnabled) Color.White else Color(0xFF666666),
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (isEnabled) activeSubText else inactiveSubText,
                    color = if (isEnabled) Color.Gray else Color(0xFF333333),
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
            }

            Box(
                modifier = Modifier
                    .width(46.dp)
                    .height(24.dp)
                    .background(color = if (isEnabled) Color(0xFF222222) else Color(0xFF111111), shape = CircleShape)
                    .border(BorderStroke(1.dp, Color(0xFF2A2A2A)), CircleShape)
                    .clickable { onToggleChange(!isEnabled) }
                    .padding(3.dp),
                contentAlignment = if (isEnabled) Alignment.CenterEnd else Alignment.CenterStart
            ) {
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .background(color = if (isEnabled) Color.White else Color(0xFF444444), shape = CircleShape)
                )
            }
        }
    }

    private fun getDevelopmentSettingsState(): Boolean {
        return try {
            Settings.Global.getInt(contentResolver, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0) == 1
        } catch (_: Exception) {
            false
        }
    }
}