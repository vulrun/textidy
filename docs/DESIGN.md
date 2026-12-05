# Textidy design system

The rules every screen follows. New features should be built from these tokens and components,
not from raw Material defaults, so the app keeps one look.

Code lives in `app/src/main/java/com/textidy/app/ui/theme/` (tokens) and `ui/components/` (parts).

## Principles

1. **Calm neutrals, one accent.** Sky blue is the only brand colour. Everything else is a calm
   graphite neutral with a hint of blue. Every text/accent pair meets WCAG AA (4.5:1). Colour is used for meaning (unread, overdue, destructive), not decoration.
2. **Tone, not shadows.** Surfaces are separated by `surfaceContainer*` tones. Elevation tint is
   switched off (`surfaceTint = Transparent`). Only the FAB casts a shadow.
3. **Rounded, grouped, generous.** Related rows sit together on one rounded card. Lists breathe
   (12dp vertical row padding, no dividers between inbox rows).
4. **Show the useful bit first.** OTPs, amounts and due dates are pulled out of the text and
   given their own pill so they can be read and acted on at a glance.
5. **Works with wallpaper colours.** Anything derived from the scheme still looks right when the
   user turns on dynamic colour. Fixed colours are only used where meaning must not change
   (star gold, success green, warning amber, avatar palette).

## Colour (`Color.kt`)

| Token | Light | Dark | Use |
|---|---|---|---|
| `primary` | `#1474D0` Sky | `#8DC5FF` SkySoft | Selected tab, send button, unread time, links, primary buttons |
| `background` / `surface` | `#FBFCFD` | `#0E1013` | Page background, top bars |
| `surfaceContainerLow` | `#F3F5F8` | `#16191D` | Cards, grouped rows, sheets, dialogs |
| `surfaceContainer` | `#EEF1F5` | `#1A1D22` | Unselected tab pills, day headers |
| `surfaceContainerHigh` | `#E8EBF0` | `#20242A` | Incoming bubbles, text fields |
| `onSurfaceVariant` | `#5B6471` | `#A3ABB6` | Secondary text, icons, timestamps |
| `secondaryContainer` | `#E3ECF6` | `#26303C` | Read-only banner, "later" due pills |
| `tertiary` | `#4F55C8` | `#B9B8FF` | Secondary accent (OTP and travel icons) |
| `error` | `#C4302B` | `#FF8A80` | Destructive actions, failed sends, overdue |

Extra tokens (`TextidyTheme.colors`), which have no Material slot:

| Token | Use |
|---|---|
| `bubbleOutgoing` / `onBubbleOutgoing` | Your messages: solid `primary` in light, `primaryContainer` in dark |
| `bubbleIncoming` / `onBubbleIncoming` | Their messages |
| `star` | Starred indicator (gold) |
| `success` | Done reminders, delivery reports |
| `warning`, `warningContainer`, `onWarningContainer` | Bills, due-soon pills, reminders banner |
| `hairline` | Dividers inside grouped cards and above the composer |
| `brandGradient` | Hero surfaces only (onboarding, About card), always with white content |
| `avatars` | 8 (background, content) pairs; chosen from the sender key so a sender keeps its colour |

Never hard-code a colour in a screen. If a new meaning is needed, add a token here first.

## Type (`Type.kt`)

System sans-serif, tuned weights and tracking. Large sizes are tracked slightly tighter. Sizes are a
step below the Material 3 baseline so lists and settings stay light at the default display size;
message text keeps the full 16sp through `MessageTextStyle`.

| Style | Size / line | Weight | Use |
|---|---|---|---|
| `headlineLarge` | 28 / 34 | SemiBold | Onboarding headline |
| `headlineMedium` | 26 / 32 | SemiBold | Large collapsing titles (Settings, Reminders…) |
| `headlineSmall` | 22 / 28 | SemiBold | Inbox title, big numbers in stat cards |
| `titleLarge` | 19 / 25 | SemiBold | Empty-state titles, OTP code in a bubble |
| `titleMedium` | 15 / 21 | SemiBold | Row titles (Medium when read, Bold when unread) |
| `MessageTextStyle` | 16 / 23 | Regular | Message bubbles and the composer |
| `bodyLarge` | 15 / 22 | Regular | Settings row titles, search and recipient fields |
| `bodyMedium` | 13 / 19 | Regular | Snippets, descriptions |
| `bodySmall` | 11.5 / 15.5 | Regular | Row subtitles, helper text |
| `labelLarge` | 13 / 19 | SemiBold | Buttons, tab pills |
| `labelMedium` | 11.5 / 15.5 | Medium | Timestamps, pills, section labels (uppercase, +0.9sp) |

Digits that people compare or copy (OTPs, counts, amounts) use tabular figures:
`style.copy(fontFeatureSettings = NumericFeatures)`.

## Shape and spacing (`Shape.kt`)

