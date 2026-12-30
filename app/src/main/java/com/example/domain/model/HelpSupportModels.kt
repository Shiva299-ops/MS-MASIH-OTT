package com.example.domain.model

import androidx.compose.runtime.Immutable

enum class FaqCategory(val id: String, val label: String, val subtitle: String) {
    GETTING_STARTED(
        id = "getting_started",
        label = "Getting Started",
        subtitle = "Navigating MS Masih Play and finding content",
    ),
    ACCOUNT_PROFILE(
        id = "account_profile",
        label = "Account & Profile",
        subtitle = "Unified single profile, avatar & settings",
    ),
    VIDEO_PLAYBACK(
        id = "video_playback",
        label = "Video Playback",
        subtitle = "Streaming, audio, subtitles, quality & reporting",
    ),
    DOWNLOADS_OFFLINE(
        id = "downloads_offline",
        label = "Downloads & Offline Viewing",
        subtitle = "Saving eligible titles and watching offline",
    ),
    SEARCH_DISCOVERY(
        id = "search_discovery",
        label = "Search & Discovery",
        subtitle = "Smart filters, suggestions & recent searches",
    ),
    CHROMECAST_TV(
        id = "chromecast_tv",
        label = "Chromecast & TV Support",
        subtitle = "Casting to supported TVs and Android TV navigation",
    ),
    NOTIFICATIONS(
        id = "notifications",
        label = "Notifications",
        subtitle = "Release alerts, reminders & notification settings",
    ),
    GENERAL_APP_INFO(
        id = "general_app_info",
        label = "General App Information",
        subtitle = "Platform standards, privacy & backend status",
    );

    companion object {
        fun fromId(raw: String?): FaqCategory =
            entries.firstOrNull { it.id == raw } ?: GETTING_STARTED
    }
}

@Immutable
data class FaqItem(
    val id: String,
    val category: FaqCategory,
    val question: String,
    val answer: String,
)

enum class HelpTopicIcon {
    MOVIES_SERIES,
    SEARCH,
    MY_LIST,
    RESUME,
    DOWNLOAD,
    MANAGE_DOWNLOADS,
    CHROMECAST,
    PLAYBACK_SETTINGS,
    PROFILE_SETTINGS,
}

@Immutable
data class HelpTopic(
    val id: String,
    val title: String,
    val summary: String,
    val icon: HelpTopicIcon,
    val steps: List<String>,
)

enum class SupportSubmissionStatus(val id: String, val label: String) {
    SAVED_LOCALLY("saved_locally", "Saved Locally"),
    PENDING_SYNC("pending_sync", "Pending Backend Sync"),
    SUBMITTED("submitted", "Submitted");

    companion object {
        fun fromId(raw: String?): SupportSubmissionStatus =
            entries.firstOrNull { it.id == raw } ?: SAVED_LOCALLY
    }
}

@Immutable
data class SupportMessage(
    val messageId: String,
    val subject: String,
    val message: String,
    val timestampMillis: Long,
    val status: SupportSubmissionStatus = SupportSubmissionStatus.SAVED_LOCALLY,
    val isLocalOnly: Boolean = true,
)

sealed interface SupportValidationResult {
    data class Valid(
        val sanitizedSubject: String,
        val sanitizedMessage: String,
    ) : SupportValidationResult

    data class Invalid(val message: String) : SupportValidationResult
}

/**
 * Clean gateway contract prepared for future backend customer-support delivery.
 * No live backend or Firebase endpoint is connected in this build.
 */
interface SupportBackendGateway {
    val isBackendConfigured: Boolean
    suspend fun sendMessage(supportMessage: SupportMessage): Result<String>
}

class LocalOnlySupportGateway : SupportBackendGateway {
    override val isBackendConfigured: Boolean = false

    override suspend fun sendMessage(supportMessage: SupportMessage): Result<String> =
        Result.failure(
            IllegalStateException(
                "Support backend is not connected yet. Your message is saved locally on this device only.",
            ),
        )
}

