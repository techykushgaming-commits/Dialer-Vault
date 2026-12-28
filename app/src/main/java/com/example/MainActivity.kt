package com.example

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.fragment.app.FragmentActivity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.applock.AppLockService
import com.example.security.BiometricAuthHelper
import com.example.security.FacedownLockDetector
import com.example.security.ShakeToLockDetector
import com.example.ui.AppScreen
import com.example.ui.DialCallResult
import com.example.ui.UiEvent
import com.example.ui.VaultViewModel
import com.example.ui.dialer.DialerScreen
import com.example.ui.theme.DialerVaultTheme
import com.example.ui.vault.VaultScaffold
import kotlinx.coroutines.flow.collectLatest

class MainActivity : FragmentActivity() {
  private val viewModel: VaultViewModel by viewModels()
  private var pendingCallNumber: String? = null
  private var askedPhoneState: Boolean = false
  private var pendingDeleteOriginalsCount: Int = 0

  private val callPermissionLauncher =
    registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      val number = pendingCallNumber
      pendingCallNumber = null
      if (!number.isNullOrBlank()) {
        if (granted) {
          startDirectCall(number)
        } else {
          openSystemDialer(number)
        }
      }
    }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    AppLockService.startIfNeeded(this)

    setContent {
      val state by viewModel.uiState.collectAsStateWithLifecycle()
      DialerVaultTheme(themeMode = state.themeMode) {
        val superCategories by viewModel.superCategories.collectAsStateWithLifecycle()
        val albums by viewModel.albums.collectAsStateWithLifecycle()
        val activeMedia by viewModel.activeMedia.collectAsStateWithLifecycle()
        val trashedMedia by viewModel.trashedMedia.collectAsStateWithLifecycle()
        val notes by viewModel.notes.collectAsStateWithLifecycle()
        val dialHistory by viewModel.dialHistory.collectAsStateWithLifecycle()
        val contacts by viewModel.contacts.collectAsStateWithLifecycle()
        val isLoadingContacts by viewModel.isLoadingContacts.collectAsStateWithLifecycle()

        // Apply FLAG_SECURE only while inside the unlocked vault when screenshot blocking is enabled
        LaunchedEffect(state.screen, state.blockScreenshots) {
          if (state.screen is AppScreen.Vault && state.blockScreenshots) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
          } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
          }
        }

        // Listen for face-down flip and quick shake only while unlocked, enabled, and foregrounded
        val lifecycleOwner = LocalLifecycleOwner.current
        val facedownDetector = remember {
          FacedownLockDetector(this@MainActivity) { viewModel.lockVault() }
        }
        val shakeDetector = remember {
          ShakeToLockDetector(this@MainActivity) { viewModel.lockVault() }
        }
        DisposableEffect(
          lifecycleOwner,
          state.screen,
          state.facedownLockEnabled,
          state.shakeToLockEnabled,
        ) {
          val unlocked = state.screen is AppScreen.Vault
          val monitorFacedown = unlocked && state.facedownLockEnabled
          val monitorShake = unlocked && state.shakeToLockEnabled
          if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            if (monitorFacedown) facedownDetector.start()
            if (monitorShake) shakeDetector.start()
          }
          val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
              if (monitorFacedown) facedownDetector.start()
              if (monitorShake) shakeDetector.start()
            } else if (event == Lifecycle.Event.ON_PAUSE) {
              facedownDetector.stop()
              shakeDetector.stop()
            }
          }
          lifecycleOwner.lifecycle.addObserver(observer)
          onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            facedownDetector.stop()
            shakeDetector.stop()
          }
        }

        // Zero-permission document picker for importing photos/videos with deletable original URIs
        val mediaPickerLauncher =
          rememberLauncherForActivityResult(
            contract = ActivityResultContracts.OpenMultipleDocuments()
          ) { uris ->
            if (uris.isNotEmpty()) {
              viewModel.importMedia(uris)
            }
          }

        // System confirmation dialog to permanently remove original files from phone storage
        val deleteOriginalsLauncher =
          rememberLauncherForActivityResult(
            contract = ActivityResultContracts.StartIntentSenderForResult()
          ) { result ->
            val count = pendingDeleteOriginalsCount
            pendingDeleteOriginalsCount = 0
            if (result.resultCode == Activity.RESULT_OK) {
              val msg =
                if (count > 0) "Permanently removed $count original item(s) from device"
                else "Permanently removed original item(s) from device"
              Toast.makeText(this@MainActivity, msg, Toast.LENGTH_SHORT).show()
            } else {
              Toast.makeText(
                  this@MainActivity,
                  "Saved in vault. Originals were kept on device.",
                  Toast.LENGTH_SHORT,
                )
                .show()
            }
          }

        LaunchedEffect(Unit) {
          viewModel.events.collectLatest { event ->
            when (event) {
              is UiEvent.Message -> {
                Toast.makeText(this@MainActivity, event.text, Toast.LENGTH_SHORT).show()
              }
              is UiEvent.ShareUri -> {
                val shareIntent =
                  Intent(Intent.ACTION_SEND).apply {
                    type = event.mimeType
                    putExtra(Intent.EXTRA_STREAM, event.uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                  }
                startActivity(Intent.createChooser(shareIntent, "Share media"))
              }
              is UiEvent.RequestDeleteOriginals -> {
                pendingDeleteOriginalsCount = event.count
                viewModel.markExternalActivityLaunch()
                deleteOriginalsLauncher.launch(
                  IntentSenderRequest.Builder(event.intentSender).build()
                )
              }
            }
          }
        }

        Box(modifier = Modifier.fillMaxSize()) {
          AnimatedContent(
            targetState = state.screen,
            transitionSpec = {
              (fadeIn() + scaleIn(initialScale = 0.96f)) togetherWith fadeOut()
            },
            label = "app_root_transition",
          ) { screen ->
            when (screen) {
              AppScreen.Dialer -> {
                DialerScreen(
                  state = state,
                  dialHistory = dialHistory,
                  contacts = contacts,
                  isLoadingContacts = isLoadingContacts,
                  onTabSelected = viewModel::selectDialerTab,
                  onDigitPressed = viewModel::appendDigit,
                  onBackspace = viewModel::backspaceDigit,
                  onClearInput = viewModel::clearDialInput,
                  onCallPressed = {
                    val result = viewModel.onCallPressed()
                    if (result is DialCallResult.PlaceExternalCall) {
                      launchSystemDialer(result.number)
                    }
                  },
                  onDirectCall = { number ->
                    viewModel.recordExternalCall(number)
                    launchSystemDialer(number)
                  },
                  onRedialNumber = viewModel::setDialInput,
                  onClearHistory = viewModel::clearDialHistory,
                  onRefreshContacts = viewModel::refreshContacts,
                  onExternalLaunch = viewModel::markExternalActivityLaunch,
                  onFingerprintUnlock = ::promptFingerprintUnlock,
                  onSelectSimSlot = viewModel::selectSimSlot,
                  onDismissRecovery = viewModel::dismissRecoveryDialog,
                  onVerifyAndResetPin = viewModel::verifyAndResetPin,
                )
              }
              is AppScreen.Vault -> {
                VaultScaffold(
                  state = state,
                  superCategories = superCategories,
                  albums = albums,
                  activeMedia = activeMedia,
                  trashedMedia = trashedMedia,
                  notes = notes,
                  loadThumbnail = viewModel::loadThumbnail,
                  loadFullImage = viewModel::loadFullImage,
                  prepareVideoPlayback = viewModel::prepareVideoPlayback,
                  onSaveEditedPhoto = viewModel::saveEditedPhoto,
                  onSaveTrimmedVideo = viewModel::saveTrimmedVideo,
                  onSelectTab = viewModel::selectVaultTab,
                  onLockVault = viewModel::lockVault,
                  onImportMimeTypes = { mimeTypes ->
                    viewModel.markExternalActivityLaunch()
                    mediaPickerLauncher.launch(mimeTypes)
                  },
                  onSelectFilter = viewModel::selectMediaFilter,
                  onSelectSuperCategory = viewModel::selectSuperCategory,
                  onCreateSuperCategory = viewModel::createSuperCategory,
                  onRenameSuperCategory = viewModel::renameSuperCategory,
                  onDeleteSuperCategory = viewModel::deleteSuperCategory,
                  onOpenCategory = viewModel::openCategory,
                  onCreateAlbum = viewModel::createAlbum,
                  onRenameAlbum = viewModel::renameAlbum,
                  onSetAlbumCover = viewModel::setAlbumCover,
                  onMoveAlbumToSuperCategory = viewModel::moveAlbumToSuperCategory,
                  onReorderCategories = viewModel::reorderCategories,
                  onDeleteAlbum = viewModel::deleteAlbum,
                  onToggleGridView = viewModel::toggleGridView,
                  onOpenMedia = viewModel::openMediaViewer,
                  onCloseViewer = viewModel::closeMediaViewer,
                  onToggleSelection = viewModel::toggleMediaSelection,
                  onSetSelection = viewModel::setMediaSelection,
                  onClearSelection = viewModel::clearSelection,
                  onMoveSelected = viewModel::moveSelectedToAlbum,
                  onTrashSelected = viewModel::trashMedia,
                  onRestoreSelected = viewModel::restoreMedia,
                  onRestoreAllTrashed = viewModel::restoreAllTrashed,
                  onDeleteForever = viewModel::permanentlyDelete,
                  onEmptyTrash = viewModel::emptyTrash,
                  onSaveToGallery = viewModel::exportToGallery,
                  onShareMedia = viewModel::shareMedia,
                  onStartNewNote = viewModel::startNewNote,
                  onOpenNote = viewModel::openNoteEditor,
                  onTogglePinNote = viewModel::togglePinNote,
                  onSaveNote = viewModel::saveNote,
                  onDeleteNote = viewModel::deleteNote,
                  onCloseNoteEditor = viewModel::closeNoteEditor,
                  onChangePin = viewModel::changeMainPin,
                  onSetDecoyPin = viewModel::setDecoyPin,
                  onRemoveDecoyPin = viewModel::removeDecoyPin,
                  onClearDecoyPin = viewModel::clearDecoyPin,
                  onSetSecurityQuestion = viewModel::setSecurityQuestion,
                  onDismissPostSetupPrompt = viewModel::dismissPostSetupRecoveryPrompt,
                  onToggleBlockScreenshots = viewModel::setBlockScreenshots,
                  onToggleAutoLock = viewModel::setAutoLockOnBackground,
                  onToggleHaptics = viewModel::setHapticsEnabled,
                  onToggleSwipeVideos = viewModel::setSwipeToNextVideo,
                  onToggleDefaultGridView = viewModel::setGridView,
                  onToggleShowItemBadges = viewModel::setShowItemBadges,
                  onToggleAutoPlayVideos = viewModel::setAutoPlayVideos,
                  onSetDialerTriggerMode = viewModel::setDialerTriggerMode,
                  onSetSecretDialerCode = viewModel::setSecretDialerCode,
                  onToggleFacedownLock = { enabled ->
                    if (enabled && !facedownDetector.isAvailable()) {
                      Toast.makeText(
                          this@MainActivity,
                          "Accelerometer sensor is not available on this device.",
                          Toast.LENGTH_SHORT,
                        )
                        .show()
                    } else {
                      viewModel.setFacedownLockEnabled(enabled)
                    }
                  },
                  onToggleShakeToLock = { enabled ->
                    if (enabled && !shakeDetector.isAvailable()) {
                      Toast.makeText(
                          this@MainActivity,
                          "Accelerometer sensor is not available on this device.",
                          Toast.LENGTH_SHORT,
                        )
                        .show()
                    } else {
                      viewModel.setShakeToLockEnabled(enabled)
                    }
                  },
                  onToggleBreakInAlerts = viewModel::setBreakInAlertsEnabled,
                  onBreakInAlertsChanged = viewModel::refreshBreakInAlertCount,
                  onToggleFingerprintUnlock = ::handleFingerprintToggle,
                  onSetThemeMode = viewModel::setThemeMode,
                  onSetAppLockMode = viewModel::setAppLockMode,
                  onSetAppLockEnabled = { enabled ->
                    if (enabled && !AppLockService.hasUsageAccess(this@MainActivity)) {
                      Toast.makeText(
                          this@MainActivity,
                          getString(R.string.app_lock_usage_required_toast),
                          Toast.LENGTH_LONG,
                        )
                        .show()
                    } else {
                      viewModel.setAppLockEnabled(enabled)
                      if (enabled) {
                        AppLockService.startIfNeeded(this@MainActivity)
                      } else {
                        AppLockService.stop(this@MainActivity)
                      }
                    }
                  },
                  onToggleLockedApp = viewModel::toggleLockedApp,
                  onToggleRemoveTaskOnBackground = viewModel::setRemoveTaskOnBackground,
                  onExternalLaunch = viewModel::markExternalActivityLaunch,
                )
              }
            }
          }
        }
      }
    }
  }

  override fun onResume() {
    super.onResume()
    viewModel.onAppResumed()
  }

  override fun onStop() {
    super.onStop()
    if (isChangingConfigurations) return
    val shouldRemoveTask = viewModel.onAppBackgrounded()
    if (shouldRemoveTask && viewModel.uiState.value.removeTaskOnBackground && !isFinishing) {
      finishAndRemoveTask()
    }
  }

  private fun handleFingerprintToggle(enabled: Boolean) {
    if (!enabled) {
      viewModel.setFingerprintUnlockEnabled(false)
      return
    }
    when (val availability = BiometricAuthHelper.checkAvailability(this)) {
      is BiometricAuthHelper.Availability.Unavailable -> {
        Toast.makeText(this, availability.message, Toast.LENGTH_LONG).show()
      }
      BiometricAuthHelper.Availability.Available -> {
        viewModel.markExternalActivityLaunch()
        BiometricAuthHelper.prompt(
          activity = this,
          title = getString(R.string.biometric_prompt_title),
          subtitle = getString(R.string.biometric_prompt_subtitle),
          negativeButtonText = getString(R.string.action_cancel),
          onSuccess = { viewModel.setFingerprintUnlockEnabled(true) },
          onError = { msg -> Toast.makeText(this, msg, Toast.LENGTH_SHORT).show() },
        )
      }
    }
  }

  private fun promptFingerprintUnlock() {
    when (val availability = BiometricAuthHelper.checkAvailability(this)) {
      is BiometricAuthHelper.Availability.Unavailable -> {
        Toast.makeText(this, availability.message, Toast.LENGTH_LONG).show()
      }
      BiometricAuthHelper.Availability.Available -> {
        viewModel.markExternalActivityLaunch()
        BiometricAuthHelper.prompt(
          activity = this,
          title = getString(R.string.biometric_prompt_title),
          subtitle = getString(R.string.biometric_prompt_subtitle),
          negativeButtonText = getString(R.string.biometric_prompt_cancel),
          onSuccess = { viewModel.unlockWithBiometric() },
          onError = { msg -> Toast.makeText(this, msg, Toast.LENGTH_SHORT).show() },
        )
      }
    }
  }

  private fun launchSystemDialer(number: String) {
    val trimmed = number.trim()
    if (trimmed.isEmpty()) return

    // Local device MMI codes (e.g. *#06# or *#*#...#*#*) are handled only by the system Phone app
    if (isLocalMmiCode(trimmed)) {
      openSystemDialer(trimmed)
      return
    }

    val hasCallPermission =
      ContextCompat.checkSelfPermission(this, Manifest.permission.CALL_PHONE) ==
        PackageManager.PERMISSION_GRANTED
    if (hasCallPermission) {
      startDirectCall(trimmed)
    } else {
      pendingCallNumber = trimmed
      viewModel.markExternalActivityLaunch()
      callPermissionLauncher.launch(Manifest.permission.CALL_PHONE)
    }
  }

  private fun startDirectCall(number: String) {
    try {
      viewModel.markExternalActivityLaunch()
      val uri = Uri.parse("tel:${Uri.encode(number, "*+")}")
      startActivity(Intent(Intent.ACTION_CALL, uri))
    } catch (_: Exception) {
      openSystemDialer(number)
    }
  }

  private fun openSystemDialer(number: String) {
    try {
      viewModel.markExternalActivityLaunch()
      val uri = Uri.parse("tel:${Uri.encode(number, "*+")}")
      startActivity(Intent(Intent.ACTION_DIAL, uri))
    } catch (_: Exception) {
      Toast.makeText(this, "No phone app available", Toast.LENGTH_SHORT).show()
    }
  }

  private fun isLocalMmiCode(code: String): Boolean =
    code == "*#06#" || (code.startsWith("*#*#") && code.endsWith("#*#*"))
}
