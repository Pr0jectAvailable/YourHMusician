# Компоненты и классы · YourHMusician / Quiet Studio

Канонические стили: `../quiet-studio/styles.css`. Разметка: `../quiet-studio/index.html`.  
Имена классов менять осторожно: на них завязаны `app.js`, `screens.json` и презентация. Ниже — контракт каждого семейства.

## 1. Оболочка телефона

| Селектор | Назначение | Правила |
|---|---|---|
| `.phone` | Корневой контейнер прототипа 390×844 | Внутри всё позиционируется абсолютно. В ландшафте получает `.landscape` (JS), размер `min(100vw,844) × min(100vh,390)`. |
| `.status` | Имитация системного статус-бара | Скрыт в `.landscape` и на фокусных экранах `lesson`, `song` (через `[data-active]`). |
| `.screen` | Экран/секция | Скрыт по умолчанию (`opacity:0;visibility:hidden`), активен с `.active`. Обнаруживается через `data-screen="..."`. |
| `.home-indicator` | Нижняя полоска жестов | Скрыта в ландшафте. |
| `.tabbar` | Нижняя навигация | 5 `.tab`. Скрыта классом `.hidden` на `lesson`, `song`, `result`. В ландшафте — левая панель 76 px. |

### Логотип и шапка

```html
<header class="topline">
  <div class="brand" aria-label="YourHMusician">
    <span class="brand-mark" aria-hidden="true"></span>
    <span class="brand-word">YourHMusician</span>
  </div>
  <button class="avatar" type="button" aria-label="Открыть настройки">А</button>
</header>
```

- `.brand-mark` — круг 29 px: `linear-gradient(90deg,#2A2420 50%,#AE6A4E 50%)`, центр — псевдоэлемент цвета `--bg`. Это перенос логотипа со страницы-презентации.
- `.brand-word` — Manrope 800, 17 px.
- `.avatar` — круглая кнопка 35 px на `--clay-soft`; по клику вызывает `openSettings()`.

## 2. Навигация

| Класс | Описание |
|---|---|
| `.tabbar` | `position:absolute; bottom:0; height:88px; display:flex; justify-content:space-around`. |
| `.tab` | Кнопка с `data-go="home\|lessons\|songs\|progress\|tuner"`. Внутри `.tab-ico` и подпись. |
| `.tab.active` | Терракотовый текст, подложка `.tab-ico` цвета `--clay-soft`. |
| `.tabbar.hidden` | Уезжает вниз в портрете / влево в ландшафте. |

Вкладки идут строго в порядке: **Сегодня · Занятия · Песни · Прогресс · Тюнер**.

## 3. Кнопки и элементы управления

| Селектор | Где | Контракт |
|---|---|---|
| `.btn-main` | Home, Result | Основная плоская кнопка `--clay-dark`, высота 51, радиус 15, светлый текст, иконка стрелки. |
| `.round-btn` | Result, верхняя навигация старых экранов | Круг 40 px, `--surface`, тонкая граница. |
| `.focus-btn` | Training, Song | Круглая кнопка 40 px (35 в ландшафте). Использует `data-go`. |
| `.focus-transport` | Training, Song | Ряд: `.tempo-ctl`, `.play-main`, `.metro-btn`. |
| `.tempo-ctl` | Training, Song | Капсула с кнопками `−`/`+` и `.tempo-read`. В `app.js`: `#tempoUp/#tempoDown` для тренировки и `#songTempoUp/#songTempoDown` для песни. |
| `.play-main` | Training, Song | Круглая терракотовая кнопка 68 px (64 в ландшафте). SVG `#playIcon` / `#songPlayIcon` переключает `#i-play` ↔ `#i-pause`. |
| `.metro-btn` | Lesson | Круглая кнопка 44 px. Класс `.on` = активный метроном; `aria-pressed`. |
| `.switch` | Settings | Тумблер `role="switch" aria-checked`. `.on` — олива, дорожка 40×24; `.switch i` — бегунок. |
| `.chip` | Songs | Фильтр-пилюля. `.active` — графитовая заливка, светлый текст. Только визуальная подсветка. |

## 4. Карточки и списки

