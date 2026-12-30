package com.example.ui.components

import androidx.annotation.DrawableRes
import com.example.R
import com.example.domain.model.CatalogItem
import com.example.domain.model.ContentCategory
import com.example.domain.model.UrlValidator

@DrawableRes
fun resolveCatalogBackdrop(item: CatalogItem): Int =
    resolveBackdropByKeyOrCategory(item.localBackdropKey, item.category)

@DrawableRes
fun resolveBackdropByKeyOrCategory(
    key: String,
    category: ContentCategory,
): Int = when (key.trim().lowercase()) {
    "hero" -> R.drawable.img_hero_sanctuary
    "cinema" -> R.drawable.img_cat_cinema
    "music" -> R.drawable.img_cat_music
    "animation" -> R.drawable.img_cat_animation
    else -> when (category) {
        ContentCategory.CHRISTIAN_MOVIES -> R.drawable.img_cat_cinema
        ContentCategory.AI_BIBLE_SERIES -> R.drawable.img_hero_sanctuary
        ContentCategory.MASIH_MUSIC -> R.drawable.img_cat_music
        ContentCategory.ANIMATED_STORIES -> R.drawable.img_cat_animation
    }
}

fun resolvePosterModel(item: CatalogItem): Any {
    val url = item.primaryImageUrl
    return if (UrlValidator.isSafeImageUrl(url)) url else resolveCatalogBackdrop(item)
}

fun resolveWideModel(item: CatalogItem): Any {
    val url = item.wideImageUrl
    return if (UrlValidator.isSafeImageUrl(url)) url else resolveCatalogBackdrop(item)
}
