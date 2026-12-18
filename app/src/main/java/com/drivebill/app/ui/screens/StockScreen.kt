package com.drivebill.app.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.drivebill.app.data.DriveBillDatabase
import com.drivebill.app.ui.components.ClayButton
import com.drivebill.app.ui.components.ClayCard
import com.drivebill.app.ui.components.ClaySegmentedToggle
import com.drivebill.app.ui.components.clayGradientForKey
import com.drivebill.app.ui.components.formatInr
import com.drivebill.app.ui.theme.ClayCyanDark
import com.drivebill.app.ui.theme.ClayCyanLight
import com.drivebill.app.ui.theme.ClayInk
import com.drivebill.app.ui.theme.ClayMintDark
import com.drivebill.app.ui.theme.ClayMintLight
import com.drivebill.app.ui.theme.ClayMuted
import com.drivebill.app.ui.theme.ClayRoseDark
import java.io.File

@Composable
fun StockScreen(
    db: DriveBillDatabase,
    resolveAttachmentFile: (String) -> File,
    onAddProduct: (String, String, String, Double, Double, Double, Int, Boolean, Uri?, String) -> Unit,
    onAdjustStock: (String, Int) -> Unit,
    onOneClickSellPdf: (com.drivebill.app.data.Product) -> Unit
) {
    var search by remember { mutableStateOf("") }
    var showAddDialog by remember { mutableStateOf(false) }

    val list = db.products.filter {
        search.isBlank() || it.name.contains(search, ignoreCase = true) || it.sku.contains(search, ignoreCase = true)
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = ClayMuted) },
                placeholder = { Text("Search stock...", fontSize = 13.sp) },
                singleLine = true,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(16.dp)
            )
            ClayButton(
                text = "Add Stock",
                icon = Icons.Rounded.Add,
                onClick = { showAddDialog = true }
            )
        }

        Spacer(Modifier.height(10.dp))
        val totalStockWorth = db.products.sumOf { it.stock * it.sellingPrice }
        val totalStockCost = db.products.sumOf { it.stock * it.purchasePrice }
        ClayCard {
            Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Total Stock Worth", color = ClayMuted, fontSize = 11.sp)
                    Text(formatInr(totalStockWorth), color = ClayInk, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Purchase Cost", color = ClayMuted, fontSize = 11.sp)
                    Text(formatInr(totalStockCost), color = ClayCyanDark, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            items(list, key = { it.id }) { prod ->
                val imgFile = prod.imageFileName?.let { resolveAttachmentFile(it) }?.takeIf { it.exists() }
                val low = prod.stock <= prod.lowStockThreshold
                val (tagLight, tagDark) = clayGradientForKey(prod.tagColorKey)

                ClayCard {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (imgFile != null) {
                            AsyncImage(
                                model = imgFile,
                                contentDescription = prod.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(54.dp).clip(RoundedCornerShape(16.dp))
                            )
                        } else {
                            val initials = prod.name.split(" ")
                                .mapNotNull { it.firstOrNull()?.uppercaseChar() }
                                .take(2).joinToString("").ifBlank { "IT" }
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Brush.linearGradient(listOf(tagLight, tagDark))),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(initials, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
                            }
                        }

                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(prod.name, color = ClayInk, fontSize = 14.5.sp, fontWeight = FontWeight.Bold)
                            Text(
                                "${formatInr(prod.sellingPrice)} / ${prod.unit}  |  GST ${prod.gstRate.toInt()}%",
                                color = ClayMuted,
                                fontSize = 11.5.sp
                            )
                            Spacer(Modifier.height(4.dp))
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (low) Color(0xFFFFE4E6) else Color(0xFFD1FAE5)
                            ) {
                                Text(
                                    text = if (low) "Low: ${prod.stock}" else "${prod.stock} in stock",
                                    color = if (low) ClayRoseDark else ClayMintDark,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }

                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { onAdjustStock(prod.id, -1) }, modifier = Modifier.size(28.dp)) {
                                    Icon(Icons.Rounded.Remove, contentDescription = "Minus", tint = ClayMuted)
                                }
                                Text("${prod.stock}", color = ClayInk, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                IconButton(onClick = { onAdjustStock(prod.id, 1) }, modifier = Modifier.size(28.dp)) {
                                    Icon(Icons.Rounded.Add, contentDescription = "Plus", tint = ClayCyanDark)
                                }
                            }
                            Surface(
                                onClick = { if (prod.stock > 0) onOneClickSellPdf(prod) },
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFFE0F2FE)
                            ) {
                                Text(
                                    "1-Click Sell PDF",
                                    color = ClayCyanDark,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddStockDialog(
            onDismiss = { showAddDialog = false },
            onSave = { name, sku, unit, buy, sell, gst, stock, withImg, uri, tagColor ->
                onAddProduct(name, sku, unit, buy, sell, gst, stock, withImg, uri, tagColor)
                showAddDialog = false
            }
        )
    }
}

@Composable
private fun AddStockDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, String, Double, Double, Double, Int, Boolean, Uri?, String) -> Unit
) {
    var isWithImage by remember { mutableStateOf(true) }
    var pickedUri by remember { mutableStateOf<Uri?>(null) }
    var selectedTagColor by remember { mutableStateOf("cyan") }
    var name by remember { mutableStateOf("") }
    var sku by remember { mutableStateOf("") }
    var unit by remember { mutableStateOf("Pcs") }
    var buyPrice by remember { mutableStateOf("") }
    var sellPrice by remember { mutableStateOf("") }
    var gst by remember { mutableStateOf("5") }
    var stock by remember { mutableStateOf("20") }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        pickedUri = uri
    }

    Dialog(onDismissRequest = onDismiss) {
        ClayCard {
            Column(
                modifier = Modifier
                    .padding(18.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Add Product Stock", color = ClayInk, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)

                ClaySegmentedToggle(
                    leftLabel = "With Image",
                    rightLabel = "No Image",
                    isLeftSelected = isWithImage,
                    onSelectLeft = { isWithImage = true },
                    onSelectRight = { isWithImage = false }
                )

                if (isWithImage) {
                    Surface(
                        onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFFEFF6FF),
                        border = BorderStroke(1.dp, ClayCyanLight),
                        modifier = Modifier.fillMaxWidth().height(110.dp)
                    ) {
                        if (pickedUri != null) {
                            AsyncImage(
                                model = pickedUri,
                                contentDescription = "Selected Product Photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, tint = ClayCyanDark, modifier = Modifier.size(30.dp))
                                Spacer(Modifier.height(4.dp))
                                Text("Tap to Select Product Photo (Auto-Sync to Drive)", color = ClayCyanDark, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                } else {
                    Text("Select Clay Tag Color", color = ClayMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        listOf("cyan", "peach", "mint", "lavender", "indigo").forEach { key ->
                            val (l, d) = clayGradientForKey(key)
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Brush.linearGradient(listOf(l, d)))
                                    .clickable { selectedTagColor = key }
                                    .padding(2.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                if (selectedTagColor == key) {
                                    Surface(shape = RoundedCornerShape(50), color = Color.White, modifier = Modifier.size(10.dp)) {}
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Product Name") }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = buyPrice, onValueChange = { buyPrice = it }, label = { Text("Purchase (₹)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp))
                    OutlinedTextField(value = sellPrice, onValueChange = { sellPrice = it }, label = { Text("Selling (₹)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = unit, onValueChange = { unit = it }, label = { Text("Unit") }, singleLine = true, modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp))
                    OutlinedTextField(value = gst, onValueChange = { gst = it }, label = { Text("GST %") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp))
                    OutlinedTextField(value = stock, onValueChange = { stock = it }, label = { Text("Qty") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp))
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp)) {
                        Text("Cancel", color = ClayMuted)
                    }
                    ClayButton(
                        text = if (isWithImage) "Save Product" else "Quick Add",
                        lightColor = if (isWithImage) ClayCyanLight else ClayMintLight,
                        darkColor = if (isWithImage) ClayCyanDark else ClayMintDark,
                        modifier = Modifier.weight(1.2f),
                        onClick = {
                            val sell = sellPrice.toDoubleOrNull() ?: 0.0
                            if (name.isNotBlank() && sell > 0.0) {
                                onSave(
                                    name,
                                    sku,
                                    unit,
                                    buyPrice.toDoubleOrNull() ?: 0.0,
                                    sell,
                                    gst.toDoubleOrNull() ?: 0.0,
                                    stock.toIntOrNull() ?: 0,
                                    isWithImage,
                                    pickedUri,
                                    selectedTagColor
                                )
                            }
                        }
                    )
                }
            }
        }
    }
}
