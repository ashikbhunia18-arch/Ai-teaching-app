package com.example.ui

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Functions
import androidx.compose.material.icons.rounded.HistoryEdu
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.AppUiLanguage
import com.example.domain.CuratedPrompt
import com.example.domain.DefaultCuratedPrompts
import com.example.domain.GradeLevel
import com.example.domain.LanguageMode
import com.example.domain.PopularCustomLanguageSuggestions
import com.example.domain.SubjectTopic
import com.example.domain.TeacherVoice
import com.example.domain.TutorMessage
import com.example.ui.components.StickyMiniAudioPlayer
import com.example.ui.components.TeacherBoardView

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TutorScreen(
    viewModel: TutorViewModel,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val strings = appStringsFor(uiState.settings.appUiLanguage)

    if (uiState.selectedTab == TutorTab.TOPICS_NOTES) {
        BackHandler {
            viewModel.selectTab(TutorTab.CLASS_BOARD)
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            val bitmap = decodeBitmapFromUri(context, uri)
            viewModel.onImageAttached(bitmap)
        }
    }

    val activeAudioMessage = uiState.playbackState.activeMessageId?.let { activeId ->
        uiState.messages.firstOrNull { it.id == activeId }
    }
    val showStickyAudioBar = activeAudioMessage != null && uiState.selectedTab == TutorTab.TOPICS_NOTES

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            Column(modifier = Modifier.fillMaxWidth()) {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    ),
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_teacher_avatar_1797152223745),
                                contentDescription = "Pathshala AI",
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape),
                                contentScale = ContentScale.Crop
                            )
                            Column {
                                Text(
                                    text = stringResource(R.string.app_name),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "${strings.gradeLabel(uiState.settings.gradeLevel)} • ${uiState.settings.activeTeachingLanguageLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    },
                    actions = {
                        // Quick Language Pill right on the top bar
                        Surface(
                            onClick = { viewModel.openSettingsSheet() },
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                            modifier = Modifier
                                .padding(end = 4.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("quick_language_pill")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Translate,
                                    contentDescription = strings.settingsTitle,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = uiState.settings.activeTeachingLanguageLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        IconButton(
                            onClick = { viewModel.openSettingsSheet() },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("voice_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = strings.settingsTitle,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                )

                // Clean Classroom Tab Switcher
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    SingleChoiceSegmentedButtonRow(
                        modifier = Modifier
                            .widthIn(max = 680.dp)
                            .fillMaxWidth()
                    ) {
                        SegmentedButton(
                            selected = uiState.selectedTab == TutorTab.CLASS_BOARD,
                            onClick = { viewModel.selectTab(TutorTab.CLASS_BOARD) },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                            icon = {
                                Icon(
                                    imageVector = Icons.Rounded.School,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            modifier = Modifier.testTag("tab_class_board")
                        ) {
                            Text(strings.tabClassBoard, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        SegmentedButton(
                            selected = uiState.selectedTab == TutorTab.TOPICS_NOTES,
                            onClick = { viewModel.selectTab(TutorTab.TOPICS_NOTES) },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                            icon = {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            modifier = Modifier.testTag("tab_topics_notes")
                        ) {
                            val notesSuffix = if (uiState.messages.isNotEmpty()) {
                                " (${uiState.messages.size})"
                            } else {
                                ""
                            }
                            Text(
                                "${strings.tabTopicsNotes}$notesSuffix",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        },
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
            ) {
                if (showStickyAudioBar && activeAudioMessage != null) {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        StickyMiniAudioPlayer(
                            activeMessage = activeAudioMessage,
                            playbackState = uiState.playbackState,
                            strings = strings,
                            onPlayPause = { viewModel.onPlayPauseClicked(activeAudioMessage.id) },
                            onStop = { viewModel.stopAudio() },
                            modifier = Modifier.widthIn(max = 720.dp)
                        )
                    }
                }

                ComposerBar(
                    draft = uiState.draftQuestion,
                    attachedImage = uiState.attachedImage,
                    isSubmitting = uiState.isSubmitting,
                    strings = strings,
                    onDraftChange = viewModel::onDraftQuestionChange,
                    onAttachPhoto = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onRemovePhoto = { viewModel.onImageAttached(null) },
                    onSend = { viewModel.askQuestion() }
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            when (uiState.selectedTab) {
                TutorTab.CLASS_BOARD -> {
                    val activeLesson = uiState.activeLesson
                    if (activeLesson == null) {
                        ClassroomStartView(
                            selectedSubject = uiState.settings.subjectTopic,
                            selectedLevel = uiState.settings.gradeLevel,
                            selectedLanguage = uiState.settings.languageMode,
                            customLanguageDraft = uiState.customLanguageDraft,
                            strings = strings,
                            onSelectSubject = viewModel::selectSubjectTopic,
                            onSelectLevel = viewModel::selectGradeLevel,
                            onSelectLanguage = viewModel::selectLanguageMode,
                            onCustomLanguageDraftChange = viewModel::onCustomLanguageDraftChange,
                            onApplyCustomLanguage = viewModel::applyCustomLanguage,
                            onSelectCuratedPrompt = { prompt ->
                                viewModel.askQuestion(
                                    overridePrompt = prompt.promptText,
                                    overrideLanguage = prompt.suggestedLanguage,
                                    overrideSubject = prompt.subject
                                )
                            },
                            modifier = Modifier
                                .widthIn(max = 720.dp)
                                .fillMaxSize()
                        )
                    } else {
                        val idx = uiState.messages.indexOfFirst { it.id == activeLesson.id }
                            .coerceAtLeast(0)
                        Column(
                            modifier = Modifier
                                .widthIn(max = 720.dp)
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            TeacherBoardView(
                                message = activeLesson,
                                lessonIndex = idx,
                                totalLessons = uiState.messages.size,
                                playbackState = uiState.playbackState,
                                streamingChars = if (activeLesson.isAnswerStreaming) uiState.streamingChars else 0,
                                isSubmitting = uiState.isSubmitting,
                                strings = strings,
                                onRetryAnswer = { viewModel.retryAnswer(activeLesson.id) },
                                onPlayPauseAudio = { viewModel.onPlayPauseClicked(activeLesson.id) },
                                onSeekAudio = { pos -> viewModel.seekAudio(pos) },
                                onCycleSpeed = { viewModel.cyclePlaybackSpeed() },
                                onRetryGeminiVoice = { viewModel.synthesizeAndPlay(activeLesson.id) },
                                onUseDeviceVoice = { viewModel.useDeviceVoiceFallback(activeLesson.id) },
                                onFollowUp = { followUp -> viewModel.askFollowUp(followUp) },
                                onOpenHistory = { viewModel.selectTab(TutorTab.TOPICS_NOTES) }
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                        }
                    }
                }

                TutorTab.TOPICS_NOTES -> {
                    TopicsAndNotesView(
                        messages = uiState.messages,
                        activeLessonId = uiState.activeLesson?.id,
                        selectedSubject = uiState.settings.subjectTopic,
                        strings = strings,
                        onSelectSubject = viewModel::selectSubjectTopic,
                        onOpenLesson = viewModel::openLessonOnBoard,
                        onClearHistory = viewModel::clearSession,
                        onSelectCuratedPrompt = { prompt ->
                            viewModel.askQuestion(
                                overridePrompt = prompt.promptText,
                                overrideLanguage = prompt.suggestedLanguage,
                                overrideSubject = prompt.subject
                            )
                        },
                        modifier = Modifier
                            .widthIn(max = 720.dp)
                            .fillMaxSize()
                    )
                }
            }
        }
    }

    if (uiState.isSettingsSheetOpen) {
        ModalBottomSheet(
            onDismissRequest = { viewModel.closeSettingsSheet() },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            VoiceAndLanguageSettingsSheet(
                selectedAppLanguage = uiState.settings.appUiLanguage,
                selectedLanguage = uiState.settings.languageMode,
                customLanguageDraft = uiState.customLanguageDraft,
                selectedLevel = uiState.settings.gradeLevel,
                selectedVoice = uiState.settings.teacherVoice,
                autoSpeak = uiState.settings.autoSpeak,
                strings = strings,
                onSelectAppLanguage = viewModel::selectAppUiLanguage,
                onSelectLanguage = viewModel::selectLanguageMode,
                onCustomLanguageDraftChange = viewModel::onCustomLanguageDraftChange,
                onApplyCustomLanguage = viewModel::applyCustomLanguage,
                onSelectLevel = viewModel::selectGradeLevel,
                onSelectVoice = viewModel::selectTeacherVoice,
                onAutoSpeakChange = viewModel::setAutoSpeak
            )
        }
    }
}

@Composable
private fun ClassroomStartView(
    selectedSubject: SubjectTopic,
    selectedLevel: GradeLevel,
    selectedLanguage: LanguageMode,
    customLanguageDraft: String,
    strings: AppStrings,
    onSelectSubject: (SubjectTopic) -> Unit,
    onSelectLevel: (GradeLevel) -> Unit,
    onSelectLanguage: (LanguageMode) -> Unit,
    onCustomLanguageDraftChange: (String) -> Unit,
    onApplyCustomLanguage: (String) -> Unit,
    onSelectCuratedPrompt: (CuratedPrompt) -> Unit,
    modifier: Modifier = Modifier
) {
    val filteredPrompts = DefaultCuratedPrompts.filter {
        selectedSubject == SubjectTopic.ALL || it.subject == selectedSubject
    }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Compact Warm Teacher Intro Card
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                tonalElevation = 1.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_teacher_avatar_1797152223745),
                        contentDescription = "Pathshala Teacher",
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape),
                        contentScale = ContentScale.Crop
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = strings.greetingTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = strings.greetingSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Subject & Language Selection (including Custom Language)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = strings.subjectAndLanguageHeading,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SubjectTopic.entries.forEach { subject ->
                        FilterChip(
                            selected = selectedSubject == subject,
                            onClick = { onSelectSubject(subject) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("subject_chip_${subject.name}"),
                            label = { Text(strings.subjectLabel(subject)) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LanguageMode.entries.forEach { mode ->
                        val chipLabel = if (mode == LanguageMode.CUSTOM && customLanguageDraft.isNotBlank() && selectedLanguage == LanguageMode.CUSTOM) {
                            customLanguageDraft.trim()
                        } else {
                            mode.shortLabel
                        }
                        FilterChip(
                            selected = selectedLanguage == mode,
                            onClick = { onSelectLanguage(mode) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("language_chip_${mode.name}"),
                            label = { Text(chipLabel) },
                            leadingIcon = if (selectedLanguage == mode) {
                                {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            } else null,
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        )
                    }
                }

                // Inline Custom Language Input when "Custom" is selected
                AnimatedVisibility(visible = selectedLanguage == LanguageMode.CUSTOM) {
                    CustomLanguageInputBox(
                        draft = customLanguageDraft,
                        strings = strings,
                        onDraftChange = onCustomLanguageDraftChange,
                        onApply = onApplyCustomLanguage
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GradeLevel.entries.forEach { level ->
                        FilterChip(
                            selected = selectedLevel == level,
                            onClick = { onSelectLevel(level) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("level_chip_${level.name}"),
                            label = { Text(strings.gradeLabel(level)) }
                        )
                    }
                }
            }
        }

        item {
            Text(
                text = strings.popularLessonsHeading,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
        }

        items(filteredPrompts) { prompt ->
            CuratedPromptCard(
                prompt = prompt,
                onClick = { onSelectCuratedPrompt(prompt) }
            )
        }
    }
}

@Composable
private fun CustomLanguageInputBox(
    draft: String,
    strings: AppStrings,
    onDraftChange: (String) -> Unit,
    onApply: (String) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = strings.customLanguageLabel,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = onDraftChange,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("custom_language_input"),
                    placeholder = {
                        Text(
                            text = strings.customLanguagePlaceholder,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { onApply(draft) })
                )
                FilledTonalButton(
                    onClick = { onApply(draft) },
                    enabled = draft.isNotBlank(),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("apply_custom_language_button")
                ) {
                    Text(strings.applyLanguage)
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PopularCustomLanguageSuggestions.forEach { suggestion ->
                    AssistChip(
                        onClick = {
                            onDraftChange(suggestion)
                            onApply(suggestion)
                        },
                        label = { Text(suggestion) },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    )
                }
            }
        }
    }
}

@Composable
private fun TopicsAndNotesView(
    messages: List<TutorMessage>,
    activeLessonId: String?,
    selectedSubject: SubjectTopic,
    strings: AppStrings,
    onSelectSubject: (SubjectTopic) -> Unit,
    onOpenLesson: (String) -> Unit,
    onClearHistory: () -> Unit,
    onSelectCuratedPrompt: (CuratedPrompt) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (messages.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.HistoryEdu,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = strings.sessionNotesHeading,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    TextButton(
                        onClick = onClearHistory,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("clear_session_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(strings.clearButton)
                    }
                }
            }

            items(
                items = messages.reversed(),
                key = { it.id }
            ) { msg ->
                val isCurrent = msg.id == activeLessonId
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onOpenLesson(msg.id) }
                        .testTag("history_item_${msg.id}"),
                    shape = RoundedCornerShape(16.dp),
                    color = if (isCurrent) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
                    border = BorderStroke(
                        1.dp,
                        if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = msg.topicTitle.ifBlank { msg.questionText },
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = msg.questionText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${strings.subjectLabel(msg.subject)} • ${msg.languageMode.labelWithCustom(msg.customLanguageName)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }
        }

        item {
            Text(
                text = strings.practiceTopicsHeading,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SubjectTopic.entries.forEach { subject ->
                    FilterChip(
                        selected = selectedSubject == subject,
                        onClick = { onSelectSubject(subject) },
                        label = { Text(strings.subjectLabel(subject)) },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    )
                }
            }
        }

        val filtered = DefaultCuratedPrompts.filter {
            selectedSubject == SubjectTopic.ALL || it.subject == selectedSubject
        }
        items(filtered) { prompt ->
            CuratedPromptCard(
                prompt = prompt,
                onClick = { onSelectCuratedPrompt(prompt) }
            )
        }
    }
}

@Composable
private fun CuratedPromptCard(
    prompt: CuratedPrompt,
    onClick: () -> Unit
) {
    val icon = when (prompt.subject) {
        SubjectTopic.CHEMISTRY -> Icons.Rounded.Science
        SubjectTopic.PHYSICS -> Icons.Rounded.Calculate
        else -> Icons.Rounded.Functions
    }
    val containerColor = when (prompt.subject) {
        SubjectTopic.CHEMISTRY -> MaterialTheme.colorScheme.tertiaryContainer
        SubjectTopic.PHYSICS -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.secondaryContainer
    }
    val tintColor = when (prompt.subject) {
        SubjectTopic.CHEMISTRY -> MaterialTheme.colorScheme.tertiary
        SubjectTopic.PHYSICS -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.secondary
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("curated_prompt_${prompt.suggestedLanguage.name}"),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = containerColor,
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = tintColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = prompt.label,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = prompt.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ComposerBar(
    draft: String,
    attachedImage: Bitmap?,
    isSubmitting: Boolean,
    strings: AppStrings,
    onDraftChange: (String) -> Unit,
    onAttachPhoto: () -> Unit,
    onRemovePhoto: () -> Unit,
    onSend: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 4.dp,
        shadowElevation = 6.dp
    ) {
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (attachedImage != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Image(
                            bitmap = attachedImage.asImageBitmap(),
                            contentDescription = "Attached problem preview",
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(10.dp)),
                            contentScale = ContentScale.Crop
                        )
                        Text(
                            text = strings.photoAttached,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = onRemovePhoto,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("remove_photo_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.remove_photo)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IconButton(
                        onClick = onAttachPhoto,
                        enabled = !isSubmitting,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("attach_photo_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AddPhotoAlternate,
                            contentDescription = stringResource(R.string.attach_photo),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }

                    OutlinedTextField(
                        value = draft,
                        onValueChange = onDraftChange,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("question_input"),
                        placeholder = {
                            Text(
                                text = strings.askHint,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        maxLines = 3,
                        shape = RoundedCornerShape(22.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline
                        ),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { onSend() })
                    )

                    val canSend = !isSubmitting && (draft.isNotBlank() || attachedImage != null)
                    Surface(
                        onClick = onSend,
                        enabled = canSend,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("send_question_button"),
                        shape = CircleShape,
                        color = if (canSend) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        contentColor = if (canSend) {
                            MaterialTheme.colorScheme.onSecondary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = stringResource(R.string.send_question),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VoiceAndLanguageSettingsSheet(
    selectedAppLanguage: AppUiLanguage,
    selectedLanguage: LanguageMode,
    customLanguageDraft: String,
    selectedLevel: GradeLevel,
    selectedVoice: TeacherVoice,
    autoSpeak: Boolean,
    strings: AppStrings,
    onSelectAppLanguage: (AppUiLanguage) -> Unit,
    onSelectLanguage: (LanguageMode) -> Unit,
    onCustomLanguageDraftChange: (String) -> Unit,
    onApplyCustomLanguage: (String) -> Unit,
    onSelectLevel: (GradeLevel) -> Unit,
    onSelectVoice: (TeacherVoice) -> Unit,
    onAutoSpeakChange: (Boolean) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = strings.settingsTitle,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.primary
        )

        Text(
            text = strings.appInterfaceLanguageTitle,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AppUiLanguage.entries.forEach { uiLang ->
                FilterChip(
                    selected = selectedAppLanguage == uiLang,
                    onClick = { onSelectAppLanguage(uiLang) },
                    label = { Text(uiLang.label) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("sheet_ui_language_${uiLang.name}")
                )
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        Text(
            text = strings.teachingLanguageTitle,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary
        )
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            LanguageMode.entries.forEach { mode ->
                val isSelected = selectedLanguage == mode
                val displayText = if (mode == LanguageMode.CUSTOM && customLanguageDraft.isNotBlank()) {
                    "${mode.displayLabel} — ${customLanguageDraft.trim()}"
                } else {
                    mode.displayLabel
                }
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onSelectLanguage(mode) }
                        .testTag("sheet_language_${mode.name}"),
                    shape = RoundedCornerShape(14.dp),
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = displayText,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            modifier = Modifier.weight(1f)
                        )
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Selected",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }

        CustomLanguageInputBox(
            draft = customLanguageDraft,
            strings = strings,
            onDraftChange = onCustomLanguageDraftChange,
            onApply = onApplyCustomLanguage
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = strings.autoSpeakTitle,
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = strings.autoSpeakSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = autoSpeak,
                onCheckedChange = onAutoSpeakChange,
                modifier = Modifier.testTag("auto_speak_switch")
            )
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        Text(
            text = strings.classLevelHeading,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GradeLevel.entries.forEach { level ->
                FilterChip(
                    selected = selectedLevel == level,
                    onClick = { onSelectLevel(level) },
                    label = { Text(strings.gradeLabel(level)) },
                    modifier = Modifier.minimumInteractiveComponentSize()
                )
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.RecordVoiceOver,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = strings.teacherVoiceTitle,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            TeacherVoice.entries.forEach { voice ->
                val isSelected = selectedVoice == voice
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onSelectVoice(voice) }
                        .testTag("sheet_voice_${voice.voiceId}"),
                    shape = RoundedCornerShape(14.dp),
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = voice.displayName,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = voice.toneDescription,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Selected",
                                tint = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Suppress("DEPRECATION")
private fun decodeBitmapFromUri(context: android.content.Context, uri: Uri): Bitmap? {
    return try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
                decoder.isMutableRequired = true
            }
        } else {
            MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
        }
    } catch (_: Exception) {
        null
    }
}
