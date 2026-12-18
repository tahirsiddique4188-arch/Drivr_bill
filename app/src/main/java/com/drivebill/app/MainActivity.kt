package com.drivebill.app

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.drivebill.app.drive.GoogleDriveSyncClient
import com.drivebill.app.payment.UpiAndWhatsAppHelper
import com.drivebill.app.ui.components.DriveSyncBadge
import com.drivebill.app.ui.screens.BillingScreen
import com.drivebill.app.ui.screens.CustomersScreen
import com.drivebill.app.ui.screens.DashboardScreen
import com.drivebill.app.ui.screens.DriveSettingsScreen
import com.drivebill.app.ui.screens.LoginScreen
import com.drivebill.app.ui.screens.StockScreen
import com.drivebill.app.ui.theme.ClayCanvas
import com.drivebill.app.ui.theme.ClayInk
import com.drivebill.app.ui.theme.ClayMuted
import com.drivebill.app.ui.theme.DriveBillClayTheme
import com.drivebill.app.viewmodel.DriveBillViewModel
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.Scope
import java.util.Locale

class MainActivity : ComponentActivity() {

    private val viewModel: DriveBillViewModel by viewModels()
    private lateinit var googleSignInClient: GoogleSignInClient

    private val googleSignInLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
        try {
            val account = task.getResult(ApiException::class.java)
            if (account != null) {
                viewModel.onGoogleSignedIn(account, isRestore = false)
            }
        } catch (_: Exception) {
        }
    }

    private fun isNotificationListenerEnabled(): Boolean {
        val enabled = Settings.Secure.getString(contentResolver, "enabled_notification_listeners") ?: return false
        return enabled.contains(packageName)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestEmail()
            .requestScopes(Scope(GoogleDriveSyncClient.DRIVE_FILE_SCOPE))
            .build()
        googleSignInClient = GoogleSignIn.getClient(this, gso)

        setContent {
            DriveBillClayTheme {
                DriveBillAppRoot(
                    viewModel = viewModel,
                    isListenerEnabled = { isNotificationListenerEnabled() },
                    onGoogleSignIn = { googleSignInLauncher.launch(googleSignInClient.signInIntent) },
                    onSignOut = {
                        googleSignInClient.signOut().addOnCompleteListener { viewModel.onSignedOut() }
                    },
                    onOpenListenerSettings = {
                        runCatching { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
                    },
                    onOpenAccessibilitySettings = {
                        runCatching { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
                    },
                    onSendPdfWhatsApp = { phone, pdf, msg ->
                        UpiAndWhatsAppHelper.sendPdfToCustomerWhatsApp(this, phone, pdf, msg)
                    },
                    onPrintPdf = { pdf, title ->
                        UpiAndWhatsAppHelper.printPdfDocument(this, pdf, title)
                    },
                    onOpenWhatsAppReminder = { phone, msg ->
                        UpiAndWhatsAppHelper.openWhatsAppReminder(this, phone, msg)
                    }
                )
            }
        }
    }
}

private data class BottomTab(val label: String, val icon: ImageVector)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DriveBillAppRoot(
    viewModel: DriveBillViewModel,
    isListenerEnabled: () -> Boolean,
    onGoogleSignIn: () -> Unit,
    onSignOut: () -> Unit,
    onOpenListenerSettings: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onSendPdfWhatsApp: (String, java.io.File, String) -> Unit,
    onPrintPdf: (java.io.File, String) -> Unit,
    onOpenWhatsAppReminder: (String, String) -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    var selectedTab by remember { mutableIntStateOf(0) }

    LaunchedEffect(uiState.toastMessage) {
        uiState.toastMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearToast()
        }
    }

    if (uiState.signedInEmail == null && !uiState.skippedLogin) {
        LoginScreen(
            onGoogleSignIn = onGoogleSignIn,
            onContinueOffline = { viewModel.continueOffline() }
        )
        return
    }

    val tabs = listOf(
        BottomTab("Home", Icons.Rounded.Home),
        BottomTab("Billing", Icons.Rounded.AddCircle),
        BottomTab("Inventory", Icons.Rounded.Inventory2),
        BottomTab("Parties", Icons.Rounded.People),
        BottomTab("Settings", Icons.Rounded.Settings)
    )

    Scaffold(
        containerColor = ClayCanvas,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = ClayCanvas),
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_drivebill_logo),
                            contentDescription = "DriveBill",
                            modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp))
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("DriveBill", color = ClayInk, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
                            Text(uiState.db.business.shopName, color = ClayMuted, fontSize = 11.sp)
                        }
                    }
                },
                actions = {
                    Box(modifier = Modifier.padding(end = 12.dp)) {
                        DriveSyncBadge(status = uiState.syncStatus, onClick = { selectedTab = 4 })
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar(containerColor = Color.White) {
                tabs.forEachIndexed { idx, tab ->
                    NavigationBarItem(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label, fontSize = 10.sp) }
                    )
                }
            }
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            when (selectedTab) {
                0 -> DashboardScreen(
                    uiState = uiState,
                    onNewBillClick = { selectedTab = 1 },
                    onOpenStockClick = { selectedTab = 2 },
                    onSharePdfClick = { inv ->
                        val pdf = viewModel.getOrGeneratePdf(inv)
                        val msg = "Bill ${inv.number} from ${uiState.db.business.shopName} | Total: Rs.${String.format(Locale.US, "%.2f", inv.total)}"
                        onSendPdfWhatsApp(inv.customerPhone, pdf, msg)
                    },
                    onDeleteInvoiceClick = { viewModel.deleteInvoiceAndRestoreStock(it) }
                )
                1 -> BillingScreen(
                    uiState = uiState,
                    isNotificationListenerEnabled = isListenerEnabled(),
                    resolveAttachmentFile = { viewModel.localStore.getAttachmentFile(it) },
                    onOpenListenerSettings = onOpenListenerSettings,
                    onProceedToQr = { viewModel.startQrPaymentStep(it) },
                    onCancelQr = { viewModel.cancelQrPaymentStep() },
                    onFinalizePayment = { pending, amt, mode ->
                        viewModel.finalizeBill(pending, amt, mode, autoTriggered = false)
                    },
                    onClearCompleted = { viewModel.clearCompletedStep() },
                    onPrintInvoice = { inv ->
                        val pdf = viewModel.getOrGeneratePdf(inv)
                        onPrintPdf(pdf, inv.number)
                    },
                    onSendWhatsAppAgain = { inv ->
                        val pdf = viewModel.getOrGeneratePdf(inv)
                        val msg = "Bill ${inv.number} from ${uiState.db.business.shopName} | Total: Rs.${String.format(Locale.US, "%.2f", inv.total)}"
                        onSendPdfWhatsApp(inv.customerPhone, pdf, msg)
                    }
                )
                2 -> StockScreen(
                    db = uiState.db,
                    resolveAttachmentFile = { viewModel.localStore.getAttachmentFile(it) },
                    onAddProduct = { n, sku, unit, buy, sell, gst, st, withImg, uri, tag ->
                        viewModel.addProduct(n, sku, unit, buy, sell, gst, st, withImg, uri, tag)
                    },
                    onAdjustStock = { id, delta -> viewModel.adjustStock(id, delta) },
                    onOneClickSellPdf = { prod ->
                        val inv = viewModel.oneClickSellProduct(prod)
                        if (inv != null) {
                            val pdf = viewModel.getOrGeneratePdf(inv)
                            val msg = "Bill ${inv.number} from ${uiState.db.business.shopName} | Total: Rs.${String.format(Locale.US, "%.2f", inv.total)}"
                            onSendPdfWhatsApp(inv.customerPhone, pdf, msg)
                        }
                    }
                )
                3 -> CustomersScreen(
                    db = uiState.db,
                    onAddCustomer = { n, p, g, a -> viewModel.addCustomer(n, p, g, a) },
                    onRemindWhatsApp = { cust, due ->
                        val msg = "Hello ${cust.name}, gentle reminder: your pending balance at ${uiState.db.business.shopName} is Rs.${String.format(Locale.US, "%.2f", due)}."
                        onOpenWhatsAppReminder(cust.phone, msg)
                    }
                )
                4 -> DriveSettingsScreen(
                    uiState = uiState,
                    onGoogleSignIn = onGoogleSignIn,
                    onSignOut = onSignOut,
                    onForcePush = { viewModel.triggerAutoSync(immediate = true) },
                    onForcePull = { viewModel.forcePullFromDrive() },
                    onCleanDriveData = { p, a, w -> viewModel.cleanDriveData(p, a, w) },
                    onOpenNotificationListenerSettings = {
                        this@MainActivity.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                    },
                    onOpenAccessibilitySettings = {
                        this@MainActivity.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                    },
                    onSaveBusiness = { profile, logoUri -> viewModel.updateBusinessAndLogo(profile, logoUri) },
                    onSavePdfSettings = { viewModel.updatePdfSettings(it) },
                    onSaveDueAlertSettings = { viewModel.updateDueAlertSettings(it) },
                    onRunDueAlertsNow = { viewModel.runDueAlertsNow() }
                )
            }
        }
    }
}
