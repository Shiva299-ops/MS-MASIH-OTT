package com.example.data.cast

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.mediarouter.media.MediaRouteSelector
import androidx.mediarouter.media.MediaRouter
import com.example.domain.model.CastAvailabilityState
import com.example.domain.model.CastController
import com.example.domain.model.CastDeviceInfo
import com.example.domain.model.CastHandbackEvent
import com.example.domain.model.CastHandbackReason
import com.example.domain.model.CastMediaPayload
import com.example.domain.model.CastMediaTrack
import com.example.domain.model.CastPlaybackState
import com.example.domain.model.CastSessionHandoffPolicy
import com.example.domain.model.CastTrackType
import com.google.android.gms.cast.Cast
import com.google.android.gms.cast.MediaInfo
import com.google.android.gms.cast.MediaLoadRequestData
import com.google.android.gms.cast.MediaMetadata
import com.google.android.gms.cast.MediaSeekOptions
import com.google.android.gms.cast.MediaStatus
import com.google.android.gms.cast.MediaTrack
import com.google.android.gms.cast.framework.CastContext
import com.google.android.gms.cast.framework.CastSession
import com.google.android.gms.cast.framework.SessionManagerListener
import com.google.android.gms.cast.framework.media.RemoteMediaClient
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.common.images.WebImage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

/**
 * Official Google Cast SDK controller backed by Media3 Cast's DefaultCastOptionsProvider,
 * MediaRouter device discovery, CastContext sessions, and RemoteMediaClient sync.
 *
 * Gracefully degrades to [CastAvailabilityState.Unavailable] when Google Play Services
 * or the Cast module is absent (e.g. headless tests, emulators without Play Services).
 */
