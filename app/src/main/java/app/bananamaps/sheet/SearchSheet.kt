package app.bananamaps.sheet

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.bananamaps.glass.ContinuousRoundedShape
import app.bananamaps.glass.GlassStyle
import app.bananamaps.glass.MapBackdrop
import app.bananamaps.glass.liquidGlass
import app.bananamaps.map.MapImages
import app.bananamaps.motion.lerp
import app.bananamaps.search.Place
import app.bananamaps.search.PhotonSearch
import app.bananamaps.ui.BmIcons
import app.bananamaps.ui.LocalBmColors
import app.bananamaps.ui.LocalBmType
import kotlin.math.roundToInt

/** Everything the sheet displays; owned by the app state holder. */
interface SearchSheetModel {
    val query: String
    val focused: Boolean
    val loading: Boolean
    val results: List<Place>
    val errorMessage: String?
    val selected: Place?
    val recents: List<Place>
    val home: Place?
    val work: Place?
    val attribution: String
    val metric: Boolean
    fun onQueryChange(q: String)
    fun onFocusChange(f: Boolean)
    fun onSubmit()
    fun onSelect(p: Place)
    fun onCloseSearch()
    fun onCloseCard()
    fun onSaveHome(p: Place)
    fun onSaveWork(p: Place)
    fun onClearRecents()
}

private val SheetCorner = 30.dp
private val SheetMargin = 8.dp

