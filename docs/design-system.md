# Money Cat design system

Money Cat's look, and the code that carries it. The tokens live in `androidApp/.../ui/theme`, the components in
`androidApp/.../ui/components`. Screens (`feature/…`) build only from those two packages, plus plain Material
primitives that the theme already styles (`Scaffold`, `Text`, `LazyColumn`). A screen never picks a colour, a dp value
or a text size of its own: it uses theme roles (`MaterialTheme.colorScheme.onSurfaceVariant`,
`MaterialTheme.typography.bodySmall`) and the tokens below (`MoneyCat.spacing.gutter`, `MoneyCat.amounts.large`).

Only `ui/theme` and `ui/components` use the Material 3 Expressive API (see `AGENTS.md`).

## Principles

* **One big number per screen.** The forecast shows money left until payday; a contract its amount; a budget what's
  left. Everything else is smaller and quieter.
* **State is visible at a glance.** Overdue, pending, edited, cancelled and over-budget each have a fixed colour and a
  chip, used the same way everywhere.
* **Lists are grouped.** Rows sit in rounded groups under a section header, or in one card per day under that day's
  header (the forecast, transactions), never as bare lines on the screen.
* **Money lines up.** Amounts use tabular figures, sit at the end of the row, and are signed: `+£2,650.00` in the income
  colour, `−£10.99` (Unicode minus) in the text colour.
* **Calm by default.** The light-blue brand colour is for structure and the hero; warm colours only mean "look here".
* **Answer, then explain.** A screen's first lines say what it means in plain words ("Stays above £0.00 until payday",
  "on track"); figures and lists back it up.
* **Dense where it's long.** Long lists (transactions, the forecast, payments) use the compact row; short ones
  (settings, budgets) can breathe.
* **Motion explains where things go.** A tapped row becomes the screen it opens; tabs fade through; nothing moves just
  to decorate, and nothing moves at all with "Remove animations" on.

## Brand

The logo is a walking cat filled with a frosty winter landscape and three pound signs, with a navy outline.

| File | Use |
| :--- | :--- |
| `docs/brand/logo.svg` | Master logo. The outline is traced from `logo-original.png`. |
| `res/drawable/ic_logo.xml` | Full-colour logo in the app: empty states, the Settings footer. |
| `res/drawable/ic_cat_silhouette.xml` | Plain cat for tinted watermarks (the forecast hero). |
| `res/drawable/ic_launcher_{background,foreground,monochrome}.xml` | Adaptive launcher icon: night sky, frosty cat, line-art themed icon. |
| `res/values/logo_paths.xml` | Path data shared by the drawables above. |
| `res/drawable/ic_*.xml` (the rest) | UI icons: Material Symbols Rounded, weight 400, outlined; filled only for status (`warning`, `error`, `info`, `check_circle`). A new icon comes from the same set. |

Brand colours (`Brand` in `Color.kt`; screens use roles, never these):

| Name | Hex | Where |
| :--- | :--- | :--- |
| Frost | `#A8D4FF` | The cat's fill; seed of the colour scheme. |
| Ice | `#DCEEFF` | Distant mountains. |
| Snow | `#FFFFFF` | Peaks, pines, pound signs. |
| Night | `#12324F` | Logo outline, launcher and splash background, the forecast's night-sky band. |
| Deep Frost | `#2A5F92` | Bottom of the launcher sky and of the forecast's band. |

## Colour

`moneyCatColorScheme(isDark)` builds the Material scheme with material-kolor from the Frost seed (`TonalSpot`), with a
more saturated blue primary key (`#3A7BC8`). Light and dark themes follow the system; wallpaper colours are not used.

One meaning per hue: blue is the brand and the usual case, sea green is money in, gold is attention (a low balance,
overdue, check this), crimson is only what failed or went over, and grey is what isn't real yet (pending) or is off.
The accents are picked to sit with the blue: a green that leans to teal, gold rather than orange (navy and gold), and a
crimson `error` in place of Material's orange-red. Tertiary is not used, so no second warm colour competes with gold.
Text on any fill meets WCAG AA (4.5:1 for small text).

Material roles, as Money Cat uses them:

