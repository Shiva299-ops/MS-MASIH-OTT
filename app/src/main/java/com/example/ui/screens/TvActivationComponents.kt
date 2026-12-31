package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.model.TvActivationCodePolicy
import com.example.domain.model.TvActivationState
import com.example.domain.model.TvPairingInputState
import com.example.ui.components.ElectricPrimaryButton
import com.example.ui.components.NavySecondaryButton
import com.example.ui.theme.CardNavy
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.LightBlue
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SlateDivider
import com.example.ui.theme.SoftBlueGray
import com.example.ui.theme.TealStatus
import com.example.ui.theme.WarningAmber

/**
 * Shared honest activation-code status card used by both Mobile and Android TV.
 * Never fabricates pairing codes or QR images when no live backend is connected.
 */
@Composable
fun TvActivationCodeStatusCard(
    activationState: TvActivationState,
    nowEpochMs: Long = System.currentTimeMillis(),
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("tv_activation_status_card"),
        shape = RoundedCornerShape(14.dp),
        color = DeepNavy,
        border = BorderStroke(
            width = 1.dp,
            color = when (activationState) {
                is TvActivationState.WaitingForApproval -> ElectricBlue.copy(alpha = 0.7f)
                is TvActivationState.Authorized -> TealStatus.copy(alpha = 0.7f)
                is TvActivationState.Error -> MaterialTheme.colorScheme.error.copy(alpha = 0.7f)
                else -> SlateDivider
            },
        ),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            when (activationState) {
                is TvActivationState.NotConfigured -> {
                    Icon(Icons.Rounded.Tv, contentDescription = null, tint = LightBlue, modifier = Modifier.size(34.dp))
                    Text(
                        text = "Activation Code Unavailable",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = PureWhite,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = activationState.reason,
                        style = MaterialTheme.typography.bodySmall,
                        color = SoftBlueGray,
                        textAlign = TextAlign.Center,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Rounded.QrCode2, contentDescription = null, tint = SoftBlueGray, modifier = Modifier.size(16.dp))
                        Text(
                            text = stringResource(R.string.tv_activation_qr_reserved_note),
                            style = MaterialTheme.typography.labelSmall,
                            color = SoftBlueGray,
                            textAlign = TextAlign.Center,
                        )
                    }
                }

                TvActivationState.RequestingCode -> {
                    CircularProgressIndicator(
                        color = ElectricBlue,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(30.dp),
                    )
                    Text(
                        text = "Requesting code from secure backend…",
                        style = MaterialTheme.typography.bodySmall,
                        color = LightBlue,
                        textAlign = TextAlign.Center,
                    )
                }

                is TvActivationState.WaitingForApproval -> {
                    val remainingSeconds = TvActivationCodePolicy.computeRemainingSeconds(
                        expiresAtEpochMs = activationState.expiresAtEpochMs,
                        nowEpochMs = nowEpochMs,
                    )
                    val formattedCode = TvActivationCodePolicy.formatForDisplay(activationState.code)
                    val safeUrl = activationState.qrDeepLinkUrl.ifBlank { activationState.verificationUrl }
                        .takeIf { TvActivationCodePolicy.isSafeVerificationUrl(it) }
                        .orEmpty()

                    Text(
                        text = formattedCode,
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 4.sp,
                        ),
                        color = PureWhite,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag("tv_activation_live_code"),
                    )
                    Text(
                        text = stringResource(
                            R.string.tv_activation_expires_in,
                            TvActivationCodePolicy.formatRemainingTime(remainingSeconds),
                        ),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = if (remainingSeconds <= 60L) WarningAmber else LightBlue,
                    )
                    if (safeUrl.isNotBlank()) {
                        Text(
                            text = "Visit $safeUrl on your phone or computer",
                            style = MaterialTheme.typography.bodySmall,
                            color = SoftBlueGray,
                            textAlign = TextAlign.Center,
                        )
                    }
                }

                is TvActivationState.Authorized -> {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = TealStatus, modifier = Modifier.size(36.dp))
                    Text(
                        text = stringResource(R.string.tv_activation_authorized_title),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = TealStatus,
                    )
                    Text(
                        text = stringResource(R.string.tv_activation_authorized_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = SoftBlueGray,
                        textAlign = TextAlign.Center,
                    )
                }

                TvActivationState.Expired -> {
                    Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = WarningAmber, modifier = Modifier.size(34.dp))
                    Text(
                        text = "Activation Code Expired",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = PureWhite,
                    )
                    Text(
                        text = "Previous code expired. Request a new code once the backend is connected.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SoftBlueGray,
                        textAlign = TextAlign.Center,
                    )
                }

                is TvActivationState.Error -> {
                    Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(34.dp))
                    Text(
                        text = activationState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = PureWhite,
                        textAlign = TextAlign.Center,
                    )
                }
            }

            Spacer(Modifier.height(2.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.Rounded.Lock, contentDescription = null, tint = LightBlue, modifier = Modifier.size(14.dp))
                Text(
                    text = "Expiring · Single-use · Zero passwords stored on TV",
                    style = MaterialTheme.typography.labelSmall,
                    color = LightBlue,
                )
            }
        }
    }
}

