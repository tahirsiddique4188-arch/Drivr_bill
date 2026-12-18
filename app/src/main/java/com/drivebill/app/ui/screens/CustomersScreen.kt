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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import com.drivebill.app.data.Customer
import com.drivebill.app.data.DriveBillDatabase
import com.drivebill.app.ui.components.ClayButton
import com.drivebill.app.ui.components.ClayCard
import com.drivebill.app.ui.components.formatInr
import com.drivebill.app.ui.theme.ClayCyanDark
import com.drivebill.app.ui.theme.ClayInk
import com.drivebill.app.ui.theme.ClayMintDark
import com.drivebill.app.ui.theme.ClayMuted
import com.drivebill.app.ui.theme.ClayPeachDark

@Composable
fun CustomersScreen(
    db: DriveBillDatabase,
    onAddCustomer: (String, String, String, String) -> Unit,
    onRemindWhatsApp: (Customer, Double) -> Unit
) {
    var search by remember { mutableStateOf("") }
    var showAdd by remember { mutableStateOf(false) }

    val list = db.customers.filter {
        search.isBlank() || it.name.contains(search, ignoreCase = true) || it.phone.contains(search, ignoreCase = true)
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Search party or WhatsApp...", fontSize = 12.5.sp) },
                singleLine = true,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(16.dp)
            )
            ClayButton(text = "Add", icon = Icons.Rounded.PersonAdd, onClick = { showAdd = true })
        }

        Spacer(Modifier.height(14.dp))
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            items(list, key = { it.id }) { cust ->
                val invs = db.invoices.filter { it.customerId == cust.id }
                val billed = invs.sumOf { it.total }
                val paid = invs.sumOf { it.paid }
                val due = (billed - paid).coerceAtLeast(0.0)

                ClayCard {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(cust.name, color = ClayInk, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                Text(cust.phone.ifBlank { "No WhatsApp number" }, color = ClayMuted, fontSize = 12.sp)
                            }
                            Text(
                                text = if (due > 0.5) "Due ${formatInr(due)}" else "Clear",
                                color = if (due > 0.5) ClayPeachDark else ClayMintDark,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 13.5.sp
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Bills: ${invs.size}", color = ClayMuted, fontSize = 11.5.sp)
                            Text("Billed: ${formatInr(billed)}", color = ClayCyanDark, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                            Text("Paid: ${formatInr(paid)}", color = ClayMintDark, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                        }
                        if (due > 0.5 && cust.phone.isNotBlank()) {
                            OutlinedButton(
                                onClick = { onRemindWhatsApp(cust, due) },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = null, tint = ClayMintDark, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("WhatsApp Due Reminder", color = ClayMintDark, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        var name by remember { mutableStateOf("") }
        var phone by remember { mutableStateOf("") }
        var gstin by remember { mutableStateOf("") }
        var addr by remember { mutableStateOf("") }

        Dialog(onDismissRequest = { showAdd = false }) {
            ClayCard {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Add Customer (WhatsApp Number)", color = ClayInk, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Customer Name") }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp))
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("WhatsApp Number (+91...)") }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp))
                    OutlinedTextField(value = gstin, onValueChange = { gstin = it }, label = { Text("GSTIN (Optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp))
                    OutlinedTextField(value = addr, onValueChange = { addr = it }, label = { Text("Address") }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(onClick = { showAdd = false }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp)) { Text("Cancel") }
                        ClayButton(
                            text = "Save",
                            modifier = Modifier.weight(1f),
                            onClick = {
                                if (name.isNotBlank()) {
                                    onAddCustomer(name, phone, gstin, addr)
                                    showAdd = false
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}
