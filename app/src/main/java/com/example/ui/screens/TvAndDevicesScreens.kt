package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TabletAndroid
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.AccountSessionBinding
import com.example.domain.model.DeviceManagementSnapshot
import com.example.domain.model.DevicePlatform
import com.example.domain.model.DeviceSession
import com.example.domain.model.TvActivationState
import com.example.domain.model.TvMultiDevicePolicy
import com.example.domain.model.TvPairingInputState
import com.example.ui.components.ElectricPrimaryButton
import com.example.ui.components.NavySecondaryButton
import com.example.ui.theme.CardNavy
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.LightBlue
import com.example.ui.theme.MidnightBlack
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SlateDivider
import com.example.ui.theme.SoftBlueGray
import com.example.ui.theme.WarningAmber
import com.example.ui.tv.tvFocusHighlight
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TvActivationPreviewScreen(
    activationState: TvActivationState,
    onOpenSetupStatus: () -> Unit,
    onBack: () -> Unit,
    isBackendConfigured: Boolean = false,
    isSignedIn: Boolean = false,
    pairingInputState: TvPairingInputState = TvPairingInputState.Idle,
    onLookupCode: (String) -> Unit = {},
    onApproveCode: (String, String) -> Unit = { _, _ -> },
    onResetPairing: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val steps = remember {
        listOf(
            "1. Open TV Activation Screen" to "Launch MS MASIH PLAY on your Android TV or Google TV device.",
            "2. Secure Code Generated" to "When connected to the backend, the TV requests a unique, expiring, single-use activation code.",
            "3. Open Activation Portal" to "Visit the official MS MASIH PLAY activation page on your phone or computer.",
            "4. Sign In & Enter Code" to "Sign in with your account and enter the displayed temporary code — no password is ever entered on the TV.",
            "5. Server Verification" to "The backend verifies the single-use code and authorizes this TV session securely.",
            "6. Ready to Watch" to "The TV receives confirmation and opens your Home screen automatically.",
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("tv_activation_preview_screen"),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Surface(
                modifier = Modifier.fillMaxWidth().widthIn(max = 760.dp),
                shape = RoundedCornerShape(20.dp),
                color = CardNavy,
                border = BorderStroke(1.dp, LightBlue.copy(alpha = 0.4f)),
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.55f)),
                            color = MidnightBlack,
                            modifier = Modifier.size(56.dp),
                        ) {
                            Image(
                                painter = painterResource(R.drawable.app_icon_fg),
                                contentDescription = stringResource(R.string.app_name),
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.tv_activation_title),
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                color = PureWhite,
                            )
                            Text(
                                text = stringResource(R.string.tv_activation_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = SoftBlueGray,
                            )
                        }
                    }

                    // Honest Preview Badge — never shows fake codes or fake activation success
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = WarningAmber.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.6f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Rounded.CloudOff, contentDescription = null, tint = WarningAmber, modifier = Modifier.size(16.dp))
                            Text(
                                text = stringResource(R.string.tv_activation_preview_badge),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                color = WarningAmber,
                            )
                        }
                    }

                    // Honest activation code status card (never shows fake codes or fake QR images)
                    TvActivationCodeStatusCard(
                        activationState = activationState,
                    )

                    Text(
                        text = stringResource(R.string.tv_activation_preview_notice),
                        style = MaterialTheme.typography.bodySmall,
                        color = SoftBlueGray,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        ElectricPrimaryButton(
                            label = "Firebase Setup",
                            icon = Icons.Rounded.Settings,
                            onClick = onOpenSetupStatus,
                            modifier = Modifier.weight(1f),
                            testTag = "tv_activation_setup_button",
                        )
                        NavySecondaryButton(
                            label = "Back",
                            icon = Icons.Rounded.CheckCircleOutline,
                            onClick = onBack,
                            testTag = "tv_activation_back_button",
                        )
                    }
                }
            }
        }

        item {
            MobilePairTvCodeCard(
                isBackendConfigured = isBackendConfigured,
                isSignedIn = isSignedIn,
                pairingInputState = pairingInputState,
                onLookupCode = onLookupCode,
                onApproveCode = onApproveCode,
                onResetPairing = onResetPairing,
                modifier = Modifier.widthIn(max = 760.dp),
            )
        }

        item {
            Surface(
                modifier = Modifier.fillMaxWidth().widthIn(max = 760.dp),
                shape = RoundedCornerShape(16.dp),
                color = CardNavy,
                border = BorderStroke(0.75.dp, SlateDivider),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "How Secure TV Pairing Works",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = PureWhite,
                    )
                    steps.forEach { (title, desc) ->
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(title, style = MaterialTheme.typography.titleSmall, color = LightBlue)
                            Text(desc, style = MaterialTheme.typography.bodySmall, color = SoftBlueGray)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ManageDevicesScreen(
    snapshot: DeviceManagementSnapshot,
    onRefresh: () -> Unit,
    onRenameDevice: (deviceId: String, newName: String) -> Unit = { _, _ -> },
    onRemoveDevice: (String) -> Unit,
    onSignOutDevice: (String) -> Unit = {},
    onSignOutOtherDevices: () -> Unit = {},
    onOpenTvActivationPreview: () -> Unit,
    onOpenSetupStatus: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var pendingDetails by remember { mutableStateOf<DeviceSession?>(null) }
    var pendingRename by remember { mutableStateOf<DeviceSession?>(null) }
    var pendingRemoval by remember { mutableStateOf<DeviceSession?>(null) }
    var pendingSignOut by remember { mutableStateOf<DeviceSession?>(null) }
    var pendingSignOutOthers by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("manage_devices_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.tv_manage_devices_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = if (TvMultiDevicePolicy.shouldShowDeviceLimit(snapshot.maxDevicesLimit)) {
                            "${snapshot.sessions.size}/${snapshot.maxDevicesLimit} registered devices"
                        } else if (snapshot.sessions.size == 1) {
                            "1 registered device"
                        } else {
                            "${snapshot.sessions.size} registered devices"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = LightBlue,
                    )
                    if (!snapshot.isCloudSynced) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = WarningAmber.copy(alpha = 0.14f),
                            border = BorderStroke(0.75.dp, WarningAmber.copy(alpha = 0.5f)),
                        ) {
                            Text(
                                text = "LOCAL ONLY",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = WarningAmber,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                    val scopeLabelRes = when {
                        snapshot.isCloudSynced && snapshot.accountBinding is AccountSessionBinding.Authenticated ->
                            R.string.tv_devices_scope_cloud
                        snapshot.accountBinding is AccountSessionBinding.Authenticated ->
                            R.string.tv_devices_scope_signed_in_local
                        else ->
                            R.string.tv_devices_scope_guest
                    }
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = ElectricBlue.copy(alpha = 0.12f),
                        border = BorderStroke(0.75.dp, ElectricBlue.copy(alpha = 0.45f)),
                        modifier = Modifier.testTag("manage_devices_scope_badge"),
                    ) {
                        Text(
                            text = stringResource(scopeLabelRes),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = LightBlue,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
            }
        }

        if (!snapshot.isCloudSynced) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth().testTag("manage_devices_local_notice"),
                    shape = RoundedCornerShape(14.dp),
                    color = DeepNavy,
                    border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.5f)),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            Icons.Rounded.CloudOff,
                            contentDescription = null,
                            tint = WarningAmber,
                            modifier = Modifier.padding(top = 2.dp).size(20.dp),
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = stringResource(R.string.tv_devices_local_title),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = PureWhite,
                            )
                            Text(
                                text = stringResource(R.string.tv_devices_guest_notice),
                                style = MaterialTheme.typography.bodySmall,
                                color = SoftBlueGray,
                            )
                        }
                    }
                }
            }
        }

        items(snapshot.sessions, key = { it.deviceId }) { session ->
            DeviceSessionCard(
                session = session,
                canRemove = TvMultiDevicePolicy.canRemoveDevice(session, snapshot.isCloudSynced),
                canSignOut = TvMultiDevicePolicy.canSignOutRemotely(session, snapshot.isRemoteAuthAvailable),
                onViewDetails = { pendingDetails = session },
                onRequestRename = { pendingRename = session },
                onRequestRemove = { pendingRemoval = session },
                onRequestSignOut = { pendingSignOut = session },
            )
        }

        if (snapshot.sessions.none { !it.isCurrentDevice }) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = CardNavy,
                    border = BorderStroke(0.75.dp, SlateDivider),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(Icons.Rounded.Devices, contentDescription = null, tint = LightBlue, modifier = Modifier.size(20.dp))
                        Text(
                            text = stringResource(R.string.tv_devices_no_remote),
                            style = MaterialTheme.typography.bodySmall,
                            color = SoftBlueGray,
                        )
                    }
                }
            }
        }

        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = CardNavy,
                border = BorderStroke(0.75.dp, SlateDivider),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = LightBlue, modifier = Modifier.padding(top = 2.dp).size(18.dp))
                    Text(
                        text = stringResource(R.string.tv_devices_single_profile_note) + "\n" +
                            stringResource(R.string.tv_devices_account_switch_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = SoftBlueGray,
                    )
                }
            }
        }

        if (snapshot.canSignOutOtherDevices) {
            item {
                NavySecondaryButton(
                    label = stringResource(R.string.tv_devices_signout_others_action),
                    icon = Icons.AutoMirrored.Rounded.Logout,
                    onClick = { pendingSignOutOthers = true },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "manage_devices_signout_others_button",
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                NavySecondaryButton(
                    label = "Refresh",
                    icon = Icons.Rounded.Refresh,
                    onClick = onRefresh,
                    modifier = Modifier.weight(1f),
                    testTag = "manage_devices_refresh_button",
                )
                ElectricPrimaryButton(
                    label = "TV Activation",
                    icon = Icons.Rounded.Tv,
                    onClick = onOpenTvActivationPreview,
                    modifier = Modifier.weight(1f),
                    testTag = "manage_devices_tv_activation_button",
                )
            }
        }

        item {
            NavySecondaryButton(
                label = "Inspect Setup Status",
                icon = Icons.Rounded.Settings,
                onClick = onOpenSetupStatus,
                modifier = Modifier.fillMaxWidth(),
                testTag = "manage_devices_setup_button",
            )
        }
    }

    pendingDetails?.let { device ->
        val fresh = snapshot.sessions.firstOrNull { it.deviceId == device.deviceId } ?: device
        DeviceDetailsDialog(
            session = fresh,
            canRemove = TvMultiDevicePolicy.canRemoveDevice(fresh, snapshot.isCloudSynced),
            canSignOut = TvMultiDevicePolicy.canSignOutRemotely(fresh, snapshot.isRemoteAuthAvailable),
            onDismiss = { pendingDetails = null },
            onRequestRename = {
                pendingDetails = null
                pendingRename = fresh
            },
            onRequestRemove = {
                pendingDetails = null
                pendingRemoval = fresh
            },
            onRequestSignOut = {
                pendingDetails = null
                pendingSignOut = fresh
            },
        )
    }

    pendingRename?.let { device ->
        RenameDeviceDialog(
            session = device,
            onDismiss = { pendingRename = null },
            onSave = { newName ->
                onRenameDevice(device.deviceId, newName)
                pendingRename = null
            },
        )
    }

    pendingRemoval?.let { device ->
        val titleRes = if (device.isLocalRecord) {
            R.string.tv_devices_remove_local_confirm_title
        } else {
            R.string.tv_devices_remove_confirm_title
        }
        val bodyRes = if (device.isLocalRecord) {
            R.string.tv_devices_remove_local_confirm_body
        } else {
            R.string.tv_devices_remove_confirm_body
        }
        AlertDialog(
            onDismissRequest = { pendingRemoval = null },
            containerColor = DeepNavy,
            title = { Text(stringResource(titleRes), color = PureWhite, fontWeight = FontWeight.Bold) },
            text = {
                Text(stringResource(bodyRes, device.deviceName), color = SoftBlueGray)
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onRemoveDevice(device.deviceId)
                        pendingRemoval = null
                    },
                    modifier = Modifier.height(48.dp).testTag("confirm_remove_device_button"),
                ) {
                    Text(
                        stringResource(R.string.tv_devices_remove_action),
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Bold,
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingRemoval = null },
                    modifier = Modifier.height(48.dp),
                ) {
                    Text(stringResource(R.string.action_cancel), color = LightBlue)
                }
            },
        )
    }

    pendingSignOut?.let { device ->
        AlertDialog(
            onDismissRequest = { pendingSignOut = null },
            containerColor = DeepNavy,
            title = { Text("Sign Out from Device?", color = PureWhite, fontWeight = FontWeight.Bold) },
            text = {
                Text("End the account session on ${device.deviceName}?", color = SoftBlueGray)
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onSignOutDevice(device.deviceId)
                        pendingSignOut = null
                    },
                    modifier = Modifier.height(48.dp).testTag("confirm_signout_device_button"),
                ) {
                    Text("Sign Out", color = WarningAmber, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingSignOut = null }, modifier = Modifier.height(48.dp)) {
                    Text(stringResource(R.string.action_cancel), color = LightBlue)
                }
            },
        )
    }

    if (pendingSignOutOthers) {
        AlertDialog(
            onDismissRequest = { pendingSignOutOthers = false },
            containerColor = DeepNavy,
            title = {
                Text(
                    stringResource(R.string.tv_devices_signout_others_confirm_title),
                    color = PureWhite,
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Text(
                    stringResource(
                        R.string.tv_devices_signout_others_confirm_body,
                        snapshot.verifiedRemoteDeviceCount,
                    ),
                    color = SoftBlueGray,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onSignOutOtherDevices()
                        pendingSignOutOthers = false
                    },
                    modifier = Modifier.height(48.dp).testTag("confirm_signout_others_button"),
                ) {
                    Text(
                        stringResource(R.string.tv_devices_signout_others_confirm_action),
                        color = WarningAmber,
                        fontWeight = FontWeight.Bold,
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingSignOutOthers = false },
                    modifier = Modifier.height(48.dp),
                ) {
                    Text(stringResource(R.string.action_cancel), color = LightBlue)
                }
            },
        )
    }
}

