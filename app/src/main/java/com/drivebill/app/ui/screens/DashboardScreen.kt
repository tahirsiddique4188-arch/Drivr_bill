package com.drivebill.app.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.drivebill.app.data.Invoice
import com.drivebill.app.ui.components.ClayButton
import com.drivebill.app.ui.components.ClayCard
import com.drivebill.app.ui.components.ClayGradientTile
import com.drivebill.app.ui.components.formatInr
import com.drivebill.app.ui.theme.ClayCyanDark
import com.drivebill.app.ui.theme.ClayCyanLight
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

@Composable
fun DashboardScreen(
    uiState: DriveBillUiState,
    onNewBillClick: () -> Unit,
    onOpenStockClick: () -> Unit,
    onSharePdfClick: (Invoice) -> Unit,
    onDeleteInvoiceClick: (String) -> Unit
) {
    val db = uiState.db
    val totalRevenue = db.invoices.sumOf { it.total }
    val pendingDue = db.invoices.sumOf { it.dueAmount }
    val netProfit = db.invoices.sumOf { it.netProfit }
    val stockCostValue = db.products.sumOf { it.stock * it.purchasePrice }
    val stockRetailValue = db.products.sumOf { it.stock * it.sellingPrice }
    val lowStockCount = db.products.count { it.stock <= it.lowStockThreshold }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ClayGradientTile(
                    modifier = Modifier.weight(1f),
                    lightColor = ClayCyanLight,
                    darkColor = ClayCyanDark,
                    icon = Icons.Rounded.AccountBalanceWallet,
                    label = "Total Sold",
                    value = formatInr(totalRevenue)
                )
                ClayGradientTile(
                    modifier = Modifier.weight(1f),
                    lightColor = ClayPeachLight,
                    darkColor = ClayPeachDark,
                    icon = Icons.Rounded.Schedule,
                    label = "Pending Dues",
                    value = formatInr(pendingDue)
                )
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ClayGradientTile(
                    modifier = Modifier.weight(1f),
                    lightColor = ClayMintLight,
                    darkColor = ClayMintDark,
                    icon = Icons.Rounded.TrendingUp,
                    label = "Net Profit",
                    value = formatInr(netProfit)
                )
                ClayGradientTile(
                    modifier = Modifier.weight(1f),
                    lightColor = ClayLavenderLight,
                    darkColor = ClayLavenderDark,
                    icon = Icons.Rounded.NotificationsActive,
                    label = "Stock Value",
                    value = formatInr(stockRetailValue),
                    onClick = onOpenStockClick
                )
            }
        }

        item {
            ClayCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Stock Purchase Worth", color = ClayMuted, fontSize = 12.sp)
                        Text(formatInr(stockCostValue), color = ClayInk, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Low Stock Items", color = ClayMuted, fontSize = 12.sp)
                        Text("$lowStockCount items", color = if (lowStockCount > 0) ClayRoseDark else ClayMintDark, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Auto Due Alerts", color = ClayMuted, fontSize = 12.sp)
                        Text(
                            if (db.dueAlertSettings.enabled) "Active • ${db.dueAlertSettings.lastAutoRunSummary}" else "OFF (Enable in Settings)",
                            color = if (db.dueAlertSettings.enabled) ClayMintDark else ClayMuted,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        item {
            ClayButton(
                text = "Create New Bill (Normal / GST)",
                icon = Icons.Rounded.Add,
                modifier = Modifier.fillMaxWidth(),
                onClick = onNewBillClick
            )
        }

        item {
            Text("Recent Invoices", color = ClayInk, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        }

        if (db.invoices.isEmpty()) {
            item {
                ClayCard {
                    Text(
                        "No invoices yet. Tap Create New Bill to start.",
                        color = ClayMuted,
                        fontSize = 12.5.sp,
                        modifier = Modifier.padding(18.dp)
                    )
                }
            }
        } else {
            items(db.invoices.reversed().take(8), key = { it.id }) { inv ->
                ClayCard {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(inv.customerName, color = ClayInk, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                val pillBg = when (inv.statusLabel) {
                                    "Paid" -> Color(0xFFD1FAE5)
                                    "Partial" -> Color(0xFFFEF3C7)
                                    else -> Color(0xFFFFE4E6)
                                }
                                val pillFg = when (inv.statusLabel) {
                                    "Paid" -> ClayMintDark
                                    "Partial" -> ClayPeachDark
                                    else -> ClayRoseDark
                                }
                                Surface(shape = RoundedCornerShape(50), color = pillBg) {
                                    Text(
                                        inv.statusLabel,
                                        color = pillFg,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(
                                "${inv.number}  |  ${if (inv.isGstBill) "GST" else "Normal"}  |  ${inv.date}",
                                color = ClayMuted,
                                fontSize = 11.5.sp
                            )
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            Text(formatInr(inv.total), color = ClayInk, fontWeight = FontWeight.ExtraBold, fontSize = 14.5.sp)
                            if (inv.dueAmount > 0.5) {
                                Text("Due ${formatInr(inv.dueAmount)}", color = ClayPeachDark, fontSize = 11.sp)
                            }
                        }

                        IconButton(onClick = { onSharePdfClick(inv) }) {
                            Icon(Icons.Rounded.PictureAsPdf, contentDescription = "Send PDF", tint = ClayCyanDark, modifier = Modifier.size(20.dp))
                        }
                        IconButton(onClick = { onDeleteInvoiceClick(inv.id) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = ClayRoseDark, modifier = Modifier.size(19.dp))
                        }
                    }
                }
            }
        }
    }
}
