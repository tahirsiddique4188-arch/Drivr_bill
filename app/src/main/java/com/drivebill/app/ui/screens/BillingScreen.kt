package com.drivebill.app.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.drivebill.app.data.Invoice
import com.drivebill.app.data.InvoiceLineItem
import com.drivebill.app.payment.UpiAndWhatsAppHelper
import com.drivebill.app.ui.components.ClayButton
import com.drivebill.app.ui.components.ClayCard
import com.drivebill.app.ui.components.ClaySegmentedToggle
import com.drivebill.app.ui.components.clayGradientForKey
import com.drivebill.app.ui.components.formatInr
import com.drivebill.app.ui.theme.ClayCyanDark
import com.drivebill.app.ui.theme.ClayCyanLight
import com.drivebill.app.ui.theme.ClayIndigoDark
import com.drivebill.app.ui.theme.ClayIndigoLight
import com.drivebill.app.ui.theme.ClayInk
import com.drivebill.app.ui.theme.ClayLavenderDark
import com.drivebill.app.ui.theme.ClayLavenderLight
import com.drivebill.app.ui.theme.ClayMintDark
import com.drivebill.app.ui.theme.ClayMintLight
import com.drivebill.app.ui.theme.ClayMuted
import com.drivebill.app.ui.theme.ClayPeachDark
import com.drivebill.app.ui.theme.ClayPeachLight
import com.drivebill.app.ui.theme.ClayRoseDark
import com.drivebill.app.viewmodel.DriveBillUiState
import com.drivebill.app.viewmodel.PendingQrBill
import java.io.File

