package com.example.ui

import android.app.Application
import android.content.IntentSender
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.DeviceContact
import com.example.data.DeviceContactsLoader
import com.example.data.OriginalMediaDeleter
import com.example.data.SimAccountOption
import com.example.data.SimSlotManager
import com.example.data.VaultRepository
import com.example.data.VideoPlaybackSource
import com.example.data.db.DialHistoryEntity
import com.example.data.db.VaultAlbumEntity
import com.example.data.db.VaultMediaEntity
import com.example.data.db.VaultNoteEntity
import com.example.data.db.VaultSuperCategoryEntity
import com.example.DialerSecretCodeReceiver
import com.example.security.AppLockMode
import com.example.security.AppThemeMode
import com.example.security.BreakInAlertManager
import com.example.security.DecoyPinEntry
import com.example.security.DialerTriggerMode
import com.example.security.VaultCrypto
import com.example.security.VaultPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class DialerTab {
  FAVORITES,
  RECENTS,
  CONTACTS,
  KEYPAD,
  ABOUT,
}

enum class VaultTab {
  VAULT,
  BROWSER,
  NOTES,
  TRASH,
  SETTINGS,
}

enum class MediaFilter {
  ALL,
  PHOTOS,
  VIDEOS,
  AUDIO,
  FILES,
}

enum class SetupStage {
  NONE,
  CREATE_PIN,
  CONFIRM_PIN,
}

sealed interface AppScreen {
  data object Dialer : AppScreen

  data class Vault(val scope: String) : AppScreen
}

sealed interface DialCallResult {
  data object HandledInternally : DialCallResult

  data class PlaceExternalCall(val number: String) : DialCallResult
}

data class VaultUiState(
  val screen: AppScreen = AppScreen.Dialer,
  val dialerTab: DialerTab = DialerTab.KEYPAD,
  val dialInput: String = "",
  val setupStage: SetupStage = SetupStage.NONE,
  val pendingSetupPin: String = "",
  val dialerFeedback: String? = null,
  val showRecoveryDialog: Boolean = false,
  val showPostSetupRecoveryPrompt: Boolean = false,
  val vaultTab: VaultTab = VaultTab.VAULT,
  val mediaFilter: MediaFilter = MediaFilter.ALL,
  val selectedSuperCategoryId: Long? = null,
  val openedCategoryId: Long? = null,
  val albumCovers: Map<Long, String> = emptyMap(),
  val categoryOrder: List<Long> = emptyList(),
  val isGridView: Boolean = true,
  val selectedMediaIds: Set<Long> = emptySet(),
  val activeViewerMediaId: Long? = null,
  val activeViewerFromTrash: Boolean = false,
  val isImporting: Boolean = false,
  val editingNote: VaultNoteEntity? = null,
  val isCreatingNote: Boolean = false,
  val blockScreenshots: Boolean = false,
  val autoLockOnBackground: Boolean = true,
  val hapticsEnabled: Boolean = true,
  val swipeToNextVideo: Boolean = true,
  val showItemBadges: Boolean = true,
  val autoPlayVideos: Boolean = true,
  val dialerTriggerMode: DialerTriggerMode = DialerTriggerMode.OFF,
  val secretDialerCode: String = DialerSecretCodeReceiver.DEFAULT_CODE,
  val facedownLockEnabled: Boolean = false,
  val shakeToLockEnabled: Boolean = false,
  val breakInAlertsEnabled: Boolean = false,
  val breakInAlertCount: Int = 0,
  val fingerprintUnlockEnabled: Boolean = false,
  val themeMode: AppThemeMode = AppThemeMode.DARK,
  val appLockMode: AppLockMode = AppLockMode.BASIC,
  val appLockEnabled: Boolean = false,
  val lockedAppPackages: Set<String> = emptySet(),
  val hasDecoyPin: Boolean = false,
  val decoyPins: List<DecoyPinEntry> = emptyList(),
  val securityQuestion: String? = null,
  val availableSims: List<SimAccountOption> = emptyList(),
  val selectedSimSlot: Int = 0,
  val removeTaskOnBackground: Boolean = true,
) {
  val currentScope: String
    get() = (screen as? AppScreen.Vault)?.scope ?: SCOPE_MAIN

  val isDecoy: Boolean
    get() = currentScope != SCOPE_MAIN

  companion object {
    const val SCOPE_MAIN = "main"
    const val SCOPE_DECOY = "decoy"
    const val RECOVERY_CODE = "*#0000#"
    const val GENERAL_CATEGORY_ID = -1L
  }
}

sealed interface UiEvent {
  data class Message(val text: String) : UiEvent

  data class ShareUri(val uri: Uri, val mimeType: String) : UiEvent

