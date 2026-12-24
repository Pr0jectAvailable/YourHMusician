package com.yourhmusician.app.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.yourhmusician.app.ui.StudioViewModel

@Composable
fun LessonScreen(
    vm: StudioViewModel,
    compact: Boolean,
    onTogglePlay: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FocusPracticeScreen(vm = vm, compact = compact, onTogglePlay = onTogglePlay, modifier = modifier)
}
