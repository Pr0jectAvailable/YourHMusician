@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.yourhmusician.app.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yourhmusician.app.content.Song
import com.yourhmusician.app.content.StudioContent
import com.yourhmusician.app.ui.StudioViewModel
import com.yourhmusician.app.ui.components.AppIcon
import com.yourhmusician.app.ui.components.Pressable
import com.yourhmusician.app.ui.components.SongArtwork
import com.yourhmusician.app.ui.components.Topline
import com.yourhmusician.app.ui.components.mainContentPadding
import com.yourhmusician.app.ui.icons.AppIcons
import com.yourhmusician.app.ui.theme.YColors
import com.yourhmusician.app.ui.theme.YFonts

@Composable
fun SongsScreen(vm: StudioViewModel, isLandscape: Boolean, modifier: Modifier = Modifier) {
    val songs = vm.visibleSongs()
    if (isLandscape) {
        BoxWithConstraints(modifier.mainContentPadding(true)) {
            val leftWidth = (maxWidth * 0.373f).coerceIn(260.dp, 320.dp)
            Column(Modifier.fillMaxSize()) {
                Topline(onAvatarClick = vm::openSettings, compact = true, avatarLabel = vm.avatarLetter())
                Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(25.dp)) {
                    Column(Modifier.width(leftWidth).fillMaxHeight().verticalScroll(rememberScrollState()).padding(top = 8.dp, bottom = 12.dp)) {
                        LibraryHeading(compact = true)
                        SearchField(query = vm.searchQuery, onQueryChange = vm::updateSearchQuery, compact = true, modifier = Modifier.padding(top = 8.dp))
                        Chips(vm, compact = true, modifier = Modifier.padding(top = 8.dp))
                        RecommendationCard(song = vm.recommendedSong(), compact = true, onPlay = { vm.openSong(vm.recommendedSong().id) }, modifier = Modifier.padding(top = 8.dp))
                    }
                    Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(bottom = 12.dp)) {
                        LibraryListHeader(hardFirst = vm.songsHardFirst, onToggleSort = vm::toggleSongsSort, modifier = Modifier.padding(top = 14.dp))
                        Spacer(Modifier.height(14.dp))
                        SongList(songs = songs, compact = true, onOpenSong = vm::openSong, query = vm.searchQuery)
                    }
                }
            }
        }
    } else {
        Column(modifier.mainContentPadding(false).verticalScroll(rememberScrollState())) {
            Topline(onAvatarClick = vm::openSettings, avatarLabel = vm.avatarLetter())
            LibraryHeading(compact = false)
            SearchField(query = vm.searchQuery, onQueryChange = vm::updateSearchQuery, compact = false, modifier = Modifier.padding(top = 15.dp))
            Chips(vm, compact = false, modifier = Modifier.padding(top = 11.dp))
            RecommendationCard(song = vm.recommendedSong(), compact = false, onPlay = { vm.openSong(vm.recommendedSong().id) }, modifier = Modifier.padding(top = 14.dp))
            LibraryListHeader(hardFirst = vm.songsHardFirst, onToggleSort = vm::toggleSongsSort, modifier = Modifier.padding(top = 16.dp))
            SongList(songs = songs, compact = false, onOpenSong = vm::openSong, query = vm.searchQuery, modifier = Modifier.padding(top = 4.dp))
        }
    }
}

@Composable
private fun LibraryHeading(compact: Boolean) {
    if (compact) {
        Column {
            Text("Библиотека", color = YColors.Muted, fontFamily = YFonts.Manrope, fontWeight = FontWeight.W700, fontSize = 11.sp, lineHeight = 15.sp, letterSpacing = 0.11.sp)
            Text("Песни", modifier = Modifier.padding(top = 4.dp), color = YColors.Ink, fontFamily = YFonts.Literata, fontWeight = FontWeight.W400, fontSize = 28.sp, lineHeight = 31.5.sp, letterSpacing = (-0.616).sp, maxLines = 1)
        }
    } else {
        Row(Modifier.fillMaxWidth().padding(top = 17.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.SpaceBetween) {
            Column {
                Text("Библиотека", color = YColors.Muted, fontFamily = YFonts.Manrope, fontWeight = FontWeight.W700, fontSize = 11.sp, lineHeight = 15.sp, letterSpacing = 0.11.sp)
                Text("Песни", modifier = Modifier.padding(top = 7.dp), color = YColors.Ink, fontFamily = YFonts.Literata, fontWeight = FontWeight.W400, fontSize = 32.sp, lineHeight = 36.sp, letterSpacing = (-0.70).sp, maxLines = 1)
            }
            Text("Оригинальные учебные этюды", modifier = Modifier.padding(bottom = 5.dp).widthIn(max = 150.dp), color = YColors.Muted, fontFamily = YFonts.Manrope, fontWeight = FontWeight.W600, fontSize = 10.sp, lineHeight = 14.5.sp, textAlign = TextAlign.End)
        }
    }
}

@Composable
private fun SearchField(query: String, onQueryChange: (String) -> Unit, compact: Boolean, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(if (compact) 14.dp else 15.dp)
    BasicTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier.fillMaxWidth().height(if (compact) 41.dp else 46.dp),
        singleLine = true,
        textStyle = TextStyle(color = YColors.Ink, fontFamily = YFonts.Manrope, fontWeight = FontWeight.W600, fontSize = 12.sp, lineHeight = 16.sp),
        cursorBrush = SolidColor(YColors.ClayDark),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        decorationBox = { inner ->
            Row(
                modifier = Modifier.fillMaxSize().background(YColors.Surface, shape).border(1.dp, YColors.Line, shape).padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppIcon(AppIcons.Search, contentDescription = null, modifier = Modifier.size(18.dp), tint = YColors.Ink2)
                Spacer(Modifier.width(9.dp))
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) {
                        Text(if (compact) "Поиск по песням" else "Название, техника или аккорд", color = YColors.Muted, fontFamily = YFonts.Manrope, fontWeight = FontWeight.W500, fontSize = 12.sp, lineHeight = 16.sp, maxLines = 1)
                    }
                    inner()
                }
                if (query.isNotEmpty()) {
                    Pressable(onClick = { onQueryChange("") }, modifier = Modifier.size(28.dp), shape = CircleShape, description = "Очистить поиск") {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            AppIcon(AppIcons.Close, contentDescription = null, modifier = Modifier.size(15.dp), tint = YColors.Muted)
                        }
                    }
                }
            }
        },
    )
}