@Immutable
data class AboutPlatformInfo(
    val appName: String = "MS MASIH PLAY",
    val productionBrand: String = "MS Masih Productions",
    val founderAndOwner: String = "Jashan Masih",
    val versionName: String,
    val versionCode: Long,
    val description: String =
        "MS MASIH PLAY is the official streaming platform by MS Masih Productions, featuring clean, positive, Christian and family-friendly movies, series, animated stories, and worship music.",
)

/**
 * Single source of truth for FAQs, Help Topics, Contact Support validation,
 * and privacy scrubbing—grounded strictly in implemented MS Masih Play features.
 */
object HelpSupportContent {
    const val FOUNDER_NAME = "Jashan Masih"
    const val PLATFORM_NAME = "MS MASIH PLAY"
    const val PRODUCTION_BRAND = "MS Masih Productions"

    const val MIN_SUBJECT_LENGTH = 3
    const val MAX_SUBJECT_LENGTH = 100
    const val MIN_MESSAGE_LENGTH = 10
    const val MAX_MESSAGE_LENGTH = 1200

    val faqs: List<FaqItem> = listOf(
        // Getting Started
        FaqItem(
            id = "gs_1",
            category = FaqCategory.GETTING_STARTED,
            question = "What can I watch on MS MASIH PLAY?",
            answer = "MS MASIH PLAY brings together clean, positive, Christian and family-friendly movies, series, episodes, animated stories, and worship music in one unified catalogue.",
        ),
        FaqItem(
            id = "gs_2",
            category = FaqCategory.GETTING_STARTED,
            question = "How do I navigate between sections of the app?",
            answer = "Use the five navigation tabs: Home, Search, New & Hot, Downloads, and Profile. On tablets and larger screens, these same five tabs appear in a side navigation rail.",
        ),
        FaqItem(
            id = "gs_3",
            category = FaqCategory.GETTING_STARTED,
            question = "What does the Local Preview label mean?",
            answer = "Titles marked Local Preview are bundled preview entries stored on your device so you can explore the app before a live production catalogue backend is connected.",
        ),
        // Account & Profile
        FaqItem(
            id = "ap_1",
            category = FaqCategory.ACCOUNT_PROFILE,
            question = "How many profiles does MS MASIH PLAY use?",
            answer = "MS MASIH PLAY uses one unified single profile. Your My List, Continue Watching, Watch History, Search History, Downloads, and Notification preferences all live together in that profile.",
        ),
        FaqItem(
            id = "ap_2",
            category = FaqCategory.ACCOUNT_PROFILE,
            question = "Can I change my display name or profile picture?",
            answer = "Yes. Open Profile and tap Edit (or Edit Profile). Profile pictures are chosen using the zero-permission Android Photo Picker, so the app never requests full gallery access.",
        ),
        FaqItem(
            id = "ap_4",
            category = FaqCategory.ACCOUNT_PROFILE,
            question = "Is live cloud account sign-in active right now?",
            answer = "Cloud authentication, remote device management, and TV activation codes require a connected backend. In this build, your profile and activity are stored locally on your device.",
        ),
        // Video Playback
        FaqItem(
            id = "vp_1",
            category = FaqCategory.VIDEO_PLAYBACK,
            question = "Which video formats and controls are supported?",
            answer = "The Media3 video player supports authorized HTTPS, HLS, and DASH streams with play/pause, 10-second seek, fullscreen rotation, Picture-in-Picture (on mobile), playback speed, volume, audio language, subtitles, and quality selection where tracks are provided.",
        ),
        FaqItem(
            id = "vp_2",
            category = FaqCategory.VIDEO_PLAYBACK,
            question = "Why do some titles show stream unavailable?",
            answer = "Playback requires a valid authorized streaming URL attached to the title. Preview-only titles without a live URL cannot stream until the production catalogue backend is connected.",
        ),
        FaqItem(
            id = "vp_3",
            category = FaqCategory.VIDEO_PLAYBACK,
            question = "How do I report a buffering, audio, or subtitle issue?",
            answer = "Tap the Report Problem flag inside the video player or use the Report a Problem shortcut in Help & Support. Reports are saved locally in Playback Reports inside Profile along with privacy-safe diagnostic details.",
        ),
        // Downloads & Offline Viewing
        FaqItem(
            id = "do_1",
            category = FaqCategory.DOWNLOADS_OFFLINE,
            question = "Why can I download some titles but not others?",
            answer = "Only titles marked as distribution-rights cleared for offline use with a valid authorized stream URL can be downloaded.",
        ),
        FaqItem(
            id = "do_2",
            category = FaqCategory.DOWNLOADS_OFFLINE,
            question = "Can I restrict downloads to Wi-Fi only?",
            answer = "Yes. Go to Profile → App Settings and toggle Wi-Fi Only Downloads. Queued items will wait until your device connects to Wi-Fi.",
        ),
        FaqItem(
            id = "do_3",
            category = FaqCategory.DOWNLOADS_OFFLINE,
            question = "What happens when I lose internet connection?",
            answer = "MS MASIH PLAY switches to Offline Mode and displays your verified downloaded movies and episodes in the Downloads tab so you can keep watching offline. Local Playback Reports and Help & Support remain available.",
        ),
        // Search & Discovery
        FaqItem(
            id = "sd_1",
            category = FaqCategory.SEARCH_DISCOVERY,
            question = "What can I search for in Search?",
            answer = "You can search by title, actor, director, genre, or language. Tap Filters to narrow results by media type (Movies or Series), language, genre, release year, or content rating based on real available metadata.",
        ),
        FaqItem(
            id = "sd_2",
            category = FaqCategory.SEARCH_DISCOVERY,
            question = "How do Trending, Recommended, and Top Rated work?",
            answer = "Discovery rows are built from real catalogue metadata and your own viewing activity. Top Rated appears only when genuine rating data exists on available titles.",
        ),
        FaqItem(
            id = "sd_3",
            category = FaqCategory.SEARCH_DISCOVERY,
            question = "Can I remove recent searches?",
            answer = "Yes. On the Search screen when the search bar is empty, tap the X beside any recent search or choose Clear All.",
        ),
        // Chromecast & TV Support
        FaqItem(
            id = "ct_1",
            category = FaqCategory.CHROMECAST_TV,
            question = "How does Chromecast / Google Cast work?",
            answer = "When playing a supported stream on a device with Google Cast services, tap the Cast button in the player to discover nearby Chromecast or Google Cast-enabled TVs on the same Wi-Fi network. Not all Smart TVs support Google Cast.",
        ),
        FaqItem(
            id = "ct_2",
            category = FaqCategory.CHROMECAST_TV,
            question = "What happens if Cast disconnects while watching?",
            answer = "If casting disconnects, playback resumes on your mobile device at the saved position without blocking normal viewing.",
        ),
        FaqItem(
            id = "ct_3",
            category = FaqCategory.CHROMECAST_TV,
            question = "Does MS MASIH PLAY support Android TV and Google TV?",
            answer = "Yes. The app includes a dedicated TV interface designed for D-pad navigation, focus indicators, browsing, search, details, and full-screen Media3 playback with remote controls.",
        ),
        // Notifications
        FaqItem(
            id = "nt_1",
            category = FaqCategory.NOTIFICATIONS,
            question = "Where can I find my notifications?",
            answer = "Open Profile → Notifications to view release updates, Coming Soon reminders, and playback alerts. You can manage individual alert types in Notification Settings.",
        ),
        FaqItem(
            id = "nt_2",
            category = FaqCategory.NOTIFICATIONS,
            question = "Are remote push notifications active?",
            answer = "Local notifications and Coming Soon reminders work on this device when notification permission is granted. Remote push notifications require connecting a live push backend.",
        ),
        // General App Information
        FaqItem(
            id = "gi_1",
            category = FaqCategory.GENERAL_APP_INFO,
            question = "Is MS Masih Play safe for families?",
            answer = "Yes. MS Masih Play maintains clean, positive, Christian and family-friendly content standards across its unified catalogue.",
        ),
        FaqItem(
            id = "gi_2",
            category = FaqCategory.GENERAL_APP_INFO,
            question = "Does the app collect unnecessary personal data?",
            answer = "No. Profile photos use the zero-permission Android Photo Picker, and playback reports automatically scrub stream URLs, tokens, and passwords.",
        ),
        FaqItem(
            id = "gi_3",
            category = FaqCategory.GENERAL_APP_INFO,
            question = "Are messages submitted in Contact Support delivered to a live team?",
            answer = "Not yet. Because no live support backend is connected in this build, support messages and playback reports are saved locally on your device only.",
        ),
    )