Radii: `extraSmall 6` · `small 10` (OTP chip) · `medium 16` (menus, large OTP) · `large 22`
(cards, groups, banners, FAB) · `extraLarge 28` (sheets, hero). Bubbles use 20dp with 6dp
inner corners where they join. Pills, badges and avatars of people are full circles; business
avatars are rounded squares (30% radius).

Spacing is on a 4dp grid: `Spacing.xs 4 · s 8 · m 12 · l 16 · xl 24 · xxl 32`.
Screen edge padding is `Spacing.screen` (16dp).

## Components (`ui/components/`)

| Component | Where | Notes |
|---|---|---|
| `Avatar` | Any sender | Circle = person, rounded square = business. Initial letter, icon fallback. |
| `TextidyTopBar` | Detail screens | Sits on the page background; tones up when content scrolls under. |
| `LargeTitleBar` | List screens | Collapsing large title. Pair with `exitUntilCollapsedScrollBehavior()`. |
| `CategoryTabs` (inbox) | Inbox | Pill tabs with unread `CountBadge`, then a Starred pill with a gold star. Scroll sideways on narrow screens and keep the selected pill in view. |
| `CountBadge` | Unread counts | Primary pill, tabular digits, caps at 99+. |
| `OtpChip` | Inbox rows, bubbles | Code + Copy; shows "Copied" for 1.6s. `large = true` inside bubbles. |
| `MessageComposer` | Conversation, new message | Rounded field + round send button that lights up and tilts when ready. SMS part counter after 100 chars. |
| `NoticeStrip` | In place of the composer, blocked notice | One quiet line with optional action. |
| `ReadOnlyBanner` | Top of screens when not default app | One per screen. |
| `RowGroup` + `GroupRow` / `GroupSwitchRow` + `GroupDivider` | Settings, blocked list | Rounded card of rows with icon tiles. Dividers are inset to the text. |
| `IconTile` | Leading icons in groups, features, reminders | Icon on a 14% tint of its own colour. Pick the tint by meaning. |
| `SectionLabel` | Above groups and list sections | Uppercase, tracked, `onSurfaceVariant`. |
| `ActionSheet` + `SheetAction` | Long-press actions | Header shows what is being acted on. `destructive = true` turns the row red. |
| `ChoiceSheet` | Settings with a few fixed values | Radio list in a bottom sheet; picking closes it. Use with a value shown at the end of the row. |
| `GroupFootnote` | Under a `RowGroup` | One line about what applies to the whole group (scope, exceptions). |
| `ConfirmDialog` | Anything permanent | Destructive by default (red confirm). |
| `EmptyState` | Every list | Icon on two halos, title, one helpful sentence, optional action. |
| `ListSkeleton` | First load of the inbox | Pulsing placeholder rows instead of a spinner. |

## Patterns

- **New list screen:** `Scaffold(containerColor = background)` + `LargeTitleBar` +
  `LazyColumn` of cards on `surfaceContainerLow` (`shapes.large`, 16dp side margin, 4dp gap),
  `EmptyState` when empty.
- **New setting:** add a `GroupSwitchRow`/`GroupRow` to the right `RowGroup` in
  `SettingsScreen` (sections, in order: General, Notifications, Sending, Message rules, Backup,
  Appearance, About), with an `IconTile` colour that matches its meaning. Visual choices with 2–3
  options (theme) use the `Segmented` control. A setting with a value ("Off", "7 days") is one
  row that shows the current value on the right and opens a `ChoiceSheet`. Say what a row does
  in plain words ("Codes older than 7 days"), and put shared rules in a `GroupFootnote`.
  Free text (the signature) is edited in an `AlertDialog` with one `OutlinedTextField` and a
  character count; offer **Remove** when there is a value.
- **Rules that delete:** every rule defaults to off, the row shows its period ("1 week") or
  "Off", and the "run now" row is disabled until a rule is on. Its `ConfirmDialog` lists exactly
  what each enabled rule will delete.
- **Destructive action:** red `SheetAction` → `ConfirmDialog` → act.
- **Bulk action** (mark all as read): `ConfirmDialog(destructive = false)` that says how many items
  it affects. Disable the menu item when there is nothing to act on.
- **Text size and pure black** are applied in `TextidyTheme` (font scale on top of the phone's,
  black surfaces in dark mode), so screens never need to handle them. Times come from
  `TimeFormat.short/time(millis, LocalHour24.current)` so they follow the 12/24-hour setting.
- **Status colours:** overdue/error = `error`; soon/bill = `warning`; done/delivered =
  `success`; neutral = `secondaryContainer`.
- **Motion:** screens slide 1/8 of the width with a fade (320ms, FastOutSlowIn). State changes
  animate colour (`animateColorAsState`), never layout jumps. The FAB shrinks while scrolling
  down. Keep animations under 350ms.

## App icon

Adaptive icon: the original bubble mark (`drawable/ic_launcher_foreground.xml`) on a diagonal
sky gradient, `#2B93EC` → `#1474D0` → `#0F5BAE` (`drawable/ic_launcher_background.xml`). The monochrome layer is the mark alone
for themed icons. Notification accent is `@color/brand`. Keep it in step with `Brand.Sky`.