@Composable
private fun Chips(vm: StudioViewModel, compact: Boolean, modifier: Modifier = Modifier) {
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        StudioContent.filters.forEachIndexed { index, label ->
            SongChip(label = label, selected = index == vm.selectedChip, compact = compact, onClick = { vm.selectFilter(index) })
        }
    }
}

@Composable
private fun SongChip(label: String, selected: Boolean, compact: Boolean, onClick: () -> Unit) {
    val background by animateColorAsState(if (selected) YColors.Ink else YColors.Surface.copy(alpha = 0.65f), tween(160, easing = FastOutSlowInEasing), label = "chipBackground")
    val borderColor by animateColorAsState(if (selected) YColors.Ink else Color(0x242D2319), tween(160, easing = FastOutSlowInEasing), label = "chipBorder")
    val textColor by animateColorAsState(if (selected) YColors.ChipSelectedText else YColors.Ink2, tween(160, easing = FastOutSlowInEasing), label = "chipText")
    val shape = RoundedCornerShape(100.dp)
    Pressable(
        onClick = onClick,
        modifier = Modifier.height(if (compact) 29.dp else 32.dp).background(background, shape).border(1.dp, borderColor, shape),
        shape = shape,
        pressScale = 0.96f,
        description = "Фильтр $label",
    ) {
        Box(Modifier.fillMaxHeight().padding(horizontal = if (compact) 11.dp else 10.dp), contentAlignment = Alignment.Center) {
            Text(label, color = textColor, fontFamily = YFonts.Manrope, fontWeight = FontWeight.W600, fontSize = if (compact) 10.3.sp else 11.sp, lineHeight = 14.sp, maxLines = 1)
        }
    }
}

@Composable
private fun RecommendationCard(song: Song, compact: Boolean, onPlay: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(if (compact) 18.dp else 22.dp)
    val item = StudioContent.songAsItem(song)
    Row(
        modifier = modifier.fillMaxWidth().background(YColors.Sage, shape).border(1.dp, Color(0x21405644), shape).padding(
            start = if (compact) 8.dp else 11.dp,
            end = if (compact) 10.dp else 12.dp,
            top = if (compact) 8.dp else 11.dp,
            bottom = if (compact) 8.dp else 11.dp,
        ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 10.dp else 12.dp),
    ) {
        SongArtwork(kind = song.artwork, modifier = Modifier.size(if (compact) 58.dp else 78.dp), cornerRadius = if (compact) 13.dp else 16.dp)
        Column(Modifier.weight(1f)) {
            Text("РЕКОМЕНДАЦИЯ ДЛЯ ВАС", color = YColors.OliveDark, fontFamily = YFonts.Manrope, fontWeight = FontWeight.W800, fontSize = if (compact) 7.4.sp else 8.5.sp, lineHeight = if (compact) 10.sp else 11.sp, letterSpacing = if (compact) 0.675.sp else 0.935.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(song.title, modifier = Modifier.padding(top = if (compact) 2.dp else 3.dp), color = YColors.Ink, fontFamily = YFonts.Literata, fontWeight = FontWeight.W500, fontSize = if (compact) 21.sp else 22.sp, lineHeight = if (compact) 24.sp else 25.3.sp, letterSpacing = (-0.35).sp, maxLines = 2)
            Text("${song.techniqueLabel} · ${song.chordNames.size} аккорда · ${StudioContent.plannedLabel(item, includeCountIn = false)}", modifier = Modifier.padding(top = if (compact) 2.dp else 4.dp), color = YColors.Ink2, fontFamily = YFonts.Manrope, fontWeight = FontWeight.W600, fontSize = if (compact) 9.2.sp else 10.2.sp, lineHeight = if (compact) 13.5.sp else 15.2.sp, maxLines = 2)
        }
        Pressable(
            onClick = onPlay,
            modifier = Modifier.size(if (compact) 31.dp else 36.dp).background(YColors.ClayDark, CircleShape),
            shape = CircleShape,
            pressScale = 0.92f,
            description = "Открыть песню «${song.title}»",
        ) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                AppIcon(AppIcons.Play, contentDescription = null, modifier = Modifier.size(if (compact) 13.dp else 15.dp), tint = YColors.ChipSelectedText)
            }
        }
    }
}

