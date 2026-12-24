package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.AssignmentTurnedIn
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.AssignmentTurnedIn
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.configureAppCheck
import com.example.auth.signOutUser
import com.example.data.AppConstants
import com.example.data.FoundationRepository
import com.example.data.GeminiAiRepository
import com.example.ui.AppTab
import com.example.ui.AuthScreen
import com.example.ui.BeneficiaryDetailSheet
import com.example.ui.DashboardScreen
import com.example.ui.FoundationViewModel
import com.example.ui.RecordsScreen
import com.example.ui.RegisterFormScreen
import com.example.ui.SettingsScreen
import com.example.ui.StaffScreen
import com.example.ui.theme.Emerald600
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.Navy100
import com.example.ui.theme.Navy800
import com.example.ui.theme.Navy900
import com.example.ui.theme.Saffron50
import com.example.ui.theme.Saffron500
import com.example.ui.theme.Saffron700
import com.example.ui.theme.Slate100
import com.example.ui.theme.Slate600
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Required FIRST before any Compose UI, ViewModel, or Firebase AI calls
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                PawanrajeAppRoot()
            }
        }
    }
}

@Composable
private fun PawanrajeAppRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    if (currentUser == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        val uid = currentUser!!.uid
        val displayName = currentUser!!.displayName.orEmpty().ifBlank { currentUser!!.email.orEmpty() }
        key(uid) {
            AuthenticatedAppShell(
                currentUserId = uid,
                displayName = displayName
            )
        }
    }
}

@Composable
private fun AuthenticatedAppShell(
    currentUserId: String,
    displayName: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    val vm: FoundationViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                FoundationViewModel(
                    repository = FoundationRepository(context.applicationContext),
                    aiRepository = GeminiAiRepository(),
                    currentUserName = displayName
                )
            }
        }
    )

    val activeTab by vm.activeTab.collectAsStateWithLifecycle()
    val selectedDetail by vm.selectedDetail.collectAsStateWithLifecycle()
    val userProfile by vm.userProfileState.collectAsStateWithLifecycle()

    LaunchedEffect(vm) {
        vm.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    BackHandler(enabled = activeTab != AppTab.DASHBOARD && selectedDetail == null) {
        vm.selectTab(AppTab.DASHBOARD)
    }

    val performSignOut: () -> Unit = {
        signOutUser(credentialManager = credentialManager, scope = scope)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize().background(Slate100)) {
        val isExpanded = maxWidth >= 840.dp

        Scaffold(
            containerColor = Slate100,
            contentWindowInsets = WindowInsets.navigationBars,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Branded Navy Header
                    Surface(
                        color = Navy800,
                        shadowElevation = 4.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .statusBarsPadding()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color.White.copy(alpha = 0.12f),
                                border = BorderStroke(1.5.dp, Saffron500)
                            ) {
                                Icon(
                                    Icons.Default.Shield,
                                    contentDescription = "पवनराजे फाउंडेशन",
                                    tint = Color.White,
                                    modifier = Modifier.padding(7.dp).size(22.dp)
                                )
                            }
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = AppConstants.ORG_NAME,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "हेल्पलाईन: ${AppConstants.OFFICIAL_HELPLINE}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.85f),
                                    maxLines = 1
                                )
                            }
                            // Cloud Sync Pill
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Emerald600.copy(alpha = 0.25f),
                                border = BorderStroke(1.dp, Emerald600.copy(alpha = 0.7f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Box(Modifier.size(7.dp).background(Color(0xFF4ADE80), CircleShape))
                                    Text("सिंक", style = MaterialTheme.typography.labelSmall, color = Color.White)
                                }
                            }
                            IconButton(
                                onClick = performSignOut,
                                modifier = Modifier.testTag("header_logout_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Logout, "बाहेर पडा", tint = Color.White)
                            }
                        }
                    }
                    // Free service notice strip
                    Surface(color = Saffron50, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = AppConstants.FREE_SERVICE_NOTICE,
                            color = Saffron700,
                            style = MaterialTheme.typography.labelSmall,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            },
            bottomBar = {
                if (!isExpanded) {
                    NavigationBar(
                        containerColor = Color.White,
                        tonalElevation = 4.dp
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { vm.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = tabIcon(tab, selected),
                                        contentDescription = tab.label,
                                        modifier = Modifier.size(22.dp)
                                    )
                                },
                                label = {
                                    Text(
                                        text = tab.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
                                        maxLines = 1
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = Navy800,
                                    selectedTextColor = Navy800,
                                    indicatorColor = Navy100,
                                    unselectedIconColor = Slate600,
                                    unselectedTextColor = Slate600
                                ),
                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isExpanded) {
                    NavigationRail(
                        containerColor = Color.White,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(Modifier.weight(0.1f))
                        AppTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { vm.selectTab(tab) },
                                icon = { Icon(tabIcon(tab, selected), tab.label) },
                                label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                        Spacer(Modifier.weight(1f))
                    }
                }

                Box(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(modifier = Modifier.widthIn(max = 960.dp).fillMaxSize()) {
                        when (activeTab) {
                            AppTab.DASHBOARD -> DashboardScreen(vm)
                            AppTab.REGISTER -> RegisterFormScreen(vm)
                            AppTab.RECORDS -> RecordsScreen(vm)
                            AppTab.STAFF -> StaffScreen(vm)
                            AppTab.SETTINGS -> SettingsScreen(vm, onSignOut = performSignOut)
                        }
                    }
                }
            }
        }
    }

    selectedDetail?.let { record ->
        BeneficiaryDetailSheet(
            record = record,
            viewModel = vm,
            letterheadMode = userProfile?.letterheadMode ?: false,
            onDismiss = { vm.closeDetail() }
        )
    }
}

private fun tabIcon(tab: AppTab, selected: Boolean) = when (tab) {
    AppTab.DASHBOARD -> if (selected) Icons.Filled.Dashboard else Icons.Outlined.Dashboard
    AppTab.REGISTER -> if (selected) Icons.Filled.AddCircle else Icons.Outlined.AddCircleOutline
    AppTab.RECORDS -> if (selected) Icons.Filled.AssignmentTurnedIn else Icons.Outlined.AssignmentTurnedIn
    AppTab.STAFF -> if (selected) Icons.Filled.Group else Icons.Outlined.Group
    AppTab.SETTINGS -> if (selected) Icons.Filled.Settings else Icons.Outlined.Settings
}
