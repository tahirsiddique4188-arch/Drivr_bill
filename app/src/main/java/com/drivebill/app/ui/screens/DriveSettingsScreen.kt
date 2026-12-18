package com.drivebill.app.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import com.drivebill.app.data.BusinessProfile
import com.drivebill.app.data.DueAlertSettings
import com.drivebill.app.data.PdfTemplateSettings
import com.drivebill.app.ui.components.ClayButton
import com.drivebill.app.ui.components.ClayCard
import com.drivebill.app.ui.components.ClaySegmentedToggle
import com.drivebill.app.ui.theme.ClayCyanDark
import com.drivebill.app.ui.theme.ClayIndigoDark
import com.drivebill.app.ui.theme.ClayIndigoLight
import com.drivebill.app.ui.theme.ClayInk
import com.drivebill.app.ui.theme.ClayMintDark
import com.drivebill.app.ui.theme.ClayMintLight
import com.drivebill.app.ui.theme.ClayMuted
import com.drivebill.app.ui.theme.ClayPeachDark
import com.drivebill.app.ui.theme.ClayRoseDark
import com.drivebill.app.ui.theme.ClayRoseLight
import com.drivebill.app.viewmodel.DriveBillUiState

@Composable
fun DriveSettingsScreen(
    uiState: DriveBillUiState,
    onGoogleSignIn: () -> Unit,
    onSignOut: () -> Unit,
    onForcePush: () -> Unit,
    onForcePull: () -> Unit,
    onCleanDriveData: (Boolean, Boolean, Boolean) -> Unit,
    onOpenNotificationListenerSettings: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onSaveBusiness: (BusinessProfile, Uri?) -> Unit,
    onSavePdfSettings: (PdfTemplateSettings) -> Unit,
    onSaveDueAlertSettings: (DueAlertSettings) -> Unit,
    onRunDueAlertsNow: () -> Unit
) {
    val biz = uiState.db.business
    val pdf = uiState.db.pdfSettings
    val dueAlert = uiState.db.dueAlertSettings
    var dueEnabled by remember(dueAlert) { mutableStateOf(dueAlert.enabled) }
    var dueDay by remember(dueAlert) { mutableStateOf(dueAlert.dayOfWeek) }
    var waPhoneId by remember(dueAlert) { mutableStateOf(dueAlert.whatsappPhoneNumberId) }
    var waToken by remember(dueAlert) { mutableStateOf(dueAlert.whatsappCloudAccessToken) }

    var shopName by remember(biz) { mutableStateOf(biz.shopName) }
    var phone by remember(biz) { mutableStateOf(biz.phone) }
    var gstin by remember(biz) { mutableStateOf(biz.gstin) }
    var address by remember(biz) { mutableStateOf(biz.address) }
    var upiId by remember(biz) { mutableStateOf(biz.upiId) }
    var folderName by remember(biz) { mutableStateOf(biz.driveFolderName) }
    var soundbox by remember(biz) { mutableStateOf(biz.soundboxEnabled) }
    var pickedLogoUri by remember { mutableStateOf<Uri?>(null) }

    var isBranded by remember(pdf) { mutableStateOf(pdf.isBrandedMode) }
    var autoWa by remember(pdf) { mutableStateOf(pdf.autoSendWhatsApp) }
    var showLogo by remember(pdf) { mutableStateOf(pdf.showShopLogoAndName) }
    var showAddrGst by remember(pdf) { mutableStateOf(pdf.showAddressAndGstin) }
    var showProdImgs by remember(pdf) { mutableStateOf(pdf.showProductImages) }
    var showPaidStamp by remember(pdf) { mutableStateOf(pdf.showUpiPaidStamp) }

    var showCleanDialog by remember { mutableStateOf(false) }

    val logoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        pickedLogoUri = uri
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. GOOGLE DRIVE VAULT & CLEANER
        item {
            ClayCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Folder, contentDescription = null, tint = ClayCyanDark)
                        Spacer(Modifier.width(8.dp))
                        Text("${biz.driveFolderName}/ Vault", color = ClayInk, fontSize = 15.5.sp, fontWeight = FontWeight.ExtraBold)
                    }
                    Text(
                        if (uiState.signedInEmail != null) "Connected: ${uiState.signedInEmail}\n${uiState.syncMessage}" else "Not signed in to Google Drive.",
                        color = ClayMuted,
                        fontSize = 12.sp
                    )
                    if (uiState.signedInEmail != null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ClayButton(
                                text = "Sync Now",
                                lightColor = ClayMintLight,
                                darkColor = ClayMintDark,
                                icon = Icons.Rounded.CloudUpload,
                                modifier = Modifier.weight(1f),
                                onClick = onForcePush
                            )
                            ClayButton(
                                text = "Pull Drive",
                                lightColor = ClayIndigoLight,
                                darkColor = ClayIndigoDark,
                                icon = Icons.Rounded.CloudDownload,
                                modifier = Modifier.weight(1f),
                                onClick = onForcePull
                            )
                        }
                        OutlinedButton(onClick = onSignOut, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                            Text("Sign Out Google Account", color = ClayMuted, fontSize = 12.sp)
                        }
                    } else {
                        ClayButton(
                            text = "Connect Google Drive",
                            icon = Icons.Rounded.AccountCircle,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = onGoogleSignIn
                        )
                    }

                    ClayButton(
                        text = "Clean Drive Data",
                        lightColor = ClayRoseLight,
                        darkColor = ClayRoseDark,
                        icon = Icons.Rounded.DeleteSweep,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { showCleanDialog = true }
                    )
                }
            }
        }

        // 2. PDF & WHATSAPP TEMPLATE SETUP (FULL BRANDED vs PLAIN SADA BILL)
        item {
            ClayCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("PDF & WhatsApp Auto-Send Setup", color = ClayInk, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
                    ClaySegmentedToggle(
                        leftLabel = "Full Branded PDF",
                        rightLabel = "Plain Bill (Sada)",
                        isLeftSelected = isBranded,
                        onSelectLeft = { isBranded = true },
                        onSelectRight = { isBranded = false }
                    )
                    ToggleSettingRow("Auto-Send PDF on WhatsApp", autoWa) { autoWa = it }
                    if (isBranded) {
                        ToggleSettingRow("Show Shop Logo & Name", showLogo) { showLogo = it }
                        ToggleSettingRow("Show Address & GSTIN", showAddrGst) { showAddrGst = it }
                        ToggleSettingRow("Show Product Images in PDF", showProdImgs) { showProdImgs = it }
                        ToggleSettingRow("Show UPI Paid Stamp", showPaidStamp) { showPaidStamp = it }
                    }
                    ClayButton(
                        text = "Save PDF Template",
                        icon = Icons.Rounded.Save,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            onSavePdfSettings(
                                PdfTemplateSettings(
                                    isBrandedMode = isBranded,
                                    autoSendWhatsApp = autoWa,
                                    showShopLogoAndName = showLogo,
                                    showAddressAndGstin = showAddrGst,
                                    showProductImages = showProdImgs,
                                    showUpiPaidStamp = showPaidStamp
                                )
                            )
                        }
                    )
                }
            }
        }

        // 2B. SCHEDULED AUTO DUE ALERTS + SILENT BACKGROUND WHATSAPP CLOUD API
        item {
            ClayCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Auto Due Alerts + Silent WhatsApp", color = ClayInk, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
                    Text(
                        "Automatically sends each pending customer their exact due amount + Dynamic UPI QR PNG silently without opening WhatsApp.",
                        color = ClayMuted,
                        fontSize = 11.5.sp
                    )
                    ToggleSettingRow("Enable Scheduled Auto Due Alerts", dueEnabled) { dueEnabled = it }

                    Text("Select Auto-Send Day", color = ClayMuted, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                    val days = listOf(0 to "Daily", 1 to "Mon", 2 to "Tue", 3 to "Wed", 4 to "Thu", 5 to "Fri", 6 to "Sat", 7 to "Sun")
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(days) { (dayVal, dayLabel) ->
                            FilterChip(
                                selected = dueDay == dayVal,
                                onClick = { dueDay = dayVal },
                                label = { Text(dayLabel, fontSize = 11.sp) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = waPhoneId,
                        onValueChange = { waPhoneId = it },
                        label = { Text("WhatsApp Cloud Phone Number ID (Silent Send)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    )
                    OutlinedTextField(
                        value = waToken,
                        onValueChange = { waToken = it },
                        label = { Text("WhatsApp Cloud Permanent Access Token") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    )
                    Text("Last Run: ${dueAlert.lastAutoRunSummary}", color = ClayMintDark, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ClayButton(
                            text = "Save Schedule",
                            icon = Icons.Rounded.Save,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                onSaveDueAlertSettings(
                                    dueAlert.copy(
                                        enabled = dueEnabled,
                                        dayOfWeek = dueDay,
                                        whatsappPhoneNumberId = waPhoneId.trim(),
                                        whatsappCloudAccessToken = waToken.trim()
                                    )
                                )
                            }
                        )
                        ClayButton(
                            text = "Send Now",
                            lightColor = ClayMintLight,
                            darkColor = ClayMintDark,
                            modifier = Modifier.weight(0.9f),
                            onClick = onRunDueAlertsNow
                        )
                    }
                }
            }
        }

        // 3. UPI NOTIFICATION LISTENER & ACCESSIBILITY PERMISSIONS
        item {
            ClayCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Auto-Payment & WhatsApp Automation", color = ClayInk, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
                    OutlinedButton(
                        onClick = onOpenNotificationListenerSettings,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = ClayMintDark, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Enable UPI Notification Listener", color = ClayInk, fontSize = 12.5.sp)
                    }
                    OutlinedButton(
                        onClick = onOpenAccessibilitySettings,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Enable Zero-Touch WhatsApp Auto-Tap (Optional)", color = ClayCyanDark, fontSize = 12.sp)
                    }
                }
            }
        }

        // 4. SHOP PROFILE, LOGO & UPI ID
        item {
            ClayCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Shop Profile, Logo & UPI ID", color = ClayInk, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
                    OutlinedButton(
                        onClick = { logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, tint = ClayCyanDark, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (pickedLogoUri != null) "Shop Logo Selected" else "Upload Shop Logo (Shown on PDF)", color = ClayCyanDark, fontSize = 12.sp)
                    }
                    OutlinedTextField(value = shopName, onValueChange = { shopName = it }, label = { Text("Shop Name") }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp))
                    OutlinedTextField(value = upiId, onValueChange = { upiId = it }, label = { Text("Shop UPI ID (for Dynamic QR)") }, placeholder = { Text("shop@upi") }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp))
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Shop Phone") }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp))
                    OutlinedTextField(value = gstin, onValueChange = { gstin = it }, label = { Text("Shop GSTIN") }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp))
                    OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Shop Address") }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp))
                    OutlinedTextField(value = folderName, onValueChange = { folderName = it }, label = { Text("Google Drive Folder Name") }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp))
                    ToggleSettingRow("Voice Soundbox Payment Alert", soundbox) { soundbox = it }

                    ClayButton(
                        text = "Save Shop Profile",
                        icon = Icons.Rounded.Save,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            onSaveBusiness(
                                biz.copy(
                                    shopName = shopName.trim().ifBlank { "DriveBill Store" },
                                    upiId = upiId.trim(),
                                    phone = phone.trim(),
                                    gstin = gstin.trim(),
                                    address = address.trim(),
                                    driveFolderName = folderName.trim().ifBlank { "DriveBill_Drive" },
                                    soundboxEnabled = soundbox
                                ),
                                pickedLogoUri
                            )
                        }
                    )
                }
            }
        }
    }

    if (showCleanDialog) {
        var confirmText by remember { mutableStateOf("") }
        Dialog(onDismissRequest = { showCleanDialog = false }) {
            ClayCard {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Clean Google Drive Data", color = ClayRoseDark, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
                    Text("Choose what to clean directly from Google Drive and this device:", color = ClayMuted, fontSize = 12.sp)

                    OutlinedButton(
                        onClick = {
                            onCleanDriveData(true, false, false)
                            showCleanDialog = false
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Clean PDF Invoices Only", color = ClayPeachDark, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = {
                            onCleanDriveData(false, true, false)
                            showCleanDialog = false
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Clean Pictures & Attachments Only", color = ClayPeachDark, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    }

                    OutlinedTextField(
                        value = confirmText,
                        onValueChange = { confirmText = it },
                        label = { Text("Type CLEAN to Wipe Entire Drive Folder") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { showCleanDialog = false }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) {
                            Text("Cancel")
                        }
                        ClayButton(
                            text = "Wipe All",
                            lightColor = ClayRoseLight,
                            darkColor = ClayRoseDark,
                            enabled = confirmText.equals("CLEAN", ignoreCase = true),
                            modifier = Modifier.weight(1f),
                            onClick = {
                                onCleanDriveData(true, true, true)
                                showCleanDialog = false
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ToggleSettingRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = ClayInk, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
