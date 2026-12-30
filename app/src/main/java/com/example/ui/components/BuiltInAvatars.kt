package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChildCare
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.theme.CardNavy
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.GraphiteNavy
import com.example.ui.theme.LightBlue
import com.example.ui.theme.LogoBlue
import com.example.ui.theme.LogoBlueHighlight
import com.example.ui.theme.LogoOrange
import com.example.ui.theme.LogoRed
import com.example.ui.theme.MetallicSilver
import com.example.ui.theme.MidnightBlack
import com.example.ui.theme.MidnightNavy
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SlateDivider

data class BuiltInAvatar(
    val key: String,
    val label: String,
    val icon: ImageVector,
    val startColor: Color,
    val endColor: Color,
    val iconTint: Color = PureWhite,
    val isKidsFriendly: Boolean = false,
    val drawableRes: Int? = null,
)

/**
 * Built-in Midnight Black & Electric Blue OTT avatar collection.
 * Stable `avatar:*` keys persist identically in Room and future Firebase sync.
 */
object BuiltInAvatars {
    const val PREFIX = "avatar:"
    const val DEFAULT_KEY = "avatar:electric_viewer"
    const val CARTOON_ONE_KEY = "avatar:cartoon_1"
    const val CARTOON_TWO_KEY = "avatar:cartoon_2"

    val editorChoices: List<BuiltInAvatar> = listOf(
        BuiltInAvatar(
            key = CARTOON_ONE_KEY,
            label = "Avatar 1",
            icon = Icons.Rounded.Person,
            startColor = LogoBlue,
            endColor = MidnightNavy,
            drawableRes = R.drawable.img_avatar_cartoon_one_1798611774907,
        ),
        BuiltInAvatar(
            key = CARTOON_TWO_KEY,
            label = "Avatar 2",
            icon = Icons.Rounded.Face,
            startColor = LogoOrange,
            endColor = MidnightNavy,
            drawableRes = R.drawable.img_avatar_cartoon_two_1798611746679,
        ),
    )

    val all: List<BuiltInAvatar> = editorChoices + listOf(
        BuiltInAvatar(
            key = "avatar:electric_viewer",
            label = "Logo Blue",
            icon = Icons.Rounded.Person,
            startColor = LogoBlue,
            endColor = MidnightNavy,
            iconTint = MetallicSilver,
        ),
        BuiltInAvatar(
            key = "avatar:cinema_fan",
            label = "Cinema",
            icon = Icons.Rounded.Movie,
            startColor = Color(0xFF28466C),
            endColor = GraphiteNavy,
            iconTint = MetallicSilver,
        ),
        BuiltInAvatar(
            key = "avatar:starlight",
            label = "Sunrise",
            icon = Icons.Rounded.Star,
            startColor = LogoOrange,
            endColor = Color(0xFF4D2F16),
            iconTint = MidnightNavy,
        ),
        BuiltInAvatar(
            key = "avatar:worship_beat",
            label = "Worship",
            icon = Icons.Rounded.Headphones,
            startColor = Color(0xFF1F5D99),
            endColor = MidnightNavy,
            iconTint = LogoBlueHighlight,
        ),
        BuiltInAvatar(
            key = "avatar:radiant_hope",
            label = "Radiance",
            icon = Icons.Rounded.AutoAwesome,
            startColor = Color(0xFF334C6E),
            endColor = MidnightNavy,
            iconTint = MetallicSilver,
        ),
        BuiltInAvatar(
            key = "avatar:grace_heart",
            label = "Grace",
            icon = Icons.Rounded.Favorite,
            startColor = LogoRed,
            endColor = Color(0xFF3A1620),
            iconTint = MetallicSilver,
        ),
        BuiltInAvatar(
            key = "avatar:kids_joy",
            label = "Kids Joy",
            icon = Icons.Rounded.ChildCare,
            startColor = LogoBlueHighlight,
            endColor = Color(0xFF163D62),
            iconTint = PureWhite,
            isKidsFriendly = true,
        ),
        BuiltInAvatar(
            key = "avatar:kids_spark",
            label = "Spark",
            icon = Icons.Rounded.Face,
            startColor = LogoOrange,
            endColor = Color(0xFF27394F),
            iconTint = MidnightNavy,
            isKidsFriendly = true,
        ),
    )

    fun resolve(avatarRef: String?): BuiltInAvatar? {
        if (avatarRef.isNullOrBlank()) return all.first()
        if (!avatarRef.startsWith(PREFIX)) return null
        return all.firstOrNull { it.key == avatarRef } ?: all.first()
    }

    fun defaultFor(isKids: Boolean): String =
        if (isKids) "avatar:kids_joy" else DEFAULT_KEY
}

@Composable
fun ProfileAvatarBadge(
    avatarUri: String,
    name: String,
    size: Dp,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(16.dp),
    borderStroke: BorderStroke? = null,
    isKids: Boolean = false,
) {
    val builtIn = BuiltInAvatars.resolve(avatarUri)
    Surface(
        modifier = modifier.size(size),
        shape = shape,
        color = CardNavy,
        border = borderStroke ?: BorderStroke(1.dp, SlateDivider),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(shape)
                .background(
                    if (builtIn != null) {
                        Brush.linearGradient(listOf(builtIn.startColor, builtIn.endColor))
                    } else {
                        Brush.linearGradient(listOf(DeepNavy, MidnightBlack))
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (builtIn?.drawableRes != null) {
                val previewPainter = if (LocalInspectionMode.current) {
                    painterResource(builtIn.drawableRes)
                } else {
                    null
                }
                AsyncImage(
                    model = builtIn.drawableRes,
                    contentDescription = "$name avatar",
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else if (builtIn != null) {
                Icon(
                    imageVector = builtIn.icon,
                    contentDescription = "$name avatar",
                    tint = builtIn.iconTint,
                    modifier = Modifier.size((size.value * 0.52f).dp),
                )
            } else {
                AsyncImage(
                    model = avatarUri,
                    contentDescription = "$name avatar",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            if (isKids && size >= 52.dp) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(LightBlue.copy(alpha = 0.9f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ChildCare,
                        contentDescription = null,
                        tint = MidnightBlack,
                        modifier = Modifier.size(10.dp),
                    )
                }
            }
        }
    }
}