@Composable
fun SearchSheet(
    state: SheetState,
    model: SearchSheetModel,
    backdrop: MapBackdrop,
    dark: Boolean,
    bottomInset: Dp,
    modifier: Modifier = Modifier,
) {
    val colors = LocalBmColors.current
    val type = LocalBmType.current
    val density = LocalDensity.current
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val listState = rememberLazyListState()

    LaunchedEffect(model.focused) {
        if (!model.focused) { focusManager.clearFocus(); keyboard?.hide() }
    }

    val dragState = rememberDraggableState { delta -> state.drag(-delta) }

    Box(
        modifier
            .fillMaxSize()
            .layout { measurable, constraints ->
                // Read the animated height in the LAYOUT phase only: no recomposition per frame.
                val h = state.height
                val tLarge = state.toLarge
                val margin = with(density) { lerp(SheetMargin.toPx(), 0f, tLarge) }
                val bottomGap = with(density) { lerp(SheetMargin.toPx() + bottomInset.toPx(), -SheetCorner.toPx(), tLarge) }
                val w = (constraints.maxWidth - 2 * margin).roundToInt().coerceAtLeast(0)
                val visible = (h - bottomGap).roundToInt().coerceAtLeast(0)
                val placeable = measurable.measure(constraints.copy(minWidth = w, maxWidth = w, minHeight = visible, maxHeight = visible))
                layout(constraints.maxWidth, constraints.maxHeight) {
                    placeable.place(margin.roundToInt(), (constraints.maxHeight - h).roundToInt())
                }
            }
            .liquidGlass(backdrop, style = { GlassStyle.sheet(dark, SheetCorner, state.toLarge) })
            .draggable(dragState, state.orientation,
                onDragStarted = { state.startDrag() },
                onDragStopped = { v -> state.release(-v) })
            .semantics { contentDescription = "Search sheet" },
    ) {
        Column(Modifier.fillMaxSize()) {
            // Grabber: appears as the sheet leaves its collapsed detent.
            Box(Modifier.fillMaxWidth().height(14.dp), contentAlignment = Alignment.Center) {
                Box(
                    Modifier
                        .graphicsLayer { alpha = state.toMedium }
                        .size(36.dp, 5.dp)
                        .clip(CircleShape)
                        .background(colors.tertiaryLabel),
                )
            }
            SearchHeader(model, focusRequester, onFocus = { state.animateTo(Detent.Large) })

            val sel = model.selected
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .graphicsLayer { alpha = (state.toMedium * 1.6f - 0.2f).coerceIn(0f, 1f) }
                    .nestedScroll(state.nestedScroll)
                    .imePadding(),
                contentPadding = PaddingValues(bottom = 24.dp + bottomInset),
            ) {
                when {
                    sel != null -> placeCard(sel, model)
                    model.query.isNotBlank() -> results(model)
                    else -> home(model)
                }
                item("legal") {
                    BasicText(
                        model.attribution,
                        Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
                        style = type.caption.copy(color = colors.secondaryLabel),
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchHeader(model: SearchSheetModel, focusRequester: FocusRequester, onFocus: () -> Unit) {
    val colors = LocalBmColors.current
    val type = LocalBmType.current
    Row(
        Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 0.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier
                .weight(1f)
                .height(44.dp)
                .clip(ContinuousRoundedShape(12.dp))
                .background(colors.tertiaryFill)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Glyph(BmIcons.Search, colors.secondaryLabel, 20.dp)
            Spacer(Modifier.width(7.dp))
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (model.query.isEmpty()) {
                    BasicText("Search Maps", style = type.body.copy(color = colors.secondaryLabel), maxLines = 1)
                }
                BasicTextField(
                    value = model.query,
                    onValueChange = model::onQueryChange,
                    singleLine = true,
                    textStyle = type.body.copy(color = colors.label),
                    cursorBrush = SolidColor(colors.tint),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { model.onSubmit() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                        .onFocusChanged { fs ->
                            if (fs.isFocused && !model.focused) { model.onFocusChange(true); onFocus() }
                        }
                        .semantics { contentDescription = "Search Maps" },
                )
            }
            if (model.query.isNotEmpty()) {
                Box(
                    Modifier.size(28.dp).clip(CircleShape).clickable { model.onQueryChange("") },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(Modifier.size(17.dp).clip(CircleShape).background(colors.tertiaryLabel), contentAlignment = Alignment.Center) {
                        Glyph(BmIcons.Close, if (colors.dark) Color.Black else Color.White, 11.dp)
                    }
                }
            } else {
                Glyph(BmIcons.Mic, colors.secondaryLabel, 20.dp)
            }
        }
        Spacer(Modifier.width(10.dp))
        if (model.focused || model.selected != null) {
            Box(
                Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(colors.tertiaryFill)
                    .clickable { if (model.selected != null) model.onCloseCard() else model.onCloseSearch() }
                    .semantics { contentDescription = "Close" },
                contentAlignment = Alignment.Center,
            ) { Glyph(BmIcons.Close, colors.secondaryLabel, 17.dp) }
        } else {
            // Profile placeholder (no account system; purely visual, labelled for accessibility).
            Box(
                Modifier.size(44.dp).clip(CircleShape).background(Color(0xFFB7BCC6)).semantics { contentDescription = "Profile" },
                contentAlignment = Alignment.Center,
            ) {
                BasicText("B", style = type.headline.copy(color = Color.White))
            }
        }
    }
}

private fun LazyListScope.home(model: SearchSheetModel) {
    item("places-title") { SectionTitle("Places") }
    item("places") {
        val colors = LocalBmColors.current
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp).clip(ContinuousRoundedShape(14.dp)).background(colors.cell).padding(vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            PlaceShortcut("Home", BmIcons.House, Color(0xFF0A84FF), model.home?.let { "Saved" } ?: "Add") { model.home?.let(model::onSelect) }
            PlaceShortcut("Work", BmIcons.Briefcase, Color(0xFF8E6C4E), model.work?.let { "Saved" } ?: "Add") { model.work?.let(model::onSelect) }
            PlaceShortcut("Recents", BmIcons.Clock, Color(0xFF8E8E93), "${model.recents.size}") { model.recents.firstOrNull()?.let(model::onSelect) }
        }
    }
    item("hint") {
        if (model.home == null || model.work == null) {
            val colors = LocalBmColors.current
            BasicText(
                "Search for a place, then save it as Home or Work from its card.",
                Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                style = LocalBmType.current.footnote.copy(color = colors.secondaryLabel),
            )
        }
    }
    item("recents-title") {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { SectionTitle("Recents") }
            if (model.recents.isNotEmpty()) {
                BasicText(
                    "Clear",
                    Modifier.padding(end = 20.dp, top = 18.dp).clickable { model.onClearRecents() },
                    style = LocalBmType.current.subhead.copy(color = LocalBmColors.current.tint),
                )
            }
        }
    }
    if (model.recents.isEmpty()) {
        item("recents-empty") {
            BasicText(
                "Places you view will appear here.",
                Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                style = LocalBmType.current.subhead.copy(color = LocalBmColors.current.secondaryLabel),
            )
        }
    } else {
        item("recents-card") {
            val colors = LocalBmColors.current
            Column(Modifier.padding(horizontal = 16.dp).clip(ContinuousRoundedShape(14.dp)).background(colors.cell)) {
                model.recents.forEachIndexed { i, p ->
                    PlaceRow(p, model.metric, showDivider = i < model.recents.lastIndex) { model.onSelect(p) }
                }
            }
        }
    }
}

private fun LazyListScope.results(model: SearchSheetModel) {
    val err = model.errorMessage
    when {
        err != null -> item("error") { Message(err) }
        model.loading && model.results.isEmpty() -> item("loading") { Message("Searching…") }
        model.results.isEmpty() -> item("empty") { Message("No Results") }
        else -> items(model.results, key = { "${it.name}${it.lat}${it.lon}" }) { p ->
            PlaceRow(p, model.metric, showDivider = true) { model.onSelect(p) }
        }
    }
}

private fun LazyListScope.placeCard(p: Place, model: SearchSheetModel) {
    item("card") {
        val colors = LocalBmColors.current
        val type = LocalBmType.current
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
            BasicText(p.name, style = type.title2.copy(color = colors.label), maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(4.dp))
            val meta = listOfNotNull(
                p.category?.replace('_', ' ')?.replaceFirstChar { it.uppercase() },
                p.distanceMeters?.let { PhotonSearch.formatDistance(it, model.metric) },
            ).joinToString(" · ")
            if (meta.isNotEmpty()) BasicText(meta, style = type.subhead.copy(color = colors.secondaryLabel))
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CardButton("Save as Home", Modifier.weight(1f)) { model.onSaveHome(p) }
                CardButton("Save as Work", Modifier.weight(1f)) { model.onSaveWork(p) }
            }
            Spacer(Modifier.height(18.dp))
            Column(Modifier.fillMaxWidth().clip(ContinuousRoundedShape(14.dp)).background(colors.cell).padding(16.dp)) {
                BasicText("Address", style = type.footnote.copy(color = colors.secondaryLabel))
                Spacer(Modifier.height(2.dp))
                BasicText(p.subtitle.ifBlank { "—" }, style = type.body.copy(color = colors.label))
                Spacer(Modifier.height(12.dp))
                BasicText("Coordinates", style = type.footnote.copy(color = colors.secondaryLabel))
                Spacer(Modifier.height(2.dp))
                BasicText(formatCoordinates(p.lat, p.lon), style = type.body.copy(color = colors.label))
            }
            Spacer(Modifier.height(10.dp))
            BasicText(
                "Directions, Look Around and place details are not part of version 0.1.",
                style = type.footnote.copy(color = colors.secondaryLabel),
            )
        }
    }
}

