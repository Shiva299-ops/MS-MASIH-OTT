package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.ComingSoonReminderEntity
import com.example.data.network.ConnectivityMonitor
import com.example.data.repository.DiscoveryRepository
import com.example.data.repository.NotificationRepository
import com.example.data.repository.UserDataRepository
import com.example.domain.model.AppNotification
import com.example.domain.model.CatalogItem
import com.example.domain.model.NotificationPolicy
import com.example.domain.model.ProfileNotificationPreferences
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class NotificationCenterUiState(
    val activeProfileId: String = UserDataRepository.DEFAULT_PROFILE_ID,
    val activeProfileName: String = "Main Viewer",
    val isOffline: Boolean = false,
    val isRemotePushConfigured: Boolean = false,
    val notifications: List<AppNotification> = emptyList(),
    val unreadCount: Int = 0,
    val savedReminders: List<ComingSoonReminderEntity> = emptyList(),
    val preferences: ProfileNotificationPreferences = ProfileNotificationPreferences(
        profileId = UserDataRepository.DEFAULT_PROFILE_ID,
    ),
)

@OptIn(ExperimentalCoroutinesApi::class)
class NotificationViewModel(
    private val notificationRepository: NotificationRepository,
    private val discoveryRepository: DiscoveryRepository,
    private val userDataRepository: UserDataRepository,
    connectivityMonitor: ConnectivityMonitor,
) : ViewModel() {

    private val _currentProfileId = MutableStateFlow(UserDataRepository.DEFAULT_PROFILE_ID)

    private val rawNotifications = userDataRepository.activeProfile.flatMapLatest { profile ->
        _currentProfileId.value = profile.profileId
        notificationRepository.observeNotifications(profile.profileId)
    }

    private val rawPreferences = userDataRepository.activeProfile.flatMapLatest { profile ->
        notificationRepository.observePreferences(profile.profileId)
    }

    private val rawReminders = userDataRepository.activeProfile.flatMapLatest { profile ->
        discoveryRepository.observeReminders(profile.profileId)
    }

    private val baseFlow = combine(
        userDataRepository.activeProfile,
        connectivityMonitor.snapshot,
    ) { profile, network ->
        Triple(profile.profileId, profile.name, network.isOffline)
    }

    val uiState: StateFlow<NotificationCenterUiState> = combine(
        baseFlow,
        rawNotifications,
        rawPreferences,
        rawReminders,
    ) { (profileId, profileName, isOffline), allNotifications, prefs, reminders ->
        NotificationCenterUiState(
            activeProfileId = profileId,
            activeProfileName = profileName,
            isOffline = isOffline,
            isRemotePushConfigured = notificationRepository.isRemotePushConfigured,
            notifications = allNotifications,
            unreadCount = NotificationPolicy.unreadCount(allNotifications),
            savedReminders = reminders,
            preferences = prefs,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = NotificationCenterUiState(),
    )

    fun markAsRead(notificationId: String) {
        viewModelScope.launch {
            notificationRepository.markAsRead(notificationId)
        }
    }

    fun markAllRead() {
        val current = uiState.value
        viewModelScope.launch {
            notificationRepository.markAllRead(current.activeProfileId)
        }
    }

    fun deleteNotification(notificationId: String) {
        viewModelScope.launch {
            notificationRepository.deleteNotification(notificationId)
        }
    }

    fun clearAll() {
        val current = uiState.value
        viewModelScope.launch {
            notificationRepository.clearAll(current.activeProfileId)
        }
    }

    fun updatePreferences(transform: (ProfileNotificationPreferences) -> ProfileNotificationPreferences) {
        val current = uiState.value.preferences
        viewModelScope.launch {
            notificationRepository.updatePreferences(transform(current))
        }
    }

    fun cancelComingSoonReminder(reminder: ComingSoonReminderEntity) {
        val profileId = uiState.value.activeProfileId
        viewModelScope.launch {
            val dummyItem = CatalogItem(
                contentId = reminder.contentId,
                title = reminder.title,
                expectedReleaseDateMillis = reminder.expectedReleaseDateMillis,
            )
            discoveryRepository.toggleComingSoonReminder(profileId, dummyItem)
        }
    }
}
