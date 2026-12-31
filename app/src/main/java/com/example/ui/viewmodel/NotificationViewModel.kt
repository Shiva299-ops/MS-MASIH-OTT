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
import com.example.domain.model.NotificationReadFilter
import com.example.domain.model.NotificationType
import com.example.domain.model.ProfileNotificationPreferences
import com.example.domain.model.PushRegistrationState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class NotificationCenterUiState(
    val activeProfileId: String = UserDataRepository.DEFAULT_PROFILE_ID,
    val activeProfileName: String = "Main Viewer",
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val isOffline: Boolean = false,
    val isRemotePushConfigured: Boolean = false,
    val pushRegistrationState: PushRegistrationState = PushRegistrationState.NOT_CONFIGURED,
    val selectedReadFilter: NotificationReadFilter = NotificationReadFilter.ALL,
    val selectedCategory: NotificationType? = null,
    val notifications: List<AppNotification> = emptyList(),
    val filteredNotifications: List<AppNotification> = emptyList(),
    val unreadCount: Int = 0,
    val readCount: Int = 0,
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

    private val _selectedReadFilter = MutableStateFlow(NotificationReadFilter.ALL)
    private val _selectedCategory = MutableStateFlow<NotificationType?>(null)
    private val _errorMessage = MutableStateFlow<String?>(null)

    private val rawNotifications = userDataRepository.activeProfile
        .flatMapLatest { profile ->
            notificationRepository.observeNotifications(profile.profileId)
                .catch { throwable ->
                    _errorMessage.value = throwable.message ?: "Unable to load notifications."
                    emit(emptyList())
                }
        }

    private val rawUnreadCount = userDataRepository.activeProfile
        .flatMapLatest { profile ->
            notificationRepository.observeUnreadCount(profile.profileId)
                .catch { emit(0) }
        }

    private val rawPreferences = userDataRepository.activeProfile
        .flatMapLatest { profile ->
            notificationRepository.observePreferences(profile.profileId)
                .catch { emit(ProfileNotificationPreferences(profileId = profile.profileId)) }
        }

    private val rawReminders = userDataRepository.activeProfile
        .flatMapLatest { profile ->
            discoveryRepository.observeReminders(profile.profileId)
                .catch { emit(emptyList()) }
        }

    private val baseFlow = combine(
        userDataRepository.activeProfile,
        connectivityMonitor.snapshot,
        _selectedReadFilter,
        _selectedCategory,
        _errorMessage,
    ) { profile, network, readFilter, category, errorMessage ->
        NotificationMeta(
            profileId = profile.profileId,
            profileName = profile.name,
            isOffline = network.isOffline,
            readFilter = readFilter,
            category = category,
            errorMessage = errorMessage,
        )
    }

    val uiState: StateFlow<NotificationCenterUiState> = combine(
        baseFlow,
        rawNotifications,
        rawUnreadCount,
        rawPreferences,
        rawReminders,
    ) { meta, allNotifications, daoUnreadCount, prefs, reminders ->
        val filtered = NotificationPolicy.filterNotifications(
            notifications = allNotifications,
            readFilter = meta.readFilter,
            categoryFilter = meta.category,
        )
        val computedUnread = daoUnreadCount.coerceAtLeast(0)
        val readCount = (allNotifications.size - NotificationPolicy.unreadCount(allNotifications)).coerceAtLeast(0)
        val pushState = when {
            !notificationRepository.isRemotePushConfigured -> PushRegistrationState.NOT_CONFIGURED
            prefs.masterEnabled || prefs.accountNotificationsEnabled -> PushRegistrationState.READY_FOR_TOKEN_SYNC
            else -> PushRegistrationState.DISABLED_BY_USER
        }
        NotificationCenterUiState(
            activeProfileId = meta.profileId,
            activeProfileName = meta.profileName,
            isLoading = false,
            errorMessage = meta.errorMessage,
            isOffline = meta.isOffline,
            isRemotePushConfigured = notificationRepository.isRemotePushConfigured,
            pushRegistrationState = pushState,
            selectedReadFilter = meta.readFilter,
            selectedCategory = meta.category,
            notifications = allNotifications,
            filteredNotifications = filtered,
            unreadCount = computedUnread,
            readCount = readCount,
            savedReminders = reminders,
            preferences = prefs,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = NotificationCenterUiState(isLoading = true),
    )

    fun selectReadFilter(filter: NotificationReadFilter) {
        _selectedReadFilter.value = filter
    }

    fun selectCategory(category: NotificationType?) {
        _selectedCategory.value = if (_selectedCategory.value == category) null else category
    }

    fun clearError() {
        _errorMessage.value = null
    }

    fun markAsRead(notificationId: String) {
        viewModelScope.launch {
            runCatching { notificationRepository.markAsRead(notificationId) }
                .onFailure { _errorMessage.value = "Unable to update notification status." }
        }
    }

    fun markAsUnread(notificationId: String) {
        viewModelScope.launch {
            runCatching { notificationRepository.markAsUnread(notificationId) }
                .onFailure { _errorMessage.value = "Unable to update notification status." }
        }
    }

    fun markAllRead() {
        val current = uiState.value
        viewModelScope.launch {
            runCatching { notificationRepository.markAllRead(current.activeProfileId) }
                .onFailure { _errorMessage.value = "Unable to mark all notifications as read." }
        }
    }

    fun deleteNotification(notificationId: String) {
        viewModelScope.launch {
            runCatching { notificationRepository.deleteNotification(notificationId) }
                .onFailure { _errorMessage.value = "Unable to delete notification." }
        }
    }

    fun clearAll() {
        val current = uiState.value
        viewModelScope.launch {
            runCatching { notificationRepository.clearAll(current.activeProfileId) }
                .onFailure { _errorMessage.value = "Unable to clear notifications." }
        }
    }

    fun updatePreferences(transform: (ProfileNotificationPreferences) -> ProfileNotificationPreferences) {
        val current = uiState.value.preferences
        viewModelScope.launch {
            runCatching { notificationRepository.updatePreferences(transform(current)) }
                .onFailure { _errorMessage.value = "Unable to save notification settings." }
        }
    }

    fun cancelComingSoonReminder(reminder: ComingSoonReminderEntity) {
        val profileId = uiState.value.activeProfileId
        viewModelScope.launch {
            runCatching {
                val dummyItem = CatalogItem(
                    contentId = reminder.contentId,
                    title = reminder.title,
                    expectedReleaseDateMillis = reminder.expectedReleaseDateMillis,
                )
                discoveryRepository.toggleComingSoonReminder(profileId, dummyItem)
            }.onFailure {
                _errorMessage.value = "Unable to cancel reminder."
            }
        }
    }

    private data class NotificationMeta(
        val profileId: String,
        val profileName: String,
        val isOffline: Boolean,
        val readFilter: NotificationReadFilter,
        val category: NotificationType?,
        val errorMessage: String?,
    )
}
