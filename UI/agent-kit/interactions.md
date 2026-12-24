# Взаимодействия и состояния · Quiet Studio

Реализация: `../quiet-studio/app.js` (один IIFE, без библиотек). Ниже — фактическое поведение текущего прототипа.

## 1. Инициализация и навигация

```js
const TABS = ['home','lessons','songs','lesson','song','result','progress','tuner'];
let current = 'home', autoRotate = true;
```

- При загрузке `syncOrientation()` ставит/снимает `.landscape` на `#phone`.
- Стартовый экран берётся из `location.hash`. Если хэш невалиден — `home`.
- `go(name, push=true)`:
  - если уходим с `lesson` — `stopPlayback(true)`;
  - если уходим с `song` — `stopSong(false)`;
  - обновляет `phone.dataset.active`, `.screen.active`, `.tabbar.hidden`, `.tab.active`;
  - закрывает настройки (`closeSettings(false)`);
  - при входе в `lesson` без `?still=1` вызывает `paintStep(2)`;
  - при входе в `song` без `?still=1` вызывает `resetSong()`;
  - обновляет `location.hash` через `history.replaceState`.
- `window.addEventListener('hashchange', ...)` тоже вызывает `go`.
- Клик по любому `[data-go]` в документе перехватывается делегированным обработчиком. Поэтому кнопки назад/вперёд, табы, строки занятий, песни и рекомендация используют один атрибут.
- `.tabbar` показывается только для `home`, `lessons`, `songs`, `progress`, `tuner`.

### Карта переходов

| Откуда | Элемент | Куда |
|---|---|---|
| Home | `.today-card .btn-main` | `lesson` |
| Home | `.task[data-go="song"]` | `song` |
| Home / Lessons / Songs / Progress / Tuner | `.avatar` | открыть настройки |
| Lessons | `.lesson-item` (любой) | `lesson` (демо-заглушка) |
| Songs | `.pick-play`, `.song-row` с «У костра» | `song` |
| Songs | остальные `.song-row` | `lesson` |
| Lesson | `.focus-btn[data-go="home"]` | `home` |
| Lesson | `.focus-btn[data-go="result"]` | `result` |
| Song | оба `.focus-btn[data-go="songs"]` | `songs` |
| Result | `.btn-main` | `home` |
| Result | `.btn-ghost` | `lesson` |
| Tuner | `.tune-string` | не переход, а `paintTuner(i)` |
| Settings | `.setting-link[data-go="tuner"]` | `tuner` + закрытие настроек |

## 2. Тренировка (`#lesson`)

### Данные

```js
SEQ = [
  {ch:'Am',finger:'p',lane:4}, {ch:'Am',finger:'i',lane:2},
  {ch:'Am',finger:'m',lane:1}, {ch:'Am',finger:'a',lane:0},
  {ch:'C', finger:'p',lane:4}, {ch:'C', finger:'i',lane:2},
  {ch:'C', finger:'m',lane:1}, {ch:'C', finger:'a',lane:0}
]
```

`LANES = ['e','B','G','D','A','E']` сверху вниз. Номера ладов/пальцы для диаграмм — в `CHORDS` (`Am`, `C`, `G`).

### Состояние

```js
state = { step: 2, playing: false, bpm: 70, timer: null, metro: true }
```

- Начальный кадр: `step=2` — `p` и `i` уже сыграны (терракотовые), `m` текущий с пульсацией, `a` следующий, аккорд `Am`.
- `paintStep(step)`:
  - расставляет `.done/.now/.next-up` на 8 токенах;
  - вызывает `paintChord(ch, animate)`; при смене `Am→C` текст/диаграмма обновляются через 110 мс;
  - двигает `#playhead` по формуле двух полос по 4 доли;
  - обновляет `#coachTitle/#coachText`:

| Шаг | Аккорд | Палец | Заголовок | Текст |
|---|---|---|---|---|
| 0 | Am | p | Слышу бас | Большой палец ведёт бас. Звук мягкий. |
| 1 | Am | i | Слышу чисто | Указательный — по третьей струне. |
| 2 | Am | m | Слышу чисто | Средний — по второй. Пусть звучит. |
| 3 | Am | a | Слышу чисто | Безымянный — по первой. Ровно! |
| 4 | C | p | Слышу бас | Бас на третьем ладу. Слышу тепло. |
| 5 | C | i | Слышу чисто | Указательный — по третьей. Хорошо. |
| 6 | C | m | Слышу чисто | Средний — по второй. Чисто! |
| 7 | C | a | Слышу чисто | Последняя нота. Держите ритм! |

- `startPlayback()`: если `?still=1` — ничего не делает. Иначе каждые `60000 / bpm` мс вызывает `paintStep(next)`.
- После шага 7: `stopPlayback()`, затем через 550 мс `go('result')`, если всё ещё `current === 'lesson'`.
- `stopPlayback(reset=false)` очищает таймеры и возвращает иконку Play; при `reset=true` рисует шаг 2.
- `#playBtn` — Play/Pause. `#tempoUp/#tempoDown` меняют `bpm` на ±5 в диапазоне 40–100. `#metroBtn` только переключает `.on` и `aria-pressed`.
- Никакого Web Audio, микрофона или распознавания нет.

## 3. Песня (`#song`)

### Данные

```js
SONG = [{ch:'Am'},{ch:'C'},{ch:'G'},{ch:'Am'}]
SONG_PATTERN = ['p','i','m','a','p','i','m','a']  // 8 щипков на аккорд
```

Строки для `p` (большой палец): `Am` → струна A (lane 4), `C` → A (lane 4), `G` → низкая E (lane 5). `i` всегда lane 2, `m` lane 1, `a` lane 0.

### Состояние

