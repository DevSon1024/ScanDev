package com.devson.scandev.ui.scanner.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.devson.scandev.scanner.action.PayloadActionDispatcher
import com.devson.scandev.scanner.model.ScannedPayload

private data class PayloadMeta(
    val title: String,
    val icon: ImageVector,
    val actionLabel: String,
    val actionIcon: ImageVector
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScanResultBottomSheet(
    payload: ScannedPayload,
    onDismiss: () -> Unit,
    onPrimaryAction: () -> Unit,
    onCopyRaw: () -> Unit,
    onShare: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val meta = remember(payload) { payloadMeta(payload) }
    var isRawExpanded by rememberSaveable(payload.rawValue) { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = { BottomSheetDefaults.DragHandle() },
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = meta.icon,
                                contentDescription = null,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    Text(
                        text = meta.title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                ) {
                    Text(
                        text = payload.formatName,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            PayloadDetailsCard(payload = payload)

            Spacer(modifier = Modifier.height(12.dp))

            Surface(
                onClick = { isRawExpanded = !isRawExpanded },
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.6f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Raw Payload",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Icon(
                            imageVector = if (isRawExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = if (isRawExpanded) "Collapse raw payload" else "Expand raw payload",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    AnimatedVisibility(visible = isRawExpanded) {
                        SelectionContainer {
                            Text(
                                text = payload.rawValue,
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(top = 8.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Button(
                onClick = onPrimaryAction,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
            ) {
                Icon(
                    imageVector = meta.actionIcon,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = meta.actionLabel)
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onCopyRaw,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Copy")
                }

                OutlinedButton(
                    onClick = onShare,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Share")
                }
            }
        }
    }
}

@Composable
private fun PayloadDetailsCard(payload: ScannedPayload) {
    val context = LocalContext.current
    var showWifiPassword by rememberSaveable(payload.rawValue) { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            when (payload) {
                is ScannedPayload.UpiPayment -> {
                    val rows = buildList {
                        payload.payeeName?.let { add("Payee Name" to it) }
                        add("UPI ID" to payload.payeeVpa)
                        payload.amount?.let { amt ->
                            val formatted = payload.currency?.let { "$it $amt" } ?: amt
                            add("Amount" to formatted)
                        }
                        payload.transactionNote?.let { add("Note" to it) }
                    }
                    DetailRows(rows)
                }

                is ScannedPayload.WifiConfig -> {
                    DetailRow(label = "Network (SSID)", value = payload.ssid)
                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))
                    DetailRow(label = "Security", value = payload.encryptionType)
                    if (payload.isHidden) {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))
                        DetailRow(label = "Visibility", value = "Hidden Network")
                    }
                    payload.password?.let { pwd ->
                        HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Password",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                SelectionContainer {
                                    Text(
                                        text = if (showWifiPassword) pwd else "*".repeat(pwd.length.coerceAtLeast(8)),
                                        style = MaterialTheme.typography.bodyLarge.copy(
                                            fontFamily = FontFamily.Monospace
                                        )
                                    )
                                }
                            }
                            Row {
                                IconButton(
                                    onClick = { showWifiPassword = !showWifiPassword },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = if (showWifiPassword) {
                                            Icons.Rounded.VisibilityOff
                                        } else {
                                            Icons.Rounded.Visibility
                                        },
                                        contentDescription = if (showWifiPassword) "Hide password" else "Show password"
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        PayloadActionDispatcher.copyToClipboard(context, "Wi-Fi Password", pwd)
                                    },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ContentCopy,
                                        contentDescription = "Copy password"
                                    )
                                }
                            }
                        }
                    }
                }

                is ScannedPayload.WebUrl -> {
                    val rows = buildList {
                        payload.host?.let { add("Host" to it) }
                        add("URL" to payload.url)
                    }
                    DetailRows(rows)
                }

                is ScannedPayload.ContactVCard -> {
                    val rows = buildList {
                        payload.fullName?.let { add("Name" to it) }
                        payload.phone?.let { add("Phone" to it) }
                        payload.email?.let { add("Email" to it) }
                        payload.organization?.let { add("Organization" to it) }
                    }
                    DetailRows(rows)
                }

                is ScannedPayload.PhoneCall -> {
                    DetailRow(label = "Phone Number", value = payload.number)
                }

                is ScannedPayload.SmsMessage -> {
                    val rows = buildList {
                        add("Recipient" to payload.phoneNumber)
                        payload.message?.let { add("Message" to it) }
                    }
                    DetailRows(rows)
                }

                is ScannedPayload.EmailAddress -> {
                    val rows = buildList {
                        add("To" to payload.address)
                        payload.subject?.let { add("Subject" to it) }
                        payload.body?.let { add("Body" to it) }
                    }
                    DetailRows(rows)
                }

                is ScannedPayload.GeoLocation -> {
                    val rows = buildList {
                        add("Coordinates" to "${payload.latitude}, ${payload.longitude}")
                        payload.query?.let { add("Label" to it) }
                    }
                    DetailRows(rows)
                }

                is ScannedPayload.DeviceImei -> {
                    DetailRows(
                        listOf(
                            "IMEI" to payload.imei,
                            "Symbology" to payload.formatName
                        )
                    )
                }

                is ScannedPayload.ProductBarcode -> {
                    DetailRows(
                        listOf(
                            "Barcode" to payload.code,
                            "Symbology" to payload.formatName
                        )
                    )
                }

                is ScannedPayload.PlainText -> {
                    DetailRow(label = "Content", value = payload.text)
                }
            }
        }
    }
}