| Селектор | Экран | Анатомия |
|---|---|---|
| `.today-card` | Home | `.today-top` (`.small-label`, `.duration`), `.today-title`, `.today-desc`, `.steps-row` (`.steps-bar i.done/.current`), `.btn-main`. **Без `.ready-row`.** |
| `.task-list` / `.task` | Home | Строка 66 px, радиус 18. `.task[data-go]` — кнопка-переход; `.task.upcoming` — информационная с пунктирной границей. `.task-icon.sage/.sand`, `.task-copy`, `.task-go`/`.task-note`. |
| `.course-card` | Lessons | `.course-top`, `.course-name`, `.course-count`, `.course-bar i` (ширина 40% = 2 из 5). |
| `.lesson-list` / `.lesson-item` | Lessons | Строка 68 px. Модификаторы `.done` (галочка в оливковом круге), `.current` (номер на терракоте + тень), `.upcoming` (песочный номер). `.lesson-step`, `.lesson-copy`, `.lesson-state` / `.lesson-go`. |
| `.pick-card` | Songs | Компактная рекомендация на `--sage`: `.pick-cover`, `.pick-label`, `.pick-copy`, `.pick-play`. |
| `.song-list` / `.song-row` | Songs | Строка 69 px с разделителями. `.cover`, `.song-copy`, `.song-side` (`.diff i.on`, `.song-arrow`). |
| `.week-card` | Progress | `.week-top`, `.week-kicker`, `h2`, `.week-delta`, `.week-goal` + `.goal-bar`, `.bars .bar-col` с `.bar.filled/.today`. |
| `.skills-card` / `.skill` | Progress | 4 строки: название, `.skill-track i` с CSS-переменной `--w`, процент. |
| `.tuner-card` | Tuner | `.listening-pill` («Слушаю»), `.note-orb` + `.note-letter`, `.note-name`, `.tuner-gauge svg`, `.tuner-verdict`, `.tuner-freq`. В ландшафте — grid из двух колонок. |
| `.tuner-strings` / `.tune-string` | Tuner | 6 кнопок `data-index="0..5"`; `.active` — терракотовая. |
| `.res-card` | Result | `.accuracy-row` (`.ring-wrap` SVG + `.ring-center`, `.metrics .metric-row`), `.tip` с `.tip-ico` и `.tip-copy`. |
| `.result-meta` | Result | Строка «8 минут практики · 5 дней подряд» с иконкой часов. |

## 5. Фокусный лист тренировки и песни

Оба экрана используют общий каркас `.screen.focus-screen`:

```text
.focus-top                 ← назад / мета / завершить
.focus-progress | .song-road ← прогресс тренировки ИЛИ дорожка аккордов песни
.focus-sheet
  .focus-chord-group
    .focus-chord (.mini-label, .chord-big, .chord-name-ru)
    .chord-diagram svg
  .focus-pattern
    .focus-pattern-head (подпись + .finger-key)
    .picking
      .pick-track
        [.pick-bars]        ← только у тренировки
        .beat-grid
        .playhead
        .pick-lanes         ← создаётся в JS
          .pick-lane × 6 + .lane-label
          .token × N        ← создаются в JS
.focus-bottom
  .focus-feedback (.feedback-dot, svg, strong, span)
  .focus-transport
```

### Токены перебора

- `.token` — круг 25 px (27 px у песни), буква пальца `p/i/m/a`.
- `.token.done` — сыгранный: терракота; для `.c-token` (аккорд C в тренировке) — олива.
- `.token.now` — текущий: светлый фон, терракотовая обводка, лёгкая пульсация.
- `.token.next-up` — следующий, более тёмная граница.
- `.playhead` — вертикальная линия текущей доли, позиция задаётся `left` в процентах.
- `.pick-bar-label.am` — терракотовая подложка, `.pick-bar-label.c` — оливковая.

### Отличия song

- Вместо `.focus-progress` — `.song-road` с четырьмя `.song-chord` (`.passed`, `.current`).
- В `#songPicking` нет `.pick-bars`; `.beat-grid` содержит 4 `.beat-bar`, создаваемые в JS.
- У токенов дополнительный класс `.song-token`; высота дорожки 26 px, `picking` высотой 184 px.
- В `#songFeedback` только точка, микрофон и «Слышу ритм».

## 6. Настройки

| Селектор | Роль |
|---|---|
| `.settings-layer` | Оверлей на весь `.phone`, `z-index:90`, скрыт. `.open` показывает. |
| `.settings-backdrop` | Затемнение; `data-settings-close`. |
| `.settings-sheet` | Панель: снизу в портрете, справа в ландшафте. |
| `.settings-head` | Заголовок «Настройки» + `.settings-close`. |
| `.settings-profile` | Карточка профиля: `.profile-avatar`, `.profile-copy` («Аня», «Профиль ученицы»), `.profile-arrow`. |
| `.settings-group` | Подпись группы: «Занятия», «Микрофон и экран». |
| `.settings-list` | Белая скруглённая группа. |
| `.setting-row` | Строка 61 px (49 в ландшафте): `.setting-icon.sand/.sage`, `.setting-copy`, справа `.switch` или `.setting-chevron`. |
| `.setting-row.setting-link` | Кнопка перехода «Калибровка микрофона» (`data-go="tuner"` + `data-settings-close`). |
| `.switch[data-toggle]` | `metro`, `reminders`, `rotate`. |

## 7. Иконки

Все иконки — inline SVG-спрайт в начале `quiet-studio/index.html` (`<symbol id="i-...">`), подключаются через `<use href="#i-...">`. Базовый класс `.ic`: stroke `currentColor`, толщина 1.8, круглые концы.

Доступные символы: `i-home`, `i-lessons`, `i-note`, `i-chart`, `i-tune`, `i-arrow-r`, `i-chevron-l`, `i-play`, `i-pause`, `i-search`, `i-clock`, `i-mic`, `i-check`, `i-close`, `i-leaf`, `i-trend`, `i-repeat`, `i-metro`, `i-lessons`, `i-bell`, `i-rotate`, `i-info`, `i-calendar`.

> При добавлении иконки не подключайте внешние библиотеки: добавьте `<symbol>` в спрайт и используйте `.ic`.