class GoogleCastController(
    context: Context,
    private val appScope: CoroutineScope,
) : CastController {

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _state = MutableStateFlow<CastAvailabilityState>(CastAvailabilityState.NoDevicesFound)
    override val state: StateFlow<CastAvailabilityState> = _state.asStateFlow()

    private val _devices = MutableStateFlow<List<CastDeviceInfo>>(emptyList())
    override val devices: StateFlow<List<CastDeviceInfo>> = _devices.asStateFlow()

    private val _playbackState = MutableStateFlow(CastPlaybackState())
    override val playbackState: StateFlow<CastPlaybackState> = _playbackState.asStateFlow()

    private val _handbackEvent = MutableStateFlow<CastHandbackEvent?>(null)
    override val handbackEvent: StateFlow<CastHandbackEvent?> = _handbackEvent.asStateFlow()

    override val isCastSdkIntegrated: Boolean = true

    private var castContext: CastContext? = null
    private var mediaRouter: MediaRouter? = null
    private var routeSelector: MediaRouteSelector? = null
    private var activeCastSession: CastSession? = null
    private var activeRemoteClient: RemoteMediaClient? = null
    private var progressPollingJob: Job? = null
    private var pendingMediaPayload: CastMediaPayload? = null
    private var activeContentId: String? = null
    private var isInitialized = false
    private var isDiscovering = false
    private var isUserDisconnecting = AtomicBoolean(false)
    private var handbackEmittedForSession = AtomicBoolean(false)
    private val eventIdCounter = AtomicLong(0L)

    private val castVolumeListener = object : Cast.Listener() {
        override fun onVolumeChanged() {
            syncVolumeState()
        }
    }

    private val remoteMediaCallback = object : RemoteMediaClient.Callback() {
        override fun onStatusUpdated() {
            syncRemoteMediaState()
        }

        override fun onMetadataUpdated() {
            syncRemoteMediaState()
        }

        override fun onQueueStatusUpdated() = Unit
        override fun onPreloadStatusUpdated() = Unit
        override fun onSendingRemoteMediaRequest() {
            _playbackState.update { it.copy(isBuffering = true, errorMessage = null) }
        }

        override fun onAdBreakStatusUpdated() = Unit
    }

    private val mediaRouterCallback = object : MediaRouter.Callback() {
        override fun onRouteAdded(router: MediaRouter, route: MediaRouter.RouteInfo) {
            updateDiscoveredRoutes()
        }

        override fun onRouteRemoved(router: MediaRouter, route: MediaRouter.RouteInfo) {
            updateDiscoveredRoutes()
        }

        override fun onRouteChanged(router: MediaRouter, route: MediaRouter.RouteInfo) {
            updateDiscoveredRoutes()
        }
    }

    private val sessionListener = object : SessionManagerListener<CastSession> {
        override fun onSessionStarting(session: CastSession) {
            val deviceName = session.castDevice?.friendlyName.orEmpty().ifBlank { "Cast Device" }
            handbackEmittedForSession.set(false)
            isUserDisconnecting.set(false)
            _state.value = CastAvailabilityState.Connecting(deviceName)
            _playbackState.update {
                it.copy(
                    isConnecting = true,
                    isConnected = false,
                    deviceName = deviceName,
                    errorMessage = null,
                )
            }
        }

        override fun onSessionStarted(session: CastSession, sessionId: String) {
            attachCastSession(session)
            pendingMediaPayload?.let { payload ->
                pendingMediaPayload = null
                loadMedia(payload)
            }
        }

        override fun onSessionStartFailed(session: CastSession, error: Int) {
            val message = CastSessionHandoffPolicy.sanitizeErrorMessage(
                "Could not connect to the Cast device (code $error). Continuing playback on your phone.",
            )
            pendingMediaPayload = null
            detachCastSession(emitHandback = false)
            _playbackState.update { it.copy(isConnecting = false, isConnected = false, errorMessage = message) }
            _state.value = CastAvailabilityState.Error(message)
        }

        override fun onSessionEnding(session: CastSession) {
            captureLatestRemotePosition()
        }

        override fun onSessionEnded(session: CastSession, error: Int) {
            val reason = if (isUserDisconnecting.getAndSet(false)) {
                CastHandbackReason.USER_DISCONNECTED
            } else {
                CastHandbackReason.CONNECTION_LOST
            }
            detachCastSession(emitHandback = true, reason = reason)
            updateDiscoveredRoutes()
        }

        override fun onSessionResuming(session: CastSession, sessionId: String) {
            val deviceName = session.castDevice?.friendlyName.orEmpty().ifBlank { "Cast Device" }
            _state.value = CastAvailabilityState.Connecting(deviceName)
            _playbackState.update { it.copy(isConnecting = true, deviceName = deviceName) }
        }

        override fun onSessionResumed(session: CastSession, wasSuspended: Boolean) {
            attachCastSession(session)
        }

        override fun onSessionResumeFailed(session: CastSession, error: Int) {
            detachCastSession(emitHandback = true, reason = CastHandbackReason.CONNECTION_LOST)
            updateDiscoveredRoutes()
        }

        override fun onSessionSuspended(session: CastSession, reason: Int) {
            captureLatestRemotePosition()
            detachCastSession(emitHandback = true, reason = CastHandbackReason.CONNECTION_LOST)
        }
    }

    private fun runOnMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            mainHandler.post(block)
        }
    }

    private fun runOnMainForResult(timeoutMs: Long = 1_500L, block: () -> Result<Unit>): Result<Unit> {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            return block()
        }
        val latch = CountDownLatch(1)
        val outcomeRef = AtomicReference<Result<Unit>>()
        val posted = mainHandler.post {
            try {
                outcomeRef.set(block())
            } catch (err: Throwable) {
                outcomeRef.set(Result.failure(err))
            } finally {
                latch.countDown()
            }
        }
        if (!posted) {
            return Result.failure(IllegalStateException("Could not dispatch Cast request to the main thread."))
        }
        val completed = runCatching { latch.await(timeoutMs, TimeUnit.MILLISECONDS) }.getOrDefault(false)
        return if (completed) {
            outcomeRef.get() ?: Result.failure(IllegalStateException("Cast request returned no result."))
        } else {
            Result.failure(IllegalStateException("Cast request timed out. Please try again."))
        }
    }

    private fun ensureInitialized(): Boolean {
        if (isInitialized) return castContext != null
        isInitialized = true
        return try {
            val playServicesStatus = GoogleApiAvailability.getInstance()
                .isGooglePlayServicesAvailable(appContext)
            if (playServicesStatus != ConnectionResult.SUCCESS) {
                _state.value = CastAvailabilityState.Unavailable
                return false
            }
            val ctx = CastContext.getSharedInstance(appContext)
            castContext = ctx
            mediaRouter = MediaRouter.getInstance(appContext)
            routeSelector = ctx.mergedSelector
            ctx.sessionManager.addSessionManagerListener(sessionListener, CastSession::class.java)

            // Re-attach if a Cast session was already active across Activity recreation.
            ctx.sessionManager.currentCastSession?.let { existing ->
                if (existing.isConnected) {
                    attachCastSession(existing)
                }
            }
            true
        } catch (_: Throwable) {
            castContext = null
            mediaRouter = null
            routeSelector = null
            _state.value = CastAvailabilityState.Unavailable
            false
        }
    }

    override fun startDiscovery() {
        runOnMain {
            if (!ensureInitialized()) return@runOnMain
            val router = mediaRouter ?: return@runOnMain
            val selector = routeSelector ?: return@runOnMain
            if (!isDiscovering) {
                router.addCallback(
                    selector,
                    mediaRouterCallback,
                    MediaRouter.CALLBACK_FLAG_REQUEST_DISCOVERY,
                )
                isDiscovering = true
            }
            updateDiscoveredRoutes()
        }
    }

    override fun stopDiscovery() {
        runOnMain {
            if (isDiscovering) {
                runCatching { mediaRouter?.removeCallback(mediaRouterCallback) }
                isDiscovering = false
            }
        }
    }

    override fun refreshDevices() {
        runOnMain {
            if (!ensureInitialized()) return@runOnMain
            if (!isDiscovering) {
                startDiscovery()
            } else {
                updateDiscoveredRoutes()
            }
        }
    }

    private fun updateDiscoveredRoutes() {
        val router = mediaRouter ?: return
        val selector = routeSelector ?: return
        val currentSession = activeCastSession ?: castContext?.sessionManager?.currentCastSession
        val connectedDeviceName = currentSession?.takeIf { it.isConnected }?.castDevice?.friendlyName

        val compatibleDevices = router.routes
            .filter { route -> !route.isDefault && route.isEnabled && route.matchesSelector(selector) }
            .distinctBy { it.id }
            .map { route ->
                CastDeviceInfo(
                    id = route.id,
                    name = route.name.orEmpty().ifBlank { "Cast Device" },
                    description = route.description.orEmpty(),
                    isConnected = route.isSelected && currentSession?.isConnected == true,
                )
            }

        _devices.value = compatibleDevices

        if (currentSession?.isConnected == true) {
            val label = connectedDeviceName.orEmpty().ifBlank {
                compatibleDevices.firstOrNull { it.isConnected }?.name ?: "Cast Device"
            }
            _state.value = CastAvailabilityState.Connected(label)
        } else if (currentSession?.isConnecting == true) {
            val label = currentSession.castDevice?.friendlyName.orEmpty().ifBlank { "Cast Device" }
            _state.value = CastAvailabilityState.Connecting(label)
        } else {
            _state.value = if (compatibleDevices.isEmpty()) {
                CastAvailabilityState.NoDevicesFound
            } else {
                CastAvailabilityState.Available(compatibleDevices.map { it.name })
            }
        }
    }

    override fun connect(deviceName: String): Result<Unit> {
        val match = _devices.value.firstOrNull { it.name.equals(deviceName, ignoreCase = true) }
            ?: return Result.failure(IllegalStateException("Cast device is no longer available on this network."))
        return connectDevice(match.id)
    }

    override fun connectDevice(deviceId: String, pendingPayload: CastMediaPayload?): Result<Unit> =
        runOnMainForResult { connectDeviceInternal(deviceId, pendingPayload) }

    private fun connectDeviceInternal(deviceId: String, pendingPayload: CastMediaPayload?): Result<Unit> {
        if (!ensureInitialized()) {
            return Result.failure(IllegalStateException("Google Cast is unavailable on this device."))
        }
        val router = mediaRouter ?: return Result.failure(IllegalStateException("Cast discovery is unavailable."))
        val targetRoute = router.routes.firstOrNull { it.id == deviceId }
            ?: return Result.failure(IllegalStateException("Selected Cast device is no longer available."))

        this.pendingMediaPayload = pendingPayload
        isUserDisconnecting.set(false)
        handbackEmittedForSession.set(false)
        val deviceName = targetRoute.name.orEmpty().ifBlank { "Cast Device" }
        _state.value = CastAvailabilityState.Connecting(deviceName)
        _playbackState.update {
            it.copy(
                isConnecting = true,
                deviceId = targetRoute.id,
                deviceName = deviceName,
                errorMessage = null,
            )
        }
        return runCatching {
            router.selectRoute(targetRoute)
        }.onFailure { err ->
            this.pendingMediaPayload = null
            val message = CastSessionHandoffPolicy.sanitizeErrorMessage(err.message)
            _playbackState.update { it.copy(isConnecting = false, errorMessage = message) }
            _state.value = CastAvailabilityState.Error(message)
        }
    }

    override fun loadMedia(payload: CastMediaPayload): Result<Unit> =
        runOnMainForResult { loadMediaInternal(payload) }

    private fun loadMediaInternal(payload: CastMediaPayload): Result<Unit> {
        val remoteClient = activeRemoteClient ?: castContext?.sessionManager?.currentCastSession?.remoteMediaClient
            ?: run {
                pendingMediaPayload = payload
                return Result.failure(IllegalStateException("No active Cast session is connected."))
            }

        val metadataType = if (payload.isSeriesEpisode) {
            MediaMetadata.MEDIA_TYPE_TV_SHOW
        } else {
            MediaMetadata.MEDIA_TYPE_MOVIE
        }
        val metadata = MediaMetadata(metadataType).apply {
            putString(MediaMetadata.KEY_TITLE, payload.title)
            if (payload.subtitle.isNotBlank()) {
                putString(MediaMetadata.KEY_SUBTITLE, payload.subtitle)
            }
            payload.seasonNumber?.let { putInt(MediaMetadata.KEY_SEASON_NUMBER, it) }
            payload.episodeNumber?.let { putInt(MediaMetadata.KEY_EPISODE_NUMBER, it) }
            val safeArtwork = CastSessionHandoffPolicy.sanitizeArtworkUrl(payload.artworkUrl)
            if (safeArtwork.isNotBlank()) {
                addImage(WebImage(Uri.parse(safeArtwork)))
            }
        }

        val mimeType = CastSessionHandoffPolicy.resolveMimeType(payload.streamUrl, payload.mimeType)
        val mediaInfo = MediaInfo.Builder(payload.streamUrl)
            .setStreamType(MediaInfo.STREAM_TYPE_BUFFERED)
            .setContentType(mimeType)
            .setMetadata(metadata)
            .apply {
                if (payload.durationMs > 0L) {
                    setStreamDuration(payload.durationMs)
                }
            }
            .build()

        val startPos = CastSessionHandoffPolicy.clampPositionMs(payload.startPositionMs, payload.durationMs)
        val loadRequest = MediaLoadRequestData.Builder()
            .setMediaInfo(mediaInfo)
            .setAutoplay(true)
            .setCurrentTime(startPos)
            .build()

        activeContentId = payload.contentId
        _playbackState.update {
            it.copy(
                isConnected = true,
                isConnecting = false,
                contentId = payload.contentId,
                title = payload.title,
                subtitle = payload.subtitle,
                artworkUrl = CastSessionHandoffPolicy.sanitizeArtworkUrl(payload.artworkUrl),
                positionMs = startPos,
                durationMs = payload.durationMs,
                isBuffering = true,
                isPlaying = false,
                isCompleted = false,
                errorMessage = null,
            )
        }

        return runCatching {
            remoteClient.load(loadRequest).setResultCallback { result ->
                if (!result.status.isSuccess) {
                    val safeMsg = CastSessionHandoffPolicy.sanitizeErrorMessage(
                        "The Cast receiver could not play this stream.",
                    )
                    _playbackState.update { it.copy(isBuffering = false, errorMessage = safeMsg) }
                }
            }
        }.onFailure { err ->
            val safeMsg = CastSessionHandoffPolicy.sanitizeErrorMessage(err.message)
            _playbackState.update { it.copy(isBuffering = false, errorMessage = safeMsg) }
        }
    }

    override fun play() {
        runOnMain {
            activeRemoteClient?.play()
        }
    }

    override fun pause() {
        runOnMain {
            activeRemoteClient?.pause()
        }
    }

    override fun togglePlayPause() {
        runOnMain {
            val client = activeRemoteClient ?: return@runOnMain
            if (client.isPlaying) {
                client.pause()
            } else {
                client.play()
            }
        }
    }

    override fun seekTo(positionMs: Long) {
        runOnMain {
            val client = activeRemoteClient ?: return@runOnMain
            val duration = _playbackState.value.durationMs
            val clamped = CastSessionHandoffPolicy.clampPositionMs(positionMs, duration)
            val seekOptions = MediaSeekOptions.Builder()
                .setPosition(clamped)
                .build()
            _playbackState.update { it.copy(positionMs = clamped, isCompleted = false) }
            client.seek(seekOptions)
        }
    }

    override fun seekBy(deltaMs: Long) {
        val current = _playbackState.value.positionMs
        val duration = _playbackState.value.durationMs
        seekTo(CastSessionHandoffPolicy.seekBy(current, deltaMs, duration))
    }

    override fun setVolume(volume: Float) {
        val clamped = CastSessionHandoffPolicy.clampVolume(volume)
        _playbackState.update { it.copy(volume = clamped, isMuted = clamped <= 0.001f) }
        runOnMain {
            val session = activeCastSession ?: return@runOnMain
            runCatching {
                session.volume = clamped.toDouble()
                if (clamped > 0.001f && session.isMute) {
                    session.isMute = false
                }
            }
        }
    }

    override fun setMuted(muted: Boolean) {
        _playbackState.update { it.copy(isMuted = muted) }
        runOnMain {
            val session = activeCastSession ?: return@runOnMain
            runCatching { session.isMute = muted }
        }
    }

    override fun toggleMute() {
        setMuted(!_playbackState.value.isMuted)
    }

    override fun selectTextTrack(trackId: Long?) {
        updateReceiverTrack(CastTrackType.TEXT, trackId)
    }

    override fun selectAudioTrack(trackId: Long) {
        updateReceiverTrack(CastTrackType.AUDIO, trackId)
    }

    private fun updateReceiverTrack(type: CastTrackType, selectedTrackId: Long?) {
        runOnMain {
            val client = activeRemoteClient ?: return@runOnMain
            val state = _playbackState.value
            val allTracks = state.availableTextTracks + state.availableAudioTracks
            val merged = CastSessionHandoffPolicy.mergeActiveTrackIds(
                currentActiveIds = client.mediaStatus?.activeTrackIds,
                availableTracks = allTracks,
                typeToUpdate = type,
                selectedTrackId = selectedTrackId,
            )
            _playbackState.update { current ->
                when (type) {
                    CastTrackType.TEXT -> current.copy(
                        activeTextTrackId = selectedTrackId,
                        availableTextTracks = current.availableTextTracks.map { it.copy(isSelected = it.id == selectedTrackId) },
                    )
                    CastTrackType.AUDIO -> current.copy(
                        activeAudioTrackId = selectedTrackId,
                        availableAudioTracks = current.availableAudioTracks.map { it.copy(isSelected = it.id == selectedTrackId) },
                    )
                }
            }
            runCatching {
                client.setActiveMediaTracks(merged).setResultCallback { result ->
                    if (!result.status.isSuccess) {
                        val msg = CastSessionHandoffPolicy.sanitizeErrorMessage("Could not switch Cast track on receiver.")
                        _playbackState.update { it.copy(errorMessage = msg) }
                    } else {
                        syncRemoteMediaState()
                    }
                }
            }
        }
    }

    override fun disconnect() {
        runOnMain {
            isUserDisconnecting.set(true)
            captureLatestRemotePosition()
            val ctx = castContext
            if (ctx != null && ctx.sessionManager.currentCastSession != null) {
                runCatching { ctx.sessionManager.endCurrentSession(true) }
                runCatching { mediaRouter?.unselect(MediaRouter.UNSELECT_REASON_DISCONNECTED) }
            } else {
                detachCastSession(emitHandback = true, reason = CastHandbackReason.USER_DISCONNECTED)
                updateDiscoveredRoutes()
            }
        }
    }

    override fun clearHandbackEvent() {
        _handbackEvent.value = null
    }

    override fun clearError() {
        _playbackState.update { it.copy(errorMessage = null) }
        if (_state.value is CastAvailabilityState.Error) {
            updateDiscoveredRoutes()
        }
    }

    private fun attachCastSession(session: CastSession) {
        activeCastSession?.let { previous ->
            if (previous != session) {
                runCatching { previous.removeCastListener(castVolumeListener) }
            }
        }
        activeCastSession = session
        runCatching { session.addCastListener(castVolumeListener) }
        activeRemoteClient?.unregisterCallback(remoteMediaCallback)
        val client = session.remoteMediaClient
        activeRemoteClient = client
        client?.registerCallback(remoteMediaCallback)

        val deviceName = session.castDevice?.friendlyName.orEmpty().ifBlank { "Cast Device" }
        handbackEmittedForSession.set(false)
        _state.value = CastAvailabilityState.Connected(deviceName)
        _playbackState.update {
            it.copy(
                isConnected = true,
                isConnecting = false,
                deviceId = session.castDevice?.deviceId ?: it.deviceId,
                deviceName = deviceName,
                errorMessage = null,
            )
        }
        syncVolumeState()
        startProgressPolling()
        syncRemoteMediaState()
        updateDiscoveredRoutes()
    }

    private fun detachCastSession(
        emitHandback: Boolean,
        reason: CastHandbackReason = CastHandbackReason.CONNECTION_LOST,
    ) {
        stopProgressPolling()
        val lastPos = _playbackState.value.positionMs
        val lastDur = _playbackState.value.durationMs
        val lastContentId = activeContentId ?: _playbackState.value.contentId

        activeRemoteClient?.unregisterCallback(remoteMediaCallback)
        activeCastSession?.let { previous ->
            runCatching { previous.removeCastListener(castVolumeListener) }
        }
        activeRemoteClient = null
        activeCastSession = null
        pendingMediaPayload = null

        if (emitHandback && handbackEmittedForSession.compareAndSet(false, true)) {
            _handbackEvent.value = CastHandbackEvent(
                eventId = eventIdCounter.incrementAndGet(),
                contentId = lastContentId,
                positionMs = CastSessionHandoffPolicy.clampPositionMs(lastPos, lastDur),
                durationMs = lastDur,
                reason = reason,
            )
        }

        _playbackState.value = CastPlaybackState()
        activeContentId = null
    }

    private fun syncVolumeState() {
        val session = activeCastSession ?: return
        val remoteVolume = runCatching { CastSessionHandoffPolicy.clampVolume(session.volume.toFloat()) }.getOrNull()
        val remoteMute = runCatching { session.isMute }.getOrNull()
        _playbackState.update { current ->
            current.copy(
                volume = remoteVolume ?: current.volume,
                isMuted = remoteMute ?: current.isMuted,
            )
        }
    }

    private fun captureLatestRemotePosition() {
        val client = activeRemoteClient ?: return
        val remotePos = client.approximateStreamPosition.coerceAtLeast(0L)
        val remoteDur = client.streamDuration.coerceAtLeast(0L)
        _playbackState.update {
            it.copy(
                positionMs = if (remotePos > 0L) remotePos else it.positionMs,
                durationMs = if (remoteDur > 0L) remoteDur else it.durationMs,
            )
        }
    }

    private fun startProgressPolling() {
        stopProgressPolling()
        progressPollingJob = appScope.launch(Dispatchers.Main.immediate) {
            while (isActive && activeCastSession?.isConnected == true) {
                syncRemoteMediaState()
                delay(1_000L)
            }
        }
    }

    private fun stopProgressPolling() {
        progressPollingJob?.cancel()
        progressPollingJob = null
    }

    private fun syncRemoteMediaState() {
        val client = activeRemoteClient ?: return
        val status = client.mediaStatus
        val mediaInfo = client.mediaInfo
        val metadata = mediaInfo?.metadata

        val playerState = status?.playerState ?: MediaStatus.PLAYER_STATE_UNKNOWN
        val idleReason = status?.idleReason ?: MediaStatus.IDLE_REASON_NONE
        val isPlaying = playerState == MediaStatus.PLAYER_STATE_PLAYING
        val isBuffering = playerState == MediaStatus.PLAYER_STATE_BUFFERING ||
            playerState == MediaStatus.PLAYER_STATE_LOADING
        val isEnded = playerState == MediaStatus.PLAYER_STATE_IDLE &&
            idleReason == MediaStatus.IDLE_REASON_FINISHED
        val idleError = if (playerState == MediaStatus.PLAYER_STATE_IDLE) {
            CastSessionHandoffPolicy.resolveRemoteIdleMessage(
                isError = idleReason == MediaStatus.IDLE_REASON_ERROR,
                isCanceled = idleReason == MediaStatus.IDLE_REASON_CANCELED,
            )
        } else {
            null
        }

        val activeIds = status?.activeTrackIds?.toSet().orEmpty()
        val rawTracks = mediaInfo?.mediaTracks.orEmpty()
        val textTracks = rawTracks
            .filter { it.type == MediaTrack.TYPE_TEXT }
            .map { track ->
                CastMediaTrack(
                    id = track.id,
                    type = CastTrackType.TEXT,
                    name = track.name.orEmpty().ifBlank { track.language.orEmpty().uppercase().ifBlank { "Subtitles ${track.id}" } },
                    language = track.language.orEmpty(),
                    isSelected = track.id in activeIds,
                )
            }
        val audioTracks = rawTracks
            .filter { it.type == MediaTrack.TYPE_AUDIO }
            .map { track ->
                CastMediaTrack(
                    id = track.id,
                    type = CastTrackType.AUDIO,
                    name = track.name.orEmpty().ifBlank { track.language.orEmpty().uppercase().ifBlank { "Audio ${track.id}" } },
                    language = track.language.orEmpty(),
                    isSelected = track.id in activeIds,
                )
            }

        val remotePos = client.approximateStreamPosition.coerceAtLeast(0L)
        val remoteDur = client.streamDuration.coerceAtLeast(0L)
        val remoteTitle = metadata?.getString(MediaMetadata.KEY_TITLE).orEmpty()
        val remoteSubtitle = metadata?.getString(MediaMetadata.KEY_SUBTITLE).orEmpty()
        val remoteArtwork = metadata?.images?.firstOrNull()?.url?.toString().orEmpty()

        syncVolumeState()
        _playbackState.update { current ->
            val resolvedDuration = if (remoteDur > 0L) remoteDur else current.durationMs
            val resolvedPosition = CastSessionHandoffPolicy.clampPositionMs(
                if (remotePos > 0L || isPlaying) remotePos else current.positionMs,
                resolvedDuration,
            )
            current.copy(
                isConnected = true,
                isConnecting = false,
                title = remoteTitle.ifBlank { current.title },
                subtitle = remoteSubtitle.ifBlank { current.subtitle },
                artworkUrl = remoteArtwork.ifBlank { current.artworkUrl },
                isPlaying = isPlaying,
                isBuffering = isBuffering,
                isCompleted = isEnded,
                positionMs = resolvedPosition,
                durationMs = resolvedDuration,
                errorMessage = idleError ?: if (isPlaying || isBuffering) null else current.errorMessage,
                availableTextTracks = textTracks,
                availableAudioTracks = audioTracks,
                activeTextTrackId = textTracks.firstOrNull { it.isSelected }?.id,
                activeAudioTrackId = audioTracks.firstOrNull { it.isSelected }?.id,
            )
        }
    }

    override fun release() {
        stopProgressPolling()
        stopDiscovery()
        runOnMain {
            activeRemoteClient?.unregisterCallback(remoteMediaCallback)
            activeCastSession?.let { previous ->
                runCatching { previous.removeCastListener(castVolumeListener) }
            }
            castContext?.sessionManager?.removeSessionManagerListener(sessionListener, CastSession::class.java)
            activeRemoteClient = null
            activeCastSession = null
        }
    }
}