@Composable
private fun LibraryListHeader(hardFirst: Boolean, onToggleSort: () -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().padding(horizontal = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Text("Все песни", color = YColors.Ink, fontFamily = YFonts.Manrope, fontWeight = FontWeight.W800, fontSize = 12.5.sp, lineHeight = 16.sp, letterSpacing = (-0.0625).sp)
        val pillShape = RoundedCornerShape(100.dp)
        Pressable(
            onClick = onToggleSort,
            modifier = Modifier.height(28.dp).background(YColors.Surface.copy(alpha = 0.72f), pillShape).border(1.dp, YColors.Line, pillShape),
            shape = pillShape,
            pressScale = 0.95f,
            description = if (hardFirst) "Сортировать сначала лёгкие" else "Сортировать сначала сложные",
        ) {
            Row(Modifier.fillMaxHeight().padding(start = 8.dp, end = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                AppIcon(AppIcons.Sort, contentDescription = null, modifier = Modifier.size(13.dp), tint = YColors.ClayDark)
                Text(if (hardFirst) "Сначала сложные" else "Сначала лёгкие", color = YColors.Ink2, fontFamily = YFonts.Manrope, fontWeight = FontWeight.W700, fontSize = 10.sp, lineHeight = 13.sp, maxLines = 1)
            }
        }
    }
}

@Composable
private fun SongList(songs: List<Song>, compact: Boolean, onOpenSong: (String) -> Unit, query: String, modifier: Modifier = Modifier) {
    if (songs.isEmpty()) {
        Column(
            modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = if (compact) 24.dp else 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("Ничего не найдено", color = YColors.Ink, fontFamily = YFonts.Literata, fontWeight = FontWeight.W500, fontSize = 20.sp, lineHeight = 25.sp, textAlign = TextAlign.Center)
            Text(
                if (query.isNotBlank()) "Попробуйте другое название, аккорд или выберите фильтр «Для вас»." else "В этой подборке пока нет песен. Выберите другой фильтр.",
                modifier = Modifier.padding(top = 5.dp),
                color = YColors.Muted,
                fontFamily = YFonts.Manrope,
                fontWeight = FontWeight.W500,
                fontSize = 11.sp,
                lineHeight = 16.sp,
                textAlign = TextAlign.Center,
            )
        }
        return
    }
    Column(modifier.fillMaxWidth()) {
        songs.forEachIndexed { index, song ->
            SongRow(song = song, compact = compact, last = index == songs.lastIndex, onClick = { onOpenSong(song.id) })
        }
    }
}

@Composable
private fun SongRow(song: Song, compact: Boolean, last: Boolean, onClick: () -> Unit) {
    val item = StudioContent.songAsItem(song)
    Pressable(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().heightIn(min = if (compact) 66.dp else 69.dp).drawBehind {
            if (!last) {
                val y = size.height - 0.5.dp.toPx()
                drawLine(Color(0x172D2319), Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
            }
        },
        shape = RoundedCornerShape(0.dp),
        pressScale = 0.99f,
        description = "Открыть песню «${song.title}»",
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = if (compact) 7.dp else 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(11.dp),
        ) {
            SongArtwork(kind = song.artwork, modifier = Modifier.size(if (compact) 50.dp else 52.dp), cornerRadius = 13.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(song.title, color = YColors.Ink, fontFamily = YFonts.Manrope, fontWeight = FontWeight.W700, fontSize = 14.sp, lineHeight = 17.5.sp, letterSpacing = (-0.168).sp, maxLines = 2)
                Text(StudioContent.songMeta(song), color = YColors.Muted, fontFamily = YFonts.Manrope, fontWeight = FontWeight.W600, fontSize = 9.7.sp, lineHeight = 14.sp, maxLines = 2)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    repeat(3) { dot ->
                        Box(Modifier.size(5.dp).background(if (dot < song.difficulty) YColors.Clay else Color(0x262D2319), CircleShape))
                    }
                }
                Box(Modifier.size(28.dp).background(YColors.Surface.copy(alpha = 0.78f), CircleShape).border(1.dp, YColors.Line, CircleShape), contentAlignment = Alignment.Center) {
                    AppIcon(AppIcons.Play, contentDescription = null, modifier = Modifier.size(12.dp), tint = YColors.Ink2)
                }
            }
        }
    }
}
