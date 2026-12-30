package com.example.domain.model

import androidx.compose.runtime.Immutable

@Immutable
data class LegalDocument(
    val title: String,
    val subtitle: String,
    val noticeBanner: String,
    val sections: List<Pair<String, String>>,
)

/**
 * Shared legal document drafts consumed by both mobile and Android TV screens
 * so policy wording stays identical across form factors.
 */
object LegalDocuments {
    val privacyPolicy = LegalDocument(
        title = "Privacy Policy",
        subtitle = "MS Masih Play · Draft — Requires Owner & Legal Review",
        noticeBanner = "DRAFT NOTICE: This document requires review and final approval by the MS Masih Productions owner and qualified legal counsel before public release or Google Play publication. Bracketed placeholders must be confirmed and replaced with accurate details.",
        sections = listOf(
            "Information Collection" to "In this offline-ready build, MS Masih Play stores your single profile name, optional Photo Picker avatar reference, playback settings, My List, Watch History, recent searches, local notifications, playback diagnostic reports, and contact-support drafts on your device using Room and DataStore. Profile photos use the zero-permission Android Photo Picker without requesting full gallery access. [OWNER TO CONFIRM: Any additional data collected once the live backend is connected.]",
            "Account Information" to "Sign-in is optional; Guest Mode works without an account. If you choose to sign in with Google (powered by Firebase Authentication via Android Credential Manager), the app receives basic account details provided by Google (such as your email address, display name, profile photo URL, and Firebase user ID) to display your session on this device. No passwords or phone/OTP sign-in are used. Cloud profile synchronization and Firestore storage remain disabled in this build. [OWNER TO CONFIRM: Server-side account data handling, retention, and deletion disclosures before public release.]",
            "Device Information" to "To support local device management, the app generates a random, non-hardware installation identifier stored in DataStore, plus basic metadata (device type, model, Android OS version, app version, and local last-active timestamp). It does not read IMEI, MAC address, or other restricted hardware identifiers. Playback error reports automatically scrub stream URLs, tokens, and passwords.",
            "Watch History and Preferences" to "Watch History, Continue Watching progress, My List items, search history, playback quality, subtitle, autoplay, and Wi-Fi-only download settings are stored locally on this device to power resume playback and personalized discovery rows. Cloud synchronization across devices is not active in this build.",
            "Downloads and Local Storage" to "Offline downloads (when enabled for rights-cleared titles) and sidecar subtitles are stored in app-private internal storage. Android Auto Backup and device-to-device transfer rules explicitly exclude the local Room database, Media3 download database, DataStore preferences (including installation ID), and downloaded media files.",
            "Notifications" to "On-device notifications and Coming Soon / Continue Watching reminders work only when Android notification permission is granted and match your category toggles in Notification Settings (backed by a single local master setting). Remote push notifications (FCM) are not enabled in this build.",
            "Data Sharing" to "In this build, the app does not transmit your local profile, watch history, support messages, or playback reports to external servers or advertisers. [OWNER TO CONFIRM: Future data-sharing disclosures when live backend services, analytics, or customer support tools are connected.]",
            "Data Retention and Deletion" to "Local data remains on your device until you remove individual entries (e.g., Clear Watch History, delete recent searches, remove downloads, delete playback reports or support drafts), clear app storage, or uninstall the app. [OWNER TO CONFIRM: Server-side retention periods, deletion timelines, and account-deletion request process once the live backend is active.]",
            "Security Practices" to "Network validation and Android Network Security Config enforce HTTPS-only media and artwork URLs and block cleartext HTTP traffic. Sensitive local files are excluded from Android backups.",
            "Third-Party Services" to "This project includes libraries for AndroidX Media3 (playback and offline downloads), Google Cast / Play Services Cast (optional casting to compatible devices on your Wi-Fi network), Android Credential Manager and Firebase Authentication (used only if you optionally sign in with Google; Guest Mode works without signing in), and Cloud Firestore SDK (present in the project build, with runtime sync intentionally disabled and inactive). Remote push notifications (FCM) and Firebase Storage are not enabled in this build. [OWNER TO CONFIRM: Final list of active third-party processors and links to their privacy policies before publication.]",
            "User Privacy Rights" to "You can edit your profile name and avatar, disable notifications, clear search and watch history, delete local downloads, remove playback reports, and delete support message drafts directly inside the app. [OWNER TO CONFIRM: Applicable statutory rights (e.g., access, correction, portability, erasure) based on target regions and final legal review.]",
            "Policy Updates and Contact Information" to "Effective Date: [OWNER TO CONFIRM: Effective Date]. This policy may be updated when backend features, billing, or legal requirements change. Public Privacy Policy URL: [OWNER TO CONFIRM: Hosted HTTPS URL]. Privacy Contact Email: [OWNER TO CONFIRM: Official Contact Email]. Postal/Business Address: [OWNER TO CONFIRM: Entity Name & Address].",
        ),
    )

