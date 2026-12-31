package com.example.ui.tv.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.TvActivationState
import com.example.ui.screens.TvActivationCodeStatusCard
import com.example.ui.theme.GraphiteNavy
import com.example.ui.theme.LogoBlueHighlight
import com.example.ui.theme.MetallicSilver
import com.example.ui.theme.NavyDivider
import com.example.ui.theme.SoftSilver

/**
 * 10-foot D-pad-friendly Android TV / Google TV activation screen.
 * Reuses [TvActivationCodeStatusCard] and displays honest unconfigured status — never fabricates codes.
 */
@Composable
fun TvActivationScreen(
    activationState: TvActivationState,
    isBackendConfigured: Boolean,
    onCheckStatus: () -> Unit,
    onOpenManageDevices: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val steps = remember {
        listOf(
            "1. Keep This Screen Open" to "Stay on this activation screen while pairing your TV.",
            "2. Secure Single-Use Code" to "When connected to the live backend, an 8-character expiring code appears on the left.",
            "3. Open MS MASIH PLAY on Mobile" to "Open Profile → TV Activation on your phone and sign in with Google.",
            "4. Enter Code & Confirm" to "Type the temporary code shown here — no password is ever typed on your TV.",
            "5. Server Verification" to "Cloud Functions verifies the single-use code and authorizes this TV installation.",
            "6. Ready to Stream" to "Your TV refreshes automatically and unlocks your unified account.",
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("tv_activation_screen"),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            TvSubScreenHeader(
                title = stringResource(R.string.tv_activation_title),
                subtitle = if (isBackendConfigured) {
                    "Secure single-use pairing for this TV"
                } else {
                    stringResource(R.string.tv_activation_preview_badge)
                },
                onBack = onBack,
                testTag = "tv_activation",
            )
        }

        if (!isBackendConfigured) {
            item {
                TvNoticeBanner(
                    text = stringResource(R.string.tv_activation_preview_notice),
                    testTag = "tv_activation_preview_banner",
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    TvActivationCodeStatusCard(
                        activationState = activationState,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        TvActionChip(
                            label = stringResource(R.string.tv_activation_check_status),
                            icon = Icons.Rounded.Refresh,
                            onClick = onCheckStatus,
                            testTag = "tv_activation_check_status_button",
                        )
                        TvActionChip(
                            label = "Manage Devices",
                            icon = Icons.Rounded.Devices,
                            onClick = onOpenManageDevices,
                            testTag = "tv_activation_manage_devices_button",
                        )
                    }

                    Surface(
                        color = GraphiteNavy,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, NavyDivider),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.Lock, contentDescription = null, tint = LogoBlueHighlight)
                            Text(
                                text = stringResource(R.string.tv_activation_guest_preserved),
                                style = MaterialTheme.typography.bodySmall,
                                color = SoftSilver,
                            )
                        }
                    }
                }

                Surface(
                    color = GraphiteNavy,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, NavyDivider),
                    modifier = Modifier.weight(1f),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "How Secure TV Pairing Works",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MetallicSilver,
                        )
                        steps.forEach { (title, desc) ->
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = LogoBlueHighlight,
                                )
                                Text(
                                    text = desc,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SoftSilver,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
