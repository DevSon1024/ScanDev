package com.devson.scandev.ui.scanner.components

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.devson.scandev.scanner.model.ScannedPayload

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MultiScanResultBottomSheet(
    payloads: List<ScannedPayload>,
    onDismiss: () -> Unit,
    onInspectItem: (ScannedPayload) -> Unit,
    onCopySingle: (ScannedPayload) -> Unit,
    onCopySelected: (String) -> Unit,
    onShareSelected: (String) -> Unit,
    onSaveSelected: (List<ScannedPayload>) -> Unit,
    modifier: Modifier = Modifier
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val labeledPayloads = remember(payloads) { buildSmartLabels(payloads) }
    val selectionMap = remember(payloads) {
        mutableStateMapOf<Int, Boolean>().apply {
            payloads.indices.forEach { put(it, true) }
        }
    }

    val selectedIndices = payloads.indices.filter { selectionMap[it] == true }
    val allSelected = selectedIndices.size == payloads.size && payloads.isNotEmpty()
    val hasSelection = selectedIndices.isNotEmpty()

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
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Captured ${payloads.size} Codes",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
                TextButton(
                    onClick = {
                        val target = !allSelected
                        payloads.indices.forEach { selectionMap[it] = target }
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(if (allSelected) "Deselect All" else "Select All")
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 340.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(
                    items = labeledPayloads,
                    key = { index, pair -> "${index}_${pair.second.rawValue}" }
                ) { index, (smartLabel, payload) ->
                    val isChecked = selectionMap[index] == true
                    Surface(
                        onClick = { onInspectItem(payload) },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 6.dp, top = 8.dp, end = 4.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = isChecked,
                                onCheckedChange = { checked -> selectionMap[index] = checked }
                            )

                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 6.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                ) {
                                    Text(
                                        text = smartLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = payload.rawValue,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontFamily = FontFamily.Monospace
                                    ),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            IconButton(
                                onClick = { onCopySingle(payload) },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = "Copy $smartLabel"
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            val formattedSelection = selectedIndices.joinToString("\n") { idx ->
                val (label, payload) = labeledPayloads[idx]
                "$label: ${payload.rawValue}"
            }

            Button(
                onClick = { onCopySelected(formattedSelection) },
                enabled = hasSelection,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.ContentCopy,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Copy Selected (${selectedIndices.size})")
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = { onShareSelected(formattedSelection) },
                    enabled = hasSelection,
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

                OutlinedButton(
                    onClick = {
                        val selectedPayloads = selectedIndices.map { payloads[it] }
                        onSaveSelected(selectedPayloads)
                    },
                    enabled = hasSelection,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.BookmarkAdd,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Save All")
                }
            }
        }
    }
}

private fun buildSmartLabels(payloads: List<ScannedPayload>): List<Pair<String, ScannedPayload>> {
    var imeiCounter = 0
    return payloads.map { payload ->
        val label = when (payload) {
            is ScannedPayload.DeviceImei -> {
                imeiCounter += 1
                "IMEI $imeiCounter"
            }
            is ScannedPayload.ProductBarcode -> {
                if (payload.formatName == "Code 128") {
                    "Serial / Code 128"
                } else {
                    "Product (${payload.formatName})"
                }
            }
            is ScannedPayload.UpiPayment -> "UPI Payment"
            is ScannedPayload.WifiConfig -> "Wi-Fi (${payload.ssid})"
            is ScannedPayload.WebUrl -> "Website"
            is ScannedPayload.ContactVCard -> "Contact"
            is ScannedPayload.PhoneCall -> "Phone"
            is ScannedPayload.SmsMessage -> "SMS"
            is ScannedPayload.EmailAddress -> "Email"
            is ScannedPayload.GeoLocation -> "Location"
            is ScannedPayload.PlainText -> "Text (${payload.formatName})"
        }
        label to payload
    }
}
