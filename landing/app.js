/* Kaleido — Visual Edition
   Backdrop Lab, live shader stage, lightbox and page interactions.
   Classic script (no modules) so the page works from file:// as well as HTTP. */
(function () {
  'use strict';

  var root = document.documentElement;
  root.classList.remove('no-js');
  root.classList.add('js');

  var STYLES = ['Aurora', 'Glass', 'Terminal', 'Neon'];
  var DEFAULT_VARIANT = { Aurora: 'Ribbons', Glass: 'Caustics', Terminal: 'Trace', Neon: 'Fibers' };
  var SKIN_MODE = { Aurora: 'dark', Glass: 'light', Terminal: 'dark', Neon: 'dark' };
  var REST_PHASE = 0.125;
  var LOOP_MS = 22000;
  var MAX_W = 1280;
  var MAX_H = 860;
  var MAX_DPR = 2;

  var backdrops = Array.isArray(window.OPENCODE_BACKDROPS) ? window.OPENCODE_BACKDROPS : [];
  var palettes = Array.isArray(window.OPENCODE_PALETTES) ? window.OPENCODE_PALETTES : [];
  var entries = new Map(backdrops.map(function (e) { return [e.key, e]; }));
  var palettesById = new Map(palettes.map(function (p) { return [p.id, p]; }));

  function $(sel, ctx) { return (ctx || document).querySelector(sel); }
  function $$(sel, ctx) { return Array.prototype.slice.call((ctx || document).querySelectorAll(sel)); }

  /* ---------- localization ---------- */
  var LANG_KEY = 'oc-landing-lang';
  var I18N = {
    en: {
      'meta.title': 'Kaleido — Visual Edition',
      'meta.description': 'Kaleido — Visual Edition. Sixteen real-time AGSL backdrops, four hand-tuned styles and colours that follow every theme. The rolling visual pre-release for Android.',
      'skip': 'Skip to content',
      'brand.home': 'Kaleido — Visual Edition, back to top',
      'nav.primary': 'Primary',
      'nav.backdrops': 'Backdrops',
      'nav.styles': 'Styles',
      'nav.screens': 'Screens',
      'nav.notes': 'Field notes',
      'nav.download': 'Download',
      'lang.group': 'Language',
      'lang.en': 'English',
      'lang.ru': 'Russian',
      'lang.label': 'Language',
      'menu.open': 'Open menu',
      'menu.close': 'Close menu',
      'menu.label': 'Menu',
      'nav.mobile': 'Mobile',
      'hero.title': '<span class="hero__title-sans"><span class="hero__line">The terminal</span> <span class="hero__line">never looked</span></span> <span class="hero__title-serif">this alive.</span>',
      'hero.sub': 'Kaleido puts the full coding agent in your pocket. This visual build adds sixteen real-time AGSL backdrops, four hand-tuned styles and colours that follow every theme — light, dark or high contrast.',
      'hero.cta.download': 'Download APK',
      'hero.cta.play': 'Play with the backdrops',
      'hero.meta.label': 'Build details',
      'hero.meta.android': 'Android 13+',
      'hero.meta.size': '54.8 MB',
      'hero.meta.build': 'signed visual build',
      'hero.alt.dark': 'Kaleido session in dark mode with the Aurora · Ribbons backdrop',
      'hero.alt.light': 'Kaleido session in light mode with the Aurora · Veil backdrop',
      'hero.chip.light': 'Aurora · Veil — light',
      'hero.chip.loop': '<span class="chip__key">22 s</span> drift loop',
      'hero.scroll.aria': 'Scroll to the Backdrop Lab',
      'hero.scroll.label': 'Scroll',
      'hero.coords': 'FIG. 01 — SIGNAL NOCTURNE / SIXTEEN SHADERS',
      'ticker.aria': 'All sixteen backdrops',
      'lab.overline': 'Backdrop Lab',
      'lab.title': 'Sixteen backdrops. <em>One canvas.</em>',
      'lab.lede': 'Every tile below is the real shader from the app, compiled in your browser as WebGL2. Pick a style, a variant, a mood and a theme — the whole lab repaints itself in the theme’s own colours.',
      'lab.meta': 'Live WebGL2 <span aria-hidden="true">·</span> rest phase 0.125 <span aria-hidden="true">·</span>&nbsp;22&nbsp;s&nbsp;loop',
      'lab.hud.phase': 'PHASE',
      'desc.aurora.ribbons': 'Flow of silk ribbons',
      'desc.aurora.veil': 'Curtains of light',
      'desc.aurora.ripples': 'Concentric waves',
      'desc.aurora.halo': 'Orbiting rings',
      'desc.glass.caustics': 'Refracted light contours',
      'desc.glass.prism': 'Spectral beams',
      'desc.glass.bokeh': 'Soft out-of-focus discs',
      'desc.glass.facets': 'Crystal shards',
      'desc.terminal.trace': 'Oscilloscope waveforms',
      'desc.terminal.rain': 'Falling glyph streams',
      'desc.terminal.circuit': 'PCB traces and pads',
      'desc.terminal.radar': 'Sweep with a fading tail',
      'desc.neon.fibers': 'Woven laser strands',
      'desc.neon.grid': 'Perspective horizon grid',
      'desc.neon.tunnel': 'Warping rectangular tunnel',
      'desc.neon.bolt': 'Branching lightning',
      'lab.corePalette': 'Core palette',
      'lab.legibility.aria': 'Legibility check with a sample transcript',
      'lab.legibility.label': 'Legibility check',
      'mode.dark': 'Dark',
      'mode.light': 'Light',
      'lab.legibility.user': 'Refactor the parser and keep the diff small.',
      'lab.legibility.reply': 'Done — split the tokenizer from the cursor and left the public API alone.',
      'lab.legibility.thought': 'Thought · collapsed',
      'lab.legibility.activity': '3 files edited · 12 commands',
      'lab.group.mode.aria': 'Colour mode',
      'lab.label.mode': 'Mode',
      'lab.group.theme.aria': 'Theme',
      'lab.label.theme': 'Theme',
      'lab.label.wildcard': 'Wildcard',
      'lab.shuffle': 'Shuffle',
      'lab.pause': 'Pause',
      'lab.play': 'Play',
      'lab.pause.aria': 'Pause backdrop drift',
      'lab.resume.aria': 'Resume backdrop drift',
      'lab.keys': '<span class="console__keys-label">Shortcuts</span><span class="key-hint"><kbd>1</kbd>–<kbd>4</kbd> style</span><span class="key-hint"><kbd>←</kbd><kbd>→</kbd> variant</span><span class="key-hint"><kbd>M</kbd> dark / light</span><span class="key-hint"><kbd>T</kbd> theme</span><span class="key-hint"><kbd>S</kbd> shuffle</span><span class="key-hint"><kbd>P</kbd> pause drift</span><span class="key-hint"><kbd>K</kbd> kaleido</span>',
      'lab.group.style.aria': 'Style',
      'lab.label.style': 'Style',
      'lab.hint.label': 'One memory per style',
      'lab.group.aurora.desc': 'Soft colour blooms behind the canvas, rounder cards and a gentle drift.',
      'lab.group.glass.desc': 'Translucent cards with a lit edge and airy corners.',
      'lab.group.terminal.desc': 'Sharp corners and a quiet monochrome frame.',
      'lab.group.neon.desc': 'Accent glow over deep surfaces with crisp light edges.',
      'lab.group.aurora.state': 'On stage · Ribbons',
      'lab.group.glass.state': 'Remembers Caustics',
      'lab.group.terminal.state': 'Remembers Trace',
      'lab.group.neon.state': 'Remembers Fibers',
      'aria.backdrops.aurora': 'Aurora backdrops',
      'aria.backdrops.glass': 'Glass backdrops',
      'aria.backdrops.terminal': 'Terminal backdrops',
      'aria.backdrops.neon': 'Neon backdrops',
      'lab.note': 'Static previews sit at the app’s rest phase, 0.125. In the app the drift runs on a 22-second loop and settles when Reduce Motion is on.',
      'styles.overline': 'Four skins',
      'styles.title': 'Four moods. <em>Zero half-measures.</em>',
      'styles.lede': 'Four hand-tuned skins share one canvas. Each bends the same shader into its own material — soft bloom, lit glass, a monochrome signal or raw neon — with four backdrops apiece.',
      'styles.aurora.tag': 'Aurora · Ribbons — still 0.125 / dark',
      'styles.glass.tag': 'Glass · Caustics — still 0.125 / light',
      'styles.terminal.tag': 'Terminal · Trace — still 0.125 / dark',
      'styles.neon.tag': 'Neon · Fibers — still 0.125 / dark',
      'styles.aurora.tagline': 'Light as a material.',
      'styles.glass.tagline': 'Refraction, not decoration.',
      'styles.terminal.tagline': 'Signal in the noise.',
      'styles.neon.tagline': 'High voltage, low effort.',
      'styles.open': 'Open in the lab',
      'screens.overline': 'Shot on device',
      'screens.title': 'Not renders. <em>Real screens.</em>',
      'screens.lede': 'Captured on the Android emulator from the signed visual build. Phone at 1080 × 2400; tablet at 1280 × 800 dp in landscape.',
      'screens.meta': 'Click any frame to open it full size',
      'shots.veilLight.title': 'Aurora · Veil — light',
      'shots.veilLight.caption': 'A deep multiply tint keeps dark text crisp on a pale canvas.',
      'shots.veilLight.tag': 'Phone · 1080 × 2400',
      'shots.veilLight.alt': 'Aurora · Veil — light: a light session with a pale multiply-tinted backdrop.',
      'shots.ribbonsDark.title': 'Aurora · Ribbons — dark',
      'shots.ribbonsDark.caption': 'Hot-core emission in the theme palette, nothing between you and the code.',
      'shots.ribbonsDark.tag': 'Phone · 1080 × 2400',
      'shots.ribbonsDark.alt': 'Aurora · Ribbons — dark: a dark session with bright silk ribbons behind the interface.',
      'shots.pickerLight.title': 'The picker, light',
      'shots.pickerLight.caption': 'Four Aurora backdrops, live previews, remembered per style.',
      'shots.pickerLight.tag': 'Phone · 1080 × 2400',
      'shots.pickerLight.alt': 'The Appearance picker in light mode showing four Aurora backdrop previews.',
      'shots.pickerDark.title': 'The picker, dark',
      'shots.pickerDark.caption': 'Aurora · Veil selected — the whole app repaints.',
      'shots.pickerDark.tag': 'Phone · 1080 × 2400',
      'shots.pickerDark.alt': 'The Appearance picker in dark mode with Aurora · Veil selected.',
      'shots.thoughts.title': 'Thoughts, collapsed',
      'shots.thoughts.caption': 'Thoughts fold into one line; tap to open, tap to fold back.',
      'shots.thoughts.tag': 'Phone · 1080 × 2400',
      'shots.thoughts.alt': 'A dark session screen showing collapsed thoughts above the tool activity.',
      'shots.classicFlat.title': 'Classic stays flat',
      'shots.classicFlat.caption': 'No backdrop section, no shader, no drift.',
      'shots.classicFlat.tag': 'Phone · 1080 × 2400',
      'shots.classicFlat.alt': 'The Appearance picker in Classic style: flat surfaces with no backdrop section.',
      'screens.note.fig': 'FIG. 01 — 06',
      'screens.note.kicker': 'Emulator capture',
      'screens.note.quote': 'Real pixels, <em>zero retouching.</em>',
      'screens.note.body': 'Tap any frame to open it full size. Screenshots come straight from the signed build running on the Android emulator — status bar, motion and all.',
      'screens.note.build': 'Signed visual build',
      'screens.tablet.overline': 'Large screens',
      'screens.tablet.title': '1280 × 800&nbsp;dp, <em>no phone tricks.</em>',
      'screens.tablet.body': 'The Backdrop picker steps from two columns to four across the width, and the same live shader runs edge to edge behind the session.',
      'screens.tablet.specsAria': 'Tablet details',
      'screens.tablet.spec1': '16:10 landscape',
      'screens.tablet.spec2': 'Two-pane session',
      'screens.tablet.spec3': 'Four tiles across',
      'shots.tabletLight.title': 'Glass · Facets — light on tablet',
      'shots.tabletLight.shortTitle': 'Glass · Facets, light',
      'shots.tabletLight.caption': 'Two panes, one live shader running edge to edge behind the session.',
      'shots.tabletLight.tag': 'Tablet · 1280 × 800 dp',
      'shots.tabletLight.alt': 'Tablet landscape screenshot of a light session in Glass · Facets styling with the sidebar, transcript and right pane.',
      'shots.tabletDark.title': 'Four across, dark',
      'shots.tabletDark.shortTitle': 'Four across, dark',
      'shots.tabletDark.caption': 'The Backdrop picker steps up to four tiles in a row on tablet.',
      'shots.tabletDark.tag': 'Tablet · 1280 × 800 dp',
      'shots.tabletDark.alt': 'Tablet landscape screenshot of the dark Appearance picker with four backdrop tiles across the width.',
      'screens.palettes.title': 'Same shader, eight palettes.',
      'screens.palettes.note': 'Six dark frames, six light frames. The backdrop repaints with every theme’s own tokens — hover to hold a row.',
      'screens.palettes.darkAria': 'Dark theme screenshots',
      'screens.palettes.lightAria': 'Light theme screenshots',
      'palette.dark.matrix': 'Matrix theme in dark mode with the Neon · Grid backdrop',
      'palette.dark.gruvbox': 'Gruvbox theme in dark mode with the Aurora · Halo backdrop',
      'palette.dark.rosepine': 'Rosé Pine theme in dark mode with the Glass · Prism backdrop',
      'palette.dark.tokyonight': 'Tokyo Night theme in dark mode with the Terminal · Rain backdrop',
      'palette.dark.catppuccin': 'Catppuccin theme in dark mode with the Glass · Caustics backdrop',
      'palette.dark.dracula': 'Dracula theme in dark mode with the Terminal · Radar backdrop',
      'palette.light.tokyonight': 'Tokyo Night theme in light mode with the Aurora · Halo backdrop',
      'palette.light.gruvbox': 'Gruvbox theme in light mode with the Glass · Bokeh backdrop',
      'palette.light.rosepine': 'Rosé Pine theme in light mode with the Neon · Tunnel backdrop',
      'palette.light.github': 'GitHub theme in light mode with the Terminal · Trace backdrop',
      'palette.light.catppuccin': 'Catppuccin theme in light mode with the Aurora · Ripples backdrop',
      'palette.light.dracula': 'Dracula theme in light mode with the Neon · Bolt backdrop',
      'notes.overline': 'Field notes',
      'notes.title': 'Engineered to sit <em>behind</em> the work.',
      'notes.lede': 'Eight decisions that keep the motion on the canvas and the interface out of your way.',
      'notes.quote': 'A backdrop should never win a fight with <em>your code.</em>',
      'notes.quoteBody': 'It is the one rule every shader, token and animation in the app answers to. Hot cores stay behind cards, light mode multiplies a deep tint into the canvas, and motion settles whenever it stops being useful — out of the foreground, under Reduce Motion or in Calm.',
      'notes.1.title': 'Real shaders, not gradients',
      'notes.1.body': 'Sixteen AGSL programs draw every frame on the GPU; this page runs the same sources as WebGL2.',
      'notes.2.title': 'Theme-true colour',
      'notes.2.body': 'Hot cores, deep tints and all three accents come from the active theme’s palette tokens, in light and dark.',
      'notes.3.title': 'One memory per style',
      'notes.3.body': 'Aurora can keep Veil while Glass keeps Facets; every choice persists in app storage.',
      'notes.4.title': 'Light is not an afterthought',
      'notes.4.body': 'Light mode multiplies a deep tint onto the theme canvas, with a per-variant gain so every backdrop stays subtle and legible.',
      'notes.5.title': 'Motion that knows when to stop',
      'notes.5.body': 'The drift pauses when the app is not in front; Reduce Motion or Calm holds the rest frame.',
      'notes.6.title': 'High contrast, handled',
      'notes.6.body': 'Shader strength drops to 60% so the canvas never competes with text.',
      'notes.7.title': 'Classic stays flat',
      'notes.7.body': 'No backdrop section, no shader, no drift; the flat style is untouched.',
      'notes.8.title': 'Quiet interface details',
      'notes.8.body': 'Thoughts start collapsed; backdrop tiles are 48 dp touch targets; the grid is two across on a phone and four on a tablet.',
      'notes.spec.aria': 'At a glance',
      'notes.spec.1': '<strong>16</strong> AGSL shaders',
      'notes.spec.2': '<strong>4</strong> styles',
      'notes.spec.3': '<strong>8</strong> palettes shown',
      'notes.spec.4': 'Dark + Light',
      'notes.spec.5': '<strong>60%</strong> high-contrast strength',
      'notes.spec.6': '<strong>22 s</strong> drift loop',
      'notes.spec.7': '<strong>48 dp</strong> touch targets',
      'notes.spec.8': 'Android 13+',
      'cta.overline': 'Download',
      'cta.title': 'Put a little <em>voltage</em> in your pocket.',
      'cta.copy': 'The rolling visual pre-release for Android. Every build is signed by CI with the fork’s fixed visual key, so each new one installs straight over the last and keeps your data.',
      'cta.release': 'Release page',
      'cta.source': 'Source',
      'cta.manifest.title': 'Build manifest',
      'cta.manifest.badge': 'Signed · Visual',
      'cta.manifest.version': 'Version',
      'cta.manifest.versionCode': 'Version code',
      'cta.manifest.size': 'Size',
      'cta.manifest.sizeValue': '54.8 MB <span>(54,808,436 bytes)</span>',
      'cta.manifest.android': 'Android',
      'cta.manifest.androidValue': '13+ <span>(minSdk 33)</span>',
      'cta.term.title': 'Install from the terminal',
      'cta.term.result': '<span class="term__ok">Success</span> — data preserved',
      'cta.term.note': 'Installs over any earlier build signed with the same visual key.',
      'footer.fork': 'Fork of <a href="https://github.com/anomalyco/opencode-mobile" target="_blank" rel="noopener noreferrer">anomalyco/opencode-mobile</a>&nbsp;· branch <code>visual/premium</code>&nbsp;· commit <code data-manifest="commit">9bf01f9</code>',
      'footer.nav.aria': 'Footer',
      'footer.release': 'Release',
      'footer.upstream': 'Upstream',
      'footer.top': 'Back to top',
      'footer.base': 'No cookies. No analytics. No CDN fonts. Three files and sixteen shaders.',
      'lightbox.closeAria': 'Close preview',
      'lightbox.close': 'Close',
      'lightbox.prevAria': 'Previous screenshot',
      'lightbox.nextAria': 'Next screenshot',
      'lightbox.hint': 'Click outside or press Esc to close · ← → to browse',
      'lightbox.fallbackTitle': 'Screenshot',
      'group.onStage': 'On stage · {variant}',
      'group.remembers': 'Remembers {variant}',
      'status.styleRestored': 'Style {style} restored, showing {variant}.',
      'status.selected': 'Selected {style} · {variant}.',
      'status.modeDark': 'Dark mode.',
      'status.modeLight': 'Light mode.',
      'status.palette': '{palette} palette.',
      'status.shuffled': 'Shuffled to {style} · {variant}.',
      'status.styleOpen': 'Style {style} open in the lab.',
      'status.driftPaused': 'Backdrop drift paused at phase {phase}.',
      'status.driftResumed': 'Backdrop drift resumed.',
      'status.kaleido': 'Kaleido burst — spectrum spun 360°.',
      'toTop.aria': 'Back to top',
      'copy.action': 'Copy',
      'copy.copied': 'Copied',
      'copy.manual': 'Press Ctrl+C',
      'copy.aria.hash': 'Copy SHA-256',
      'copy.aria.adb': 'Copy ADB install command',
      'copy.status.hash': 'SHA-256 copied to clipboard.',
      'copy.status.adb': 'ADB install command copied to clipboard.',
      'copy.status.fail': 'Copy failed. Select the text and copy it manually.'
    },
    ru: {
      'meta.title': 'Kaleido — Visual Edition: терминал, который ожил',
      'meta.description': 'Kaleido — Visual Edition. Шестнадцать AGSL-фонов, работающих в реальном времени, четыре выверенных стиля и цвета, которые следуют за выбранной темой. Постоянно обновляемый визуальный предрелиз для Android.',
      'skip': 'Перейти к содержимому',
      'brand.home': 'Kaleido — Visual Edition, наверх',
      'nav.primary': 'Основная навигация',
      'nav.backdrops': 'Фоны',
      'nav.styles': 'Стили',
      'nav.screens': 'Экраны',
      'nav.notes': 'Заметки',
      'nav.download': 'Скачать',
      'lang.group': 'Язык',
      'lang.en': 'Английский',
      'lang.ru': 'Русский',
      'lang.label': 'Язык',
      'menu.open': 'Открыть меню',
      'menu.close': 'Закрыть меню',
      'menu.label': 'Меню',
      'nav.mobile': 'Мобильная навигация',
      'hero.title': '<span class="hero__title-sans"><span class="hero__line">Терминал</span> <span class="hero__line">ещё никогда</span> <span class="hero__line">не выглядел</span></span> <span class="hero__title-serif">так живо.</span>',
      'hero.sub': 'Kaleido кладёт полноценного агента-программиста прямо в карман. Визуальная сборка добавляет шестнадцать AGSL-фонов, работающих в реальном времени, четыре выверенных стиля и цвета, которые следуют за выбранной темой — светлой, тёмной или контрастной.',
      'hero.cta.download': 'Скачать APK',
      'hero.cta.play': 'Поиграть с фонами',
      'hero.meta.label': 'Детали сборки',
      'hero.meta.android': 'Android 13+',
      'hero.meta.size': '54,8\u00a0МБ',
      'hero.meta.build': 'подписанная визуальная сборка',
      'hero.alt.dark': 'Сессия Kaleido в тёмной теме с фоном Aurora · Ribbons',
      'hero.alt.light': 'Сессия Kaleido в светлой теме с фоном Aurora · Veil',
      'hero.chip.light': 'Aurora · Veil — светлая',
      'hero.chip.loop': '<span class="chip__key">22&nbsp;с</span> цикл дрейфа',
      'hero.scroll.aria': 'Прокрутить к лаборатории фонов',
      'hero.scroll.label': 'Листай',
      'hero.coords': 'РИС. 01 — SIGNAL NOCTURNE / ШЕСТНАДЦАТЬ ШЕЙДЕРОВ',
      'ticker.aria': 'Все шестнадцать фонов',
      'lab.overline': 'Лаборатория фонов',
      'lab.title': 'Шестнадцать фонов. <em>Один холст.</em>',
      'lab.lede': 'Каждая плитка ниже — настоящий шейдер из приложения, скомпилированный в вашем браузере как WebGL2. Выберите стиль, вариант, режим и тему — и вся лаборатория перекрасится в цвета выбранной темы.',
      'lab.meta': 'Живой WebGL2 <span aria-hidden="true">·</span> фаза покоя 0.125 <span aria-hidden="true">·</span>&nbsp;цикл&nbsp;22&nbsp;с',
      'lab.hud.phase': 'ФАЗА',
      'desc.aurora.ribbons': 'Поток шёлковых лент',
      'desc.aurora.veil': 'Занавес из света',
      'desc.aurora.ripples': 'Концентрические волны',
      'desc.aurora.halo': 'Вращающиеся кольца',
      'desc.glass.caustics': 'Контуры преломлённого света',
      'desc.glass.prism': 'Спектральные лучи',
      'desc.glass.bokeh': 'Мягкие диски расфокуса',
      'desc.glass.facets': 'Кристальные осколки',
      'desc.terminal.trace': 'Кривые осциллографа',
      'desc.terminal.rain': 'Струи падающих глифов',
      'desc.terminal.circuit': 'Печатные дорожки и контакты',
      'desc.terminal.radar': 'Развёртка с затухающим шлейфом',
      'desc.neon.fibers': 'Плетение лазерных нитей',
      'desc.neon.grid': 'Перспективная сетка горизонта',
      'desc.neon.tunnel': 'Уносящийся прямоугольный туннель',
      'desc.neon.bolt': 'Ветвящиеся молнии',
      'lab.corePalette': 'Основная палитра',
      'lab.legibility.aria': 'Проверка читаемости на примере переписки',
      'lab.legibility.label': 'Проверка читаемости',
      'mode.dark': 'Тёмный',
      'mode.light': 'Светлый',
      'lab.legibility.user': 'Отрефактори парсер и не раздувай дифф.',
      'lab.legibility.reply': 'Готово — отделил токенизатор от курсора, публичный API не тронул.',
      'lab.legibility.thought': 'Размышления · свёрнуты',
      'lab.legibility.activity': 'Изменено 3\u00a0файла · 12\u00a0команд',
      'lab.group.mode.aria': 'Цветовой режим',
      'lab.label.mode': 'Режим',
      'lab.group.theme.aria': 'Тема',
      'lab.label.theme': 'Тема',
      'lab.label.wildcard': 'Рулетка',
      'lab.shuffle': 'Перемешать',
      'lab.pause': 'Пауза',
      'lab.play': 'Продолжить',
      'lab.pause.aria': 'Поставить дрейф фона на паузу',
      'lab.resume.aria': 'Возобновить дрейф фона',
      'lab.keys': '<span class="console__keys-label">Горячие клавиши</span><span class="key-hint"><kbd>1</kbd>–<kbd>4</kbd> стиль</span><span class="key-hint"><kbd>←</kbd><kbd>→</kbd> вариант</span><span class="key-hint"><kbd>M</kbd> тёмный / светлый</span><span class="key-hint"><kbd>T</kbd> тема</span><span class="key-hint"><kbd>S</kbd> перемешать</span><span class="key-hint"><kbd>P</kbd> пауза дрейфа</span><span class="key-hint"><kbd>K</kbd> калейдо</span>',
      'lab.group.style.aria': 'Стиль',
      'lab.label.style': 'Стиль',
      'lab.hint.label': 'У каждого стиля — своя память',
      'lab.group.aurora.desc': 'Мягкие цветовые пятна за холстом, округлые карточки и неспешный дрейф.',
      'lab.group.glass.desc': 'Полупрозрачные карточки со светящимся краем и воздушными углами.',
      'lab.group.terminal.desc': 'Острые углы и сдержанная монохромная рамка.',
      'lab.group.neon.desc': 'Акцентное свечение на глубоких поверхностях и чёткие световые кромки.',
      'lab.group.aurora.state': 'На сцене · Ribbons',
      'lab.group.glass.state': 'Помнит Caustics',
      'lab.group.terminal.state': 'Помнит Trace',
      'lab.group.neon.state': 'Помнит Fibers',
      'aria.backdrops.aurora': 'Фоны Aurora',
      'aria.backdrops.glass': 'Фоны Glass',
      'aria.backdrops.terminal': 'Фоны Terminal',
      'aria.backdrops.neon': 'Фоны Neon',
      'lab.note': 'Статичные превью застыли на фазе покоя приложения — 0.125. В самом приложении дрейф идёт 22-секундными циклами и замирает, когда включено Reduce Motion.',
      'styles.overline': 'Четыре оболочки',
      'styles.title': 'Четыре настроения. <em>Без полумер.</em>',
      'styles.lede': 'Четыре оболочки, настроенные вручную, делят один холст. Каждая превращает один и тот же шейдер в собственный материал — мягкое свечение, светящееся стекло, монохромный сигнал или чистый неон — и добавляет по четыре фона.',
      'styles.aurora.tag': 'Aurora · Ribbons — стоп-кадр 0.125 / тёмный',
      'styles.glass.tag': 'Glass · Caustics — стоп-кадр 0.125 / светлый',
      'styles.terminal.tag': 'Terminal · Trace — стоп-кадр 0.125 / тёмный',
      'styles.neon.tag': 'Neon · Fibers — стоп-кадр 0.125 / тёмный',
      'styles.aurora.tagline': 'Свет как материал.',
      'styles.glass.tagline': 'Рефракция, а не декор.',
      'styles.terminal.tagline': 'Сигнал в шуме.',
      'styles.neon.tagline': 'Высокий вольтаж, минимум усилий.',
      'styles.open': 'Открыть в лаборатории',
      'screens.overline': 'Снято на устройстве',
      'screens.title': 'Не рендеры. <em>Настоящие скриншоты.</em>',
      'screens.lede': 'Снято на эмуляторе Android с подписанной визуальной сборки. Телефон — 1080\u00a0×\u00a02400; планшет — 1280\u00a0×\u00a0800\u00a0dp в альбомной ориентации.',
      'screens.meta': 'Нажмите на любой кадр, чтобы открыть его в полном размере',
      'shots.veilLight.title': 'Aurora · Veil — светлая',
      'shots.veilLight.caption': 'Плотный слой в режиме умножения держит тёмный текст чётким на светлом холсте.',
      'shots.veilLight.tag': 'Телефон · 1080\u00a0×\u00a02400',
      'shots.veilLight.alt': 'Aurora · Veil — светлая: светлая сессия со светлым фоном, затемнённым умножением.',
      'shots.ribbonsDark.title': 'Aurora · Ribbons — тёмная',
      'shots.ribbonsDark.caption': 'Горячее ядро светится в палитре темы — между вами и кодом ничего нет.',
      'shots.ribbonsDark.tag': 'Телефон · 1080\u00a0×\u00a02400',
      'shots.ribbonsDark.alt': 'Aurora · Ribbons — тёмная: тёмная сессия с яркими шёлковыми лентами за интерфейсом.',
      'shots.pickerLight.title': 'Выбор фона, светлая',
      'shots.pickerLight.caption': 'Четыре фона Aurora, живые превью и собственная память для каждого стиля.',
      'shots.pickerLight.tag': 'Телефон · 1080\u00a0×\u00a02400',
      'shots.pickerLight.alt': 'Экран выбора оформления в светлом режиме с четырьмя превью фонов Aurora.',
      'shots.pickerDark.title': 'Выбор фона, тёмная',
      'shots.pickerDark.caption': 'Выбран Aurora · Veil — и всё приложение перекрашивается.',
      'shots.pickerDark.tag': 'Телефон · 1080\u00a0×\u00a02400',
      'shots.pickerDark.alt': 'Экран выбора оформления в тёмном режиме с выбранным Aurora · Veil.',
      'shots.thoughts.title': 'Размышления свёрнуты',
      'shots.thoughts.caption': 'Размышления складываются в одну строку: тап — раскрыть, ещё тап — свернуть.',
      'shots.thoughts.tag': 'Телефон · 1080\u00a0×\u00a02400',
      'shots.thoughts.alt': 'Тёмный экран сессии со свёрнутыми размышлениями над списком действий инструментов.',
      'shots.classicFlat.title': 'Classic остаётся плоским',
      'shots.classicFlat.caption': 'Никаких фонов, шейдеров и дрейфа.',
      'shots.classicFlat.tag': 'Телефон · 1080\u00a0×\u00a02400',
      'shots.classicFlat.alt': 'Экран выбора оформления в стиле Classic: плоские поверхности без раздела фонов.',
      'screens.note.fig': 'РИС. 01 — 06',
      'screens.note.kicker': 'Кадры с эмулятора',
      'screens.note.quote': 'Настоящие пиксели, <em>ноль ретуши.</em>',
      'screens.note.body': 'Нажмите на любой кадр, чтобы открыть его в полном размере. Скриншоты сняты прямо с подписанной сборки, запущенной на эмуляторе Android — со строкой состояния, анимацией и всем остальным.',
      'screens.note.build': 'Подписанная визуальная сборка',
      'screens.tablet.overline': 'Большие экраны',
      'screens.tablet.title': '1280 × 800&nbsp;dp — <em>без телефонных компромиссов.</em>',
      'screens.tablet.body': 'Выбор фона растёт с двух колонок до четырёх на всю ширину, а один и тот же живой шейдер тянется от края до края за сессией.',
      'screens.tablet.specsAria': 'Детали планшета',
      'screens.tablet.spec1': 'Альбомная ориентация 16:10',
      'screens.tablet.spec2': 'Двухпанельная сессия',
      'screens.tablet.spec3': 'Четыре плитки в ряд',
      'shots.tabletLight.title': 'Glass · Facets — светлая тема на планшете',
      'shots.tabletLight.shortTitle': 'Glass · Facets, светлая',
      'shots.tabletLight.caption': 'Две панели и один живой шейдер от края до края за сессией.',
      'shots.tabletLight.tag': 'Планшет · 1280\u00a0×\u00a0800\u00a0dp',
      'shots.tabletLight.alt': 'Скриншот планшета в альбомной ориентации: светлая сессия в стиле Glass · Facets с боковой панелью, перепиской и правой панелью.',
      'shots.tabletDark.title': 'Четыре в ряд, тёмная',
      'shots.tabletDark.shortTitle': 'Четыре в ряд, тёмная',
      'shots.tabletDark.caption': 'На планшете выбор фона вырастает до четырёх плиток в ряд.',
      'shots.tabletDark.tag': 'Планшет · 1280\u00a0×\u00a0800\u00a0dp',
      'shots.tabletDark.alt': 'Скриншот планшета в альбомной ориентации: тёмный экран выбора оформления с четырьмя плитками фонов в ряд.',
      'screens.palettes.title': 'Один шейдер, восемь палитр.',
      'screens.palettes.note': 'Шесть тёмных кадров, шесть светлых. Фон перекрашивается под токены каждой темы — наведите курсор, чтобы остановить ряд.',
      'screens.palettes.darkAria': 'Скриншоты тёмных тем',
      'screens.palettes.lightAria': 'Скриншоты светлых тем',
      'palette.dark.matrix': 'Тема Matrix в тёмном режиме с фоном Neon · Grid',
      'palette.dark.gruvbox': 'Тема Gruvbox в тёмном режиме с фоном Aurora · Halo',
      'palette.dark.rosepine': 'Тема Rosé Pine в тёмном режиме с фоном Glass · Prism',
      'palette.dark.tokyonight': 'Тема Tokyo Night в тёмном режиме с фоном Terminal · Rain',
      'palette.dark.catppuccin': 'Тема Catppuccin в тёмном режиме с фоном Glass · Caustics',
      'palette.dark.dracula': 'Тема Dracula в тёмном режиме с фоном Terminal · Radar',
      'palette.light.tokyonight': 'Тема Tokyo Night в светлом режиме с фоном Aurora · Halo',
      'palette.light.gruvbox': 'Тема Gruvbox в светлом режиме с фоном Glass · Bokeh',
      'palette.light.rosepine': 'Тема Rosé Pine в светлом режиме с фоном Neon · Tunnel',
      'palette.light.github': 'Тема GitHub в светлом режиме с фоном Terminal · Trace',
      'palette.light.catppuccin': 'Тема Catppuccin в светлом режиме с фоном Aurora · Ripples',
      'palette.light.dracula': 'Тема Dracula в светлом режиме с фоном Neon · Bolt',
      'notes.overline': 'Полевые заметки',
      'notes.title': 'Спроектировано, чтобы оставаться <em>позади работы.</em>',
      'notes.lede': 'Восемь решений, которые держат движение на холсте, а интерфейс — там, где он не мешает.',
      'notes.quote': 'Фон никогда не должен спорить с <em>твоим кодом.</em>',
      'notes.quoteBody': 'Этому единственному правилу подчиняются все шейдеры, токены и анимации приложения. Горячие ядра остаются за карточками, светлый режим накладывает на холст глубокий оттенок умножением, а движение замирает, как только перестаёт быть полезным — когда приложение уходит с переднего плана, включён Reduce Motion или выбран Calm.',
      'notes.1.title': 'Настоящие шейдеры, а не градиенты',
      'notes.1.body': 'Шестнадцать AGSL-программ рисуют каждый кадр на GPU; эта страница запускает те же исходники как WebGL2.',
      'notes.2.title': 'Цвет — из самой темы',
      'notes.2.body': 'Горячие ядра, глубокие оттенки и все три акцента берутся из токенов палитры активной темы — и в тёмной, и в светлой.',
      'notes.3.title': 'Своя память у каждого стиля',
      'notes.3.body': 'Aurora может помнить Veil, пока Glass хранит Facets; каждый выбор сохраняется в памяти приложения.',
      'notes.4.title': 'Свет — не довесок',
      'notes.4.body': 'В светлом режиме на холст темы накладывается глубокий оттенок умножением; у каждого варианта свой коэффициент усиления, чтобы фон оставался деликатным и читаемым.',
      'notes.5.title': 'Движение знает, когда остановиться',
      'notes.5.body': 'Дрейф замирает, когда приложение не на переднем плане; Reduce Motion или Calm удерживают кадр покоя.',
      'notes.6.title': 'Высокий контраст — под контролем',
      'notes.6.body': 'Сила шейдера падает до 60%, чтобы холст никогда не спорил с текстом.',
      'notes.7.title': 'Classic остаётся плоским',
      'notes.7.body': 'Ни раздела фонов, ни шейдера, ни дрейфа — плоский стиль нетронут.',
      'notes.8.title': 'Тихие детали интерфейса',
      'notes.8.body': 'Размышления по умолчанию свёрнуты, плитки фонов — сенсорные цели 48 dp, а сетка — две плитки на телефоне и четыре на планшете.',
      'notes.spec.aria': 'Коротко о главном',
      'notes.spec.1': '<strong>16</strong>&nbsp;шейдеров AGSL',
      'notes.spec.2': '<strong>4</strong>&nbsp;стиля',
      'notes.spec.3': '<strong>8</strong>&nbsp;палитр',
      'notes.spec.4': 'Тёмная + светлая',
      'notes.spec.5': '<strong>60%</strong>&nbsp;силы в высоком контрасте',
      'notes.spec.6': '<strong>22&nbsp;с</strong>&nbsp;цикл дрейфа',
      'notes.spec.7': '<strong>48&nbsp;dp</strong>&nbsp;сенсорные цели',
      'notes.spec.8': 'Android 13+',
      'cta.overline': 'Скачать',
      'cta.title': 'Немного <em>вольтажа</em> в кармане.',
      'cta.copy': 'Постоянно обновляемый визуальный предрелиз для Android. Каждая сборка подписывается в CI фиксированным визуальным ключом форка, поэтому новая версия ставится поверх предыдущей и сохраняет данные.',
      'cta.release': 'Страница релиза',
      'cta.source': 'Исходники',
      'cta.manifest.title': 'Манифест сборки',
      'cta.manifest.badge': 'Подписано · Visual',
      'cta.manifest.version': 'Версия',
      'cta.manifest.versionCode': 'Код версии',
      'cta.manifest.size': 'Размер',
      'cta.manifest.sizeValue': '54,8&nbsp;МБ <span>(54&nbsp;808&nbsp;436 байт)</span>',
      'cta.manifest.android': 'Android',
      'cta.manifest.androidValue': '13+ <span>(minSdk 33)</span>',
      'cta.term.title': 'Установка из терминала',
      'cta.term.result': '<span class="term__ok">Готово</span> — данные сохранены',
      'cta.term.note': 'Ставится поверх любой предыдущей сборки с тем же визуальным ключом.',
      'footer.fork': 'Форк <a href="https://github.com/anomalyco/opencode-mobile" target="_blank" rel="noopener noreferrer">anomalyco/opencode-mobile</a>&nbsp;· ветка <code>visual/premium</code>&nbsp;· коммит <code data-manifest="commit">9bf01f9</code>',
      'footer.nav.aria': 'Навигация в подвале',
      'footer.release': 'Релиз',
      'footer.upstream': 'Апстрим',
      'footer.top': 'Наверх',
      'footer.base': 'Ни cookie, ни аналитики, ни шрифтов с CDN. Три файла и шестнадцать шейдеров.',
      'lightbox.closeAria': 'Закрыть просмотр',
      'lightbox.close': 'Закрыть',
      'lightbox.prevAria': 'Предыдущий скриншот',
      'lightbox.nextAria': 'Следующий скриншот',
      'lightbox.hint': 'Клик вне окна или Esc — закрыть · ← → — листать',
      'lightbox.fallbackTitle': 'Скриншот',
      'group.onStage': 'На сцене · {variant}',
      'group.remembers': 'Помнит {variant}',
      'status.styleRestored': 'Стиль {style} восстановлен, показан {variant}.',
      'status.selected': 'Выбран {style} · {variant}.',
      'status.modeDark': 'Тёмный режим.',
      'status.modeLight': 'Светлый режим.',
      'status.palette': 'Палитра {palette}.',
      'status.shuffled': 'Перемешано: {style} · {variant}.',
      'status.styleOpen': 'Стиль {style} открыт в лаборатории.',
      'status.driftPaused': 'Дрейф фона на паузе, фаза {phase}.',
      'status.driftResumed': 'Дрейф фона продолжен.',
      'status.kaleido': 'Вспышка Kaleido — спектр прокручен на 360°.',
      'toTop.aria': 'Наверх',
      'copy.action': 'Копировать',
      'copy.copied': 'Скопировано',
      'copy.manual': 'Нажмите Ctrl+C',
      'copy.aria.hash': 'Скопировать SHA-256',
      'copy.aria.adb': 'Скопировать команду ADB install',
      'copy.status.hash': 'SHA-256 скопирован в буфер обмена.',
      'copy.status.adb': 'Команда ADB install скопирована в буфер обмена.',
      'copy.status.fail': 'Не удалось скопировать. Выделите текст и скопируйте вручную.'
    }
  };

  function normalizeLang(value) {
    var code = String(value == null ? '' : value).toLowerCase().replace(/^\s+|\s+$/g, '').split(/[-_]/)[0];
    return code === 'ru' || code === 'en' ? code : '';
  }
  function detectLang() {
    var found = '';
    try { found = normalizeLang(new URLSearchParams(window.location.search).get('lang')); } catch (err) {}
    if (found) return found;
    try { found = normalizeLang(window.localStorage.getItem(LANG_KEY)); } catch (err) {}
    if (found) return found;
    try { return String(navigator.language || '').toLowerCase().indexOf('ru') === 0 ? 'ru' : 'en'; } catch (err) { return 'en'; }
  }
  var lang = detectLang();
  var dynamicSync = null;

  function lookup(code, key) {
    var dict = I18N[code] || I18N.en;
    if (Object.prototype.hasOwnProperty.call(dict, key)) return dict[key];
    if (Object.prototype.hasOwnProperty.call(I18N.en, key)) return I18N.en[key];
    return null;
  }
  function t(key, vars) {
    var value = lookup(lang, key);
    if (value == null) value = key;
    if (vars) {
      value = value.replace(/\{(\w+)\}/g, function (match, name) {
        return vars[name] != null ? String(vars[name]) : match;
      });
    }
    return value;
  }
  function applyI18nAttrs() {
    $$('[data-i18n]').forEach(function (el) {
      var value = lookup(lang, el.getAttribute('data-i18n'));
      if (value != null) el.textContent = value;
    });
    $$('[data-i18n-html]').forEach(function (el) {
      var value = lookup(lang, el.getAttribute('data-i18n-html'));
      if (value != null) el.innerHTML = value;
    });
    $$('[data-i18n-attr]').forEach(function (el) {
      String(el.getAttribute('data-i18n-attr') || '').split(';').forEach(function (pair) {
        var at = pair.indexOf(':');
        if (at < 1) return;
        var attr = pair.slice(0, at).replace(/^\s+|\s+$/g, '');
        var key = pair.slice(at + 1).replace(/^\s+|\s+$/g, '');
        var value = lookup(lang, key);
        if (attr && key && value != null) el.setAttribute(attr, value);
      });
    });
  }
  function updateLangInUrl(code) {
    try {
      if (!window.history || typeof window.history.replaceState !== 'function') return;
      var url = new URL(window.location.href);
      url.searchParams.set('lang', code);
      window.history.replaceState(null, '', url.pathname + url.search + url.hash);
    } catch (err) { /* file:// or sandboxed contexts keep the in-page language only */ }
  }
  function setLanguage(next, opts) {
    opts = opts || {};
    lang = normalizeLang(next) || 'en';
    try {
      root.setAttribute('lang', lang);
      root.setAttribute('data-lang', lang);
    } catch (err) {}
    try { applyI18nAttrs(); } catch (err) {}
    try { renderManifest(); } catch (err) {}
    $$('[data-lang-set]').forEach(function (btn) {
      var on = btn.getAttribute('data-lang-set') === lang;
      btn.setAttribute('aria-pressed', String(on));
      btn.classList.toggle('is-active', on);
    });
    if (opts.persist) {
      try { window.localStorage.setItem(LANG_KEY, lang); } catch (err) {}
    }
    if (opts.url) updateLangInUrl(lang);
    root.classList.remove('i18n-boot');
    try {
      if (window.__ocLangBootTimer) {
        window.clearTimeout(window.__ocLangBootTimer);
        window.__ocLangBootTimer = 0;
      }
    } catch (err) {}
    if (typeof dynamicSync === 'function') {
      try { dynamicSync(); } catch (err) {}
    }
  }
  function wireLangSwitchers() {
    $$('[data-lang-set]').forEach(function (btn) {
      btn.addEventListener('click', function () {
        var next = normalizeLang(btn.getAttribute('data-lang-set'));
        if (!next) return;
        setLanguage(next, { persist: true, url: true });
      });
    });
  }


  /* ---------- release manifest ---------- */
  var MANIFEST_URL = 'https://api.github.com/repos/tema2637/opencode-mobile/releases/tags/visual%2Flatest';
  var manifest = null;

  function formatSize(bytes, code) {
    var mb = (Number(bytes) / 1e6).toFixed(1);
    return code === 'ru' ? mb.replace('.', ',') + '\u00a0МБ' : mb + ' MB';
  }
  function formatBytes(bytes, code) {
    var digits = String(Math.round(Number(bytes))).replace(/\B(?=(\d{3})+(?!\d))/g, code === 'ru' ? '\u00a0' : ',');
    return code === 'ru' ? digits + '\u00a0байт' : digits + ' bytes';
  }
  function renderManifest() {
    if (!manifest) return;
    var m = manifest;
    function set(sel, value) {
      $$(sel).forEach(function (el) { el.textContent = value; });
    }
    set('[data-manifest="versionTag"]', 'v' + m.version);
    set('[data-manifest="version"]', m.version);
    set('[data-manifest="code"]', String(m.code));
    set('[data-manifest="sizeShort"]', formatSize(m.size, lang));
    $$('[data-manifest="sizeValue"]').forEach(function (el) {
      el.innerHTML = formatSize(m.size, lang) + ' <span>(' + formatBytes(m.size, lang) + ')</span>';
    });
    set('[data-manifest="sha"]', m.sha);
    set('[data-manifest="commit"]', m.commit);
    $$('[data-manifest-copy="sha"]').forEach(function (btn) { btn.dataset.copy = m.sha; });
  }
  function parseRelease(data) {
    if (!data || typeof data !== 'object') return null;
    var assets = Array.isArray(data.assets) ? data.assets : [];
    var apk = null;
    for (var i = 0; i < assets.length; i++) {
      if (assets[i] && assets[i].name === 'opencode-visual.apk') apk = assets[i];
    }
    var body = String(data.body || '');
    var ver = body.match(/version\s+(0\.1\.0-[0-9a-f]{7,})/);
    var code = body.match(/code\s+(\d+)/);
    var digest = apk ? String(apk.digest || '') : '';
    if (!apk || !ver || !code || !/^sha256:[0-9a-f]{64}$/.test(digest) || !(apk.size > 0)) return null;
    var commit = body.match(/ at ([0-9a-f]{40}) /);
    return {
      version: ver[1],
      code: code[1],
      size: apk.size,
      sha: digest.slice(7),
      commit: commit ? commit[1].slice(0, 7) : ver[1].slice(6)
    };
  }
  function refreshManifest() {
    if (typeof window.fetch !== 'function') return;
    var ctrl = typeof AbortController === 'function' ? new AbortController() : null;
    var timer = ctrl ? window.setTimeout(function () { try { ctrl.abort(); } catch (err) {} }, 8000) : 0;
    function clear() {
      if (timer) {
        window.clearTimeout(timer);
        timer = 0;
      }
    }
    var options = { cache: 'no-store' };
    if (ctrl) options.signal = ctrl.signal;
    try {
      window.fetch(MANIFEST_URL, options).then(function (res) {
        if (!res || !res.ok) throw new Error('manifest ' + (res ? res.status : 0));
        return res.json();
      }).then(function (data) {
        clear();
        manifest = parseRelease(data);
        if (manifest) renderManifest();
      }).catch(function () { clear(); });
    } catch (err) { clear(); }
  }

  /* ---------- colour helpers ---------- */
  function to8(v) {
    var n = Number(v);
    if (!isFinite(n)) return 0;
    return Math.max(0, Math.min(255, Math.round(n <= 1 ? n * 255 : n)));
  }
  function hexToRgb(hex) {
    if (typeof hex !== 'string') return null;
    var h = hex.trim().replace('#', '');
    if (h.length === 3) h = h.split('').map(function (c) { return c + c; }).join('');
    if (!/^[0-9a-f]{6}$/i.test(h)) return null;
    return [parseInt(h.slice(0, 2), 16), parseInt(h.slice(2, 4), 16), parseInt(h.slice(4, 6), 16)];
  }
  function tripletOf(color) {
    if (Array.isArray(color)) return to8(color[0]) + ' ' + to8(color[1]) + ' ' + to8(color[2]);
    var rgb = hexToRgb(color);
    return rgb ? rgb.join(' ') : '255 255 255';
  }
  function hexOf(color) {
    if (Array.isArray(color)) return '#' + color.slice(0, 3).map(function (v) { return to8(v).toString(16).padStart(2, '0'); }).join('');
    var rgb = hexToRgb(color);
    return rgb ? '#' + rgb.map(function (v) { return v.toString(16).padStart(2, '0'); }).join('') : '#ffffff';
  }
  function color4(color) {
    if (Array.isArray(color)) return [to8(color[0]) / 255, to8(color[1]) / 255, to8(color[2]) / 255, 1];
    var rgb = hexToRgb(color) || [255, 255, 255];
    return [rgb[0] / 255, rgb[1] / 255, rgb[2] / 255, 1];
  }

  /* ---------- shared offscreen WebGL2 renderer ---------- */
  var glTried = false;
  var gl = null;
  var glCanvas = null;
  var vao = null;
  var vertexShader = null;
  var programs = new Map();
  var VERTEX_SRC = '#version 300 es\nvoid main(){vec2 p=vec2(float((gl_VertexID<<1)&2),float(gl_VertexID&2));gl_Position=vec4(p*2.0-1.0,0.0,1.0);}';

  function ensureGL() {
    if (glTried) return !!gl;
    glTried = true;
    try {
      glCanvas = document.createElement('canvas');
      glCanvas.width = 4;
      glCanvas.height = 4;
      gl = glCanvas.getContext('webgl2', {
        antialias: false,
        alpha: true,
        premultipliedAlpha: false,
        depth: false,
        stencil: false
      });
      if (!gl) return false;
      vertexShader = gl.createShader(gl.VERTEX_SHADER);
      gl.shaderSource(vertexShader, VERTEX_SRC);
      gl.compileShader(vertexShader);
      if (!gl.getShaderParameter(vertexShader, gl.COMPILE_STATUS)) {
        gl.deleteShader(vertexShader);
        vertexShader = null;
        gl = null;
        return false;
      }
      vao = gl.createVertexArray();
      gl.disable(gl.DEPTH_TEST);
      gl.disable(gl.BLEND);
      return true;
    } catch (err) {
      gl = null;
      return false;
    }
  }

  function getProgram(entry) {
    if (programs.has(entry.key)) return programs.get(entry.key);
    var prog = null;
    try {
      var fs = gl.createShader(gl.FRAGMENT_SHADER);
      gl.shaderSource(fs, entry.glsl);
      gl.compileShader(fs);
      if (!gl.getShaderParameter(fs, gl.COMPILE_STATUS)) {
        gl.deleteShader(fs);
        programs.set(entry.key, null);
        return null;
      }
      var p = gl.createProgram();
      gl.attachShader(p, vertexShader);
      gl.attachShader(p, fs);
      gl.linkProgram(p);
      gl.deleteShader(fs);
      if (!gl.getProgramParameter(p, gl.LINK_STATUS)) {
        gl.deleteProgram(p);
        programs.set(entry.key, null);
        return null;
      }
      prog = { p: p, u: {} };
      ['uRes', 'uColA', 'uColB', 'uColC', 'uColD', 'uParams'].forEach(function (name) {
        prog.u[name] = gl.getUniformLocation(p, name);
      });
    } catch (err) {
      prog = null;
    }
    programs.set(entry.key, prog);
    return prog;
  }

  function drawShader(entry, palette, paletteMode, styleName, phase, w, h, scale) {
    if (!gl || !entry || !palette || !palette.modes) return false;
    var mode = palette.modes[paletteMode] || palette.modes.dark;
    if (!mode) return false;
    w = Math.max(2, Math.round(w));
    h = Math.max(2, Math.round(h));
    try {
      var prog = getProgram(entry);
      if (!prog) return false;
      if (glCanvas.width !== w || glCanvas.height !== h) {
        glCanvas.width = w;
        glCanvas.height = h;
      }
      gl.viewport(0, 0, w, h);
      gl.useProgram(prog.p);
      gl.bindVertexArray(vao);
      if (prog.u.uRes) gl.uniform4f(prog.u.uRes, w, h, scale || 1, phase);
      var isTerminal = styleName === 'Terminal' || entry.style === 'Terminal';
      var colA = isTerminal ? (mode.accent || mode.link || '#ffffff') : (mode.A || mode.ink || '#ffffff');
      if (prog.u.uColA) gl.uniform4fv(prog.u.uColA, color4(colA));
      if (prog.u.uColB) gl.uniform4fv(prog.u.uColB, color4(mode.B || mode.D || mode.link || '#ffffff'));
      if (prog.u.uColC) gl.uniform4fv(prog.u.uColC, color4(mode.C || mode.link || '#ffffff'));
      if (prog.u.uColD) gl.uniform4fv(prog.u.uColD, color4(mode.D || mode.B || mode.link || '#ffffff'));
      if (prog.u.uParams) gl.uniform4f(prog.u.uParams, 1.0, paletteMode === 'light' ? 1.0 : 0.0, Number(entry.lightGain) || 1.0, 0.0);
      gl.drawArrays(gl.TRIANGLES, 0, 3);
      return true;
    } catch (err) {
      return false;
    }
  }

  function renderStill(canvas, entry, palette, paletteMode, styleName) {
    if (!canvas || !entry || !palette || !palette.modes) return false;
    var mode = palette.modes[paletteMode] || palette.modes.dark;
    var ctx = canvas.getContext('2d');
    if (!mode || !ctx || !ensureGL()) return false;
    var w = canvas.width;
    var h = canvas.height;
    var ok = drawShader(entry, palette, paletteMode, styleName, REST_PHASE, w, h);
    ctx.save();
    ctx.setTransform(1, 0, 0, 1, 0, 0);
    ctx.globalAlpha = 1;
    if (!ok) {
      ctx.clearRect(0, 0, w, h);
      ctx.restore();
      return false;
    }
    ctx.fillStyle = mode.canvas || '#000000';
    ctx.fillRect(0, 0, w, h);
    ctx.globalCompositeOperation = paletteMode === 'light' ? 'multiply' : 'lighter';
    ctx.drawImage(glCanvas, 0, 0, w, h, 0, 0, w, h);
    ctx.restore();
    return true;
  }

  function boot() {
    if (!backdrops.length || !palettes.length) {
      root.classList.remove('js');
      root.classList.add('no-webgl');
      return;
    }

    var header = $('#site-header');
    var menuBtn = $('.menu-toggle');
    var menu = $('#mobile-menu');
    var stage = $('#stage');
    var heroWrap = $('.hero__gl');
    var heroCanvas = $('#hero-canvas');
    var labWrap = $('.stage__gl');
    var labCanvas = $('#lab-canvas');
    var phaseEl = $('[data-stage-phase]');
    var labStatus = $('#lab-status');
    var copyStatus = $('#copy-status');
    var memoryEl = $('[data-memory]');
    var els = {
      theme: $('[data-stage-theme]'),
      style: $('[data-stage-style]'),
      index: $('[data-stage-index]'),
      title: $('[data-stage-title]'),
      desc: $('[data-stage-desc]'),
      legMode: $('[data-legibility-mode]')
    };
    var tileEls = $$('.tile');
    var styleGroups = $$('.style-group');
    var styleTabs = $$('.style-tab');
    var modeBtns = $$('#mode-control .seg');
    var themeChips = $$('.theme-chip');
    var skinEls = $$('.skin');
    var haloCanvas = $('#halo-canvas');
    var scrollBar = $('#scroll-progress');
    var toTopBtn = $('#to-top');
    var toTopBar = $('#to-top-bar');
    var navLinks = $$('.nav a[href^="#"]');
    var heroEl = $('.hero');
    var spySections = ['lab', 'styles', 'screens', 'notes', 'download']
      .map(function (id) { return document.getElementById(id); })
      .filter(Boolean);
    var driftToggle = $('#drift-toggle');

    /* ---------- state ---------- */
    var memory = {};
    STYLES.forEach(function (style) {
      var found = backdrops.find(function (b) { return b.style === style && b.title === DEFAULT_VARIANT[style]; }) ||
        backdrops.find(function (b) { return b.style === style; });
      memory[style] = found ? found.title : DEFAULT_VARIANT[style];
    });
    var firstEntry = entries.get('aurora/ribbons') || backdrops[0];
    var firstPalette = palettesById.get('opencode') || palettes[0];
    var state = {
      style: firstEntry.style,
      variant: firstEntry.title,
      mode: 'dark',
      theme: firstPalette.id,
      memory: memory
    };
    if (STYLES.indexOf(state.style) === -1) STYLES.push(state.style);
    memory[state.style] = state.variant;
    var driftPaused = false;

    function currentEntry() {
      return entries.get(state.style.toLowerCase() + '/' + state.variant.toLowerCase()) || backdrops[0];
    }
    function currentPalette() {
      return palettesById.get(state.theme) || palettes[0];
    }
    function currentMode() {
      var palette = currentPalette();
      return palette.modes[state.mode] || palette.modes.dark;
    }

    /* ---------- live contexts & scheduler ---------- */
    var lives = [];
    if (heroWrap && heroCanvas) lives.push({ kind: 'hero', wrap: heroWrap, canvas: heroCanvas, ctx: heroCanvas.getContext('2d'), visible: false, elapsed: 0, failed: false });
    if (labWrap && labCanvas) lives.push({ kind: 'lab', wrap: labWrap, canvas: labCanvas, ctx: labCanvas.getContext('2d'), visible: false, elapsed: 0, failed: false });
    var heroLive = lives.find(function (l) { return l.kind === 'hero'; });
    var labLive = lives.find(function (l) { return l.kind === 'lab'; });

    var canGL = ensureGL();
    if (!canGL) root.classList.add('no-webgl');

    var motionQuery = window.matchMedia ? window.matchMedia('(prefers-reduced-motion: reduce)') : null;
    var reduced = !!(motionQuery && motionQuery.matches);
    var rafId = 0;
    var lastTs = 0;
    var rendered = { tiles: false, skins: false, halo: false };

    function phaseOf(live) {
      return (live.elapsed / LOOP_MS + REST_PHASE) % 1;
    }
    function updatePhase(phase) {
      if (phaseEl) phaseEl.textContent = phase.toFixed(3);
    }
    function renderLive(live, phase) {
      if (!live || live.failed) return false;
      if (!ensureGL() || !live.ctx) {
        live.failed = true;
        live.wrap.classList.add('is-fallback');
        return false;
      }
      var rect = live.wrap.getBoundingClientRect();
      if (rect.width < 1 || rect.height < 1) return false;
      var dpr = Math.min(window.devicePixelRatio || 1, MAX_DPR);
      var scale = Math.min(dpr, MAX_W / rect.width, MAX_H / rect.height);
      var w = Math.max(2, Math.round(rect.width * scale));
      var h = Math.max(2, Math.round(rect.height * scale));
      if (live.canvas.width !== w || live.canvas.height !== h) {
        live.canvas.width = w;
        live.canvas.height = h;
      }
      var p;
      if (live.kind === 'hero') {
        var heroEntry = entries.get('aurora/ribbons') || backdrops[0];
        p = {
          entry: heroEntry,
          palette: palettesById.get('opencode') || palettes[0],
          mode: 'dark',
          style: heroEntry.style
        };
      } else {
        p = { entry: currentEntry(), palette: currentPalette(), mode: state.mode, style: state.style };
      }
      if (!p.entry || !p.palette) return false;
      var ok = drawShader(p.entry, p.palette, p.mode, p.style, phase, w, h, w / rect.width);
      if (!ok) {
        live.failed = true;
        live.wrap.classList.add('is-fallback');
        return false;
      }
      var ctx = live.ctx;
      ctx.save();
      ctx.setTransform(1, 0, 0, 1, 0, 0);
      ctx.globalAlpha = 1;
      ctx.globalCompositeOperation = 'source-over';
      ctx.clearRect(0, 0, w, h);
      ctx.drawImage(glCanvas, 0, 0, w, h, 0, 0, w, h);
      ctx.restore();
      var modeData = p.palette.modes[p.mode] || {};
      live.wrap.style.backgroundColor = modeData.canvas || '#161616';
      live.wrap.dataset.mode = p.mode;
      return true;
    }

    function tick(ts) {
      rafId = 0;
      if (document.hidden || reduced) return;
      var dt = Math.min(Math.max(ts - lastTs, 0), 90);
      lastTs = ts;
      var any = false;
      lives.forEach(function (live) {
        if (!live.visible || live.failed) return;
        if (live.kind === 'lab' && driftPaused) return;
        live.elapsed += dt;
        var phase = phaseOf(live);
        if (renderLive(live, phase)) any = true;
        if (live.kind === 'lab') updatePhase(phase);
      });
      if (any) rafId = window.requestAnimationFrame(tick);
    }
    function kick() {
      if (rafId || reduced || document.hidden) return;
      if (!lives.some(function (l) { return l.visible && !l.failed; })) return;
      lastTs = performance.now();
      rafId = window.requestAnimationFrame(tick);
    }
    function drawRestFrames() {
      lives.forEach(function (live) {
        if (!live.failed) renderLive(live, REST_PHASE);
      });
      updatePhase(REST_PHASE);
    }

    /* ---------- lazy stills ---------- */
    function renderTiles() {
      if (!ensureGL()) return;
      var palette = currentPalette();
      tileEls.forEach(function (tile) {
        var entry = entries.get(tile.dataset.key);
        var canvas = $('.tile__canvas', tile);
        if (entry && canvas) renderStill(canvas, entry, palette, state.mode, entry.style);
      });
      rendered.tiles = true;
    }
    function renderSkins() {
      if (!ensureGL()) return;
      var palette = currentPalette();
      skinEls.forEach(function (skin) {
        var style = skin.dataset.skin;
        var entry = entries.get(skin.dataset.defaultKey) || backdrops.find(function (b) { return b.style === style; });
        var canvas = $('.skin__canvas', skin);
        if (entry && canvas) renderStill(canvas, entry, palette, skin.dataset.mode || SKIN_MODE[style] || 'dark', style);
      });
      rendered.skins = true;
    }
    function renderHalo() {
      if (!ensureGL() || !haloCanvas) return;
      var entry = entries.get('neon/fibers') || backdrops[backdrops.length - 1];
      renderStill(haloCanvas, entry, currentPalette(), 'dark', 'Neon');
      rendered.halo = true;
    }
    function renderNear(name) {
      if (name === 'lab' && !rendered.tiles) renderTiles();
      if (name === 'styles' && !rendered.skins) renderSkins();
      if (name === 'download' && !rendered.halo) renderHalo();
    }

    /* ---------- chrome / lab state ---------- */
    function syncChrome() {
      var entry = currentEntry();
      var palette = currentPalette();
      var mode = currentMode();
      var isTerminal = entry.style === 'Terminal';
      var activeColor = isTerminal ? (mode.accent || mode.link || mode.A) : (mode.A || mode.ink || '#ffffff');

      root.style.setProperty('--p-a', tripletOf(mode.A || mode.ink || '#ffffff'));
      root.style.setProperty('--p-b', tripletOf(mode.B || mode.D || mode.link || '#ffffff'));
      root.style.setProperty('--p-c', tripletOf(mode.C || mode.link || '#ffffff'));
      root.style.setProperty('--p-active', tripletOf(activeColor));
      root.dataset.theme = palette.id;
      root.dataset.mode = state.mode;

      modeBtns.forEach(function (btn) {
        var on = btn.dataset.mode === state.mode;
        btn.classList.toggle('is-active', on);
        btn.setAttribute('aria-pressed', String(on));
      });
      themeChips.forEach(function (chip) {
        var on = chip.dataset.theme === palette.id;
        chip.classList.toggle('is-active', on);
        chip.setAttribute('aria-pressed', String(on));
        var chipPalette = palettesById.get(chip.dataset.theme);
        if (chipPalette) {
          var cm = chipPalette.modes[state.mode] || chipPalette.modes.dark;
          var dots = $$('.theme-chip__dots i', chip);
          [cm.canvas, hexOf(cm.ink || cm.A), cm.link].forEach(function (col, i) {
            if (dots[i] && col) dots[i].style.backgroundColor = col;
          });
        }
      });
      styleTabs.forEach(function (tab) {
        var on = tab.dataset.style === state.style;
        tab.classList.toggle('is-active', on);
        tab.setAttribute('aria-pressed', String(on));
      });
      styleGroups.forEach(function (group) {
        var name = group.dataset.group;
        var on = name === state.style;
        group.classList.toggle('is-active', on);
        var label = $('[data-group-state]', group);
        if (label) label.textContent = on
          ? t('group.onStage', { variant: entry.title })
          : t('group.remembers', { variant: state.memory[name] || DEFAULT_VARIANT[name] || '—' });
      });
      tileEls.forEach(function (tile) {
        var on = tile.dataset.key === entry.key;
        tile.classList.toggle('is-active', on);
        tile.setAttribute('aria-pressed', String(on));
        tile.classList.toggle('is-remembered', tile.dataset.style !== entry.style && state.memory[tile.dataset.style] === tile.dataset.variant);
      });
      if (memoryEl) memoryEl.textContent = STYLES.map(function (s) { return s + ' → ' + state.memory[s]; }).join(' · ');

      if (els.style) els.style.textContent = entry.style;
      if (els.index) els.index.textContent = String(STYLES.indexOf(entry.style) + 1).padStart(2, '0') + '/04';
      if (els.title) els.title.textContent = entry.title;
      if (els.desc) {
        var desc = lookup(lang, 'desc.' + entry.style.toLowerCase() + '.' + entry.title.toLowerCase());
        els.desc.textContent = desc == null ? entry.description : desc;
      }
      if (els.theme) els.theme.textContent = palette.label;
      if (els.legMode) els.legMode.textContent = t(state.mode === 'dark' ? 'mode.dark' : 'mode.light');
      if (stage) {
        stage.dataset.mode = state.mode;
        [
          ['--st-text', mode.text],
          ['--st-body', mode.bodyText],
          ['--st-weak', mode.textWeak],
          ['--st-user', mode.userBubble],
          ['--st-canvas', mode.canvas]
        ].forEach(function (pair) {
          if (!pair[1]) return;
          stage.style.setProperty(pair[0], pair[1]);
          stage.style.setProperty(pair[0] + '-rgb', tripletOf(pair[1]));
        });
      }
    }

    var lastStatus = null;
    function applyState(opts) {
      opts = opts || {};
      syncChrome();
      var phase = reduced ? REST_PHASE : (labLive ? phaseOf(labLive) : REST_PHASE);
      if (labLive) renderLive(labLive, phase);
      updatePhase(phase);
      if (opts.rerender) {
        if (rendered.tiles) renderTiles();
        if (rendered.skins) renderSkins();
        if (rendered.halo) renderHalo();
      }
      if (opts.message) {
        lastStatus = opts.message;
        if (labStatus) labStatus.textContent = t(lastStatus.key, lastStatus.vars);
      }
    }

    /* ---------- drift pause, kaleido burst & counters ---------- */
    function syncDrift() {
      if (stage) stage.classList.toggle('is-paused', driftPaused);
      if (!driftToggle) return;
      driftToggle.classList.toggle('is-paused', driftPaused);
      driftToggle.setAttribute('aria-pressed', String(driftPaused));
      var label = $('.hud-toggle__label', driftToggle);
      if (label) label.textContent = t(driftPaused ? 'lab.play' : 'lab.pause');
      var hint = t(driftPaused ? 'lab.resume.aria' : 'lab.pause.aria');
      driftToggle.setAttribute('aria-label', hint);
      driftToggle.setAttribute('title', hint);
    }
    function setDriftPaused(paused, announce) {
      driftPaused = !!paused;
      syncDrift();
      if (!driftPaused) kick();
      if (announce) {
        var phase = labLive ? phaseOf(labLive) : REST_PHASE;
        lastStatus = driftPaused
          ? { key: 'status.driftPaused', vars: { phase: phase.toFixed(3) } }
          : { key: 'status.driftResumed' };
        if (labStatus) labStatus.textContent = t(lastStatus.key, lastStatus.vars);
      }
    }
    var kaleidoTimer = 0;
    function triggerKaleido() {
      var shell = $('.stage-shell');
      if (!shell) return;
      shell.classList.remove('is-kaleido');
      void shell.offsetWidth;
      shell.classList.add('is-kaleido');
      if (kaleidoTimer) window.clearTimeout(kaleidoTimer);
      kaleidoTimer = window.setTimeout(function () {
        kaleidoTimer = 0;
        shell.classList.remove('is-kaleido');
      }, 1650);
      lastStatus = { key: 'status.kaleido' };
      if (labStatus) labStatus.textContent = t('status.kaleido');
    }
    function animateCounts(scope) {
      if (!scope || reduced) return;
      $$('strong', scope).forEach(function (el) {
        if (el.dataset.counted === '1') return;
        var match = String(el.textContent || '').match(/^(\d+)(.*)$/);
        if (!match) return;
        var target = parseInt(match[1], 10);
        var suffix = match[2] || '';
        if (!target || target > 1000) return;
        el.dataset.counted = '1';
        var started = 0;
        var duration = 900;
        el.textContent = '0' + suffix;
        function step(ts) {
          if (reduced) {
            el.textContent = String(target) + suffix;
            return;
          }
          if (!started) started = ts;
          var k = Math.min(1, (ts - started) / duration);
          var eased = 1 - Math.pow(1 - k, 3);
          el.textContent = String(Math.round(target * eased)) + suffix;
          if (k < 1) window.requestAnimationFrame(step);
          else el.textContent = String(target) + suffix;
        }
        window.requestAnimationFrame(step);
      });
    }

    /* ---------- lab controls ---------- */
    styleTabs.forEach(function (tab) {
      tab.addEventListener('click', function () {
        var style = tab.dataset.style;
        if (!style || !state.memory[style]) return;
        state.style = style;
        state.variant = state.memory[style];
        applyState({ message: { key: 'status.styleRestored', vars: { style: style, variant: state.variant } } });
      });
    });
    tileEls.forEach(function (tile) {
      tile.addEventListener('click', function () {
        var entry = entries.get(tile.dataset.key);
        if (!entry) return;
        state.style = entry.style;
        state.variant = entry.title;
        state.memory[entry.style] = entry.title;
        applyState({ message: { key: 'status.selected', vars: { style: entry.style, variant: entry.title } } });
      });
    });
    modeBtns.forEach(function (btn) {
      btn.addEventListener('click', function () {
        var mode = btn.dataset.mode;
        if (!mode || mode === state.mode) return;
        state.mode = mode;
        applyState({ rerender: true, message: { key: mode === 'dark' ? 'status.modeDark' : 'status.modeLight' } });
      });
    });
    themeChips.forEach(function (chip) {
      chip.addEventListener('click', function () {
        var id = chip.dataset.theme;
        var palette = palettesById.get(id);
        if (!palette || id === state.theme) return;
        state.theme = id;
        applyState({ rerender: true, message: { key: 'status.palette', vars: { palette: palette.label } } });
      });
    });
    var shuffleBtn = $('#shuffle');
    if (shuffleBtn) {
      shuffleBtn.addEventListener('click', function () {
        var currentKey = currentEntry().key;
        var pool = backdrops.filter(function (b) { return b.key !== currentKey; });
        if (!pool.length) pool = backdrops.slice();
        var pick = pool[Math.floor(Math.random() * pool.length)];
        state.style = pick.style;
        state.variant = pick.title;
        state.memory[pick.style] = pick.title;
        applyState({ message: { key: 'status.shuffled', vars: { style: pick.style, variant: pick.title } } });
      });
    }
    $$('[data-open-style]').forEach(function (btn) {
      btn.addEventListener('click', function () {
        var style = btn.dataset.openStyle;
        if (!style || !state.memory[style]) return;
        state.style = style;
        state.variant = state.memory[style];
        applyState({ message: { key: 'status.styleOpen', vars: { style: style } } });
        var lab = $('#lab');
        if (lab) lab.scrollIntoView({ behavior: reduced ? 'auto' : 'smooth', block: 'start' });
      });
    });
    if (driftToggle) {
      driftToggle.addEventListener('click', function () {
        setDriftPaused(!driftPaused, true);
      });
    }

    /* ---------- lab keyboard shortcuts ---------- */
    var labActive = false;
    document.addEventListener('keydown', function (e) {
      if (!labActive || e.defaultPrevented || e.ctrlKey || e.metaKey || e.altKey) return;
      var target = e.target;
      if (target && (target.tagName === 'INPUT' || target.tagName === 'TEXTAREA' || target.tagName === 'SELECT' || target.isContentEditable)) return;
      if (dialog && dialog.open) return;
      if (menu && menu.hidden === false) return;
      var code = e.code || '';
      var handled = true;
      if (code === 'Digit1' || code === 'Numpad1' || code === 'Digit2' || code === 'Numpad2' ||
          code === 'Digit3' || code === 'Numpad3' || code === 'Digit4' || code === 'Numpad4') {
        var tabIdx = Number(code.slice(-1)) - 1;
        var tab = styleTabs[tabIdx];
        if (tab) tab.click();
      } else if (e.key === 'ArrowLeft' || e.key === 'ArrowRight') {
        var styleTiles = tileEls.filter(function (tile) { return tile.dataset.style === state.style; });
        if (!styleTiles.length) return;
        var curKey = currentEntry().key;
        var curIdx = -1;
        styleTiles.forEach(function (tile, i) { if (tile.dataset.key === curKey) curIdx = i; });
        var stepDir = e.key === 'ArrowRight' ? 1 : -1;
        var nextTile = styleTiles[(curIdx + stepDir + styleTiles.length) % styleTiles.length];
        if (nextTile) nextTile.click();
      } else if (code === 'KeyM') {
        var otherMode = modeBtns.find ? modeBtns.find(function (b) { return b.dataset.mode !== state.mode; }) : null;
        if (otherMode) otherMode.click();
      } else if (code === 'KeyT') {
        if (!themeChips.length) return;
        var tIdx = -1;
        themeChips.forEach(function (chip, i) { if (chip.dataset.theme === state.theme) tIdx = i; });
        var nextChip = themeChips[(tIdx + 1) % themeChips.length];
        if (nextChip) nextChip.click();
      } else if (code === 'KeyS') {
        if (shuffleBtn) shuffleBtn.click();
      } else if (code === 'KeyP') {
        setDriftPaused(!driftPaused, true);
      } else if (code === 'KeyK') {
        triggerKaleido();
      } else {
        handled = false;
      }
      if (handled) e.preventDefault();
    });

    /* ---------- observers ---------- */
    function onNear(name) {
      renderNear(name);
    }
    if ('IntersectionObserver' in window) {
      var nearIO = new IntersectionObserver(function (list, obs) {
        list.forEach(function (item) {
          if (!item.isIntersecting) return;
          onNear(item.target.dataset.near);
          obs.unobserve(item.target);
        });
      }, { rootMargin: '700px 0px' });
      $$('[data-near]').forEach(function (el) { nearIO.observe(el); });

      if (stage) {
        var labIO = new IntersectionObserver(function (list) {
          list.forEach(function (item) { labActive = item.isIntersecting; });
        }, { threshold: 0.12 });
        labIO.observe(stage);
      }

      var liveIO = new IntersectionObserver(function (list) {
        list.forEach(function (item) {
          var live = lives.find(function (l) { return l.wrap === item.target; });
          if (!live) return;
          live.visible = item.isIntersecting;
          if (live.visible && !live.failed && !reduced) {
            var phase = phaseOf(live);
            renderLive(live, phase);
            if (live.kind === 'lab') updatePhase(phase);
          }
          kick();
        });
      }, { rootMargin: '80px 0px', threshold: 0.01 });
      lives.forEach(function (live) { liveIO.observe(live.wrap); });
    } else {
      ['lab', 'styles', 'download'].forEach(onNear);
      lives.forEach(function (live) { live.visible = true; });
      labActive = true;
      kick();
    }

    var revealEls = $$('[data-reveal]');
    var revealIO = null;
    if ('IntersectionObserver' in window && !reduced) {
      revealIO = new IntersectionObserver(function (list, obs) {
        var order = 0;
        list.forEach(function (item) {
          if (!item.isIntersecting) return;
          item.target.style.setProperty('--reveal-delay', Math.min(order * 55, 220) + 'ms');
          item.target.classList.add('is-in');
          if (item.target.classList.contains('spec-ribbon')) animateCounts(item.target);
          obs.unobserve(item.target);
          order += 1;
        });
      }, { rootMargin: '0px 0px -7% 0px', threshold: 0.08 });
      revealEls.forEach(function (el) { revealIO.observe(el); });
    } else {
      revealEls.forEach(function (el) { el.classList.add('is-in'); });
    }

    /* ---------- motion preference, visibility, resize ---------- */
    function onMotionChange() {
      reduced = !!(motionQuery && motionQuery.matches);
      if (reduced) {
        if (rafId) {
          window.cancelAnimationFrame(rafId);
          rafId = 0;
        }
        drawRestFrames();
        revealEls.forEach(function (el) { el.classList.add('is-in'); });
        if (marqueeRaf) {
          window.cancelAnimationFrame(marqueeRaf);
          marqueeRaf = 0;
        }
        applyMarqueeRate(1);
      } else {
        kick();
      }
      onScroll();
    }
    if (motionQuery) {
      if (motionQuery.addEventListener) motionQuery.addEventListener('change', onMotionChange);
      else if (motionQuery.addListener) motionQuery.addListener(onMotionChange);
    }
    document.addEventListener('visibilitychange', function () {
      if (document.hidden) {
        if (rafId) window.cancelAnimationFrame(rafId);
        rafId = 0;
      } else if (reduced) {
        drawRestFrames();
      } else {
        kick();
      }
    });

    var resizeRaf = 0;
    window.addEventListener('resize', function () {
      if (resizeRaf) return;
      resizeRaf = window.requestAnimationFrame(function () {
        resizeRaf = 0;
        if (reduced) drawRestFrames();
        else lives.forEach(function (live) { if (!live.failed) renderLive(live, phaseOf(live)); });
        onScroll();
      });
    }, { passive: true });

    /* ---------- scroll chrome: progress, back-to-top, scrollspy, hero depth ---------- */
    var marqueeAnims = [];
    var marqueeRate = 1;
    var marqueeRaf = 0;
    function collectMarqueeAnims() {
      if (marqueeAnims.length || reduced) return;
      $$('.ticker__track, .palette-track').forEach(function (el) {
        if (typeof el.getAnimations !== 'function') return;
        try { marqueeAnims = marqueeAnims.concat(el.getAnimations()); } catch (err) {}
      });
    }
    function applyMarqueeRate(rate) {
      marqueeRate = rate;
      marqueeAnims.forEach(function (anim) {
        try { anim.playbackRate = rate; } catch (err) {}
      });
    }
    function marqueeDecay() {
      marqueeRaf = 0;
      if (reduced) {
        applyMarqueeRate(1);
        return;
      }
      var next = 1 + (marqueeRate - 1) * 0.9;
      if (next < 1.015) {
        applyMarqueeRate(1);
        return;
      }
      applyMarqueeRate(next);
      marqueeRaf = window.requestAnimationFrame(marqueeDecay);
    }
    function bumpMarquee(amount) {
      if (reduced || !amount) return;
      collectMarqueeAnims();
      if (!marqueeAnims.length) return;
      var target = Math.min(3.4, 1 + amount / 28);
      if (target > marqueeRate) {
        applyMarqueeRate(target);
        if (!marqueeRaf) marqueeRaf = window.requestAnimationFrame(marqueeDecay);
      }
    }
    var lastScrollY = window.scrollY || 0;
    var scrollRaf = 0;
    function updateScrollUI() {
      scrollRaf = 0;
      var y = window.scrollY || window.pageYOffset || 0;
      var docEl = document.documentElement;
      var max = Math.max(1, docEl.scrollHeight - window.innerHeight);
      var p = Math.min(1, Math.max(0, y / max));
      if (scrollBar) scrollBar.style.transform = 'scaleX(' + p.toFixed(4) + ')';
      if (header) header.classList.toggle('is-scrolled', y > 24);
      if (toTopBtn) {
        toTopBtn.classList.toggle('is-visible', y > window.innerHeight * 0.72);
        if (toTopBar) toTopBar.style.strokeDashoffset = (100 - p * 100).toFixed(2);
      }
      if (heroEl) {
        var hh = heroEl.offsetHeight || window.innerHeight || 1;
        var shift = reduced ? 0 : Math.min(1, Math.max(0, y / Math.max(1, hh)));
        heroEl.style.setProperty('--hero-shift', shift.toFixed(3));
      }
      var probe = (header ? header.offsetHeight : 70) + window.innerHeight * 0.32;
      var currentId = '';
      spySections.forEach(function (sec) {
        if (sec.getBoundingClientRect().top <= probe) currentId = sec.id;
      });
      if (spySections.length && window.innerHeight + y >= docEl.scrollHeight - 4) {
        currentId = spySections[spySections.length - 1].id;
      }
      navLinks.forEach(function (link) {
        var on = link.getAttribute('href') === '#' + currentId;
        link.classList.toggle('is-active', on);
        if (on) link.setAttribute('aria-current', 'location');
        else link.removeAttribute('aria-current');
      });
      var dy = y - lastScrollY;
      lastScrollY = y;
      bumpMarquee(Math.abs(dy));
    }
    function onScroll() {
      if (scrollRaf) return;
      scrollRaf = window.requestAnimationFrame(updateScrollUI);
    }
    window.addEventListener('scroll', onScroll, { passive: true });
    if (toTopBtn) {
      toTopBtn.addEventListener('click', function () {
        try { window.scrollTo({ top: 0, behavior: reduced ? 'auto' : 'smooth' }); }
        catch (err) { window.scrollTo(0, 0); }
      });
    }
    collectMarqueeAnims();
    onScroll();

    /* ---------- header & mobile menu ---------- */

    function setMenu(open) {
      if (!menu || !menuBtn) return;
      if (open && window.innerWidth > 1023) open = false;
      menu.hidden = !open;
      menuBtn.setAttribute('aria-expanded', String(open));
      menuBtn.setAttribute('aria-label', open ? t('menu.close') : t('menu.open'));
      if (header) header.classList.toggle('menu-open', open);
      document.body.classList.toggle('menu-open', open);
    }
    if (menuBtn && menu) {
      menuBtn.addEventListener('click', function () {
        var willOpen = menuBtn.getAttribute('aria-expanded') !== 'true';
        setMenu(willOpen);
        if (willOpen) {
          var firstLink = menu.querySelector('a');
          if (firstLink) firstLink.focus({ preventScroll: true });
        }
      });
      menu.addEventListener('click', function (e) {
        if (e.target.closest && e.target.closest('a')) setMenu(false);
      });
      document.addEventListener('keydown', function (e) {
        if (e.key === 'Escape' && !menu.hidden) {
          setMenu(false);
          menuBtn.focus({ preventScroll: true });
        }
      });
      document.addEventListener('pointerdown', function (e) {
        if (!menu.hidden && header && !header.contains(e.target)) setMenu(false);
      });
      if (header) {
        header.addEventListener('focusout', function (e) {
          if (!menu.hidden && e.relatedTarget && !header.contains(e.relatedTarget)) setMenu(false);
        });
      }
      window.addEventListener('resize', function () {
        if (!menu.hidden && window.innerWidth > 1023) setMenu(false);
      }, { passive: true });
    }

    /* ---------- hero pointer parallax ---------- */
    var hero = $('.hero');
    var finePointer = !window.matchMedia || window.matchMedia('(hover: hover) and (pointer: fine)').matches;
    if (hero && finePointer) {
      var parRaf = 0;
      var parX = 0;
      var parY = 0;
      var spotX = 0;
      var spotY = 0;
      hero.addEventListener('pointermove', function (e) {
        if (reduced) return;
        var r = hero.getBoundingClientRect();
        spotX = e.clientX - r.left;
        spotY = e.clientY - r.top;
        parX = (spotX / r.width - 0.5) * 2;
        parY = (spotY / r.height - 0.5) * 2;
        if (parRaf) return;
        parRaf = window.requestAnimationFrame(function () {
          parRaf = 0;
          hero.style.setProperty('--par-x', (-parX * 10).toFixed(2) + 'px');
          hero.style.setProperty('--par-y', (-parY * 8).toFixed(2) + 'px');
          hero.style.setProperty('--hero-x', spotX.toFixed(0) + 'px');
          hero.style.setProperty('--hero-y', spotY.toFixed(0) + 'px');
        });
      }, { passive: true });
      hero.addEventListener('pointerleave', function () {
        hero.style.setProperty('--par-x', '0px');
        hero.style.setProperty('--par-y', '0px');
      });
    }

    /* ---------- pointer spotlight & glare ---------- */
    if (finePointer) {
      var glowTargets = $$('.panel, .console, .skin, .shot, .tablet-shot, .palette-card, .tile');
      glowTargets.forEach(function (el) {
        var gRaf = 0;
        var gx = 0;
        var gy = 0;
        el.addEventListener('pointermove', function (e) {
          if (reduced) return;
          var frame = $('.phone-frame, .tablet-frame, .skin__frame, .tile__frame', el) || el;
          var r = frame.getBoundingClientRect();
          gx = Math.round(e.clientX - r.left);
          gy = Math.round(e.clientY - r.top);
          if (gRaf) return;
          gRaf = window.requestAnimationFrame(function () {
            gRaf = 0;
            el.style.setProperty('--mx', gx + 'px');
            el.style.setProperty('--my', gy + 'px');
          });
        }, { passive: true });
      });
    }

    /* ---------- lightbox ---------- */
    var dialog = $('#lightbox');
    var lbImg = $('#lightbox-img');
    var lbTitle = $('#lightbox-title');
    var lbCap = $('#lightbox-caption');
    var lbTag = $('#lightbox-tag');
    var lbCount = $('#lightbox-count');
    var shots = $$('[data-shot]');
    var lastShot = null;
    var shotIndex = -1;
    function closeLightbox() {
      if (dialog && dialog.open) {
        try { dialog.close(); } catch (err) {}
        document.body.classList.remove('modal-open');
      }
    }
    function fillLightbox(shot, dir) {
      if (!shot || !lbImg) return;
      var base = shot.getAttribute('data-i18n-shot');
      function text(suffix, fallback) {
        if (base) {
          var value = lookup(lang, base + '.' + suffix);
          if (value != null) return value;
        }
        return fallback || '';
      }
      var title = text('title', shot.dataset.title);
      var caption = text('caption', shot.dataset.caption);
      var tag = text('tag', shot.dataset.tag);
      var shape = shot.dataset.shape === 'wide' ? 'wide' : 'phone';
      if (dialog) dialog.dataset.shape = shape;
      var src = shot.dataset.full || '';
      if (lbImg.getAttribute('src') !== src) lbImg.src = src;
      lbImg.alt = [title || t('lightbox.fallbackTitle'), caption].filter(Boolean).join(' — ');
      lbImg.width = shape === 'wide' ? 1600 : 720;
      lbImg.height = shape === 'wide' ? 935 : 1600;
      if (lbTag) lbTag.textContent = tag;
      if (lbTitle) lbTitle.textContent = title;
      if (lbCap) lbCap.textContent = caption;
      var idx = shots.indexOf(shot);
      if (lbCount) {
        lbCount.textContent = idx >= 0 && shots.length
          ? String(idx + 1).padStart(2, '0') + ' / ' + String(shots.length).padStart(2, '0')
          : '';
      }
      if (dir) {
        lbImg.classList.remove('is-swap-next', 'is-swap-prev');
        void lbImg.offsetWidth;
        lbImg.classList.add(dir > 0 ? 'is-swap-next' : 'is-swap-prev');
      } else {
        lbImg.classList.remove('is-swap-next', 'is-swap-prev');
      }
    }
    function stepLightbox(dir) {
      if (!dialog || !dialog.open || !shots.length) return;
      var idx = shotIndex >= 0 ? shotIndex : 0;
      var next = (idx + dir + shots.length) % shots.length;
      lastShot = shots[next];
      shotIndex = next;
      fillLightbox(lastShot, dir);
    }
    function openLightbox(shot) {
      if (!shot || !dialog || typeof dialog.showModal !== 'function') return;
      lastShot = shot;
      shotIndex = shots.indexOf(shot);
      fillLightbox(shot, 0);
      try {
        dialog.showModal();
        document.body.classList.add('modal-open');
      } catch (err) {
        lastShot = null;
        shotIndex = -1;
        return;
      }
      var closeBtn = $('[data-lightbox-close]', dialog);
      if (closeBtn) closeBtn.focus({ preventScroll: true });
    }
    if (dialog && lbImg) {
      document.addEventListener('click', function (e) {
        var shot = e.target.closest ? e.target.closest('[data-shot]') : null;
        if (!shot) return;
        openLightbox(shot);
      });
      var closeBtn = $('[data-lightbox-close]', dialog);
      if (closeBtn) closeBtn.addEventListener('click', closeLightbox);
      $$('[data-lightbox-step]', dialog).forEach(function (btn) {
        btn.addEventListener('click', function () {
          var step = Number(btn.getAttribute('data-lightbox-step')) || 0;
          if (step) stepLightbox(step);
        });
      });
      dialog.addEventListener('keydown', function (e) {
        if (e.key === 'ArrowRight') {
          e.preventDefault();
          stepLightbox(1);
        } else if (e.key === 'ArrowLeft') {
          e.preventDefault();
          stepLightbox(-1);
        }
      });
      dialog.addEventListener('cancel', function () {
        document.body.classList.remove('modal-open');
      });
      dialog.addEventListener('click', function (e) {
        if (e.target === dialog) {
          closeLightbox();
          return;
        }
        var r = dialog.getBoundingClientRect();
        if (e.clientX < r.left || e.clientX > r.right || e.clientY < r.top || e.clientY > r.bottom) closeLightbox();
      });
      dialog.addEventListener('close', function () {
        document.body.classList.remove('modal-open');
        lbImg.classList.remove('is-swap-next', 'is-swap-prev');
        if (lastShot && typeof lastShot.focus === 'function') lastShot.focus({ preventScroll: true });
        lastShot = null;
        shotIndex = -1;
      });
    }

    /* ---------- copy buttons ---------- */
    function legacyCopy(text) {
      var prevFocus = document.activeElement;
      try {
        var ta = document.createElement('textarea');
        ta.value = text;
        ta.setAttribute('readonly', '');
        ta.style.position = 'fixed';
        ta.style.top = '0';
        ta.style.left = '-9999px';
        ta.style.opacity = '0';
        document.body.appendChild(ta);
        ta.focus();
        ta.select();
        ta.setSelectionRange(0, text.length);
        var ok = document.execCommand('copy');
        ta.remove();
        if (prevFocus && typeof prevFocus.focus === 'function') prevFocus.focus({ preventScroll: true });
        return ok;
      } catch (err) {
        if (prevFocus && typeof prevFocus.focus === 'function') prevFocus.focus({ preventScroll: true });
        return false;
      }
    }
    function copyText(text) {
      try {
        if (navigator.clipboard && typeof navigator.clipboard.writeText === 'function') {
          return navigator.clipboard.writeText(text).then(function () { return true; }, function () { return legacyCopy(text); });
        }
      } catch (err) { /* fall through to the legacy path */ }
      return Promise.resolve(legacyCopy(text));
    }
    var copyBtns = $$('.copy-btn');
    var copyStatusState = null;
    function copyLabelEl(btn) { return $('[data-copy-label]', btn) || btn; }
    function resetCopyFeedback() {
      copyBtns.forEach(function (btn) {
        if (btn.__ocCopyTimer) {
          window.clearTimeout(btn.__ocCopyTimer);
          btn.__ocCopyTimer = 0;
        }
        btn.classList.remove('is-copied', 'is-failed');
        copyLabelEl(btn).textContent = t('copy.action');
      });
      if (copyStatusState && copyStatus) {
        copyStatus.textContent = copyStatusState.ok ? t(copyStatusState.key) : t('copy.status.fail');
      }
    }
    function syncCopyLanguage() {
      copyBtns.forEach(function (btn) {
        var label = copyLabelEl(btn);
        if (!label) return;
        if (btn.classList.contains('is-copied')) label.textContent = t('copy.copied');
        else if (btn.classList.contains('is-failed')) label.textContent = t('copy.manual');
        else label.textContent = t('copy.action');
      });
      if (copyStatusState && copyStatus) {
        copyStatus.textContent = copyStatusState.ok ? t(copyStatusState.key) : t('copy.status.fail');
      }
    }
    copyBtns.forEach(function (btn) {
      btn.addEventListener('click', function () {
        var text = btn.dataset.copy || '';
        copyText(text).then(function (ok) {
          resetCopyFeedback();
          copyStatusState = { ok: ok, key: btn.dataset.copyStatusKey || 'copy.status.hash' };
          btn.classList.toggle('is-copied', ok);
          btn.classList.toggle('is-failed', !ok);
          copyLabelEl(btn).textContent = ok ? t('copy.copied') : t('copy.manual');
          if (copyStatus) copyStatus.textContent = ok ? t(copyStatusState.key) : t('copy.status.fail');
          btn.__ocCopyTimer = window.setTimeout(function () {
            btn.__ocCopyTimer = 0;
            btn.classList.remove('is-copied', 'is-failed');
            copyLabelEl(btn).textContent = t('copy.action');
          }, 1900);
        });
      });
    });

    /* ---------- language sync & initial paint ---------- */
    function prepHeroTitle() {
      var title = $('#hero-title');
      if (!title) return;
      var parts = $$('.hero__line, .hero__title-serif', title);
      var index = 0;
      parts.forEach(function (part) {
        var text = String(part.textContent || '').replace(/\s+/g, ' ').replace(/^\s+|\s+$/g, '');
        if (!text) return;
        var frag = document.createDocumentFragment();
        text.split(' ').forEach(function (word, i) {
          if (i) frag.appendChild(document.createTextNode(' '));
          var span = document.createElement('span');
          span.className = 'hero__word';
          span.style.setProperty('--w', String(index));
          span.textContent = word;
          frag.appendChild(span);
          index += 1;
        });
        part.textContent = '';
        part.appendChild(frag);
      });
    }
    function syncLanguage() {
      prepHeroTitle();
      syncChrome();
      syncCopyLanguage();
      syncDrift();
      if (lastStatus && labStatus) labStatus.textContent = t(lastStatus.key, lastStatus.vars);
      if (menuBtn && menu) {
        var menuOpen = menuBtn.getAttribute('aria-expanded') === 'true';
        menuBtn.setAttribute('aria-label', menuOpen ? t('menu.close') : t('menu.open'));
      }
      if (dialog && dialog.open && lastShot) fillLightbox(lastShot);
    }
    dynamicSync = syncLanguage;

    syncLanguage();
    if (!reduced) updatePhase(REST_PHASE);
    if (canGL) {
      lives.forEach(function (live) { renderLive(live, REST_PHASE); });
    } else {
      lives.forEach(function (live) { live.wrap.classList.add('is-fallback'); });
    }
    if (reduced) {
      updatePhase(REST_PHASE);
      revealEls.forEach(function (el) { el.classList.add('is-in'); });
    }
  }

  wireLangSwitchers();
  setLanguage(lang, {});
  try {
    boot();
  } catch (err) {
    root.classList.remove('js');
    root.classList.add('no-webgl');
  } finally {
    root.classList.remove('i18n-boot');
    try {
      if (window.__ocLangBootTimer) {
        window.clearTimeout(window.__ocLangBootTimer);
        window.__ocLangBootTimer = 0;
      }
    } catch (err) {}
  }
  refreshManifest();
})();