| Role | Meaning |
| :--- | :--- |
| `surfaceContainerLow` (light) / `surface` (dark) | Every screen's page (the theme's `background`, so every `Scaffold`), top bars, sheets: `CardListColors.page`. |
| `surfaceContainerLowest` (light) / `surfaceContainer` (dark) | Every card and list row: `CardListColors.card`. |
| `primary` / `primaryContainer` | Structure: section titles, today's date, edit icons, the selected tab, primary buttons. |
| `secondaryContainer` | Monograms, neutral badges, selected rows in multi-select. |
| `surfaceContainerHighest` / `onSurfaceVariant` | Things waiting: pending transactions and suggestions (`Tone.Pending`), and what's off (`Tone.Neutral`). |
| `error` / `errorContainer` | Negative balances, over budget, destructive actions, reconnect, failed syncs. Overridden to crimson: `#B3263A` / `#FFDADF` light, `#FFB2BC` / `#8C1A2D` dark. |

Money roles (`MoneyCatColors`, read as `MoneyCat.colors`):

| Token | Light | Dark | Meaning |
| :--- | :--- | :--- | :--- |
| `income` | `#0E7A68` | `#6FD9C2` | Money in. |
| `incomeContainer` / `onIncomeContainer` | `#CCEEE6` / `#00382F` | `#00513F` / `#C5F2E7` | Income monograms, "Salary", healthy states. |
| `warning` | `#8A6100` | `#F5C451` | Needs attention, not an error. |
| `warningContainer` / `onWarningContainer` | `#FDE9B5` / `#332400` | `#5A4300` / `#FFE7A6` | Low balances (the hero's verdict, the banner, a day header's balance pill), overdue rows, stale data, expiring access. |
| `heroStart` → `heroEnd`, `onHero`, `onHeroVariant` | Night `#12324F` → Deep Frost `#2A5F92`, ice text (`onHeroVariant` `#CFE2F5`) | Night → `#1B4469`, same text | The forecast's night-sky band: the hero top bar in `heroStart`, the `HeroBand` fading to `heroEnd`. |
| `onHeroNegative`, `onHeroWarning`, `onHeroIncome` | `#FFD0D7`, `#FFD978`, `#A8EEDD` | same | Negative figures, chart warnings and chip outlines on the band (the `HeroBand` swaps the first two in for `error` and `warning`). Every hero text colour is at least 4.5:1 on Deep Frost. |
| `isDark` | `false` | `true` | Which theme the tokens are for (`CardListColors`, status bar icons). |

## Typography

The Material type scale (Roboto Flex), with headlines, titles and `labelLarge` one weight heavier (SemiBold), and the
reading sizes one step smaller so a name and its amount fit side by side on a 360 dp wide phone: `headlineSmall`
22, `titleLarge` 20, `titleMedium` 15, `titleSmall` 13, `bodyLarge` 15, `bodyMedium` 13, `labelLarge` 13 sp. Check new
layouts at 360 dp (`adb shell wm size 1080x2520; adb shell wm density 480` on the emulator).

| Style | Use |
| :--- | :--- |
| `headlineSmall` | Root screen titles, sheet titles, month dividers. |
| `titleLarge` | Titles of pushed screens. |
| `titleMedium` | Day headers, card titles. |
| `titleSmall` (primary) | Section headers. |
| `bodyLarge` | Row headlines. |
| `bodyMedium` / `bodySmall` | Supporting text. |
| `labelLarge` | Eyebrows over figures ("Lowest in 30 days"). |
| `labelMedium` | Chips. |

Amounts (`AmountTypography`, read as `MoneyCat.amounts`), all with tabular figures:

| Token | Size / weight | Use |
| :--- | :--- | :--- |
| `hero` | 44 sp SemiBold, pence at 55 % | Money left until payday. |
| `large` | 26 sp SemiBold | Headline amount of a sheet or detail screen. |
| `medium` | 18 sp SemiBold | Figures in the hero and summary cards, what's left of a budget. |
| `row` | 15 sp Medium | Row amounts, money fields. |
| `small` | 13 sp Medium | Running balances in day headers. |

## Shape

Material scale (`MoneyCatMaterialShapes`): 4, 8, 12, 20, 28 dp. Named shapes (`MoneyCat.shapes`):

| Token | Corner | Use |
| :--- | :--- | :--- |
| `hero` | 32 dp | Forecast hero. |
| `card` | 24 dp | Section, summary and suggestion cards. |
| `banner` | 20 dp | Banners. |
| `pill` / `avatar` | full | Chips, monograms. |

Row groups use the Expressive segmented-list shapes (`ListItemDefaults.segmentedShapes`): large outer corners on the
first and last row, small ones between. Icon badges use the Expressive `MaterialShapes.Cookie9Sided`, so they read
differently from merchant monograms.

## Spacing and sizes