    val helpTopics: List<HelpTopic> = listOf(
        HelpTopic(
            id = "find_movies_series",
            title = "How to find Movies and Series",
            summary = "Browse curated rows on Home, New & Hot, or filter directly by Movies and Series.",
            icon = HelpTopicIcon.MOVIES_SERIES,
            steps = listOf(
                "Open the Home tab to browse Trending, Recently Added, Coming Soon, and genre/language rows.",
                "Use the category filter chips near the top of Home to focus on specific collections.",
                "Open New & Hot to check upcoming releases and latest episodes.",
                "On Android TV or Google TV, select Movies or Series from the left navigation rail.",
            ),
        ),
        HelpTopic(
            id = "use_search",
            title = "How to use Search",
            summary = "Find titles quickly with smart suggestions, filters, and recent search history.",
            icon = HelpTopicIcon.SEARCH,
            steps = listOf(
                "Tap the Search tab in the bottom navigation bar.",
                "Enter a title, actor, director, genre, or language in the search bar.",
                "Use the quick Movies / Series chips or tap Filters to narrow by Language, Genre, Year, or Rating.",
                "Tap any suggestion chip to search immediately, or clear old entries under Recent Searches.",
            ),
        ),
        HelpTopic(
            id = "add_my_list",
            title = "How to add content to My List",
            summary = "Bookmark movies, series, episodes, and songs for quick access later.",
            icon = HelpTopicIcon.MY_LIST,
            steps = listOf(
                "Tap the bookmark / My List icon on any content card or open the title's detail page.",
                "Tap My List to save the item to your unified profile.",
                "To view or remove saved items, open Profile → My List.",
            ),
        ),
        HelpTopic(
            id = "resume_watching",
            title = "How to resume watching",
            summary = "Pick up right where you left off across movies and episodes.",
            icon = HelpTopicIcon.RESUME,
            steps = listOf(
                "Playback progress is saved automatically while you watch.",
                "Open the Home tab and select any title from the Continue Watching row.",
                "You can also open a title's detail page and choose Resume or Start Over.",
                "View all previously watched items inside Profile → Watch History.",
            ),
        ),
        HelpTopic(
            id = "download_content",
            title = "How to download available content",
            summary = "Save eligible titles for offline playback without an internet connection.",
            icon = HelpTopicIcon.DOWNLOAD,
            steps = listOf(
                "Open the detail page of a movie or episode.",
                "If the title is cleared for offline distribution and has a valid stream URL, tap Download.",
                "For adaptive HLS/DASH streams, pick your preferred download quality in the sheet.",
                "If Wi-Fi Only Downloads is turned on in Profile → App Settings, connect to Wi-Fi to start downloading.",
            ),
        ),
        HelpTopic(
            id = "manage_downloads",
            title = "How to manage downloaded content",
            summary = "Pause, resume, verify, or remove offline downloads to save storage.",
            icon = HelpTopicIcon.MANAGE_DOWNLOADS,
            steps = listOf(
                "Open the Downloads tab from the bottom navigation bar.",
                "Tap a completed title to watch offline anytime, even with no internet connection.",
                "Use Pause, Resume, Retry, or Delete on individual items to manage your queue.",
                "Use bulk actions such as Pause All, Resume All, Delete Watched, or Delete All when needed.",
            ),
        ),
        HelpTopic(
            id = "use_chromecast",
            title = "How to use Chromecast where supported",
            summary = "Cast authorized streams to Chromecast or Google Cast-enabled TVs on your Wi-Fi.",
            icon = HelpTopicIcon.CHROMECAST,
            steps = listOf(
                "Ensure your mobile device and Chromecast / Google Cast-enabled TV are on the same Wi-Fi network.",
                "Start playing a supported title in the video player.",
                "Tap the Cast icon in the player toolbar and choose an available compatible device.",
                "Use the mobile remote controls to play, pause, seek, or disconnect casting. If unavailable, mobile playback continues normally.",
            ),
        ),
        HelpTopic(
            id = "change_playback_settings",
            title = "How to change playback settings",
            summary = "Customize autoplay, subtitles, video quality, audio tracks, and speed.",
            icon = HelpTopicIcon.PLAYBACK_SETTINGS,
            steps = listOf(
                "For defaults, open Profile → App Settings to toggle Autoplay Next Episode, Prefer Subtitles, and High Quality Video.",
                "While watching, tap the video surface to show player controls.",
                "Use the Audio, Subtitles, Quality, and Settings buttons to switch available tracks or playback speed.",
                "If something goes wrong, tap the Report Problem flag inside the player to save a diagnostic report.",
            ),
        ),
        HelpTopic(
            id = "manage_profile_settings",
            title = "How to manage Profile settings",
            summary = "Personalize your unified single profile and app preferences.",
            icon = HelpTopicIcon.PROFILE_SETTINGS,
            steps = listOf(
                "Open the Profile tab in the bottom navigation bar.",
                "Tap Edit or Edit Profile to change your display name and pick a profile photo or avatar.",
                "From Profile, you can also access My List, Watch History, Downloads, Notifications, Playback Reports, and Help & Support.",
            ),
        ),
    )

