package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.DeviceSession
import com.example.domain.model.TvMultiDevicePolicy
import com.example.ui.theme.CardNavy
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.LightBlue
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SlateDivider
import com.example.ui.theme.SoftBlueGray
import com.example.ui.theme.WarningAmber
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DeviceDetailsDialog(
    session: DeviceSession,
    canRemove: Boolean,
    canSignOut: Boolean,
    onDismiss: () -> Unit,
    onRequestRename: () -> Unit,
    onRequestRemove: () -> Unit,
    onRequestSignOut: () -> Unit,
) {
    val dateFormatter = remember { SimpleDateFormat("MMM d, yyyy · h:mm a", Locale.getDefault()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("device_details_dialog"),
        containerColor = DeepNavy,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = session.deviceName,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = PureWhite,
                )
                Text(
                    text = session.platform.label,
                    style = MaterialTheme.typography.bodySmall,
                    color = LightBlue,
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                DeviceDetailRow("Status", session.status.label)
                DeviceDetailRow(
                    "Registration",
                    if (session.isLocalRecord) {
                        "Local Device (not server-verified)"
                    } else {
                        "Verified Account Device"
                    },
                )
                if (session.deviceModel.isNotBlank()) {
                    DeviceDetailRow("Model", session.deviceModel)
                }
                if (session.osVersion.isNotBlank()) {
                    DeviceDetailRow("OS Version", session.osVersion)
                }
                if (session.appVersion.isNotBlank()) {
                    DeviceDetailRow("App Version", session.appVersion)
                }
                if (session.hasRegisteredTimestamp) {
                    DeviceDetailRow("Registered", dateFormatter.format(Date(session.registeredAtEpochMs)))
                }
                DeviceDetailRow(
                    "Last Active",
                    if (session.hasLastActiveTimestamp) {
                        dateFormatter.format(Date(session.lastActiveEpochMs))
                    } else {
                        "Not reported"
                    },
                )
                DeviceDetailRow("Installation ID", session.deviceId)

                if (session.isCurrentDevice) {
                    HorizontalDivider(color = SlateDivider)
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = CardNavy,
                        border = BorderStroke(0.75.dp, ElectricBlue.copy(alpha = 0.45f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Rounded.Lock, contentDescription = null, tint = LightBlue)
                            Text(
                                text = stringResource(R.string.tv_devices_current_protected_note),
                                style = MaterialTheme.typography.bodySmall,
                                color = SoftBlueGray,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.height(48.dp).testTag("device_details_close_button"),
            ) {
                Text("Close", color = LightBlue, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(
                    onClick = onRequestRename,
                    modifier = Modifier.height(48.dp).testTag("device_details_rename_button"),
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = null, tint = PureWhite)
                    Text(" Rename", color = PureWhite)
                }
                if (canSignOut) {
                    TextButton(
                        onClick = onRequestSignOut,
                        modifier = Modifier.height(48.dp).testTag("device_details_signout_button"),
                    ) {
                        Text("Sign Out", color = WarningAmber, fontWeight = FontWeight.SemiBold)
                    }
                } else if (canRemove) {
                    TextButton(
                        onClick = onRequestRemove,
                        modifier = Modifier.height(48.dp).testTag("device_details_remove_button"),
                    ) {
                        Text("Remove", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        },
    )
}

@Composable
private fun DeviceDetailRow(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = SoftBlueGray,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
            color = PureWhite,
        )
    }
}

@Composable
fun RenameDeviceDialog(
    session: DeviceSession,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var draft by remember(session.deviceId, session.deviceName) { mutableStateOf(session.deviceName) }
    val sanitized = remember(draft) { TvMultiDevicePolicy.sanitizeDeviceName(draft) }
    val isValid = sanitized != null

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("rename_device_dialog"),
        containerColor = DeepNavy,
        title = { Text("Rename Device", color = PureWhite, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Set a clear display name for this device record.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SoftBlueGray,
                )
                OutlinedTextField(
                    value = draft,
                    onValueChange = { if (it.length <= TvMultiDevicePolicy.MAX_DEVICE_NAME_LENGTH) draft = it },
                    singleLine = true,
                    label = { Text("Device Name") },
                    isError = draft.isNotBlank() && !isValid,
                    supportingText = {
                        val msg = if (draft.isNotBlank() && !isValid) {
                            "Minimum ${TvMultiDevicePolicy.MIN_DEVICE_NAME_LENGTH} characters"
                        } else {
                            "${draft.trim().length}/${TvMultiDevicePolicy.MAX_DEVICE_NAME_LENGTH}"
                        }
                        Text(msg)
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ElectricBlue,
                        unfocusedBorderColor = SlateDivider,
                        focusedLabelColor = LightBlue,
                        unfocusedLabelColor = SoftBlueGray,
                        focusedTextColor = PureWhite,
                        unfocusedTextColor = PureWhite,
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("rename_device_input"),
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = isValid,
                onClick = { sanitized?.let(onSave) },
                modifier = Modifier.height(48.dp).testTag("confirm_rename_device_button"),
            ) {
                Text("Save", color = if (isValid) LightBlue else SoftBlueGray, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.height(48.dp),
            ) {
                Text(stringResource(R.string.action_cancel), color = SoftBlueGray)
            }
        },
    )
}