/** Degrees–minutes–seconds with hemisphere letters, e.g. 37° 47′ 43.8″ N. */
fun formatCoordinates(lat: Double, lon: Double): String {
    fun dms(v: Double, pos: Char, neg: Char): String {
        val a = kotlin.math.abs(v)
        val d = a.toInt()
        val mFull = (a - d) * 60
        val m = mFull.toInt()
        val s = (mFull - m) * 60
        return "%d° %d′ %.1f″ %c".format(java.util.Locale.ROOT, d, m, s, if (v >= 0) pos else neg)
    }
    return "${dms(lat, 'N', 'S')}, ${dms(lon, 'E', 'W')}"
}

@Composable
private fun CardButton(label: String, modifier: Modifier, onClick: () -> Unit) {
    val colors = LocalBmColors.current
    Box(
        modifier.height(44.dp).clip(ContinuousRoundedShape(12.dp)).background(colors.tertiaryFill).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(label, style = LocalBmType.current.subhead.copy(color = colors.tint))
    }
}

@Composable
private fun SectionTitle(text: String) {
    BasicText(
        text,
        Modifier.padding(start = 20.dp, top = 18.dp, bottom = 8.dp),
        style = LocalBmType.current.title3.copy(color = LocalBmColors.current.label),
    )
}

@Composable
private fun Message(text: String) {
    Box(Modifier.fillMaxWidth().padding(vertical = 36.dp), contentAlignment = Alignment.Center) {
        BasicText(text, style = LocalBmType.current.headline.copy(color = LocalBmColors.current.secondaryLabel))
    }
}

@Composable
private fun PlaceShortcut(title: String, icon: ImageVector, tint: Color, caption: String, onClick: () -> Unit) {
    val type = LocalBmType.current
    val colors = LocalBmColors.current
    Column(
        Modifier.width(84.dp).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(56.dp).clip(CircleShape).background(colors.tertiaryFill), contentAlignment = Alignment.Center) {
            Glyph(icon, tint, 26.dp)
        }
        Spacer(Modifier.height(6.dp))
        BasicText(title, style = type.footnoteBold.copy(color = colors.label))
        BasicText(caption, style = type.caption.copy(color = colors.secondaryLabel))
    }
}

@Composable
private fun PlaceRow(p: Place, metric: Boolean, showDivider: Boolean, onClick: () -> Unit) {
    val colors = LocalBmColors.current
    val type = LocalBmType.current
    val cat = p.category?.let { MapImages.classToCategory[it] } ?: MapImages.PoiCategory.Services
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(38.dp).clip(CircleShape).background(Color(cat.color)), contentAlignment = Alignment.Center) {
                Glyph(BmIcons.Pin, Color.White, 20.dp)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                BasicText(p.name, style = type.headline.copy(color = colors.label), maxLines = 1, overflow = TextOverflow.Ellipsis)
                val sub = listOfNotNull(p.distanceMeters?.let { PhotonSearch.formatDistance(it, metric) }, p.subtitle.ifBlank { null }).joinToString(" · ")
                if (sub.isNotEmpty()) BasicText(sub, style = type.subhead.copy(color = colors.secondaryLabel), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (showDivider) Box(Modifier.padding(start = 66.dp).fillMaxWidth().height(0.5.dp).background(colors.separator))
    }
}

@Composable
fun Glyph(icon: ImageVector, tint: Color, size: Dp, modifier: Modifier = Modifier) {
    Image(icon, contentDescription = null, modifier = modifier.size(size), colorFilter = ColorFilter.tint(tint))
}

@Suppress("unused")
private val PillShape = RoundedCornerShape(50)