    fun faqsForCategory(category: FaqCategory?): List<FaqItem> =
        if (category == null) faqs else faqs.filter { it.category == category }

    fun searchFaqs(query: String, category: FaqCategory? = null): List<FaqItem> {
        val base = faqsForCategory(category)
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return base
        return base.filter {
            it.question.contains(trimmed, ignoreCase = true) ||
                it.answer.contains(trimmed, ignoreCase = true) ||
                it.category.label.contains(trimmed, ignoreCase = true)
        }
    }

    fun findTopicById(topicId: String): HelpTopic? =
        helpTopics.firstOrNull { it.id == topicId }

    fun validateSupportMessage(
        subject: String,
        message: String,
    ): SupportValidationResult {
        val cleanSubject = PlaybackErrorReportPolicy.sanitizeDiagnosticText(subject)
        val cleanMessage = PlaybackErrorReportPolicy.sanitizeDiagnosticText(message)

        return when {
            cleanSubject.isBlank() ->
                SupportValidationResult.Invalid("Please enter a subject for your message.")
            cleanSubject.length < MIN_SUBJECT_LENGTH ->
                SupportValidationResult.Invalid("Subject must be at least $MIN_SUBJECT_LENGTH characters.")
            cleanSubject.length > MAX_SUBJECT_LENGTH ->
                SupportValidationResult.Invalid("Subject must be under $MAX_SUBJECT_LENGTH characters.")
            cleanMessage.isBlank() ->
                SupportValidationResult.Invalid("Please describe how we can help.")
            cleanMessage.length < MIN_MESSAGE_LENGTH ->
                SupportValidationResult.Invalid("Please enter at least $MIN_MESSAGE_LENGTH characters in your message.")
            cleanMessage.length > MAX_MESSAGE_LENGTH ->
                SupportValidationResult.Invalid("Please keep your message under $MAX_MESSAGE_LENGTH characters.")
            else -> SupportValidationResult.Valid(cleanSubject, cleanMessage)
        }
    }
}
