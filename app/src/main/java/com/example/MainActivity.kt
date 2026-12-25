package com.example

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.AppScreen
import com.example.ui.DialCallResult
import com.example.ui.UiEvent
import com.example.ui.VaultViewModel
import com.example.ui.dialer.DialerScreen
import com.example.ui.theme.DialerVaultTheme
import com.example.ui.vault.VaultScaffold
import kotlinx.coroutines.flow.collectLatest

class MainActivity : ComponentActivity() {
  private val viewModel: VaultViewModel by viewModels()

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()

    setContent {
      DialerVaultTheme {
        val state by viewModel.uiState.collectAsStateWithLifecycle()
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

        // Zero-permission Android Photo Picker for importing photos and videos
        val mediaPickerLauncher =
          rememberLauncherForActivityResult(
            contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 25)
          ) { uris ->
            if (uris.isNotEmpty()) {
              viewModel.importMedia(uris)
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
                  onSelectTab = viewModel::selectVaultTab,
                  onLockVault = viewModel::lockVault,
                  onImportClick = {
                    viewModel.markExternalActivityLaunch()
                    mediaPickerLauncher.launch(
                      PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                    )
                  },
                  onSelectFilter = viewModel::selectMediaFilter,
                  onSelectSuperCategory = viewModel::selectSuperCategory,
                  onCreateSuperCategory = viewModel::createSuperCategory,
                  onRenameSuperCategory = viewModel::renameSuperCategory,
                  onDeleteSuperCategory = viewModel::deleteSuperCategory,
                  onOpenCategory = viewModel::openCategory,
                  onCreateAlbum = viewModel::createAlbum,
                  onRenameAlbum = viewModel::renameAlbum,
                  onMoveAlbumToSuperCategory = viewModel::moveAlbumToSuperCategory,
                  onDeleteAlbum = viewModel::deleteAlbum,
                  onToggleGridView = viewModel::toggleGridView,
                  onOpenMedia = viewModel::openMediaViewer,
                  onCloseViewer = viewModel::closeMediaViewer,
                  onToggleSelection = viewModel::toggleMediaSelection,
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
                  onClearDecoyPin = viewModel::clearDecoyPin,
                  onSetSecurityQuestion = viewModel::setSecurityQuestion,
                  onDismissPostSetupPrompt = viewModel::dismissPostSetupRecoveryPrompt,
                  onToggleBlockScreenshots = viewModel::setBlockScreenshots,
                  onToggleAutoLock = viewModel::setAutoLockOnBackground,
                  onToggleHaptics = viewModel::setHapticsEnabled,
                )
              }
            }
          }
        }
      }
    }
  }

  override fun onStop() {
    super.onStop()
    viewModel.onAppBackgrounded()
  }

  private fun launchSystemDialer(number: String) {
    try {
      viewModel.markExternalActivityLaunch()
      val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(number)}"))
      startActivity(intent)
    } catch (_: Exception) {
      Toast.makeText(this, "No phone app available", Toast.LENGTH_SHORT).show()
    }
  }
}
