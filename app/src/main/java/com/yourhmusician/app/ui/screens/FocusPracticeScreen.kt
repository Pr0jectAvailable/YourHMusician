package com.yourhmusician.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.yourhmusician.app.content.ChordTimeline
import com.yourhmusician.app.content.PracticeKind
import com.yourhmusician.app.content.StrumDirection
import com.yourhmusician.app.content.StudioContent
import com.yourhmusician.app.ui.AppScreen
import com.yourhmusician.app.ui.PracticeMode
import com.yourhmusician.app.ui.PracticePhase
import com.yourhmusician.app.ui.StudioViewModel
import com.yourhmusician.app.ui.components.DiagramToken
import com.yourhmusician.app.ui.components.TrackViewport
import com.yourhmusician.app.ui.theme.YColors

private data class FeedbackCopy(val title: String, val detail: String? = null, val tone: FeedbackTone)

@Composable
fun FocusPracticeScreen(
    vm: StudioViewModel,
    compact: Boolean,
    onTogglePlay: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val item = vm.activeItem ?: return
    val ui = vm.practiceUi
    // Independent of scale/pickingScale: only spacing along the horizontal beat axis changes.
    var trackZoom by rememberSaveable(item.id) { mutableFloatStateOf(1f) }
    val exercise = item.exercise
    val guided = item.kind == PracticeKind.Guided
    val rolling = item.isSong || item.id == "lesson-05"
    val sheetSong = item.isSong || rolling
    val showRoad = item.isSong || rolling
    val elapsed = ui.elapsedBeats
    val timelineBeat = elapsed.coerceAtLeast(0f).coerceAtMost(exercise.totalBeats)
    val progression = item.progression

    val chordTransitions = remember(item.id) { ChordTimeline.transitions(item) }
    // One continuous timeline for the whole exercise. Nothing is reset at a chord or bar change.
    val tokens = remember(item.id) {
        exercise.events.mapNotNull { event ->
            if (guided) {
                if (event.strum == null) null
                else DiagramToken(
                    label = if (event.strum == StrumDirection.Up) "↑" else "↓",
                    lane = 2.5f,
                    chord = event.chordName,
                    beat = event.beat,
                )
            } else if (event.midi != null) {
                DiagramToken(
                    label = event.finger ?: "•",
                    lane = event.lane.toFloat(),
                    chord = event.chordName,
                    beat = event.beat,
                )
            } else null
        }.sortedBy { it.beat }
    }

    val chordGuide = ChordTimeline.guide(item, timelineBeat)
    val chordSpec = StudioContent.chords[chordGuide.current] ?: StudioContent.chords.getValue("Am")
    val upcomingChordSpec = chordGuide.upcoming?.let { StudioContent.chords[it] }
    val currentChordForRoad = chordGuide.progressionIndex

    val feedback = feedbackCopy(vm, guided)
    val scrubbingEnabled = ui.phase == PracticePhase.Idle || ui.phase == PracticePhase.Paused
    val onTrackZoom: (Float) -> Unit = { trackZoom = TrackViewport.clampZoom(it) }
    val playing = ui.phase == PracticePhase.Running || ui.phase == PracticePhase.CountIn || ui.phase == PracticePhase.Preparing
    val playDescription = when {
        ui.phase == PracticePhase.Paused -> "Продолжить занятие"
        playing -> "Поставить на паузу"
        ui.mode == PracticeMode.Listen -> "Прослушать композицию"
        guided -> "Играть под аккомпанемент"
        else -> "Начать занятие с микрофоном"
    }
    val onSelectMode: (PracticeMode) -> Unit = { mode ->
        if (mode != ui.mode) vm.setPracticeMode(mode)
    }

    if (compact) {
        BoxWithConstraints(modifier = modifier.focusPadding(compact = true)) {
            // Card fills the height between the top bar/road and the transport row.
            // Fixed overhead: top bar 32 + optional road 28 + sheet top gap 5 +
            // sheet vertical padding 16 + bottom controls 64.
            val fixedOverhead = if (showRoad) 145f else 117f
            val pickingScale = ((maxHeight.value - fixedOverhead) / 200f).coerceIn(0.72f, 1.40f)
            val narrow = maxWidth < 760.dp
            val modeSwitchWidth = if (narrow) 174.dp else 194.dp
            val transportWidth = if (narrow) 254.dp else 288.dp
            val bottomGap = if (narrow) 6.dp else 8.dp

            Column(Modifier.fillMaxSize()) {
                FocusTopBar(
                    compact = true,
                    backDescription = if (item.isSong) "Вернуться к песням" else "Вернуться на главную",
                    doneDescription = "Завершить и посмотреть результат",
                    onBack = { vm.navigate(if (item.isSong) AppScreen.Songs else AppScreen.Home) },
                    onRestart = vm::restartPractice,
                    onDone = vm::finishPracticeEarly,
                    meta = {
                        if (item.isSong) SongMeta(compact = true, title = item.shortTitle)
                        else TrainingMeta(compact = true, lessonNumber = item.lessonNumber)
                    },
                )
                if (showRoad) SongRoad(compact = true, progression = progression, currentIndex = currentChordForRoad)
                FocusSheet(
                    chord = chordSpec,
                    upcomingChord = upcomingChordSpec,
                    tokens = tokens,
                    currentBeat = elapsed,
                    patternTitle = exercise.patternTitle,
                    guided = guided,
                    compact = true,
                    song = sheetSong,
                    modifier = Modifier.padding(top = 5.dp),
                    pickingScale = pickingScale,
                    grades = ui.tokenGrades,
                    transitions = chordTransitions,
                    zoom = trackZoom,
                    totalBeats = exercise.totalBeats,
                    scrubbingEnabled = scrubbingEnabled,
                    onZoomChange = onTrackZoom,
                    onScrubPreview = vm::previewSeek,
                    onScrubCommit = vm::commitSeek,
                    onScrubCancel = vm::previewSeek,
                )
                Spacer(Modifier.weight(1f))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(bottomGap),
                ) {
                    PracticeFeedback(
                        title = feedback.title,
                        detail = feedback.detail,
                        tone = feedback.tone,
                        compact = true,
                        modifier = Modifier.weight(1f),
                    )
                    PracticeModeSwitch(
                        mode = ui.mode,
                        compact = true,
                        onSelect = onSelectMode,
                        modifier = Modifier.width(modeSwitchWidth),
                    )
                    FocusTransport(
                        bpm = ui.bpm,
                        compact = true,
                        playing = playing,
                        metroOn = ui.metroOn,
                        onTogglePlay = onTogglePlay,
                        onToggleMetro = vm::toggleMetronome,
                        onTempoDown = { vm.changeTempo(-item.bpmStep) },
                        onTempoUp = { vm.changeTempo(item.bpmStep) },
                        playDescription = playDescription,
                        layoutWidth = transportWidth,
                    )
                }
            }
        }
    } else {
        Column(modifier.focusPadding(compact = false)) {
            FocusTopBar(
                compact = false,
                backDescription = if (item.isSong) "Вернуться к песням" else "Вернуться на главную",
                doneDescription = "Завершить и посмотреть результат",
                onBack = { vm.navigate(if (item.isSong) AppScreen.Songs else AppScreen.Home) },
                onRestart = vm::restartPractice,
                onDone = vm::finishPracticeEarly,
                meta = {
                    if (item.isSong) SongMeta(compact = false, title = item.shortTitle)
                    else TrainingMeta(compact = false, lessonNumber = item.lessonNumber)
                },
            )
            if (showRoad) SongRoad(compact = false, progression = progression, currentIndex = currentChordForRoad)
            Box(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                PracticeModeSwitch(
                    mode = ui.mode,
                    compact = false,
                    onSelect = onSelectMode,
                    modifier = Modifier.widthIn(max = 330.dp),
                )
            }
            Spacer(Modifier.weight(1f))
            FocusSheet(
                chord = chordSpec,
                upcomingChord = upcomingChordSpec,
                tokens = tokens,
                currentBeat = elapsed,
                patternTitle = exercise.patternTitle,
                guided = guided,
                compact = false,
                song = sheetSong,
                grades = ui.tokenGrades,
                transitions = chordTransitions,
                zoom = trackZoom,
                totalBeats = exercise.totalBeats,
                scrubbingEnabled = scrubbingEnabled,
                onZoomChange = onTrackZoom,
                onScrubPreview = vm::previewSeek,
                onScrubCommit = vm::commitSeek,
                onScrubCancel = vm::previewSeek,
            )
            Spacer(Modifier.weight(1f))
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                PracticeFeedback(
                    title = feedback.title,
                    detail = feedback.detail,
                    tone = feedback.tone,
                    compact = false,
                    modifier = Modifier.fillMaxWidth(),
                )
                FocusTransport(
                    bpm = ui.bpm,
                    compact = false,
                    playing = playing,
                    metroOn = ui.metroOn,
                    onTogglePlay = onTogglePlay,
                    onToggleMetro = vm::toggleMetronome,
                    onTempoDown = { vm.changeTempo(-item.bpmStep) },
                    onTempoUp = { vm.changeTempo(item.bpmStep) },
                    playDescription = playDescription,
                )
            }
        }
    }
}