/**
 * Mobile "Pair a TV with Code" entry & approval card.
 * Enforces strict 8-character Crockford-safe formatting (`XXXX-XXXX`), Guest Mode & backend gating,
 * and never fakes lookup or approval success.
 */
@Composable
fun MobilePairTvCodeCard(
    isBackendConfigured: Boolean,
    isSignedIn: Boolean,
    pairingInputState: TvPairingInputState,
    onLookupCode: (String) -> Unit,
    onApproveCode: (String, String) -> Unit,
    onResetPairing: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var codeDraft by remember { mutableStateOf("") }
    var deviceLabelDraft by remember { mutableStateOf("") }

    val hasInvalidChars = remember(codeDraft) {
        codeDraft.isNotBlank() && TvActivationCodePolicy.hasDisallowedCharacters(codeDraft)
    }
    val normalizedCode = remember(codeDraft) { TvActivationCodePolicy.normalizeInput(codeDraft) }
    val isCodeComplete = remember(codeDraft) { TvActivationCodePolicy.isValidCode(codeDraft) }
    val canSubmitLookup = isCodeComplete &&
        isBackendConfigured &&
        isSignedIn &&
        pairingInputState !is TvPairingInputState.Validating &&
        pairingInputState !is TvPairingInputState.Approving

    val supportingMessage = when {
        hasInvalidChars -> stringResource(R.string.tv_activation_code_invalid_chars)
        codeDraft.isNotBlank() && normalizedCode.length < TvActivationCodePolicy.CODE_LENGTH ->
            stringResource(R.string.tv_activation_code_incomplete)
        else -> stringResource(R.string.tv_activation_code_helper)
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("mobile_pair_tv_card"),
        shape = RoundedCornerShape(18.dp),
        color = CardNavy,
        border = BorderStroke(1.dp, LightBlue.copy(alpha = 0.35f)),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = LightBlue, modifier = Modifier.size(22.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.tv_activation_enter_code_title),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = PureWhite,
                    )
                    Text(
                        text = stringResource(R.string.tv_activation_enter_code_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = SoftBlueGray,
                    )
                }
            }

            if (!isBackendConfigured || !isSignedIn) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = DeepNavy,
                    border = BorderStroke(0.75.dp, WarningAmber.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tv_pair_gate_notice"),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            Icons.Rounded.CloudOff,
                            contentDescription = null,
                            tint = WarningAmber,
                            modifier = Modifier.padding(top = 2.dp).size(16.dp),
                        )
                        Text(
                            text = stringResource(
                                if (!isBackendConfigured) {
                                    R.string.tv_activation_backend_required_note
                                } else {
                                    R.string.tv_activation_signin_required_note
                                },
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = SoftBlueGray,
                        )
                    }
                }
            }

            when (pairingInputState) {
                is TvPairingInputState.AwaitingConfirmation -> {
                    val preview = pairingInputState.preview
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = DeepNavy,
                        border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.65f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("tv_pair_confirmation_card"),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "Confirm TV Device",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = PureWhite,
                            )
                            Text(
                                text = "${preview.platform.label} · ${preview.deviceModel.ifBlank { "TV Device" }} · Code ${preview.displayCode}",
                                style = MaterialTheme.typography.bodySmall,
                                color = LightBlue,
                            )
                            OutlinedTextField(
                                value = deviceLabelDraft,
                                onValueChange = {
                                    if (it.length <= 40) deviceLabelDraft = it
                                },
                                singleLine = true,
                                label = { Text("Device label (optional)") },
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = ElectricBlue,
                                    unfocusedBorderColor = SlateDivider,
                                    focusedLabelColor = LightBlue,
                                    unfocusedLabelColor = SoftBlueGray,
                                    focusedTextColor = PureWhite,
                                    unfocusedTextColor = PureWhite,
                                ),
                                modifier = Modifier.fillMaxWidth().testTag("tv_pair_device_label_input"),
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                ElectricPrimaryButton(
                                    label = stringResource(R.string.tv_activation_approve_action),
                                    icon = Icons.Rounded.CheckCircle,
                                    onClick = { onApproveCode(preview.normalizedCode, deviceLabelDraft.trim()) },
                                    modifier = Modifier.weight(1f),
                                    testTag = "tv_pair_approve_button",
                                )
                                NavySecondaryButton(
                                    label = stringResource(R.string.action_cancel),
                                    onClick = onResetPairing,
                                    testTag = "tv_pair_cancel_button",
                                )
                            }
                        }
                    }
                }

                is TvPairingInputState.Approved -> {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = DeepNavy,
                        border = BorderStroke(1.dp, TealStatus.copy(alpha = 0.65f)),
                        modifier = Modifier.fillMaxWidth().testTag("tv_pair_approved_banner"),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = TealStatus, modifier = Modifier.size(20.dp))
                            Text(
                                text = "Authorized ${pairingInputState.deviceLabel.ifBlank { "TV device" }}.",
                                style = MaterialTheme.typography.bodySmall,
                                color = PureWhite,
                            )
                        }
                    }
                }

                else -> {
                    OutlinedTextField(
                        value = codeDraft,
                        onValueChange = { raw ->
                            val clean = raw.uppercase()
                            codeDraft = if (TvActivationCodePolicy.hasDisallowedCharacters(clean)) {
                                clean.take(12)
                            } else {
                                TvActivationCodePolicy.formatForDisplay(clean)
                            }
                            if (pairingInputState !is TvPairingInputState.Idle) {
                                onResetPairing()
                            }
                        },
                        singleLine = true,
                        label = { Text(stringResource(R.string.tv_activation_code_label)) },
                        placeholder = { Text(stringResource(R.string.tv_activation_code_placeholder)) },
                        isError = hasInvalidChars,
                        supportingText = {
                            Text(
                                text = supportingMessage,
                                color = if (hasInvalidChars) MaterialTheme.colorScheme.error else SoftBlueGray,
                                modifier = Modifier.testTag("tv_pair_code_supporting_text"),
                            )
                        },
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Characters,
                            keyboardType = KeyboardType.Ascii,
                            autoCorrectEnabled = false,
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ElectricBlue,
                            unfocusedBorderColor = SlateDivider,
                            errorBorderColor = MaterialTheme.colorScheme.error,
                            focusedLabelColor = LightBlue,
                            unfocusedLabelColor = SoftBlueGray,
                            focusedTextColor = PureWhite,
                            unfocusedTextColor = PureWhite,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("tv_pair_code_input"),
                    )

                    if (pairingInputState is TvPairingInputState.Unavailable) {
                        Text(
                            text = pairingInputState.reason,
                            style = MaterialTheme.typography.bodySmall,
                            color = WarningAmber,
                            modifier = Modifier.testTag("tv_pair_unavailable_text"),
                        )
                    } else if (pairingInputState is TvPairingInputState.Error) {
                        Text(
                            text = pairingInputState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.testTag("tv_pair_error_text"),
                        )
                    }

                    ElectricPrimaryButton(
                        label = stringResource(R.string.tv_activation_verify_action),
                        icon = Icons.Rounded.VerifiedUser,
                        onClick = { onLookupCode(normalizedCode) },
                        enabled = canSubmitLookup,
                        enableGlow = canSubmitLookup,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "tv_pair_verify_button",
                    )
                }
            }
        }
    }
}