@Composable
private fun DetailRows(rows: List<Pair<String, String>>) {
    rows.forEachIndexed { index, (label, value) ->
        if (index > 0) {
            HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))
        }
        DetailRow(label = label, value = value)
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(2.dp))
        SelectionContainer {
            Text(
                text = value,
                style = MaterialTheme.typography.bodyLarge
            )
        }
    }
}

private fun payloadMeta(payload: ScannedPayload): PayloadMeta = when (payload) {
    is ScannedPayload.UpiPayment -> PayloadMeta(
        title = "UPI Payment",
        icon = Icons.Rounded.AccountBalanceWallet,
        actionLabel = "Pay via UPI",
        actionIcon = Icons.Rounded.AccountBalanceWallet
    )
    is ScannedPayload.WifiConfig -> PayloadMeta(
        title = "Wi-Fi Network",
        icon = Icons.Rounded.Wifi,
        actionLabel = "Connect to Wi-Fi",
        actionIcon = Icons.Rounded.Wifi
    )
    is ScannedPayload.WebUrl -> PayloadMeta(
        title = "Website",
        icon = Icons.Rounded.Language,
        actionLabel = "Open Link",
        actionIcon = Icons.Rounded.Language
    )
    is ScannedPayload.ContactVCard -> PayloadMeta(
        title = "Contact Card",
        icon = Icons.Rounded.PersonAdd,
        actionLabel = "Save Contact",
        actionIcon = Icons.Rounded.PersonAdd
    )
    is ScannedPayload.PhoneCall -> PayloadMeta(
        title = "Phone Number",
        icon = Icons.Rounded.Phone,
        actionLabel = "Dial Number",
        actionIcon = Icons.Rounded.Phone
    )
    is ScannedPayload.SmsMessage -> PayloadMeta(
        title = "SMS Message",
        icon = Icons.Rounded.Sms,
        actionLabel = "Send SMS",
        actionIcon = Icons.Rounded.Sms
    )
    is ScannedPayload.EmailAddress -> PayloadMeta(
        title = "Email",
        icon = Icons.Rounded.Email,
        actionLabel = "Send Email",
        actionIcon = Icons.Rounded.Email
    )
    is ScannedPayload.GeoLocation -> PayloadMeta(
        title = "Location",
        icon = Icons.Rounded.LocationOn,
        actionLabel = "Open in Maps",
        actionIcon = Icons.Rounded.LocationOn
    )
    is ScannedPayload.DeviceImei -> PayloadMeta(
        title = "Device IMEI",
        icon = Icons.Rounded.PhoneAndroid,
        actionLabel = "Copy IMEI",
        actionIcon = Icons.Rounded.ContentCopy
    )
    is ScannedPayload.ProductBarcode -> PayloadMeta(
        title = "Product Barcode",
        icon = Icons.Rounded.ShoppingBag,
        actionLabel = "Search Product",
        actionIcon = Icons.Rounded.QrCode2
    )
    is ScannedPayload.PlainText -> PayloadMeta(
        title = "Text",
        icon = Icons.Rounded.TextFields,
        actionLabel = "Copy Text",
        actionIcon = Icons.Rounded.ContentCopy
    )
}