private fun feedbackCopy(vm: StudioViewModel, guided: Boolean): FeedbackCopy {
    val ui = vm.practiceUi
    return when (ui.phase) {
        PracticePhase.Preparing -> FeedbackCopy("Готовим звук", tone = FeedbackTone.Neutral)
        PracticePhase.CountIn -> FeedbackCopy("Приготовьтесь", tone = FeedbackTone.Positive)
        PracticePhase.Paused -> if (ui.uncreditedBySeek) {
            FeedbackCopy("Пауза · без зачёта", tone = FeedbackTone.Attention)
        } else {
            FeedbackCopy("Пауза", tone = FeedbackTone.Attention)
        }
        PracticePhase.Running -> if (ui.uncreditedBySeek) {
            FeedbackCopy("Без зачёта", tone = FeedbackTone.Attention)
        } else {
            FeedbackCopy(
                title = when {
                    ui.mode == PracticeMode.Listen -> "Звучит эталон"
                    guided -> "Играйте вместе"
                    else -> "Слушаю игру"
                },
                tone = FeedbackTone.Positive,
            )
        }
        else -> when {
            ui.message != null -> FeedbackCopy("Нужно внимание", ui.message, FeedbackTone.Attention)
            ui.completedPreview -> FeedbackCopy("Композиция прослушана", tone = FeedbackTone.Positive)
            ui.uncreditedBySeek -> FeedbackCopy("Старт · без зачёта", tone = FeedbackTone.Attention)
            ui.mode == PracticeMode.Listen -> FeedbackCopy("Слушать", tone = FeedbackTone.Neutral)
            else -> FeedbackCopy("Играть", tone = FeedbackTone.Neutral)
        }
    }
}

@Composable
internal fun Modifier.focusPadding(compact: Boolean): Modifier {
    return this
        .fillMaxSize()
        .background(YColors.Bg)
        .windowInsetsPadding(WindowInsets.displayCutout)
        .padding(
            start = if (compact) 16.dp else 14.dp,
            end = if (compact) 16.dp else 14.dp,
            top = if (compact) 8.dp else 12.dp,
            bottom = if (compact) 6.dp else 20.dp,
        )
}