@Composable
private fun DeviceSessionCard(
    session: DeviceSession,
    canRemove: Boolean,
    canSignOut: Boolean,
    onViewDetails: () -> Unit,
    onRequestRename: () -> Unit,
    onRequestRemove: () -> Unit,
    onRequestSignOut: () -> Unit,
) {
    val icon = when (session.platform) {
        DevicePlatform.ANDROID_PHONE -> Icons.Rounded.PhoneAndroid
        DevicePlatform.ANDROID_TABLET -> Icons.Rounded.TabletAndroid
        DevicePlatform.ANDROID_TV, DevicePlatform.GOOGLE_TV -> Icons.Rounded.Tv
        DevicePlatform.WEB -> Icons.Rounded.Computer
        DevicePlatform.OTHER -> Icons.Rounded.Devices
    }
    val formattedLastActive = remember(session.lastActiveEpochMs) {
        if (session.hasLastActiveTimestamp) {
            SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(Date(session.lastActiveEpochMs))
        } else {
            ""
        }
    }
    val subtitleParts = buildList {
        add(session.platform.label)
        if (session.deviceModel.isNotBlank() && !session.deviceModel.equals(session.deviceName, ignoreCase = true)) {
            add(session.deviceModel)
        }
        if (session.appVersion.isNotBlank()) {
            add("v${session.appVersion}")
        }
    }

    Surface(
        onClick = onViewDetails,
        modifier = Modifier
            .fillMaxWidth()
            .tvFocusHighlight(shape = RoundedCornerShape(16.dp), focusedScale = 1.02f, enableFocusable = true)
            .testTag("device_session_card_${session.deviceId}"),
        shape = RoundedCornerShape(16.dp),
        color = CardNavy,
        border = BorderStroke(
            width = if (session.isCurrentDevice) 1.dp else 0.75.dp,
            color = if (session.isCurrentDevice) ElectricBlue.copy(alpha = 0.65f) else SlateDivider,
        ),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(ElectricBlue.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(icon, contentDescription = null, tint = LightBlue, modifier = Modifier.size(22.dp))
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = session.deviceName,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = PureWhite,
                        )
                        if (session.isCurrentDevice) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = ElectricBlue.copy(alpha = 0.2f),
                            ) {
                                Text(
                                    text = stringResource(R.string.tv_devices_current_badge),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = LightBlue,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                    Text(
                        text = subtitleParts.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = SoftBlueGray,
                    )
                    Text(
                        text = buildString {
                            append(session.status.label)
                            if (formattedLastActive.isNotBlank()) {
                                append(" · ")
                                append(formattedLastActive)
                            }
                            if (session.isLocalRecord) {
                                append(" · Local Record")
                            }
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (session.isCurrentDevice) LightBlue else SoftBlueGray,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = onViewDetails,
                    modifier = Modifier.height(48.dp).testTag("device_details_button_${session.deviceId}"),
                ) {
                    Text("Details", color = LightBlue)
                }
                TextButton(
                    onClick = onRequestRename,
                    modifier = Modifier.height(48.dp).testTag("rename_device_button_${session.deviceId}"),
                ) {
                    Text("Rename", color = PureWhite)
                }
                Spacer(modifier = Modifier.weight(1f))
                if (canSignOut) {
                    TextButton(
                        onClick = onRequestSignOut,
                        modifier = Modifier.height(48.dp).testTag("signout_device_${session.deviceId}"),
                    ) {
                        Text("Sign Out", color = WarningAmber, fontWeight = FontWeight.SemiBold)
                    }
                }
                if (canRemove) {
                    TextButton(
                        onClick = onRequestRemove,
                        modifier = Modifier.height(48.dp).testTag("remove_device_${session.deviceId}"),
                    ) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.tv_devices_remove_action),
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                } else if (session.isCurrentDevice) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(end = 4.dp),
                    ) {
                        Icon(Icons.Rounded.Lock, contentDescription = "Protected current device", tint = SoftBlueGray, modifier = Modifier.size(14.dp))
                        Text("Protected", style = MaterialTheme.typography.labelSmall, color = SoftBlueGray)
                    }
                }
            }
        }
    }
}