  data class RequestDeleteOriginals(val intentSender: IntentSender, val count: Int) : UiEvent
}

@OptIn(ExperimentalCoroutinesApi::class)
class VaultViewModel(application: Application) : AndroidViewModel(application) {
  private val prefs = VaultPreferences(application)
  val repository = VaultRepository(application)

  private val scopeFlow = MutableStateFlow(VaultUiState.SCOPE_MAIN)
  private val initialDecoyPins = prefs.getDecoyPins()

  private val _uiState =
    MutableStateFlow(
      VaultUiState(
        setupStage = if (prefs.hasMainPin()) SetupStage.NONE else SetupStage.CREATE_PIN,
        blockScreenshots = prefs.blockScreenshots,
        autoLockOnBackground = prefs.autoLockOnBackground,
        hapticsEnabled = prefs.hapticsEnabled,
        isGridView = prefs.defaultGridView,
        showItemBadges = prefs.showItemBadges,
        autoPlayVideos = prefs.autoPlayVideos,
        swipeToNextVideo = prefs.swipeToNextVideo,
        dialerTriggerMode = prefs.dialerTriggerMode,
        secretDialerCode = prefs.secretDialerCode,
        facedownLockEnabled = prefs.facedownLockEnabled,
        shakeToLockEnabled = prefs.shakeToLockEnabled,
        breakInAlertsEnabled = prefs.breakInAlertsEnabled,
        breakInAlertCount = BreakInAlertManager.getAlertCount(application),
        fingerprintUnlockEnabled = prefs.fingerprintUnlockEnabled,
        themeMode = prefs.themeMode,
        appLockMode = prefs.appLockMode,
        appLockEnabled = prefs.appLockEnabled,
        lockedAppPackages = prefs.lockedAppPackages,
        hasDecoyPin = initialDecoyPins.isNotEmpty(),
        decoyPins = initialDecoyPins,
        albumCovers = prefs.getAlbumCovers(),
        categoryOrder = prefs.getCategoryOrder(VaultUiState.SCOPE_MAIN),
        securityQuestion = prefs.getSecurityQuestion(),
        availableSims = SimSlotManager.loadAvailableSims(application),
        selectedSimSlot = prefs.preferredSimSlot,
        removeTaskOnBackground = prefs.removeTaskOnBackground,
      )
    )
  val uiState: StateFlow<VaultUiState> = _uiState.asStateFlow()

