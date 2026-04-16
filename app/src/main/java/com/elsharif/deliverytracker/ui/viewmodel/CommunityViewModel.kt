package com.elsharif.deliverytracker.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.elsharif.deliverytracker.data.repository.FirebaseRepository
import com.elsharif.deliverytracker.domain.model.ChatMessage
import com.elsharif.deliverytracker.domain.model.Community
import com.elsharif.deliverytracker.domain.model.MemberLocation
import com.elsharif.deliverytracker.domain.model.TransportMode
import com.google.firebase.Timestamp
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class CommunityUiState(
    val communities: List<Community>          = emptyList(),
    val activeCommunity: Community?           = null,
    val messages: List<ChatMessage>           = emptyList(),
    val memberLocations: List<MemberLocation> = emptyList(),
    val meetingPointLat: Double?              = null,
    val meetingPointLng: Double?              = null,
    val isSharingLocation: Boolean            = false,
    val isLoading: Boolean                    = false,
    val error: String?                        = null,
    val joinCodeInput: String                 = "",
    val createNameInput: String               = "",
    val chatInput: String                     = "",
    val showCreateSheet: Boolean              = false,
    val showJoinSheet: Boolean                = false
)

class CommunityViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = FirebaseRepository()

    private val _state = MutableStateFlow(CommunityUiState())
    val state: StateFlow<CommunityUiState> = _state.asStateFlow()

    private var locationPushJob: Job?        = null
    private var messageListenerJob: Job?     = null
    private var locationListenerJob: Job?    = null
    private var meetingListenerJob: Job?     = null
    private var communitiesListenerJob: Job? = null

    private var currentLat: Double         = 0.0
    private var currentLng: Double         = 0.0
    private var currentBearing: Float      = 0f
    private var currentSpeed: Double       = 0.0
    private var currentMode: TransportMode = TransportMode.WALKING
    private var currentUserId: String      = ""
    private var currentUserName: String    = ""
    private var currentUserPhoto: String   = ""

    init {
        // Only attach listener if a session already exists (app restart scenario)
        if (repo.currentUser != null) startListeningToCommunities()
    }

    // FIX: restart the Firestore listener every time the user is set so
    // createCommunity() results immediately appear in the communities list.
    fun setCurrentUser(uid: String, name: String, photoUrl: String) {
        currentUserId    = uid
        currentUserName  = name
        currentUserPhoto = photoUrl
        startListeningToCommunities()          // <- was missing before
    }

    fun updateCurrentLocation(
        lat: Double, lng: Double, bearing: Float, speed: Double, mode: TransportMode
    ) {
        currentLat = lat; currentLng = lng
        currentBearing = bearing; currentSpeed = speed; currentMode = mode
    }

    // ── Communities list ──────────────────────────────────────────────────────

    private fun startListeningToCommunities() {
        communitiesListenerJob?.cancel()
        communitiesListenerJob = viewModelScope.launch {
            repo.observeUserCommunities().collect { list ->
                _state.update { it.copy(communities = list) }
            }
        }
    }

    fun onCreateNameChanged(v: String) = _state.update { it.copy(createNameInput = v, error = null) }
    fun onJoinCodeChanged(v: String)   = _state.update { it.copy(joinCodeInput = v.uppercase(), error = null) }
    fun onChatInputChanged(v: String)  = _state.update { it.copy(chatInput = v) }

    fun showCreateSheet(show: Boolean) =
        _state.update { it.copy(showCreateSheet = show, error = null, createNameInput = if (!show) "" else it.createNameInput) }

    fun showJoinSheet(show: Boolean) =
        _state.update { it.copy(showJoinSheet = show, error = null, joinCodeInput = if (!show) "" else it.joinCodeInput) }

    fun dismissError() = _state.update { it.copy(error = null) }

    fun createCommunity() {
        val name = _state.value.createNameInput.trim()
        if (name.isBlank()) {
            _state.update { it.copy(error = "Please enter a community name.") }
            return
        }
        if (name.length < 2) {
            _state.update { it.copy(error = "Name must be at least 2 characters.") }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            repo.createCommunity(name)
                .onSuccess { community ->
                    _state.update { it.copy(isLoading = false, showCreateSheet = false, createNameInput = "") }
                    startListeningToCommunities()   // ensure list refreshes
                    openCommunity(community.id)
                }
                .onFailure { e ->
                    val msg = when {
                        e.message?.contains("PERMISSION_DENIED", ignoreCase = true) == true ->
                            "Permission denied. Check Firestore security rules."
                        e.message?.contains("not authenticated", ignoreCase = true) == true ->
                            "You are not signed in. Please restart the app."
                        else -> e.message ?: "Failed to create community. Please try again."
                    }
                    _state.update { it.copy(isLoading = false, error = msg) }
                }
        }
    }

    fun joinCommunity() {
        val code = _state.value.joinCodeInput.trim()
        if (code.length != 6) {
            _state.update { it.copy(error = "Code must be exactly 6 characters.") }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            repo.joinCommunity(code)
                .onSuccess { community ->
                    _state.update { it.copy(isLoading = false, showJoinSheet = false, joinCodeInput = "") }
                    startListeningToCommunities()
                    openCommunity(community.id)
                }
                .onFailure { e ->
                    val msg = when {
                        e.message?.contains("not found", ignoreCase = true) == true ->
                            "No community found with code \"$code\"."
                        e.message?.contains("PERMISSION_DENIED", ignoreCase = true) == true ->
                            "Permission denied. Check Firestore security rules."
                        else -> e.message ?: "Failed to join community. Please try again."
                    }
                    _state.update { it.copy(isLoading = false, error = msg) }
                }
        }
    }

    // ── Community detail ──────────────────────────────────────────────────────

    fun openCommunity(communityId: String) {
        viewModelScope.launch {
            val community = repo.fetchCommunity(communityId)
            if (community == null) {
                _state.update { it.copy(error = "Community not found.") }
                return@launch
            }
            _state.update { it.copy(activeCommunity = community) }
            startListeningToMessages(communityId)
            startListeningToMemberLocations(communityId)
            startListeningToMeetingPoint(communityId)
        }
    }

    fun closeCommunity() {
        messageListenerJob?.cancel()
        locationListenerJob?.cancel()
        meetingListenerJob?.cancel()
        stopSharingLocation()
        _state.update {
            it.copy(
                activeCommunity   = null,
                messages          = emptyList(),
                memberLocations   = emptyList(),
                meetingPointLat   = null,
                meetingPointLng   = null,
                isSharingLocation = false
            )
        }
    }

    private fun startListeningToMessages(communityId: String) {
        messageListenerJob?.cancel()
        messageListenerJob = viewModelScope.launch {
            repo.observeMessages(communityId).collect { msgs ->
                _state.update { it.copy(messages = msgs) }
            }
        }
    }

    private fun startListeningToMemberLocations(communityId: String) {
        locationListenerJob?.cancel()
        locationListenerJob = viewModelScope.launch {
            repo.observeMemberLocations(communityId).collect { locs ->
                _state.update { it.copy(memberLocations = locs) }
            }
        }
    }

    private fun startListeningToMeetingPoint(communityId: String) {
        meetingListenerJob?.cancel()
        meetingListenerJob = viewModelScope.launch {
            repo.observeMeetingPoint(communityId).collect { gp ->
                _state.update { it.copy(meetingPointLat = gp?.latitude, meetingPointLng = gp?.longitude) }
            }
        }
    }

    // ── Chat ──────────────────────────────────────────────────────────────────

    fun sendMessage() {
        val text = _state.value.chatInput.trim()
        val comm = _state.value.activeCommunity ?: return
        if (text.isBlank()) return
        _state.update { it.copy(chatInput = "") }
        viewModelScope.launch { repo.sendMessage(comm.id, text) }
    }

    // ── Location sharing ──────────────────────────────────────────────────────

    fun startSharingLocation() {
        val comm = _state.value.activeCommunity ?: return
        if (_state.value.isSharingLocation) return
        _state.update { it.copy(isSharingLocation = true) }
        locationPushJob?.cancel()
        locationPushJob = viewModelScope.launch {
            while (isActive) {
                val loc = MemberLocation(
                    userId        = currentUserId,
                    displayName   = currentUserName,
                    photoUrl      = currentUserPhoto,
                    latitude      = currentLat,
                    longitude     = currentLng,
                    bearing       = currentBearing,
                    speedKmh      = currentSpeed,
                    transportMode = currentMode.name,
                    isTracking    = true,
                    lastUpdated   = Timestamp.now()
                )
                runCatching { repo.pushLocation(comm.id, loc) }
                delay(4_000L)
            }
        }
    }

    fun stopSharingLocation() {
        locationPushJob?.cancel()
        locationPushJob = null
        _state.update { it.copy(isSharingLocation = false) }
        val comm = _state.value.activeCommunity ?: return
        viewModelScope.launch { runCatching { repo.stopSharingLocation(comm.id) } }
    }

    // ── Meeting point ─────────────────────────────────────────────────────────

    fun setMeetingPoint(lat: Double, lng: Double) {
        val comm = _state.value.activeCommunity ?: return
        viewModelScope.launch { runCatching { repo.setMeetingPoint(comm.id, lat, lng) } }
    }

    override fun onCleared() {
        locationPushJob?.cancel()
        messageListenerJob?.cancel()
        locationListenerJob?.cancel()
        meetingListenerJob?.cancel()
        communitiesListenerJob?.cancel()
        super.onCleared()
    }
}
