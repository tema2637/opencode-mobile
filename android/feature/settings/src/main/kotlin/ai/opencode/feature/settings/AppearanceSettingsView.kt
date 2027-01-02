package ai.opencode.feature.settings

import ai.opencode.core.motion.MotionPresence
import ai.opencode.core.motion.MotionProfile
import ai.opencode.core.motion.MotionRole
import ai.opencode.core.motion.MotionSharedKeys
import ai.opencode.core.ui.AppearanceBackdrop
import ai.opencode.core.ui.AppearanceStyle
import ai.opencode.core.ui.OpenCodeStyleTokens
import androidx.compose.ui.graphics.lerp
import ai.opencode.core.ui.openCodeStyleBackdrop
import ai.opencode.core.ui.openCodeBackdrop
import ai.opencode.core.ui.openCodeTapTarget
import ai.opencode.core.ui.rememberAppBackdrop
import ai.opencode.core.ui.ThemeFamily
import ai.opencode.core.ui.family
import ai.opencode.core.ui.SignatureThemes
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.text.style.TextOverflow
import ai.opencode.core.ui.OpenCodeTopBar
import ai.opencode.core.ui.OpenCodeTopBarBackButton
import ai.opencode.core.ui.rememberOverscrollIfContentScrolls
import ai.opencode.core.motion.rememberReduceMotion
import ai.opencode.core.sharing.shared
import ai.opencode.core.ui.AppTheme
import ai.opencode.core.ui.AppearanceColorScheme
import ai.opencode.core.ui.OpenCodeIcon
import ai.opencode.core.ui.OpenCodeRadius
import ai.opencode.core.ui.OpenCodeSearchField
import ai.opencode.core.ui.OpenCodeShape
import ai.opencode.core.ui.OpenCodeSurfaces
import ai.opencode.core.ui.OpenCodeTheme
import ai.opencode.core.ui.SFSymbol
import ai.opencode.core.ui.ThemeDefinition
import ai.opencode.core.ui.rememberThemeDefinition
import ai.opencode.core.ui.ThemeSharedKeys
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.background
import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imeAnimationTarget
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import ai.opencode.core.ui.OpenCodeFonts
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Density
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.math.min

/**
 * Settings → Appearance: System / Light / Dark mode override and a `Theme` row with a three-dot
 * palette swatch that pushes [ThemesSettingsView] (`Settings › Appearance › Themes`). Choosing a
 * theme or mode re-themes Settings in place: `OpenCodeAppTheme` at the root observes the keys,
 * and Compose cross-fades the colours.
 */