@Composable
fun BillingScreen(
    uiState: DriveBillUiState,
    isNotificationListenerEnabled: Boolean,
    resolveAttachmentFile: (String) -> File,
    onOpenListenerSettings: () -> Unit,
    onProceedToQr: (PendingQrBill) -> Unit,
    onCancelQr: () -> Unit,
    onFinalizePayment: (PendingQrBill, Double, String) -> Unit,
    onClearCompleted: () -> Unit,
    onPrintInvoice: (Invoice) -> Unit,
    onSendWhatsAppAgain: (Invoice) -> Unit
) {
    // STEP 3: AUTO COMPLETED SCREEN
    val completed = uiState.lastCompletedInvoice
    if (completed != null) {
        Step3CompletedView(
            invoice = completed,
            folderName = uiState.db.business.driveFolderName,
            onCreateNext = onClearCompleted,
            onPrint = { onPrintInvoice(completed) },
            onSendWhatsApp = { onSendWhatsAppAgain(completed) }
        )
        return
    }

    // STEP 2: DYNAMIC UPI QR + LIVE NOTIFICATION LISTENER
    val pending = uiState.activePendingQr
    if (pending != null) {
        Step2CollectPaymentView(
            pending = pending,
            upiId = uiState.db.business.upiId,
            shopName = uiState.db.business.shopName,
            isListenerEnabled = isNotificationListenerEnabled,
            onEnableListener = onOpenListenerSettings,
            onMarkPaidUpi = { onFinalizePayment(pending, pending.grandTotal, "UPI") },
            onCashPaid = { onFinalizePayment(pending, pending.grandTotal, "Cash") },
            onKeepDue = { onFinalizePayment(pending, 0.0, "Credit") },
            onBack = onCancelQr
        )
        return
    }

    // STEP 1: NEW BILL BUILDER (NORMAL + GST)
    val db = uiState.db
    var selectedCustomerIdx by remember { mutableStateOf(0) }
    var isGstBill by remember { mutableStateOf(true) }
    var isInterStateIgst by remember { mutableStateOf(false) }
    var discountText by remember { mutableStateOf("0") }
    val cart = remember { mutableStateListOf<InvoiceLineItem>() }

    val subtotal = cart.sumOf { it.qty * it.sellingPrice }
    val gstAmount = if (isGstBill) cart.sumOf { (it.qty * it.sellingPrice) * (it.gstRate / 100.0) } else 0.0
    val discount = discountText.toDoubleOrNull() ?: 0.0
    val grandTotal = (subtotal + gstAmount - discount).coerceAtLeast(0.0)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Step 1: Select Customer & Bill Type", color = ClayInk, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            if (db.customers.isEmpty()) {
                Text("Add a customer in Parties tab first.", color = ClayRoseDark, fontSize = 12.sp)
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(db.customers.indices.toList()) { idx ->
                        val c = db.customers[idx]
                        FilterChip(
                            selected = selectedCustomerIdx == idx,
                            onClick = { selectedCustomerIdx = idx },
                            label = { Text("${c.name} (${c.phone.takeLast(4)})", fontSize = 11.5.sp) }
                        )
                    }
                }
            }
        }

        item {
            ClaySegmentedToggle(
                leftLabel = "Normal Bill",
                rightLabel = "GST Invoice",
                isLeftSelected = !isGstBill,
                onSelectLeft = { isGstBill = false },
                onSelectRight = { isGstBill = true }
            )
        }

        if (isGstBill) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !isInterStateIgst,
                        onClick = { isInterStateIgst = false },
                        label = { Text("CGST + SGST (Same State)", fontSize = 11.sp) }
                    )
                    FilterChip(
                        selected = isInterStateIgst,
                        onClick = { isInterStateIgst = true },
                        label = { Text("IGST (Other State)", fontSize = 11.sp) }
                    )
                }
            }
        }

        item {
            Text("Tap Products to Add", color = ClayInk, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(db.products, key = { it.id }) { prod ->
                    Surface(
                        onClick = {
                            val idx = cart.indexOfFirst { it.productId == prod.id }
                            if (idx >= 0) {
                                cart[idx] = cart[idx].copy(qty = cart[idx].qty + 1)
                            } else {
                                cart.add(
                                    InvoiceLineItem(
                                        productId = prod.id,
                                        name = prod.name,
                                        unit = prod.unit,
                                        qty = 1,
                                        purchasePrice = prod.purchasePrice,
                                        sellingPrice = prod.sellingPrice,
                                        gstRate = prod.gstRate,
                                        imageFileName = prod.imageFileName,
                                        tagColorKey = prod.tagColorKey
                                    )
                                )
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = Color.White,
                        shadowElevation = 4.dp
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                            Text(prod.name.take(16), color = ClayInk, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text("${formatInr(prod.sellingPrice)}  |  Stock ${prod.stock}", color = ClayCyanDark, fontSize = 10.5.sp)
                        }
                    }
                }
            }
        }

        items(cart.indices.toList()) { idx ->
            val item = cart[idx]
            val imgFile = item.imageFileName?.let { resolveAttachmentFile(it) }?.takeIf { it.exists() }
            val (l, d) = clayGradientForKey(item.tagColorKey)

            ClayCard {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (imgFile != null) {
                        AsyncImage(
                            model = imgFile,
                            contentDescription = item.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(12.dp))
                        )
                    } else {
                        val init = item.name.split(" ").mapNotNull { it.firstOrNull()?.uppercaseChar() }.take(2).joinToString("")
                        Box(
                            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(Brush.linearGradient(listOf(l, d))),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(init.ifBlank { "IT" }, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.name, color = ClayInk, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                        Text("${formatInr(item.sellingPrice)} x ${item.qty} = ${formatInr(item.sellingPrice * item.qty)}", color = ClayMuted, fontSize = 11.5.sp)
                    }
                    IconButton(onClick = {
                        if (item.qty > 1) cart[idx] = item.copy(qty = item.qty - 1) else cart.removeAt(idx)
                    }, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Rounded.Remove, contentDescription = "Minus", tint = ClayMuted)
                    }
                    Text("${item.qty}", color = ClayInk, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    IconButton(onClick = { cart[idx] = item.copy(qty = item.qty + 1) }, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Rounded.Add, contentDescription = "Plus", tint = ClayCyanDark)
                    }
                    IconButton(onClick = { cart.removeAt(idx) }, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Remove", tint = ClayRoseDark, modifier = Modifier.size(17.dp))
                    }
                }
            }
        }

        item {
            OutlinedTextField(
                value = discountText,
                onValueChange = { discountText = it },
                label = { Text("Discount (₹)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            )
        }

        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(Brush.linearGradient(listOf(ClayIndigoLight, ClayIndigoDark)))
                    .padding(18.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Subtotal", color = Color.White.copy(alpha = 0.85f), fontSize = 12.5.sp)
                        Text(formatInr(subtotal), color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                    if (isGstBill) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(if (isInterStateIgst) "IGST" else "CGST + SGST", color = Color.White.copy(alpha = 0.85f), fontSize = 12.5.sp)
                            Text(formatInr(gstAmount), color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Grand Total", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
                        Text(formatInr(grandTotal), color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }

        item {
            ClayButton(
                text = "Proceed to QR Pay",
                icon = Icons.Rounded.QrCode2,
                enabled = db.customers.isNotEmpty() && cart.isNotEmpty(),
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    val cust = db.customers.getOrNull(selectedCustomerIdx) ?: return@ClayButton
                    onProceedToQr(
                        PendingQrBill(
                            customer = cust,
                            items = cart.toList(),
                            isGstBill = isGstBill,
                            isInterStateIgst = isInterStateIgst,
                            discount = discount,
                            subtotal = subtotal,
                            gstAmount = gstAmount,
                            grandTotal = grandTotal
                        )
                    )
                }
            )
        }
    }
}

@Composable
private fun Step2CollectPaymentView(
    pending: PendingQrBill,
    upiId: String,
    shopName: String,
    isListenerEnabled: Boolean,
    onEnableListener: () -> Unit,
    onMarkPaidUpi: () -> Unit,
    onCashPaid: () -> Unit,
    onKeepDue: () -> Unit,
    onBack: () -> Unit
) {
    val qrBitmap = remember(upiId, shopName, pending.grandTotal) {
        if (upiId.isNotBlank()) {
            val uri = UpiAndWhatsAppHelper.buildUpiUri(upiId, shopName, pending.grandTotal, "DriveBill")
            UpiAndWhatsAppHelper.generateQrBitmap(uri, 540)
        } else null
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Surface(
                onClick = { if (!isListenerEnabled) onEnableListener() },
                shape = RoundedCornerShape(50),
                color = if (isListenerEnabled) Color(0xFFD1FAE5) else Color(0xFFFFE4E6)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Rounded.NotificationsActive,
                        contentDescription = null,
                        tint = if (isListenerEnabled) ClayMintDark else ClayRoseDark,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (isListenerEnabled) "UPI Listener ON • Auto-Detecting Payment" else "Tap to Enable UPI Notification Listener",
                        color = if (isListenerEnabled) ClayMintDark else ClayRoseDark,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        item {
            ClayCard {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(pending.customer.name, color = ClayMuted, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(4.dp))
                    Text(formatInr(pending.grandTotal), color = ClayInk, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold)
                    Spacer(Modifier.height(14.dp))

                    if (qrBitmap != null) {
                        Image(
                            bitmap = qrBitmap.asImageBitmap(),
                            contentDescription = "Dynamic UPI QR",
                            modifier = Modifier.size(220.dp)
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            "Scan with GPay / PhonePe / Paytm\nUPI: $upiId",
                            color = ClayMuted,
                            fontSize = 11.5.sp,
                            textAlign = TextAlign.Center
                        )
                    } else {
                        Text(
                            "Set your Shop UPI ID in Settings tab to display live dynamic QR codes.",
                            color = ClayPeachDark,
                            fontSize = 12.5.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }

        item {
            ClayButton(
                text = "Mark Paid via UPI (Send WhatsApp Bill)",
                lightColor = ClayMintLight,
                darkColor = ClayMintDark,
                icon = Icons.Rounded.CheckCircle,
                modifier = Modifier.fillMaxWidth(),
                onClick = onMarkPaidUpi
            )
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ClayButton(
                    text = "Cash Paid",
                    lightColor = ClayPeachLight,
                    darkColor = ClayPeachDark,
                    modifier = Modifier.weight(1f),
                    onClick = onCashPaid
                )
                ClayButton(
                    text = "Keep Due",
                    lightColor = ClayLavenderLight,
                    darkColor = ClayLavenderDark,
                    modifier = Modifier.weight(1f),
                    onClick = onKeepDue
                )
            }
        }

        item {
            OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                Text("Back to Edit Items", color = ClayMuted)
            }
        }
    }
}

@Composable
private fun Step3CompletedView(
    invoice: Invoice,
    folderName: String,
    onCreateNext: () -> Unit,
    onPrint: () -> Unit,
    onSendWhatsApp: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(Brush.linearGradient(listOf(ClayMintLight, ClayMintDark)))
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = Color.White, modifier = Modifier.size(44.dp))
                    Spacer(Modifier.height(8.dp))
                    Text("Payment Received", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text(formatInr(invoice.total), color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold)
                    Text("Receipt #${invoice.number} • ${invoice.payMode}", color = Color.White.copy(alpha = 0.9f), fontSize = 12.sp)
                }
            }
        }

        item {
            ClayCard(containerColor = Color(0xFFD1FAE5)) {
                Text(
                    if (invoice.whatsappDispatched) "Auto-Sent PDF Bill on WhatsApp (${invoice.customerPhone})" else "Ready to Share on WhatsApp",
                    color = ClayMintDark,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(14.dp)
                )
            }
        }
        item {
            ClayCard(containerColor = Color(0xFFE0F2FE)) {
                Text(
                    "PDF Saved to $folderName/Invoices/",
                    color = ClayCyanDark,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(14.dp)
                )
            }
        }
        item {
            ClayCard(containerColor = Color(0xFFF3E8FF)) {
                Text(
                    "Product Stock Auto-Deducted",
                    color = ClayLavenderDark,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(14.dp)
                )
            }
        }

        item {
            ClayButton(
                text = "Create Next Bill",
                lightColor = ClayCyanLight,
                darkColor = ClayCyanDark,
                modifier = Modifier.fillMaxWidth(),
                onClick = onCreateNext
            )
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ClayButton(
                    text = "Print Bill",
                    lightColor = ClayIndigoLight,
                    darkColor = ClayIndigoDark,
                    icon = Icons.Rounded.Print,
                    modifier = Modifier.weight(1f),
                    onClick = onPrint
                )
                ClayButton(
                    text = "WhatsApp PDF",
                    lightColor = ClayMintLight,
                    darkColor = ClayMintDark,
                    icon = Icons.Rounded.Share,
                    modifier = Modifier.weight(1f),
                    onClick = onSendWhatsApp
                )
            }
        }
    }
}