```js
songState = { chord:0, pick:2, playing:false, bpm:76, metro:true, timer:null }
```

- `renderSong(animateChord)`:
  - обновляет `#songChord/#songChordRu/#songDiagram`;
  - на `#songRoad .song-chord` ставит `.current` текущему и `.passed` предыдущим;
  - пересоздаёт положение/классы 8 `.song-token`: `.done` до `pick`, `.now` на `pick`, `.next-up` на следующем; для `p` меняет lane в зависимости от аккорда;
  - двигает `#songPlayhead`.
- `startSong()` каждые `60000 / songState.bpm` мс:
  - `nextPick++`; если `nextPick >= 8`, то `nextPick=0`, `nextChord++`; если прошли все 4 аккорда — `nextChord=0` (зацикливание демо);
  - обновляет состояние и вызывает `renderSong(chordChanged)`.
- `resetSong()` ставит `chord=0, pick=2, bpm=76`, обновляет `#songTempo`, иконку Play, рисует экран.
- `stopSong(reset)` очищает таймер.
- `#songPlayBtn` — Play/Pause. `#songTempoUp/#songTempoDown` меняют темп на ±2 в диапазоне 50–110. `#songMetroBtn` только переключает UI-состояние.
- Статус `#songFeedback` статичен: «Слышу ритм». Автоматического перехода на итог у песни нет — выходят по стрелке или галочке в `songs`.

## 4. Тюнер (`#tuner`)

`drawTunerScale()` один раз строит SVG-шкалу в `#tunerScale` (250×57, диапазон −50…+50 центов, центральная зона `rgba(91,112,93,.15)`).

`paintTuner(i)` берёт запись из `TUNING`:

| data-index | Буква | Струна | Октава | Частота | Центы | Вердикт |
|---|---|---|---|---|---|---|
| 0 | E | 6-я | E2 | 82,41 | −3 | Чуть ниже — подтяните колышек |
| 1 | A | 5-я | A2 | 110,00 | +2 | Точно в ноте |
| 2 | D | 4-я | D3 | 146,83 | 0 | Точно в ноте |
| 3 | G | 3-я | G3 | 196,00 | 0 | Точно в ноте |
| 4 | B | 2-я | B3 | 246,94 | −4 | Чуть ниже — подтяните колышек |
| 5 | E | 1-я | E4 | 329,63 | +1 | Точно в ноте |

- `|cents| <= 2` → `.tuner-verdict` без доп. класса, текст «Точно в ноте».
- `cents < 0` → `.low`, текст «Чуть ниже — подтяните колышек».
- `cents > 0` → `.high`, текст «Чуть выше — ослабьте колышек».
- Стрелка `#tunerNeedle` сдвигается `translate((126 + cents/50*108) 0)`.
- Статус `.listening-pill` всегда **«Слушаю»**. Значения центов не являются реальным измерением.

## 5. Настройки (`#settingsLayer`)

### Открытие/закрытие

- Любой `.avatar` → `openSettings()`: добавляет `.open`, ставит `aria-hidden="false"`, сохраняет фокус и переводит его на `.settings-close`.
- `closeSettings(restoreFocus=true)` снимает `.open`, ставит `aria-hidden="true"`, возвращает фокус на аватар, если `restoreFocus`.
- Закрытие: `.settings-close`, `.settings-backdrop`, `[data-settings-close]`, клавиша `Escape`. Переход по `.setting-link[data-go=tuner]` вызывает `go`, а `go` сам закрывает настройки без возврата фокуса.
- `closeSettings(false)` вызывается в `go()` при любой смене экрана.

### Переключатели

`toggleSwitch(btn)`:

- читает `aria-checked`, инвертирует, обновляет `aria-checked` и класс `.on`;
- если `data-toggle="rotate"`: `autoRotate = on; syncOrientation();` — реально отключает/включает автоматический ландшафт при изменении окна;
- `metro` и `reminders` — только визуальные состояния в рамках сессии. Звука метронома и уведомлений нет.

Начальные состояния: `metro=true`, `reminders=false`, `rotate=true`. При повторной загрузке страницы сбрасываются к этим значениям.

## 6. Ориентация

```js
function syncOrientation(){
  const auto = innerWidth > innerHeight && innerHeight <= 520 && innerWidth >= 600;
  phone.classList.toggle('landscape', FORCE_LANDSCAPE || (auto && autoRotate));
}
```

- `FORCE_LANDSCAPE = params.get('orientation') === 'landscape'`.
- Слушатели: `resize`, `orientationchange` (через `setTimeout(...,80)`).
- При `autoRotate=false` автоматическое переключение выключено; `?orientation=landscape` всё равно форсирует ландшафт.
- Проверка размеров окна, а не физического устройства: прототип можно тестировать в DevTools / изменяя окно.

## 7. Детерминированные скриншоты

- `?still=1` отключает запуск автодемо из UI, чтобы кадры были статичны; CSS-переходы дополнительно отключаются через `prefers-reduced-motion` в `tools/capture.mjs`.
- `tools/capture.mjs` для каждого экрана открывает новый документ `about:blank` → URL, чтобы исключить промежуточные CSS-переходы.
- Для `09-nastroyki.png` скрипт открывает `#home`, кликает `.screen.active .avatar` и ждёт 450 мс.

## 8. Ограничения, которые нельзя выдавать за реализованное

- Нет доступа к микрофону, Web Audio, распознавания высоты/ритма/аккордов.
- Нет реального звука метронома, щипков и обратной связи.
- Нет уведомлений и сохранения настроек.
- Нет поиска/фильтрации песен, оплаты, авторизации, загрузки уроков.
- Строки `.lesson-item` кроме текущей ведут на один и тот же экран тренировки.
- Все имена, песни, проценты, минуты, частоты и отклонения — пример данных.