@Composable
fun AppearanceSettingsView(store: SettingsStore) {
    val appTheme by remember { shared(ThemeSharedKeys.appTheme).flow }.collectAsState()
    val scheme by remember { shared(ThemeSharedKeys.appearanceColorScheme).flow }.collectAsState()
    val style by remember { shared(ThemeSharedKeys.appearanceStyle).flow }.collectAsState()
    val selectedBackdrop = rememberAppBackdrop(style)
    val motionProfile by remember { shared(MotionSharedKeys.motionProfile).flow }.collectAsState()
    val isDark = scheme.resolveIsDark(isSystemInDarkTheme())
    val send = { action: HomeSettingsFeature.Action -> store.send(SettingsFeature.Action.Settings(action)) }
    // Back from the Theme picker puts TalkBack back on the Theme row.
    val returnFocus = rememberSettingsReturnFocus(store, page = SettingsPage.Appearance)
    val modeHeader = stringResource(R.string.settings_appearance_mode_header)
    val styleHeader = stringResource(R.string.settings_appearance_style_header)
    val backdropHeader = stringResource(R.string.settings_appearance_backdrop_header)
    val intensityHeader = stringResource(R.string.settings_appearance_intensity)
    val speedHeader = stringResource(R.string.settings_appearance_speed)
    val backdropDescription = stringResource(R.string.settings_appearance_backdrop_description)
    val motionHeader = stringResource(R.string.settings_appearance_motion_header)
    val motionDescription = stringResource(R.string.settings_appearance_motion_description)

    SettingsPageScaffold(title = stringResource(R.string.settings_appearance_title), store = store) {
        settingsSection(key = "mode", header = modeHeader) {
            SettingsSegmentedControl(
                options = AppearanceColorScheme.entries,
                selected = scheme,
                title = { it.title },
                onSelect = { send(HomeSettingsFeature.Action.AppearanceColorSchemeChanged(it)) },
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
        settingsSection(key = "theme") {
            // The clickable row merges its texts: "Theme", then the theme.
            SettingsRowFrame(
                modifier = returnFocus.on(SettingsPage.Themes),
                onClick = {
                    returnFocus.opened(SettingsPage.Themes)
                    store.send(SettingsFeature.Action.PagePushed(SettingsPage.Themes))
                },
            ) {
                val swatch = @Composable {
                    ThemePreviewTile(
                        rememberThemeDefinition(appTheme),
                        isDark = isDark,
                        size = ThemePreviewTile.Size.Compact,
                    )
                }
                if (isAccessibilitySize()) {
                    // The label stacks over the swatch and value at the accessibility sizes.
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(stringResource(R.string.settings_appearance_theme), style = SettingsText.title, color = OpenCodeTheme.colors.text)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            swatch()
                            Text(appTheme.title, style = SettingsText.summary, color = OpenCodeTheme.colors.secondaryText)
                            SettingsDropdownChevron()
                        }
                    }
                } else {
                    Text(stringResource(R.string.settings_appearance_theme), style = SettingsText.title, color = OpenCodeTheme.colors.text, modifier = Modifier.weight(1f))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        swatch()
                        Text(appTheme.title, style = SettingsText.summary, color = OpenCodeTheme.colors.secondaryText, maxLines = 1)
                        SettingsDropdownChevron()
                    }
                }
            }
        }
        if (selectedBackdrop != null) {
            settingsSection(key = "live-preview") {
                Box(Modifier.fillMaxWidth().heightIn(max = 240.dp).clipToBounds().openCodeBackdrop(still = true).padding(vertical = 14.dp)) {
                    AppearanceTranscriptPreview(appTheme, isDark)
                }
            }
        }
        settingsSection(key = "style", header = styleHeader) {
            AppearanceStyle.entries.forEachIndexed { index, option ->
                if (index > 0) SettingsDivider()
                AppearanceStyleRow(
                    style = option,
                    backdrop = rememberAppBackdrop(option),
                    isSelected = option == style,
                    onClick = { send(HomeSettingsFeature.Action.AppearanceStyleChanged(option)) },
                )
            }
        }
        if (selectedBackdrop != null) {
            settingsSection(key = "backdrop", header = backdropHeader) {
                BackdropOptionGrid(
                    style = style,
                    selected = selectedBackdrop,
                    onSelect = { send(HomeSettingsFeature.Action.AppearanceBackdropChanged(it)) },
                )
            }
            settingsSection(key = "backdrop-tuning", footer = footerText(backdropDescription)) {
                val intensity by remember { shared(ThemeSharedKeys.backdropIntensity).flow }.collectAsState()
                val speed by remember { shared(ThemeSharedKeys.backdropSpeed).flow }.collectAsState()
                val off = stringResource(R.string.settings_appearance_level_off)
                val low = stringResource(R.string.settings_appearance_level_low)
                val normal = stringResource(R.string.settings_appearance_level_normal)
                val high = stringResource(R.string.settings_appearance_level_high)
                val levels = mapOf(0 to off, 50 to low, 100 to normal, 150 to high)
                Text(intensityHeader, style = SettingsText.title, color = OpenCodeTheme.colors.text, modifier = Modifier.padding(start = 16.dp, top = 12.dp))
                SettingsSegmentedControl(
                    options = listOf(0, 50, 100, 150),
                    selected = intensity,
                    title = { levels.getValue(it) },
                    onSelect = { send(HomeSettingsFeature.Action.BackdropIntensityChanged(it)) },
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
                SettingsDivider()
                Text(speedHeader, style = SettingsText.title, color = OpenCodeTheme.colors.text, modifier = Modifier.padding(start = 16.dp, top = 12.dp))
                SettingsSegmentedControl(
                    options = listOf(0, 50, 100, 200),
                    selected = speed,
                    title = { if (it == 0) off else "${it / 100.0}×" },
                    onSelect = { send(HomeSettingsFeature.Action.BackdropSpeedChanged(it)) },
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }
        settingsSection(
            key = "motion",
            header = motionHeader,
            footer = footerText(motionDescription),
        ) {
            SettingsSegmentedControl(
                options = MotionProfile.entries,
                selected = motionProfile,
                title = { it.title },
                onSelect = { send(HomeSettingsFeature.Action.MotionProfileChanged(it)) },
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
    }
}

/** One Style pack row: a miniature window in the style's backdrop and card, the name, and its summary. */
@Composable
private fun AppearanceStyleRow(
    style: AppearanceStyle,
    backdrop: AppearanceBackdrop?,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val colors = OpenCodeTheme.colors
    SettingsRowFrame(
        Modifier.semantics { selected = isSelected },
        onClick = onClick,
        role = Role.RadioButton,
    ) {
        AppearanceStylePreview(style, backdrop)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(style.title, style = SettingsText.title, color = colors.text)
            Text(
                style.summary,
                style = SettingsText.summary,
                color = colors.secondaryText,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(contentAlignment = Alignment.Center) {
            MotionPresence(isOpen = !isSelected) {
                Box(
                    Modifier
                        .size(20.dp)
                        .border(1.5.dp, colors.tertiaryText.copy(alpha = 0.65f), CircleShape),
                )
            }
            MotionPresence(isOpen = isSelected) {
                OpenCodeIcon(SFSymbol.CheckmarkCircleFill, contentDescription = null, size = 22.dp, tint = colors.selection)
            }
        }
    }
}

/** A miniature window in a style pack's own backdrop, card, bubble and radii. */
@Composable
private fun AppearanceStylePreview(style: AppearanceStyle, backdrop: AppearanceBackdrop?) {
    val colors = OpenCodeTheme.colors
    val tokens = OpenCodeStyleTokens.resolve(style, colors)
    val frameShape = RoundedCornerShape(8.dp)
    val cardShape = RoundedCornerShape(tokens.cardCorner * 0.32f)
    val bubbleShape = RoundedCornerShape(tokens.bubbleRadiusScale * 1.6f)
    val barShape = RoundedCornerShape(1.dp)
    Box(
        Modifier
            .size(width = 56.dp, height = 40.dp)
            .openCodeStyleBackdrop(style, colors, frameShape, backdrop)
            .border(1.dp, colors.border, frameShape)
            .padding(horizontal = 7.dp, vertical = 7.dp)
            .clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(tokens.cardFill)
                .border(1.dp, tokens.borderBrush, cardShape)
                .padding(horizontal = 5.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.width(11.dp).height(2.dp).clip(barShape).background(colors.text.copy(alpha = 0.78f)))
                Box(
                    Modifier
                        .width(12.dp)
                        .height(5.dp)
                        .clip(bubbleShape)
                        .background(tokens.bubbleFill)
                        .then(if (tokens.bubbleOutline) Modifier.border(0.5.dp, tokens.borderBrush, bubbleShape) else Modifier),
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                Box(Modifier.width(8.dp).height(2.dp).clip(barShape).background(colors.secondaryText.copy(alpha = 0.55f)))
                Box(Modifier.width(5.dp).height(2.dp).clip(barShape).background(colors.secondaryText.copy(alpha = 0.30f)))
            }
        }
    }
}

/** The active style's backdrop variants: two columns on a phone, up to four in a row on a wide pane. */
@Composable
private fun BackdropOptionGrid(
    style: AppearanceStyle,
    selected: AppearanceBackdrop,
    onSelect: (AppearanceBackdrop) -> Unit,
) {
    val options = AppearanceBackdrop.entriesOf(style)
    val divider = OpenCodeTheme.colors.rowDivider
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = if (maxWidth >= 600.dp) min(options.size, 4) else 2
        val previewHeight = if (columns > 2) 104.dp else 88.dp
        Column(Modifier.fillMaxWidth().selectableGroup()) {
            options.chunked(columns).forEachIndexed { rowIndex, row ->
                if (rowIndex > 0) SettingsDivider()
                Row(Modifier.fillMaxWidth()) {
                    row.forEachIndexed { index, option ->
                        BackdropOptionTile(
                            style = style,
                            backdrop = option,
                            isSelected = option == selected,
                            previewHeight = previewHeight,
                            onClick = { onSelect(option) },
                            modifier = Modifier
                                .weight(1f)
                                .drawBehind {
                                    if (index > 0) drawRect(divider, Offset.Zero, Size(1f, size.height))
                                },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BackdropOptionTile(
    style: AppearanceStyle,
    backdrop: AppearanceBackdrop,
    isSelected: Boolean,
    previewHeight: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = OpenCodeTheme.colors
    Column(
        modifier
            .selectable(selected = isSelected, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        BackdropPreview(style, backdrop, previewHeight, live = isSelected)
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                MotionPresence(isOpen = !isSelected) {
                    Box(
                        Modifier
                            .size(20.dp)
                            .border(1.5.dp, colors.tertiaryText.copy(alpha = 0.65f), CircleShape),
                    )
                }
                MotionPresence(isOpen = isSelected) {
                    OpenCodeIcon(SFSymbol.CheckmarkCircleFill, contentDescription = null, size = 22.dp, tint = colors.selection)
                }
            }
            Text(
                backdrop.title,
                style = SettingsText.title.copy(fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal),
                color = colors.text,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun BackdropPreview(style: AppearanceStyle, backdrop: AppearanceBackdrop, height: Dp, live: Boolean) {
    val colors = OpenCodeTheme.colors
    val frameShape = RoundedCornerShape(OpenCodeRadius.fill)
    val ring by animateFloatAsState(if (live) 1f else 0f, MotionRole.MicroIn.animation(reduceMotion = rememberReduceMotion()), label = "backdropRing")
    val accent = OpenCodeTheme.style.accentTint
    Box(
        Modifier
            .fillMaxWidth()
            .height(height)
            .graphicsLayer {
                val s = 1f + 0.02f * ring
                scaleX = s
                scaleY = s
            }
            .openCodeStyleBackdrop(style, colors, frameShape, backdrop, live = live)
            .border((1f + ring).dp, lerp(colors.border, accent, ring.coerceIn(0f, 1f)), frameShape)
            .clearAndSetSemantics {},
    )
}

/**
 * Settings → Appearance → Themes: the top is a session preview
 * edge to edge in the theme's own canvas, pinned, and the curated theme list scrolls independently
 * beneath it, dissolving across a soft edge.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ThemesSettingsView(store: SettingsStore) {
    val appTheme by remember { shared(ThemeSharedKeys.appTheme).flow }.collectAsState()
    val scheme by remember { shared(ThemeSharedKeys.appearanceColorScheme).flow }.collectAsState()
    val isDark = scheme.resolveIsDark(isSystemInDarkTheme())
    val reduceMotion = rememberReduceMotion()
    val colors = OpenCodeTheme.colors
    val canvas = rememberThemeDefinition(appTheme).variant(isDark).canvas.color
    val density = LocalDensity.current
    var query by rememberSaveable { mutableStateOf("") }
    var family by rememberSaveable { mutableStateOf(ThemeFamily.All) }
    val matches = themesMatching(query, family)
    val ime = WindowInsets.ime
    val keyboardTarget = WindowInsets.imeAnimationTarget.getBottom(density)
    var keyboardHeight by remember { mutableIntStateOf(0) }
    LaunchedEffect(keyboardTarget) {
        if (keyboardTarget > 0) keyboardHeight = keyboardTarget
    }
    /** 1 with the preview pinned, 0 with it slid away under the bar; follows the keyboard's own frames. */
    fun previewShown(): Float {
        if (keyboardHeight <= 0) return 1f
        val keyboardUp = ime.getBottom(density).toFloat() / keyboardHeight
        return 1f - keyboardUp.coerceIn(0f, 1f)
    }
    val previewHidden by remember(ime, density) { derivedStateOf { previewShown() <= 0f } }

    Scaffold(
        containerColor = colors.groupedCanvas,
        topBar = {
            OpenCodeTopBar(
                title = { Text(stringResource(R.string.settings_themes_title), modifier = Modifier.semantics { heading() }) },
                navigation = { OpenCodeTopBarBackButton(onClick = { store.send(SettingsFeature.Action.BackTapped) }) },
                centerTitle = true,
                containerColor = canvas,
            )
        },
    ) { padding ->
        BoxWithConstraints(Modifier.fillMaxSize().padding(top = padding.calculateTopPadding()).background(canvas)) {
            val previewMaxHeight = maxHeight * PreviewMaxHeightFraction
            val previewMaxPx = with(density) { previewMaxHeight.roundToPx() }
            var previewCut by remember { mutableStateOf(false) }
            val themesList = rememberLazyListState()
            LaunchedEffect(family) { themesList.requestScrollToItem(0) }
            Column(Modifier.fillMaxSize()) {
                if (!previewHidden) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .clipToBounds()
                            // Takes less room as it slides up under the bar, so the panel follows it.
                            .layout { measurable, constraints ->
                                val placeable = measurable.measure(constraints)
                                val shownHeight = (placeable.height * previewShown()).roundToInt()
                                layout(placeable.width, shownHeight) {
                                    placeable.place(0, shownHeight - placeable.height)
                                }
                            }
                            .padding(bottom = PreviewBottomInset)
                            .heightIn(max = previewMaxHeight)
                            .clipToBounds(),
                    ) {
                        // A theme or light/dark change swaps the preview.
                        Crossfade(
                            appTheme to isDark,
                            modifier = Modifier
                                .wrapContentHeight(Alignment.Top, unbounded = true)
                                .onSizeChanged { previewCut = it.height > previewMaxPx },
                            animationSpec = MotionRole.Swap.animation(reduceMotion = reduceMotion),
                            label = "theme-preview",
                        ) { (theme, dark) ->
                            AppearanceTranscriptPreview(theme, dark)
                        }
                        if (previewCut) {
                            Box(
                                Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .height(PreviewCutFade)
                                    .background(Brush.verticalGradient(listOf(canvas.copy(alpha = 0f), canvas))),
                            )
                        }
                    }
                }
                // The border colour shows above the fill as the panel's top hairline.
                Box(Modifier.weight(1f).fillMaxWidth().clip(OpenCodeShape.sheetTop).background(colors.border)) {
                    Column(
                        Modifier
                            .fillMaxSize()
                            .padding(top = OpenCodeSurfaces.hairline)
                            .clip(OpenCodeShape.sheetTop)
                            .background(colors.groupedCanvas)
                            .imePadding(),
                    ) {
                        OpenCodeSearchField(
                            value = query,
                            onValueChange = {
                                query = it
                                themesList.requestScrollToItem(0)
                            },
                            placeholder = stringResource(R.string.settings_themes_search_placeholder),
                            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 8.dp),
                        )
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp)
                                .padding(bottom = 10.dp)
                                .selectableGroup(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            for (option in ThemeFamily.entries) {
                                ThemeFamilyChip(
                                    family = option,
                                    selected = option == family,
                                    onClick = {
                                        family = option
                                        themesList.requestScrollToItem(0)
                                    },
                                )
                            }
                        }
                        HorizontalDivider(
                            thickness = OpenCodeSurfaces.hairline,
                            color = if (themesList.canScrollBackward) colors.border else Color.Transparent,
                        )
                        LazyColumn(
                            state = themesList,
                            overscrollEffect = rememberOverscrollIfContentScrolls(themesList),
                            contentPadding = PaddingValues(top = 8.dp, bottom = padding.calculateBottomPadding() + 32.dp),
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                        ) {
                            if (matches.isEmpty()) {
                                item(key = "none") {
                                    ThemeCardRow(isFirst = true, isLast = true) {
                                        SettingsRowFrame {
                                            Text(
                                                stringResource(R.string.settings_themes_no_matches),
                                                style = SettingsText.title,
                                                color = OpenCodeTheme.colors.secondaryText,
                                            )
                                        }
                                    }
                                }
                            }
                            itemsIndexed(matches, key = { _, theme -> theme.rawValue }) { index, theme ->
                                val themeFamily = theme.family
                                val startsFamily = index == 0 || matches[index - 1].family != themeFamily
                                val endsFamily = index == matches.lastIndex || matches[index + 1].family != themeFamily
                                Column {
                                    if (startsFamily) {
                                        Text(
                                            themeFamily.title,
                                            style = SettingsText.header,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier
                                                .padding(start = 32.dp, end = 16.dp, top = 14.dp, bottom = 8.dp)
                                                .semantics { heading() },
                                        )
                                    }
                                    ThemeCardRow(isFirst = startsFamily, isLast = endsFamily) {
                                        if (!startsFamily) SettingsDivider(inset = true)
                                        ThemeOptionRow(
                                            theme = theme,
                                            definition = rememberThemeDefinition(theme),
                                            isDark = isDark,
                                            isSelected = appTheme == theme,
                                            onClick = { store.send(SettingsFeature.Action.Settings(HomeSettingsFeature.Action.AppThemeChanged(theme))) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** The themes whose name or id contains [query], in the picker's order. */
internal fun themesMatching(query: String): List<AppTheme> = themesMatching(query, ThemeFamily.All)

/** The themes in [family] (all when [ThemeFamily.All]) whose name or id contains [query]. */
internal fun themesMatching(query: String, family: ThemeFamily): List<AppTheme> {
    val wanted = query.trim().lowercase(Locale.ROOT)
    val source = if (family == ThemeFamily.Signature) SignatureThemes else AppTheme.entries
    return source.filter { theme ->
        (family == ThemeFamily.All || theme.family == family) &&
            (theme.title.lowercase(Locale.ROOT).contains(wanted) || theme.rawValue.contains(wanted))
    }
}

/** One filter pill above the theme list. */
@Composable
private fun ThemeFamilyChip(family: ThemeFamily, selected: Boolean, onClick: () -> Unit) {
    val colors = OpenCodeTheme.colors
    val shape = OpenCodeShape.capsule
    Box(
        Modifier
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .openCodeTapTarget()
            .height(32.dp)
            .clip(shape)
            .background(if (selected) colors.selection else colors.groupedCard)
            .border(1.dp, if (selected) Color.Transparent else colors.border, shape)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            family.title,
            style = SettingsText.summary.copy(fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal),
            color = if (selected) colors.onSelection else colors.text,
            maxLines = 1,
        )
    }
}

private val PreviewBottomInset = 14.dp

/** The fade over the preview's bottom edge when it is cut. */
private val PreviewCutFade = 22.dp

/** The most of the space under the bar the preview takes, so the theme list keeps the rest. */
private const val PreviewMaxHeightFraction = 0.6f

/**
 * One row's slice of the theme card. Each row is its own list item, so the list only composes the
 * rows on screen; the border colour shows around the fill as the card's hairline.
 */
@Composable
private fun ThemeCardRow(isFirst: Boolean, isLast: Boolean, content: @Composable ColumnScope.() -> Unit) {
    val style = OpenCodeTheme.style
    val top = if (isFirst) style.cardCorner else 0.dp
    val bottom = if (isLast) style.cardCorner else 0.dp
    val shape = RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom)
    Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp).clip(shape).background(style.borderBrush)) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(
                    start = OpenCodeSurfaces.hairline,
                    end = OpenCodeSurfaces.hairline,
                    top = if (isFirst) OpenCodeSurfaces.hairline else 0.dp,
                    bottom = if (isLast) OpenCodeSurfaces.hairline else 0.dp,
                )
                .clip(shape)
                .background(style.cardFill),
            content = content,
        )
    }
}

@Composable
private fun ThemeOptionRow(
    theme: AppTheme,
    definition: ThemeDefinition,
    isDark: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    // The clickable row merges its title: the theme's name once, then selected.
    SettingsRowFrame(
        Modifier.semantics { selected = isSelected },
        onClick = onClick,
        role = Role.RadioButton,
    ) {
        ThemePreviewTile(definition, isDark, ThemePreviewTile.Size.Regular)
        Text(
            theme.title,
            style = SettingsText.title.copy(fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal),
            color = OpenCodeTheme.colors.text,
            maxLines = if (isAccessibilitySize()) Int.MAX_VALUE else 1,
            modifier = Modifier.weight(1f),
        )
        Box(contentAlignment = Alignment.Center) {
            MotionPresence(isOpen = !isSelected) {
                Box(
                    Modifier
                        .size(20.dp)
                        .border(1.5.dp, OpenCodeTheme.colors.tertiaryText.copy(alpha = 0.65f), CircleShape),
                )
            }
            MotionPresence(isOpen = isSelected) {
                OpenCodeIcon(SFSymbol.CheckmarkCircleFill, contentDescription = null, size = 22.dp, tint = OpenCodeTheme.colors.selection)
            }
        }
    }
}

/** A miniature transcript window in a theme's palette: canvas, bubble, prose, accent and code band. */
object ThemePreviewTile {
    enum class Size(val width: Dp, val height: Dp, val corner: Dp) {
        Regular(56.dp, 40.dp, 8.dp),
        Compact(44.dp, 32.dp, 6.dp),
    }
}

@Composable
fun ThemePreviewTile(
    definition: ThemeDefinition,
    isDark: Boolean,
    size: ThemePreviewTile.Size = ThemePreviewTile.Size.Regular,
    modifier: Modifier = Modifier,
) {
    val variant = definition.variant(isDark)
    val outline = variant.swatchRing.color
    val canvas = variant.canvas.color
    val body = variant.bodyText.color
    val bubble = variant.userBubble.color
    val band = variant.codeBand.color
    val border = variant.border.color
    val keyword = variant.syntaxKeyword.color
    val string = variant.syntaxString.color
    val type = variant.syntaxType.color
    val accent = variant.swatchAccent.color
    val tileWidth = size.width
    val tileHeight = size.height
    val corner = with(LocalDensity.current) { size.corner.toPx() }
    Canvas(modifier.size(tileWidth, tileHeight).clearAndSetSemantics {}) {
        val w = this.size.width
        val h = this.size.height
        val s = h / 40f
        val radius = CornerRadius(corner, corner)
        val window = Path().apply { addRoundRect(RoundRect(0f, 0f, w, h, radius)) }
        val pad = 5f * s
        val lineHeight = 2.5f * s
        val lineRadius = CornerRadius(lineHeight / 2f, lineHeight / 2f)
        clipPath(window) {
            drawRect(canvas)
            val bubbleWidth = w * 0.44f
            val bubbleHeight = 5f * s
            drawRoundRect(
                color = bubble,
                topLeft = Offset(w - pad - bubbleWidth, pad),
                size = Size(bubbleWidth, bubbleHeight),
                cornerRadius = CornerRadius(2f * s, 2f * s),
            )
            val firstLine = pad + bubbleHeight + 3.5f * s
            drawRoundRect(
                color = body.copy(alpha = body.alpha * 0.82f),
                topLeft = Offset(pad, firstLine),
                size = Size(w * 0.46f, lineHeight),
                cornerRadius = lineRadius,
            )
            val dot = 3.5f * s
            drawCircle(
                color = accent,
                radius = dot / 2f,
                center = Offset(w - pad - dot / 2f, firstLine + lineHeight / 2f),
            )
            val secondLine = firstLine + lineHeight + 2.5f * s
            val keywordWidth = w * 0.14f
            drawRoundRect(
                color = keyword,
                topLeft = Offset(pad, secondLine),
                size = Size(keywordWidth, lineHeight),
                cornerRadius = lineRadius,
            )
            drawRoundRect(
                color = body.copy(alpha = body.alpha * 0.82f),
                topLeft = Offset(pad + keywordWidth + 2f * s, secondLine),
                size = Size(w * 0.26f, lineHeight),
                cornerRadius = lineRadius,
            )
            val bandTop = secondLine + lineHeight + 4f * s
            val bandWidth = w - pad * 2f
            val bandHeight = h - pad - bandTop
            val bandRadius = CornerRadius(3f * s, 3f * s)
            drawRoundRect(
                color = band,
                topLeft = Offset(pad, bandTop),
                size = Size(bandWidth, bandHeight),
                cornerRadius = bandRadius,
            )
            drawRoundRect(
                color = border,
                topLeft = Offset(pad + 0.25f * s, bandTop + 0.25f * s),
                size = Size(bandWidth - 0.5f * s, bandHeight - 0.5f * s),
                cornerRadius = bandRadius,
                style = Stroke(width = 0.5f * s),
            )
            val tokenHeight = 2.5f * s
            val tokenTop = bandTop + (bandHeight - tokenHeight) / 2f
            var x = pad + 4f * s
            for ((color, fraction) in listOf(keyword to 0.18f, string to 0.22f, type to 0.16f)) {
                val tokenWidth = w * fraction
                drawRoundRect(
                    color = color,
                    topLeft = Offset(x, tokenTop),
                    size = Size(tokenWidth, tokenHeight),
                    cornerRadius = CornerRadius(tokenHeight / 2f, tokenHeight / 2f),
                )
                x += tokenWidth + 2f * s
            }
        }
        drawRoundRect(
            color = outline.copy(alpha = outline.alpha * 0.9f),
            topLeft = Offset(0.5f * s, 0.5f * s),
            size = Size(w - 1f * s, h - 1f * s),
            cornerRadius = CornerRadius(corner - 0.5f * s, corner - 0.5f * s),
            style = Stroke(width = 1f * s),
        )
    }
}

/**
 * The real transcript rows for the Themes stage, provided by a module that sees
 * `:feature:transcript` (Home provides it where it hosts Settings). Without one,
 * [ImitationTranscriptPreview] draws the same slice from the theme's palette.
 */
val LocalAppearanceTranscriptPreview = staticCompositionLocalOf<(@Composable () -> Unit)?> { null }

/** The Themes stage. */
@Composable
private fun AppearanceTranscriptPreview(theme: AppTheme, isDark: Boolean) {
    val rows = LocalAppearanceTranscriptPreview.current
    val density = LocalDensity.current
    val style = OpenCodeTheme.style.style
    val backdrop = OpenCodeTheme.backdrop
    val previewDescription = stringResource(R.string.settings_themes_preview_description)
    Box(
        Modifier
            .fillMaxWidth()
            .clearAndSetSemantics {
                contentDescription = previewDescription
                stateDescription = theme.title
            },
    ) {
        OpenCodeTheme(theme = theme, appearance = if (isDark) AppearanceColorScheme.Dark else AppearanceColorScheme.Light, style = style, backdrop = backdrop) {
            CompositionLocalProvider(LocalDensity provides Density(density.density, min(density.fontScale, PreviewMaxFontScale))) {
                if (rows != null) rows() else ImitationTranscriptPreview(theme, isDark)
            }
        }
        // Keep sample rows inert while allowing the settings list to scroll.
        Box(Modifier.matchParentSize().pointerInput(Unit) {})
    }
}

/** XLarge body (19 sp) over Large (17 sp). */
private const val PreviewMaxFontScale = 19f / 17f

/** The palette-drawn stand-in for [LocalAppearanceTranscriptPreview] when no host provides rows. */
@Composable
private fun ImitationTranscriptPreview(theme: AppTheme, isDark: Boolean) {
    val v = rememberThemeDefinition(theme).variant(isDark)
    val mono = OpenCodeFonts.monospace
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(top = 8.dp),
    ) {
        Box(Modifier.fillMaxWidth().padding(start = 48.dp), contentAlignment = Alignment.CenterEnd) {
            Surface(
                color = v.userBubble.color,
                shape = RoundedCornerShape(OpenCodeRadius.card),
            ) {
                Text(
                    stringResource(R.string.settings_themes_preview_user_message),
                    style = SettingsText.title,
                    color = v.text.color,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        val fileName = "SessionView.swift"
        val reply = stringResource(R.string.settings_themes_preview_reply, fileName)
        val fileNameStart = reply.indexOf(fileName)
        Text(
            buildAnnotatedString {
                if (fileNameStart < 0) {
                    append(reply)
                } else {
                    append(reply.substring(0, fileNameStart))
                    withStyle(SpanStyle(fontFamily = mono, background = v.surfaceStrong.color, fontSize = 15.sp)) {
                        append(fileName)
                    }
                    append(reply.substring(fileNameStart + fileName.length))
                }
            },
            style = SettingsText.title,
            color = v.bodyText.color,
        )
        Spacer(Modifier.height(10.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(OpenCodeRadius.sm))
                .background(v.codeBand.color)
                .horizontalScroll(rememberScrollState())
                .padding(12.dp),
        ) {
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(color = v.syntaxKeyword.color)) { append("struct ") }
                    withStyle(SpanStyle(color = v.syntaxType.color)) { append("SessionSummary") }
                    append(": ")
                    withStyle(SpanStyle(color = v.syntaxType.color)) { append("Equatable") }
                    append(" {\n  ")
                    withStyle(SpanStyle(color = v.syntaxKeyword.color)) { append("var ") }
                    append("title: ")
                    withStyle(SpanStyle(color = v.syntaxType.color)) { append("String") }
                    append("\n  ")
                    withStyle(SpanStyle(color = v.syntaxKeyword.color)) { append("var ") }
                    append("isRunning: ")
                    withStyle(SpanStyle(color = v.syntaxType.color)) { append("Bool") }
                    append("\n  ")
                    withStyle(SpanStyle(color = v.syntaxKeyword.color)) { append("var ") }
                    append("detail = ")
                    withStyle(SpanStyle(color = v.syntaxString.color)) {
                        append("\"A deliberately long line to inspect horizontal scrolling on a narrow phone display\"")
                    }
                    append("\n}")
                },
                style = SettingsText.summary.copy(fontFamily = mono),
                color = v.text.color,
                softWrap = false,
            )
        }
    }
}