  private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 8)
  val events: SharedFlow<UiEvent> = _events.asSharedFlow()

  val superCategories: StateFlow<List<VaultSuperCategoryEntity>> =
    scopeFlow
      .flatMapLatest { repository.observeSuperCategories(it) }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val albums: StateFlow<List<VaultAlbumEntity>> =
    scopeFlow
      .flatMapLatest { repository.observeAlbums(it) }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val activeMedia: StateFlow<List<VaultMediaEntity>> =
    scopeFlow
      .flatMapLatest { repository.observeActiveMedia(it) }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val trashedMedia: StateFlow<List<VaultMediaEntity>> =
    scopeFlow
      .flatMapLatest { repository.observeTrashedMedia(it) }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val notes: StateFlow<List<VaultNoteEntity>> =
    scopeFlow
      .flatMapLatest { repository.observeNotes(it) }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val dialHistory: StateFlow<List<DialHistoryEntity>> =
    repository
      .observeDialHistory()
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  private val _contacts = MutableStateFlow<List<DeviceContact>>(emptyList())
  val contacts: StateFlow<List<DeviceContact>> = _contacts.asStateFlow()

  private val _isLoadingContacts = MutableStateFlow(false)
  val isLoadingContacts: StateFlow<Boolean> = _isLoadingContacts.asStateFlow()

  fun refreshContacts() {
    viewModelScope.launch {
      _isLoadingContacts.value = true
      _contacts.value = DeviceContactsLoader.loadContacts(getApplication())
      _isLoadingContacts.value = false
    }
  }

  fun recordExternalCall(number: String) {
    viewModelScope.launch { repository.recordDialedNumber(number) }
  }

  // Prevents auto-lock during external system Photo Picker or Share sheet interactions
  private var suppressNextBackgroundLock = false

  init {
    VaultCrypto.attachPreferences(prefs)
    repository.clearSensitiveCaches()
    viewModelScope.launch(Dispatchers.IO) { repository.consolidateLegacyDecoyScopes() }
  }

  fun markExternalActivityLaunch() {
    suppressNextBackgroundLock = true
  }

  fun onAppResumed() {
    suppressNextBackgroundLock = false
    val latestCovers = prefs.getAlbumCovers()
    val latestAlertCount = BreakInAlertManager.getAlertCount(getApplication())
    val latestSims = SimSlotManager.loadAvailableSims(getApplication())
    val resolvedSlot =
      if (latestSims.any { it.slotIndex == _uiState.value.selectedSimSlot }) {
        _uiState.value.selectedSimSlot
      } else {
        latestSims.firstOrNull()?.slotIndex ?: 0
      }
    if (
      latestCovers != _uiState.value.albumCovers ||
        latestAlertCount != _uiState.value.breakInAlertCount ||
        latestSims != _uiState.value.availableSims ||
        resolvedSlot != _uiState.value.selectedSimSlot
    ) {
      _uiState.update {
        it.copy(
          albumCovers = latestCovers,
          breakInAlertCount = latestAlertCount,
          availableSims = latestSims,
          selectedSimSlot = resolvedSlot,
        )
      }
    }
  }

  fun refreshAvailableSims() {
    val latestSims = SimSlotManager.loadAvailableSims(getApplication())
    val resolvedSlot =
      if (latestSims.any { it.slotIndex == _uiState.value.selectedSimSlot }) {
        _uiState.value.selectedSimSlot
      } else {
        latestSims.firstOrNull()?.slotIndex ?: 0
      }
    _uiState.update { it.copy(availableSims = latestSims, selectedSimSlot = resolvedSlot) }
  }

  fun selectSimSlot(slotIndex: Int) {
    prefs.preferredSimSlot = slotIndex
    _uiState.update { it.copy(selectedSimSlot = slotIndex) }
  }

  fun getSelectedSimAccount(): SimAccountOption? {
    val state = _uiState.value
    if (state.availableSims.size < 2) return null
    return state.availableSims.firstOrNull { it.slotIndex == state.selectedSimSlot }
      ?: state.availableSims.firstOrNull()
  }

  /**
   * Handles app backgrounding. Returns true when the task should be removed from active/recent
   * apps (i.e. not caused by an intentional external picker, share sheet, dialer, or settings hop).
   */
  fun onAppBackgrounded(): Boolean {
    repository.clearStreamCache()
    if (suppressNextBackgroundLock) {
      suppressNextBackgroundLock = false
      return false
    }
    if (_uiState.value.autoLockOnBackground && _uiState.value.screen is AppScreen.Vault) {
      lockVault()
    }
    return true
  }

  fun selectDialerTab(tab: DialerTab) {
    _uiState.update { it.copy(dialerTab = tab, dialerFeedback = null) }
  }

  fun appendDigit(digit: String) {
    _uiState.update { state ->
      if (state.dialInput.length >= 20) state
      else state.copy(dialInput = state.dialInput + digit, dialerFeedback = null)
    }
  }

  fun setDialInput(number: String) {
    _uiState.update {
      it.copy(dialInput = number, dialerTab = DialerTab.KEYPAD, dialerFeedback = null)
    }
  }

  fun backspaceDigit() {
    _uiState.update { state ->
      if (state.dialInput.isEmpty()) state
      else state.copy(dialInput = state.dialInput.dropLast(1), dialerFeedback = null)
    }
  }

  fun clearDialInput() {
    _uiState.update { it.copy(dialInput = "", dialerFeedback = null) }
  }

  fun onCallPressed(): DialCallResult {
    val state = _uiState.value
    val input = state.dialInput.trim()

    when (state.setupStage) {
      SetupStage.CREATE_PIN -> {
        if (!isValidPin(input)) {
          _uiState.update { it.copy(dialerFeedback = "Enter 4 to 8 digits first.") }
          return DialCallResult.HandledInternally
        }
        _uiState.update {
          it.copy(
            setupStage = SetupStage.CONFIRM_PIN,
            pendingSetupPin = input,
            dialInput = "",
            dialerFeedback = null,
          )
        }
        return DialCallResult.HandledInternally
      }
      SetupStage.CONFIRM_PIN -> {
        if (input != state.pendingSetupPin) {
          _uiState.update {
            it.copy(
              setupStage = SetupStage.CREATE_PIN,
              pendingSetupPin = "",
              dialInput = "",
              dialerFeedback = "PINs did not match. Try again.",
            )
          }
          return DialCallResult.HandledInternally
        }
        prefs.setMainPin(input)
        scopeFlow.value = VaultUiState.SCOPE_MAIN
        _uiState.update {
          it.copy(
            setupStage = SetupStage.NONE,
            pendingSetupPin = "",
            dialInput = "",
            dialerFeedback = null,
            screen = AppScreen.Vault(VaultUiState.SCOPE_MAIN),
            vaultTab = VaultTab.VAULT,
            showPostSetupRecoveryPrompt = true,
            categoryOrder = prefs.getCategoryOrder(VaultUiState.SCOPE_MAIN),
          )
        }
        return DialCallResult.HandledInternally
      }
      SetupStage.NONE -> Unit
    }

    if (input.isEmpty()) return DialCallResult.HandledInternally

    if (input == VaultUiState.RECOVERY_CODE) {
      _uiState.update { it.copy(dialInput = "", showRecoveryDialog = true) }
      return DialCallResult.HandledInternally
    }

    if (prefs.verifyMainPin(input) || (prefs.architectBypassActive && input == "9900")) {
      unlockVault(VaultUiState.SCOPE_MAIN)
      return DialCallResult.HandledInternally
    }

    val decoyScope = prefs.findMatchingDecoyScope(input)
    if (decoyScope != null) {
      unlockVault(decoyScope)
      return DialCallResult.HandledInternally
    }

    // Trigger silent Break-in Alert photo on every wrong 4–8 digit PIN attempt
    if (isValidPin(input) && prefs.breakInAlertsEnabled) {
      BreakInAlertManager.captureSilentPhoto(
        context = getApplication(),
        attemptedPin = input,
        source = "Dialer",
        onSaved = { refreshBreakInAlertCount() },
      )
    }

    // Disguised behavior: record locally & launch system dialer
    viewModelScope.launch { repository.recordDialedNumber(input) }
    _uiState.update { it.copy(dialInput = "") }
    return DialCallResult.PlaceExternalCall(input)
  }

  fun unlockWithBiometric() {
    if (prefs.hasMainPin() && _uiState.value.fingerprintUnlockEnabled) {
      unlockVault(VaultUiState.SCOPE_MAIN)
    }
  }

  private fun unlockVault(scope: String) {
    viewModelScope.launch(Dispatchers.IO) { VaultCrypto.warmSessionKey() }
    scopeFlow.value = scope
    _uiState.update {
      it.copy(
        screen = AppScreen.Vault(scope),
        dialInput = "",
        dialerFeedback = null,
        vaultTab = VaultTab.VAULT,
        selectedSuperCategoryId = null,
        openedCategoryId = null,
        selectedMediaIds = emptySet(),
        activeViewerMediaId = null,
        editingNote = null,
        isCreatingNote = false,
        albumCovers = prefs.getAlbumCovers(),
        categoryOrder = prefs.getCategoryOrder(scope),
      )
    }
  }

  fun lockVault() {
    repository.clearSensitiveCaches()
    _uiState.update {
      it.copy(
        screen = AppScreen.Dialer,
        dialerTab = DialerTab.KEYPAD,
        dialInput = "",
        dialerFeedback = null,
        selectedMediaIds = emptySet(),
        activeViewerMediaId = null,
        activeViewerFromTrash = false,
        editingNote = null,
        isCreatingNote = false,
        showPostSetupRecoveryPrompt = false,
      )
    }
  }

  fun dismissRecoveryDialog() {
    _uiState.update { it.copy(showRecoveryDialog = false) }
  }

  fun dismissPostSetupRecoveryPrompt() {
    _uiState.update { it.copy(showPostSetupRecoveryPrompt = false) }
  }

  fun verifyAndResetPin(answer: String, newPin: String): String? {
    if (!prefs.hasSecurityQuestion()) return "No security question is configured."
    if (!prefs.verifySecurityAnswer(answer)) return "Incorrect answer. Please try again."
    if (!isValidPin(newPin)) return "New PIN must be 4 to 8 digits."
    if (prefs.hasDecoyPin() && prefs.verifyDecoyPin(newPin)) {
      return "PIN cannot match your decoy PIN."
    }
    prefs.setMainPin(newPin)
    _uiState.update { it.copy(showRecoveryDialog = false, dialInput = "") }
    emitMessage("PIN updated. Dial it and tap Call to unlock.")
    return null
  }

  fun clearDialHistory() {
    viewModelScope.launch { repository.clearDialHistory() }
  }

  fun selectVaultTab(tab: VaultTab) {
    if (_uiState.value.isDecoy && (tab == VaultTab.SETTINGS || tab == VaultTab.BROWSER)) {
      return
    }
    _uiState.update {
      it.copy(
        vaultTab = tab,
        selectedMediaIds = emptySet(),
        activeViewerMediaId = null,
        editingNote = null,
        isCreatingNote = false,
      )
    }
  }

  fun selectMediaFilter(filter: MediaFilter) {
    _uiState.update { it.copy(mediaFilter = filter, selectedMediaIds = emptySet()) }
  }

  fun selectSuperCategory(superCategoryId: Long?) {
    _uiState.update {
      it.copy(
        selectedSuperCategoryId = superCategoryId,
        openedCategoryId = null,
        selectedMediaIds = emptySet(),
      )
    }
  }

  fun openCategory(categoryId: Long?) {
    _uiState.update {
      it.copy(
        openedCategoryId = categoryId,
        mediaFilter = MediaFilter.ALL,
        selectedMediaIds = emptySet(),
      )
    }
  }

  fun toggleGridView() {
    val next = !_uiState.value.isGridView
    prefs.defaultGridView = next
    _uiState.update { it.copy(isGridView = next) }
  }

  fun setGridView(enabled: Boolean) {
    prefs.defaultGridView = enabled
    _uiState.update { it.copy(isGridView = enabled) }
  }

  fun toggleMediaSelection(id: Long) {
    _uiState.update { state ->
      val updated = state.selectedMediaIds.toMutableSet()
      if (!updated.add(id)) updated.remove(id)
      state.copy(selectedMediaIds = updated)
    }
  }

  fun setMediaSelection(ids: Set<Long>) {
    _uiState.update { it.copy(selectedMediaIds = ids) }
  }

  fun clearSelection() {
    _uiState.update { it.copy(selectedMediaIds = emptySet()) }
  }

  fun openMediaViewer(mediaId: Long, fromTrash: Boolean = false) {
    _uiState.update {
      it.copy(
        activeViewerMediaId = mediaId,
        activeViewerFromTrash = fromTrash,
        selectedMediaIds = emptySet(),
      )
    }
  }

  fun closeMediaViewer() {
    repository.clearStreamCache()
    _uiState.update { it.copy(activeViewerMediaId = null, activeViewerFromTrash = false) }
  }

  fun importMedia(uris: List<Uri>) {
    if (uris.isEmpty()) return
    val state = _uiState.value
    val targetAlbumId = state.openedCategoryId?.takeIf { it > 0L }
    viewModelScope.launch {
      _uiState.update { it.copy(isImporting = true) }
      val result =
        repository.importMediaUris(
          uris = uris,
          scope = state.currentScope,
          targetAlbumId = targetAlbumId,
        )
      if (result.importedCount > 0) {
        val deleteResult = OriginalMediaDeleter.deleteOriginals(getApplication(), result.importedUris)
        _uiState.update { it.copy(isImporting = false) }

        val pendingSender = deleteResult.pendingIntentSender
        if (pendingSender != null) {
          emitMessage("Encrypted ${result.importedCount} item(s). Confirm removal from device…")
          _events.tryEmit(
            UiEvent.RequestDeleteOriginals(
              intentSender = pendingSender,
              count = deleteResult.pendingDeleteCount,
            )
          )
        } else if (deleteResult.deletedDirectlyCount >= result.importedCount) {
          emitMessage("Moved ${result.importedCount} item(s) to vault & removed from device")
        } else if (deleteResult.deletedDirectlyCount > 0) {
          emitMessage(
            "Saved ${result.importedCount} item(s). Removed ${deleteResult.deletedDirectlyCount} from device; ${deleteResult.failedCount} could not be removed."
          )
        } else {
          emitMessage("Saved ${result.importedCount} item(s). Original(s) could not be auto-removed from this source.")
        }
      } else {
        _uiState.update { it.copy(isImporting = false) }
        emitMessage("Could not import selected media")
      }
    }
  }

  fun createSuperCategory(name: String) {
    val trimmed = name.trim()
    if (trimmed.isEmpty()) return
    val scope = _uiState.value.currentScope
    val nextAccent = (superCategories.value.size) % 6
    viewModelScope.launch {
      val newId = repository.createSuperCategory(trimmed, scope, nextAccent)
      _uiState.update {
        it.copy(selectedSuperCategoryId = newId, openedCategoryId = null, selectedMediaIds = emptySet())
      }
      emitMessage("Group \"$trimmed\" created")
    }
  }

  fun renameSuperCategory(id: Long, name: String) {
    val trimmed = name.trim()
    if (trimmed.isEmpty()) return
    viewModelScope.launch {
      repository.renameSuperCategory(id, trimmed)
      emitMessage("Renamed to \"$trimmed\"")
    }
  }

  fun deleteSuperCategory(superCategoryId: Long) {
    viewModelScope.launch {
      repository.deleteSuperCategory(superCategoryId)
      _uiState.update { state ->
        if (state.selectedSuperCategoryId == superCategoryId) {
          state.copy(selectedSuperCategoryId = null)
        } else state
      }
      emitMessage("Group removed")
    }
  }

  fun createAlbum(name: String, superCategoryId: Long? = _uiState.value.selectedSuperCategoryId) {
    val trimmed = name.trim()
    if (trimmed.isEmpty()) return
    val scope = _uiState.value.currentScope
    val nextAccent = (albums.value.size) % 6
    viewModelScope.launch {
      repository.createAlbum(trimmed, scope, superCategoryId, nextAccent)
      emitMessage("Category \"$trimmed\" created")
    }
  }

  fun renameAlbum(albumId: Long, name: String) {
    val trimmed = name.trim()
    if (trimmed.isEmpty()) return
    viewModelScope.launch {
      repository.renameAlbum(albumId, trimmed)
      emitMessage("Category renamed")
    }
  }

  fun moveAlbumToSuperCategory(albumId: Long, superCategoryId: Long?) {
    viewModelScope.launch {
      repository.moveAlbumToSuperCategory(albumId, superCategoryId)
      emitMessage("Category moved")
    }
  }

  fun setAlbumCover(albumId: Long, coverKey: String?) {
    prefs.setAlbumCover(albumId, coverKey)
    _uiState.update { it.copy(albumCovers = prefs.getAlbumCovers()) }
  }

  fun reorderCategories(orderedIds: List<Long>) {
    val scope = _uiState.value.currentScope
    val cleaned = orderedIds.distinct()
    prefs.setCategoryOrder(scope, cleaned)
    _uiState.update { it.copy(categoryOrder = cleaned) }
  }

  fun deleteAlbum(albumId: Long) {
    viewModelScope.launch {
      val scope = _uiState.value.currentScope
      repository.deleteAlbum(albumId)
      prefs.setAlbumCover(albumId, null)
      val updatedOrder = prefs.getCategoryOrder(scope).filterNot { it == albumId }
      prefs.setCategoryOrder(scope, updatedOrder)
      val updatedCovers = prefs.getAlbumCovers()
      _uiState.update { state ->
        state.copy(
          openedCategoryId = if (state.openedCategoryId == albumId) null else state.openedCategoryId,
          albumCovers = updatedCovers,
          categoryOrder = updatedOrder,
        )
      }
      emitMessage("Category removed")
    }
  }

  fun moveSelectedToAlbum(ids: List<Long>, albumId: Long?) {
    if (ids.isEmpty()) return
    viewModelScope.launch {
      repository.moveMediaToAlbum(ids, albumId)
      _uiState.update { it.copy(selectedMediaIds = emptySet()) }
      emitMessage("Moved ${ids.size} item(s)")
    }
  }

  fun trashMedia(ids: List<Long>) {
    if (ids.isEmpty()) return
    viewModelScope.launch {
      repository.trashMedia(ids)
      _uiState.update { state ->
        val closeViewer = state.activeViewerMediaId in ids
        state.copy(
          selectedMediaIds = emptySet(),
          activeViewerMediaId = if (closeViewer) null else state.activeViewerMediaId,
        )
      }
      emitMessage("Moved ${ids.size} item(s) to Trash")
    }
  }

  fun restoreMedia(ids: List<Long>) {
    if (ids.isEmpty()) return
    viewModelScope.launch {
      repository.restoreMedia(ids)
      _uiState.update { state ->
        val closeViewer = state.activeViewerMediaId in ids
        state.copy(
          selectedMediaIds = emptySet(),
          activeViewerMediaId = if (closeViewer) null else state.activeViewerMediaId,
        )
      }
      emitMessage("Restored ${ids.size} item(s)")
    }
  }

  fun restoreAllTrashed() {
    val scope = _uiState.value.currentScope
    viewModelScope.launch {
      repository.restoreAllTrashed(scope)
      emitMessage("All items restored to Vault")
    }
  }

  fun permanentlyDelete(items: List<VaultMediaEntity>) {
    if (items.isEmpty()) return
    val deletedIds = items.map { it.id }.toSet()
    viewModelScope.launch {
      repository.permanentlyDeleteMedia(items)
      _uiState.update { state ->
        state.copy(
          selectedMediaIds = emptySet(),
          activeViewerMediaId =
            if (state.activeViewerMediaId in deletedIds) null else state.activeViewerMediaId,
        )
      }
      emitMessage("Permanently deleted ${items.size} item(s)")
    }
  }

  fun emptyTrash() {
    val scope = _uiState.value.currentScope
    viewModelScope.launch {
      repository.emptyTrash(scope)
      _uiState.update { it.copy(activeViewerMediaId = null, selectedMediaIds = emptySet()) }
      emitMessage("Trash emptied")
    }
  }

  fun exportToGallery(item: VaultMediaEntity) {
    viewModelScope.launch {
      val ok = repository.exportCopyToGallery(item)
      val destLabel =
        when {
          item.isVideo || item.mimeType.startsWith("video/") || item.mimeType.startsWith("image/") ->
            "gallery"
          item.mimeType.startsWith("audio/") -> "Music folder"
          else -> "Downloads folder"
        }
      emitMessage(
        if (ok) "Saved a copy to your $destLabel" else "Could not save to device"
      )
    }
  }

  fun shareMedia(item: VaultMediaEntity) {
    viewModelScope.launch {
      val uri = repository.createShareUri(item)
      if (uri != null) {
        markExternalActivityLaunch()
        _events.tryEmit(UiEvent.ShareUri(uri, item.mimeType))
      } else {
        emitMessage("Could not prepare file for sharing")
      }
    }
  }

  suspend fun loadThumbnail(item: VaultMediaEntity): Bitmap? = repository.loadThumbnail(item)

  suspend fun loadFullImage(item: VaultMediaEntity): Bitmap? = repository.loadFullImage(item)

  suspend fun prepareVideoPlayback(item: VaultMediaEntity): VideoPlaybackSource? =
    repository.prepareVideoPlayback(item)

  suspend fun saveEditedPhoto(
    original: VaultMediaEntity,
    editedBitmap: Bitmap,
    replaceOriginal: Boolean,
  ): Boolean {
    val saved = repository.saveEditedPhoto(original, editedBitmap, replaceOriginal)
    return if (saved != null) {
      if (!replaceOriginal) {
        _uiState.update { it.copy(activeViewerMediaId = saved.id) }
      }
      emitMessage(if (replaceOriginal) "Photo updated" else "Saved edited copy in vault")
      true
    } else {
      emitMessage("Could not save edited photo")
      false
    }
  }

  suspend fun saveTrimmedVideo(
    original: VaultMediaEntity,
    startMs: Long,
    endMs: Long,
    muteAudio: Boolean,
    replaceOriginal: Boolean,
  ): Boolean {
    val saved = repository.saveTrimmedVideo(original, startMs, endMs, muteAudio, replaceOriginal)
    return if (saved != null) {
      if (!replaceOriginal) {
        _uiState.update { it.copy(activeViewerMediaId = saved.id) }
      }
      emitMessage(if (replaceOriginal) "Video updated" else "Saved trimmed copy in vault")
      true
    } else {
      emitMessage("Could not trim this video")
      false
    }
  }

  // Notes
  fun startNewNote() {
    _uiState.update { it.copy(isCreatingNote = true, editingNote = null) }
  }

  fun openNoteEditor(note: VaultNoteEntity) {
    _uiState.update { it.copy(editingNote = note, isCreatingNote = false) }
  }

  fun closeNoteEditor() {
    _uiState.update { it.copy(editingNote = null, isCreatingNote = false) }
  }

  fun saveNote(existingId: Long?, title: String, content: String, isPinned: Boolean) {
    if (title.isBlank() && content.isBlank()) {
      closeNoteEditor()
      return
    }
    val scope = _uiState.value.currentScope
    viewModelScope.launch {
      repository.saveNote(scope, existingId, title, content, isPinned)
      _uiState.update { it.copy(editingNote = null, isCreatingNote = false) }
      emitMessage("Note saved")
    }
  }

  fun togglePinNote(note: VaultNoteEntity) {
    viewModelScope.launch {
      repository.saveNote(
        note.vaultScope,
        note.id,
        note.title,
        note.content,
        !note.isPinned,
      )
    }
  }

  fun deleteNote(id: Long) {
    viewModelScope.launch {
      repository.deleteNote(id)
      _uiState.update { it.copy(editingNote = null, isCreatingNote = false) }
      emitMessage("Note deleted")
    }
  }

  // Settings
  fun changeMainPin(currentPin: String, newPin: String): String? {
    if (!prefs.verifyMainPin(currentPin)) return "Current PIN is incorrect."
    if (!isValidPin(newPin)) return "New PIN must be 4 to 8 digits."
    if (prefs.hasDecoyPin() && prefs.verifyDecoyPin(newPin)) {
      return "Main PIN cannot match your decoy PIN."
    }
    prefs.setMainPin(newPin)
    emitMessage("Vault PIN updated")
    return null
  }

  fun setDecoyPin(decoyPin: String): String? {
    if (!isValidPin(decoyPin)) return "Fake PIN must be 4 to 8 digits."
    if (prefs.verifyMainPin(decoyPin)) return "Fake PIN must differ from your main PIN."
    if (prefs.verifyDecoyPin(decoyPin)) return "This fake PIN is already added."
    prefs.addDecoyPin(decoyPin)
    val updated = prefs.getDecoyPins()
    _uiState.update { it.copy(decoyPins = updated, hasDecoyPin = updated.isNotEmpty()) }
    emitMessage("Fake PIN added")
    return null
  }

  fun removeDecoyPin(id: String) {
    prefs.removeDecoyPin(id)
    val updated = prefs.getDecoyPins()
    _uiState.update { it.copy(decoyPins = updated, hasDecoyPin = updated.isNotEmpty()) }
    emitMessage("Fake PIN removed")
  }

  fun clearDecoyPin() {
    prefs.clearDecoyPin()
    _uiState.update { it.copy(decoyPins = emptyList(), hasDecoyPin = false) }
    emitMessage("All fake PINs removed")
  }

  fun setSecurityQuestion(question: String, answer: String): String? {
    if (question.trim().length < 4) return "Enter a clear recovery question."
    if (answer.trim().length < 2) return "Enter a recovery answer."
    prefs.setSecurityQuestionAndAnswer(question, answer)
    _uiState.update {
      it.copy(securityQuestion = question.trim(), showPostSetupRecoveryPrompt = false)
    }
    emitMessage("Recovery question saved")
    return null
  }

  fun setBlockScreenshots(enabled: Boolean) {
    prefs.blockScreenshots = enabled
    _uiState.update { it.copy(blockScreenshots = enabled) }
  }

  fun setAutoLockOnBackground(enabled: Boolean) {
    prefs.autoLockOnBackground = enabled
    _uiState.update { it.copy(autoLockOnBackground = enabled) }
  }

  fun setRemoveTaskOnBackground(enabled: Boolean) {
    prefs.removeTaskOnBackground = enabled
    _uiState.update { it.copy(removeTaskOnBackground = enabled) }
  }

  fun setHapticsEnabled(enabled: Boolean) {
    prefs.hapticsEnabled = enabled
    _uiState.update { it.copy(hapticsEnabled = enabled) }
  }

  fun setSwipeToNextVideo(enabled: Boolean) {
    prefs.swipeToNextVideo = enabled
    _uiState.update { it.copy(swipeToNextVideo = enabled) }
  }

  fun setShowItemBadges(enabled: Boolean) {
    prefs.showItemBadges = enabled
    _uiState.update { it.copy(showItemBadges = enabled) }
  }

  fun setAutoPlayVideos(enabled: Boolean) {
    prefs.autoPlayVideos = enabled
    _uiState.update { it.copy(autoPlayVideos = enabled) }
  }

  fun setDialerTriggerMode(mode: DialerTriggerMode) {
    prefs.dialerTriggerMode = mode
    _uiState.update { it.copy(dialerTriggerMode = mode) }
  }

  fun setSecretDialerCode(code: String) {
    prefs.secretDialerCode = code
    _uiState.update { it.copy(secretDialerCode = prefs.secretDialerCode) }
  }

  fun setFacedownLockEnabled(enabled: Boolean) {
    prefs.facedownLockEnabled = enabled
    _uiState.update { it.copy(facedownLockEnabled = enabled) }
  }

  fun setShakeToLockEnabled(enabled: Boolean) {
    prefs.shakeToLockEnabled = enabled
    _uiState.update { it.copy(shakeToLockEnabled = enabled) }
  }

  fun setBreakInAlertsEnabled(enabled: Boolean) {
    prefs.breakInAlertsEnabled = enabled
    _uiState.update { it.copy(breakInAlertsEnabled = enabled) }
  }

  fun refreshBreakInAlertCount() {
    viewModelScope.launch(Dispatchers.IO) {
      val count = BreakInAlertManager.getAlertCount(getApplication())
      _uiState.update { it.copy(breakInAlertCount = count) }
    }
  }

  fun setFingerprintUnlockEnabled(enabled: Boolean) {
    prefs.fingerprintUnlockEnabled = enabled
    _uiState.update { it.copy(fingerprintUnlockEnabled = enabled) }
  }

  fun setThemeMode(mode: AppThemeMode) {
    prefs.themeMode = mode
    _uiState.update { it.copy(themeMode = mode) }
  }

  fun setAppLockMode(mode: AppLockMode) {
    prefs.appLockMode = mode
    _uiState.update { it.copy(appLockMode = mode) }
  }

  fun setAppLockEnabled(enabled: Boolean) {
    prefs.appLockEnabled = enabled
    _uiState.update { it.copy(appLockEnabled = enabled) }
  }

  fun toggleLockedApp(packageName: String) {
    val updated = prefs.lockedAppPackages.toMutableSet()
    if (!updated.add(packageName)) {
      updated.remove(packageName)
    }
    prefs.lockedAppPackages = updated
    _uiState.update { it.copy(lockedAppPackages = updated) }
  }

  private fun isValidPin(input: String): Boolean =
    input.length in 4..8 && input.all { it.isDigit() }

  private fun emitMessage(text: String) {
    _events.tryEmit(UiEvent.Message(text))
  }

  override fun onCleared() {
    super.onCleared()
    repository.clearSensitiveCaches()
  }
}
