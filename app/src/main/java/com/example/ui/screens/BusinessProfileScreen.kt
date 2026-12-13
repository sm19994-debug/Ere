package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.BusinessProfile
import com.example.ui.components.ShopCard
import com.example.util.GstCalculator

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BusinessProfileScreen(
    existing: BusinessProfile?,
    onSave: (BusinessProfile) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    var companyName by remember(existing) { mutableStateOf(existing?.companyName ?: "") }
    var businessType by remember(existing) { mutableStateOf(existing?.businessType ?: "Retail & Wholesale") }
    var gstNumber by remember(existing) { mutableStateOf(existing?.gstNumber ?: "") }
    var panNumber by remember(existing) { mutableStateOf(existing?.panNumber ?: "") }
    var address by remember(existing) { mutableStateOf(existing?.address ?: "") }
    var state by remember(existing) { mutableStateOf(existing?.state ?: "Maharashtra") }
    var mobile by remember(existing) { mutableStateOf(existing?.mobile ?: "") }
    var email by remember(existing) { mutableStateOf(existing?.email ?: "") }
    var bankName by remember(existing) { mutableStateOf(existing?.bankName ?: "") }
    var accountNumber by remember(existing) { mutableStateOf(existing?.accountNumber ?: "") }
    var ifscCode by remember(existing) { mutableStateOf(existing?.ifscCode ?: "") }
    var upiId by remember(existing) { mutableStateOf(existing?.upiId ?: "") }
    var logoUri by remember(existing) { mutableStateOf(existing?.logoUri ?: "") }
    var signatureUri by remember(existing) { mutableStateOf(existing?.signatureUri ?: "") }
    var upiQrUri by remember(existing) { mutableStateOf(existing?.upiQrUri ?: "") }
    var terms by remember(existing) {
        mutableStateOf(
            existing?.termsAndConditions
                ?: "1. Goods once sold will not be taken back.\n2. Subject to local jurisdiction."
        )
    }
    var stateExpanded by remember { mutableStateOf(false) }

    val logoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: Exception) {}
            logoUri = uri.toString()
        }
    }
    val signaturePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: Exception) {}
            signatureUri = uri.toString()
        }
    }
    val qrPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: Exception) {}
            upiQrUri = uri.toString()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Business Profile & GST Settings", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    Button(
                        onClick = {
                            onSave(
                                BusinessProfile(
                                    companyName = companyName,
                                    businessType = businessType,
                                    gstNumber = gstNumber,
                                    panNumber = panNumber,
                                    address = address,
                                    state = state,
                                    mobile = mobile,
                                    email = email,
                                    bankName = bankName,
                                    accountNumber = accountNumber,
                                    ifscCode = ifscCode,
                                    upiId = upiId,
                                    logoUri = logoUri,
                                    signatureUri = signatureUri,
                                    upiQrUri = upiQrUri,
                                    termsAndConditions = terms
                                )
                            )
                        },
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .testTag("save_business_profile_btn")
                    ) {
                        Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Save")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            ShopCard {
                Text("Company & Tax Details", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = companyName,
                    onValueChange = { companyName = it },
                    label = { Text("Company / Shop Name *") },
                    modifier = Modifier.fillMaxWidth().testTag("company_name_input"),
                    singleLine = true
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = businessType,
                    onValueChange = { businessType = it },
                    label = { Text("Business Type (Retail, Wholesale, Service)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = gstNumber,
                        onValueChange = { gstNumber = it.uppercase() },
                        label = { Text("GSTIN (15 chars)") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = panNumber,
                        onValueChange = { panNumber = it.uppercase() },
                        label = { Text("PAN Number") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }
                Spacer(Modifier.height(8.dp))
                ExposedDropdownMenuBox(
                    expanded = stateExpanded,
                    onExpandedChange = { stateExpanded = !stateExpanded }
                ) {
                    OutlinedTextField(
                        value = state,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Business State (Place of Supply)") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = stateExpanded) },
                        modifier = Modifier.menuAnchor().fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = stateExpanded,
                        onDismissRequest = { stateExpanded = false }
                    ) {
                        GstCalculator.indianStates.forEach { st ->
                            DropdownMenuItem(
                                text = { Text(st) },
                                onClick = {
                                    state = st
                                    stateExpanded = false
                                }
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("Shop Address") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = mobile,
                        onValueChange = { mobile = it },
                        label = { Text("Mobile Number") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("Business Email") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }
            }

            ShopCard {
                Text("Bank & UPI Payment Details", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = bankName,
                    onValueChange = { bankName = it },
                    label = { Text("Bank Name") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = accountNumber,
                        onValueChange = { accountNumber = it },
                        label = { Text("Account Number") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = ifscCode,
                        onValueChange = { ifscCode = it.uppercase() },
                        label = { Text("IFSC Code") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = upiId,
                    onValueChange = { upiId = it },
                    label = { Text("UPI ID (e.g. shop@okaxis)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
            }

            ShopCard {
                Text("Logo, Signature & UPI QR Uploads", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    text = "Used automatically on A4 and Thermal PDF invoices",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MediaPickerTile(
                        title = "Shop Logo",
                        uriString = logoUri,
                        onPick = {
                            logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.weight(1f)
                    )
                    MediaPickerTile(
                        title = "Signature",
                        uriString = signatureUri,
                        onPick = {
                            signaturePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.weight(1f)
                    )
                    MediaPickerTile(
                        title = "UPI QR",
                        uriString = upiQrUri,
                        onPick = {
                            qrPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.weight(1f),
                        isQr = true
                    )
                }
            }

            ShopCard {
                Text("Invoice Terms & Conditions", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = terms,
                    onValueChange = { terms = it },
                    label = { Text("Printed on invoice footer") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3
                )
            }
        }
    }
}

@Composable
private fun MediaPickerTile(
    title: String,
    uriString: String,
    onPick: () -> Unit,
    modifier: Modifier = Modifier,
    isQr: Boolean = false
) {
    Surface(
        onClick = onPick,
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = modifier.height(104.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (uriString.isNotBlank()) {
                AsyncImage(
                    model = uriString,
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(56.dp).clip(MaterialTheme.shapes.small)
                )
            } else {
                Icon(
                    imageVector = if (isQr) Icons.Filled.QrCode2 else Icons.Filled.Image,
                    contentDescription = title,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(30.dp)
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(title, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
        }
    }
}
