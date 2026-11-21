---
name: "NFC Bridge Lite — Material 3 Dark"
description: "Minimalist Material Design 3 dark-mode utility system for NFC-to-PC bridging with electric blue accents and crisp technical legibility."
---

## Overview

NFC Bridge Lite is a focused Android hardware-utility interface designed for effortless, distraction-free NFC tag bridging to a paired Windows workstation. The visual language pairs Material Design 3 dark-mode ergonomics with calm, technical precision: deep charcoal surfaces (`#121212` and `#1E1E1E`), an electric blue primary signal (`#3B82F6`), and high-legibility typography with zero visual clutter or saturation.

The emotional tone is reliable, immediate, and understated—built for quick glances and confident one-handed control without bottom navigation bars or decorative noise.

## Colors

The palette preserves the exact user-specified dark surfaces (`#121212` canvas, `#1E1E1E` elevated cards) and electric blue accent (`#3B82F6`), paired with soft neutral grays for secondary metadata and semantic status hues reserved strictly for hardware and connection states.

- **Electric Blue (`electric-blue`, `#3B82F6`):** Active NFC reader glow, primary status emphasis, and sleep-mode highlight.
- **LED Green (`led-green`, `#22C55E`):** Live PC connection indicator dot only.
- **Amber Pause (`amber-pause`, `#F59E0B`):** Paused reader state when toggled.
- **Red Disconnect (`red-disconnect`, `#FF8982` / `#B91A24`):** Discreet outlined disconnect action at the bottom of the control stack.

```yaml
colors:
  electric-blue: "#3B82F6"
  on-electric-blue: "#001A42"
  electric-blue-soft: "#16243D"
  on-electric-blue-soft: "#ADC6FF"
  electric-blue-border: "#2573E6"
  led-green: "#22C55E"
  amber-pause: "#F59E0B"
  on-amber-pause: "#2A1700"
  amber-pause-soft: "#2A1F0A"
  on-amber-pause-soft: "#FFB95F"
  red-disconnect: "#FF8982"
  red-disconnect-border: "#7F2929"
  red-disconnect-soft: "#241414"
  oled-black: "#000000"
  oled-surface: "#0A0A0A"
  oled-outline: "#1F1F1F"
  oled-dim: "#787776"
  dark:
    surface: "#121212"
    on-surface: "#F3F0EF"
    on-surface-muted: "#ADABAA"
    surface-card: "#1E1E1E"
    on-surface-card: "#F3F0EF"
    surface-elevated: "#262626"
    on-surface-elevated: "#E5E2E1"
    outline: "#313030"
    outline-variant: "#474646"
```

## Typography

A technical, high-legibility triad: **Wix Madefor Display** for crisp geometric headings and PC device titles, **Instrument Sans** for clean UI labels and Spanish body copy, and **Spline Sans Mono** with `tabular-nums` for hardware IDs and latency metrics.

```yaml
typography:
  headline-lg:
    fontFamily: "Wix Madefor Display"
    fontSize: 24px
    fontWeight: 600
    lineHeight: 32px
    letterSpacing: -0.25px
  headline-md:
    fontFamily: "Wix Madefor Display"
    fontSize: 20px
    fontWeight: 600
    lineHeight: 28px
    letterSpacing: -0.15px
  title-lg:
    fontFamily: "Wix Madefor Display"
    fontSize: 18px
    fontWeight: 600
    lineHeight: 24px
    letterSpacing: 0px
  title-md:
    fontFamily: "Instrument Sans"
    fontSize: 16px
    fontWeight: 600
    lineHeight: 22px
    letterSpacing: 0px
  body-md:
    fontFamily: "Instrument Sans"
    fontSize: 14px
    fontWeight: 400
    lineHeight: 20px
    letterSpacing: 0.1px
  label-lg:
    fontFamily: "Instrument Sans"
    fontSize: 14px
    fontWeight: 500
    lineHeight: 20px
    letterSpacing: 0.1px
  label-md:
    fontFamily: "Instrument Sans"
    fontSize: 12px
    fontWeight: 500
    lineHeight: 16px
    letterSpacing: 0.2px
  mono-sm:
    fontFamily: "Spline Sans Mono"
    fontSize: 12px
    fontWeight: 400
    lineHeight: 16px
    letterSpacing: 0.3px
```

## Layout & Spacing

A single-column mobile-first Android layout (`390px` viewport) built on a strict `4px`/`8px` rhythm with `20px` horizontal page margins and no bottom navigation bar. Vertical space is distributed intentionally into three zones: top header with active PC card, a spacious centered NFC reader status focal zone, and a thumb-reachable bottom action stack.

```yaml
spacing:
  gutter-xs: 4px
  gutter-sm: 8px
  gutter-md: 12px
  gutter-lg: 16px
  gutter-xl: 24px
  section: 32px
  page-margin: 20px
```

## Elevation & Depth

Tonal layering replaces heavy drop shadows in dark mode. The base `#121212` canvas steps up to `#1E1E1E` for the active PC card and `#262626` for status chips and secondary buttons, separated by subtle `1px` ghost borders (`#313030`) where needed for tactile clarity. The central NFC indicator uses a soft, restrained radial blue halo (`#3B82F6` at low opacity) rather than harsh neon bloom.

## Shapes

Material Design 3 generous rounding gives hardware cards and pill chips an approachable, modern Android feel.

```yaml
rounded:
  sm: 8px
  DEFAULT: 12px
  md: 16px
  lg: 20px
  xl: 24px
  full: 9999px
```

## Motion & Micro-interaction

Interactions are crisp and immediate. Button presses and state transitions (such as toggling between Active and Paused) respond within `150ms`, while the NFC radar ring uses a calm, subtle breathing pulse only when active. All animations honor `prefers-reduced-motion` and animate only `transform` and `opacity`.

```yaml
motion:
  state-change:
    duration: 150ms
    delay: 0ms
    timingFunction: cubic-bezier(0.2, 0, 0, 1)
  surface-enter:
    duration: 250ms
    delay: 0ms
    timingFunction: cubic-bezier(0.2, 0, 0, 1)
```

## Voice & Content Strategy

All interface copy is in **Spanish**, using concise sentence case and direct technical clarity. Status labels state the exact system state ("Lector NFC activo", "TCP Red Local • 4 ms") and action buttons use clear infinitive verbs ("Pausar", "Desconectar") or named modes ("Modo Reposo").

## Components

Component implementations live as individual HTML sticker sheet files in
`components/`. Each file contains the canonical, styled HTML components with
`<!-- COMPONENT: name -->` comment markers. Read each file before use.

- **Button** → `@components/button.html`: `button-primary`, `button-icon`, `button-with-icon`
- **Card** → `@components/card.html`: `card-elevated`, `card-action`, `card-interactive`, `card-interactive-2`
- **Chip** → `@components/chip.html`: `chip-action`, `chip-input`, `chip-with-icon`
- **Typography** → `@components/typography.html`: `typography-display`, `typography-body`, `typography-label`