A 4 dp scale (`MoneyCat.spacing`): `xxs` 2, `xs` 4, `s` 8, `m` 12, `l` 16, `xl` 24, `xxl` 32, `xxxl` 48. Plus:
`gutter` 12 (screen margin; with 12 dp inside a row, a 360 dp phone keeps room for long names), `groupGap` 2 (between rows of a group), `fabClearance` 88 (list padding under a FAB).

Sizes (`MoneyCat.sizes`): `avatar` 36, `avatarLarge` 56, `icon` 24, `iconSmall` 18, `iconTiny` 14,
`illustration` 160, `compactRow` 56 (minimum height of a compact row), `valueWidth` 176 (widest value at a row's
end), `chartHeight` 72 dp (the hero's balance chart).

## Motion

Motion tokens live in `ui/theme/Motion.kt` (`MoneyCat.motion`). Springs come from the Material motion scheme
(`MotionScheme.expressive()`), so no screen picks a duration or stiffness:

| Token | Spring (damping / stiffness) | Use |
| :--- | :--- | :--- |
| `spatial()` | 0.8 / 380 | Position and size of large things: screens sliding, a contract's header flying in, a budget bar growing. |
| `fastSpatial()` | 0.6 / 800 | Small things moving: the multi-select FAB popping in. |
| `effects()` | 1.0 / 1600 | Fading large areas in. |
| `fastEffects()` | 1.0 / 3800 | Fading out; anything whose size is someone else's padding (the bottom bar), so it can't bounce. |
| `slowEffects()` | 1.0 / 800 | Slow reveals that explain: the balance chart drawing itself. |

Screen fades are the exception: Material's patterns fade the old screen out before the new one fades in, which needs
a duration to split. `sharedAxisMillis` (450) and `fadeThroughMillis` (300); the old screen fades out over the first
35 %, the new one in over the rest (Material's `FadeThroughProvider` threshold). Plus `slideDistance` (30 dp: how far
a pushed screen slides) and `fadeThroughScale` (0.92: the incoming tab's start).

Transitions (`ui/components/Transitions.kt`, wired in `nav/AppNav.kt`):

| Change | Pattern |
| :--- | :--- |
| Tab to tab | Fade through: the old tab fades out, then the new one fades in and grows from 92 %. The bottom bar stays put: the tabs and the bar are one screen (`TabsKey`) at the root of the back stack. |
| Push (a contract, Settings and its screens) | Shared X axis: the old screen (with the bottom bar) slides 30 dp to the start and fades out, then the new one slides in from the end and fades in. |
| Back | The reverse. Predictive back shrinks the screen being left, following the gesture. |
| Within a screen | Multi-select's top bar cross-fades, its FAB pops in; accepted or dismissed suggestions and contracts animate in and out of their list (`animateItem`, short lists only); the hero amount rolls up or down when it changes; budget bars grow to their value. |

Rules:

* **Remove animations.** Compose finishes every animation at once when the system's animator duration scale is 0.
  `MoneyCat.motion.reduced` reads that setting too: the loading indicator is still, and the chart and budget bars
  start at their final value.
* **No cross-fades of whole screens.** Two screens half-transparent on top of each other look like a glitch; fade one
  out, then the other in.
* **No shared elements between screens.** Separate texts and badges flying from a row into a header (tried in the
  redesign) tear apart mid-flight and stretch text; the shared axis carries the relationship.
* **No per-row motion on long lists.** No `animateItem` or animated colours in the transactions or forecast lists;
  state that changes per frame is read in draw lambdas (`drawWithCache`, `drawWithContent`), not in composition.
* **Sheets and dialogs** use Material's own slide-up.

## Components

| Component | File | What it is |
| :--- | :--- | :--- |
| `Amount` | `Amount.kt` | An amount with an `AmountTone` (`Auto`, `Neutral`, `Muted`, `Income`, `Warning`, `Negative`), signed or not. |
| `Balance` | `Amount.kt` | A running balance: unsigned, error colour below zero. |
| `HeroAmount` | `Amount.kt` | The one big number, pence smaller; rolls up or down when it changes. |
| `ListRow` | `Rows.kt` | The roomy list row (Expressive `SegmentedListItem`, press-shape morph): headline, overline, supporting text or content, leading badge, trailing amount; `GroupPosition` for segmented groups; `RowEmphasis` (`Normal`, `Warning`); click, long-click and selection. For short lists. |
| `CompactRow`, `TagIcon` | `Rows.kt` | The dense row for long lists: same colours and group corners as `ListRow`, 56–64 dp, plain layout (cheap to compose), a headline of up to two lines (long bank names on a 360 dp phone), a supporting line after inline tags (small chips, `TagIcon`s). |
| `NavigationRow`, `ValueRow`, `SwitchRow` | `Rows.kt` | A row that opens a screen (chevron); a form-like row with the label at the start and the value plus an edit icon at the end; a row with a switch. |
| `SectionHeader` | `Rows.kt` | Primary-coloured title above a group, optional supporting line and trailing content. |
| `DayHeader` | `Headers.kt` | Sticky day header: "Today" / date, a relative hint, an optional tag ("Payday"), the end-of-day balance or another figure (a day's total); `dense` for the transactions list; a balance under the low-balance threshold is drawn in a gold pill with a falling-line icon. It sits on the page above its day's card, text in line with the card's content; once stuck it is a floating `secondaryContainer` pill with a small shadow that the cards scroll under. `rememberStuckProgress` ties the pill to the scroll, not a timer: the next header grows into a pill while it pushes the stuck one out, so one pill is always at the top, and fill and shadow fade as one layer (a shadow under a half-clear fill shows as a grey smear). It is read while drawing, so scrolling doesn't recompose. |
| `BalanceChart` | `Chart.kt` | The end-of-day balance as a step line with the low-balance threshold dashed in gold and the lowest day marked (gold when under the threshold); draws itself once. |
| `PaymentBars`, `PaymentBar` | `Chart.kt` | A contract's recent payments as bars, oldest first, the next one dashed at the end, labelled by month. |
| `PeriodDivider` | `Headers.kt` | A new month in a long list, with the previous month's closing balance; `rule = false` between month cards. |
| `CardSlice` | `Rows.kt` | One item's part of a card a long list draws item by item (a day's rows in the forecast): `CompactRow` takes a `slice` and then draw the card's colour, rounded only at its ends, with no group gaps; a tinted row becomes a rounded tile inside it. |
| `HeroBand`, `Eyebrow` | `Cards.kt` | The forecast hero: a full-width night-sky band continuing the hero top bar, cat watermark, reaching a card corner below itself so the next card overlaps it; a small label over a figure. |
| `CardListColors` | `Rows.kt` | `page` and `card` for lists of `CardSlice` cards: white cards on `surfaceContainerLow` in light, `surfaceContainer` cards on `surface` in dark. |
| `SectionCard` | `Cards.kt` | Free-form content on a card; `CardTone.List` for the white card of a card-list screen (also on `SummaryCard`). |
| `SummaryCard`, `Stat` | `Cards.kt` | Two or three headline figures side by side. |
| `Banner` | `Cards.kt` | Full-width notice with `BannerTone` (`Info`, `Warning`, `Error`) and an action. |
| `EmptyState` | `Cards.kt` | The logo, a title, a line of help, an optional action. |
| `StatusChip` | `Badges.kt` | Non-interactive label with a `Tone`; `prominent` one size up for a verdict. On the hero band it is outlined in the tone's hero colour with no fill, so it belongs to the band and doesn't repeat the filled banner below. |
| `ChoiceChip` | `Badges.kt` | One option of a small choice (dates, months). |
| `Monogram`, `IconBadge`, `SelectedBadge` | `Badges.kt` | Leading badges: a merchant's letter, an icon in a cookie shape, the multi-select check. |
| `ActionButton`, `ButtonStack`, `ActionRow`, `IconAction`, `MainActionButton` | `Buttons.kt` | Buttons by `ActionKind` (`Primary`, `Tonal`, `Outlined`, `Text`, `Destructive`) with Expressive press shapes; a form's buttons stacked at full width (main action first, destructive last); a wrapping row of small buttons (not in sheets); icon buttons; the extended FAB. |
| `ActionCard`, `SheetAction` | `Sheets.kt` | A sheet's actions as rows on one white card: icon, label, chevron, hairlines between; destructive ones last, in the error colour. |
| `MoneySheet`, `SheetHeader`, `SheetSection`, `DetailHeader` | `Sheets.kt` | Bottom sheets on the card-list page colour, opening straight to their content's height, at most 88 % of the window (a long one scrolls inside, none reaches the status bar); the header with badge, title, big amount and chips; titled sections with their content on a white card (`card = false` for rows that draw their own `CardSlice` card). |
| `MoneyDialog`, `ChoiceRow`, `CheckRow`, `TextInput`, `MoneyField` | `Dialogs.kt` | Dialogs; radio and checkbox rows; text and £ amount fields. |
| `OptionPicker`, `SearchField`, `MenuChip` | `Menus.kt` | A read-only field that opens a menu; a list's search field (white pill, clear button); a filter chip that picks one option from a menu and clears on tap. |
| `BudgetMeter`, `BudgetPace` | `Meter.kt` | Expressive wavy progress with a tick at today's point in the month: primary when on track, warning when spending is ahead of the month, error over 100 %. Grows to its value. |
| `MoneyTopBar`, `MoneyNavigationBar`, `Loading` | `Scaffolding.kt` | Top bar (root, back or close; `hero` for the forecast's night sky, with light status bar icons), the Expressive short navigation bar docked in the card colour with a hairline above it, the selected tab in primary and marked by a line along the top edge that slides to a new tab (no pill indicator), the Expressive loading indicator (still with "Remove animations"). No pull to refresh: a bank refresh is a scarce read, so it is a button with a confirmation. |
| `ScreenTransitions` | `Transitions.kt` | The screen transitions (see Motion). |

### Tones

One `Tone` enum drives chips and badges, so a state looks the same everywhere:

| Tone | State |
| :--- | :--- |
| `Primary` | Forecast, contract, frequency, dates. |
| `Secondary` | Neutral things: merchants, categories, budgets. |
| `Pending` | Pending transactions, suggestions, waiting for the bank (grey, like `Neutral`, with a clock where it's a chip). |
| `Income` | Salary, money in, healthy access. |
| `Warning` | Low balance (today or ahead), overdue, check category, access ending soon. |
| `Error` | Over budget, failed sync, remove. |
| `Neutral` | Cancelled, not set, disabled. |

## Screen patterns

* **Root tabs** (Forecast, Transactions, Contracts, Budgets): `MoneyTopBar` with a large title, content in a
  `LazyColumn` with `SectionHeader` + grouped rows, a `SummaryCard` or `HeroBand` first.
* **Pushed screens** (contract, settings and its sub-screens): `MoneyTopBar` with back.
* **Sheets** start with `SheetHeader` (badge, title, supporting line, big amount, chips). A detail sheet then lists
  its actions in an `ActionCard` and its evidence in `SheetSection`s; a form sheet ends with a `ButtonStack`.
* **Forecast hero:** a night-sky band from the top bar (`MoneyTopBar(hero = true)`) down through the `HeroBand`: the
  big number, days to go, a prominent verdict chip, the `BalanceChart` from today to payday (or 30 days), then the
  balance now and the lowest balance. Warning banners overlap the band's bottom edge; without them the band ends square
  above the first day header.
* **Forecast list:** white cards on the `CardListColors.page`; the list holds this month and the next two and adds
  three more each time it nears its end, up to the year. Each day with payments has a sticky `DayHeader` on the page
  ("Today" highlighted, its end-of-day balance labelled, "Payday" tagged) and one card (`CardSlice`) of its compact
  rows, overdue ones first and tinted
  with `RowEmphasis.Warning`; a `PeriodDivider` without a rule between months. A part's name goes on the row's second
  line.
* **Transactions list:** a `SearchField` and filter chips first (a `MenuChip` for the category, `ChoiceChip`s for
  money in, in a contract, to check), then pending as one white card and booked as one white card per day
  (`CardSlice`) with a `PeriodDivider` (no rule) before every month but the newest; dense sticky `DayHeader`s with the
  day's total when it has more than one transaction, compact rows with a contract `TagIcon` and a "Check" chip.
* **Contracts list:** on the card-list page: the monthly totals on a white `SummaryCard`, suggestions as white cards
  (See payments as a text link, then Dismiss and Accept as two equal buttons), then contracts by their next payment
  in Next 7 days, Rest of the month, Later and Cancelled, each one white card; a row says its frequency and next date.
* **Budgets:** a card saying when budgets reset and what's left of all of them, then one white card per budget (tap
  to edit): name and pace ("On track", warning when ahead, error when over), what's left and about how much a day that
  is (today counts), the `BudgetMeter`, spent and budget under it; "New budget" as the last card.
* **Contract screen:** header, the next payment on its own white card (tap to edit it) with `PaymentBars` of the last
  payments, the payments after it ("Then"), details as `ValueRow`s, booked payments, excluded, settings: what to
  verify before what to edit.

## Adding to the system

Add a token or a component when two screens need the same thing, or when a screen would otherwise need a raw colour or
dp. Document it here in the same change.