    val termsAndConditions = LegalDocument(
        title = "Terms & Conditions",
        subtitle = "MS Masih Productions · Draft — Requires Owner & Legal Review",
        noticeBanner = "DRAFT NOTICE: These Terms & Conditions are a structured draft and must be reviewed and finalized by the MS Masih Productions owner and qualified legal counsel before publication. Bracketed placeholders must be completed.",
        sections = listOf(
            "Acceptance of Terms" to "By installing or using MS Masih Play, you agree to these Terms & Conditions. If you do not agree, please discontinue use of the application. [OWNER TO CONFIRM: Minimum user age / parental consent requirements and applicable legal entity name.]",
            "Account Responsibilities" to "MS Masih Play operates with one unified local profile in Guest Mode without mandatory sign-in. If you optionally sign in with Google through Firebase Authentication, you are responsible for maintaining accurate Google account details and safeguarding your Google account access. Cloud account synchronization across devices is not enabled in this build.",
            "Platform Usage Rules" to "MS Masih Play is intended for personal, non-commercial, family-friendly streaming and offline viewing where enabled. Only titles cleared for offline distribution may be downloaded, and offline files must remain inside the application.",
            "Content Ownership and Copyright" to "All films, series, music, artwork, logos, and branding provided through MS Masih Play remain the property of MS Masih Productions or their respective authorized licensors. You may not copy, record, redistribute, rebroadcast, reverse engineer, or publicly display platform content without written permission. Copyright Contact: [OWNER TO CONFIRM: Copyright / Takedown Contact Email].",
            "User Conduct" to "Users must not attempt to bypass playback controls, offline download restrictions, HTTPS protections, or access controls; upload or submit unlawful, abusive, or harmful content through support forms; or interfere with the stability and security of the app.",
            "Service Availability" to "Features requiring a live backend—including remote catalog updates, cloud sync, remote device management, TV activation codes, remote push notifications, and live support ticket delivery—are unavailable until the backend is connected. The operator may modify, pause, or update features for maintenance or operational reasons. [OWNER TO CONFIRM: Any uptime or geographic availability terms.]",
            "Account Suspension and Termination" to "For optional signed-in accounts or when live cloud services are enabled, the operator reserves the right to suspend or terminate access for serious violations of these Terms, misuse of content, or security threats. [OWNER TO CONFIRM: Notice procedures, appeal process, and effect on any future paid plans.]",
            "Intellectual Property" to "The MS Masih Play name, official MS Masih Productions logo, original visual assets, app design, and software code are protected by applicable intellectual property laws. All rights not expressly granted are reserved. [OWNER TO CONFIRM: Legal entity/owner designation and trademark notices.]",
            "Liability Limitations" to "To the maximum extent permitted by applicable law, the application is provided \"as is\" and \"as available\" without warranties of uninterrupted availability. [OWNER TO CONFIRM: Jurisdiction-specific warranty disclaimers, liability caps, and indemnification language drafted by legal counsel.]",
            "Changes to Terms" to "These Terms may be updated periodically to reflect new features, legal obligations, or policy revisions. Effective Date: [OWNER TO CONFIRM: Effective Date]. Governing Law & Dispute Resolution: [OWNER TO CONFIRM: Jurisdiction & Venue].",
            "Contact Information" to "Platform Brand: MS Masih Productions (Founder: Jashan Masih). Legal Entity Name: [OWNER TO CONFIRM]. Support / Legal Email: [OWNER TO CONFIRM: Official Contact Email]. Official Website / Hosted Terms URL: [OWNER TO CONFIRM: Hosted HTTPS URL]. Business Address: [OWNER TO CONFIRM].",
        ),
    )
}
