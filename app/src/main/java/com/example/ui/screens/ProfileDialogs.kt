package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.ProfilePolicy
import com.example.domain.model.UserProfile
import com.example.ui.components.BuiltInAvatars
import com.example.ui.components.NavySecondaryButton
import com.example.ui.components.ProfileAvatarBadge
import com.example.ui.theme.CardNavy
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.LightBlue
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SlateDivider
import com.example.ui.theme.SoftBlueGray

@Composable
fun ProfileEditorDialog(
    title: String,
    initialProfile: UserProfile,
    onDismiss: () -> Unit,
    onSave: (name: String, avatarUri: String) -> Unit,
) {
    var name by remember(initialProfile.profileId) { mutableStateOf(initialProfile.name) }
    var selectedAvatar by remember(initialProfile.profileId) {
        mutableStateOf(initialProfile.avatarUri.ifBlank { BuiltInAvatars.DEFAULT_KEY })
    }

    val nameError = when {
        name.length > ProfilePolicy.MAX_NAME_LENGTH ->
            "Display name must be ${ProfilePolicy.MAX_NAME_LENGTH} characters or fewer."
        name.isBlank() ->
            "Display name cannot be empty."
        else -> null
    }
    val isNameValid = nameError == null

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            selectedAvatar = uri.toString()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardNavy,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = PureWhite,
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // 1. Profile Icon & Use Photo
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    ProfileAvatarBadge(
                        avatarUri = selectedAvatar,
                        name = name.ifBlank { "Profile" },
                        size = 68.dp,
                        shape = RoundedCornerShape(18.dp),
                        borderStroke = BorderStroke(2.dp, ElectricBlue),
                    )
                    NavySecondaryButton(
                        label = "Use Photo",
                        icon = Icons.Rounded.PhotoCamera,
                        onClick = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        },
                        testTag = "profile_editor_photo_button",
                    )
                }

                // 2. Display Name (no counter; red validation error if > 24 chars or blank)
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Display Name") },
                    singleLine = true,
                    isError = !isNameValid,
                    supportingText = nameError?.let { errorText ->
                        {
                            Text(
                                text = errorText,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.testTag("profile_name_error"),
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("profile_name_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ElectricBlue,
                        unfocusedBorderColor = SlateDivider,
                        errorBorderColor = MaterialTheme.colorScheme.error,
                        errorLabelColor = MaterialTheme.colorScheme.error,
                        focusedTextColor = PureWhite,
                        unfocusedTextColor = PureWhite,
                    ),
                )

                // 3. Avatar Section (exactly two cartoon avatar icons, no labels)
                Text(
                    text = "Avatar",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = LightBlue,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BuiltInAvatars.editorChoices.forEachIndexed { index, avatar ->
                        val isSelected = selectedAvatar == avatar.key
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { selectedAvatar = avatar.key }
                                .testTag("avatar_choice_${avatar.key}"),
                            contentAlignment = Alignment.Center,
                        ) {
                            ProfileAvatarBadge(
                                avatarUri = avatar.key,
                                name = "Avatar option ${index + 1}",
                                size = 64.dp,
                                shape = RoundedCornerShape(16.dp),
                                borderStroke = if (isSelected) {
                                    BorderStroke(2.5.dp, LightBlue)
                                } else {
                                    BorderStroke(1.dp, SlateDivider)
                                },
                            )
                            if (isSelected) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(ElectricBlue),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Selected avatar",
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(13.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = isNameValid,
                onClick = {
                    if (isNameValid) {
                        onSave(name.trim(), selectedAvatar)
                    }
                },
                modifier = Modifier.height(48.dp).testTag("profile_editor_save_button"),
            ) {
                Text(
                    text = "Save",
                    color = if (isNameValid) LightBlue else SoftBlueGray.copy(alpha = 0.45f),
                    fontWeight = FontWeight.Bold,
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.height(48.dp).testTag("profile_editor_cancel_button"),
            ) {
                Text("Cancel", color = SoftBlueGray)
            }
        },
    )
}
