# Design system

Everything lives in `:core:designsystem`. The mood is *neon over graphite*: a near-black canvas,
saturated luminous accents, generous negative space, and colour used as information rather than
decoration.

## Colour

| Role | Value |
|---|---|
| Canvas | `#08080C` |
| Surface | `#111119` |
| Surface elevated | `#191922` |
| Outline | `#2A2A38` |
| Text primary | `#F2F2F7` |
| Text secondary | `#9A9AAE` |

Accent palettes are user-selectable (Aurora, Ember, Kelp) and every list additionally carries its
own user-chosen accent.

## Contrast is computed, never assumed

This is the part to internalise. Because accents are user-chosen *and* palettes are swappable, no
hard-coded foreground can be correct everywhere. `Contrast.onColor(background)` measures WCAG
contrast and returns whichever of `InkOnLight` or `PaperOnDark` wins.

Two specific traps, both of which bit us:

1. **Material3's default `LocalContentColor` is `Color.Black`.** Any `Text` without an explicit
   colour, outside a `Surface`, renders black — invisible on this canvas. `NovaTheme` therefore
   wraps content in a `Surface` so unstyled text is readable by default. Do not remove it.
2. **Aurora's primary `#7C4DFF` cannot carry normal-weight text at 4.5:1.** Pure white reaches
   4.81:1 (so `onColor` returns white, not the off-white body colour, which would be 4.31:1).
   Across the *gradient* `#7C4DFF → #B388FF` no single foreground clears 4.5:1 at all, so
   `GradientButton` renders its label **bold**, qualifying as WCAG large text where the bar is
   3:1. That bold is functional, not stylistic.

`ContrastTest` pins all of this.

## Motion

`NovaMotion` provides spring specs — `quick`, `expressive`, `smooth` — each of which degrades to
a short tween when reduce-motion is on. Never use a linear or ease curve for user-initiated
motion. Read the setting from `LocalReduceMotion`.

The aurora mesh background freezes to a static frame rather than animating when reduce-motion is
on.

## Components worth reaching for

| Component | Use for |
|---|---|
| `AuroraBackground` | Animated mesh gradient behind heroes and empty states |
| `GlassSurface` | Bottom bar, sheets, filter bar |
| `GradientButton` | The primary action on a screen |
| `ProgressRing` | Completion progress |
| `PropertyChip` | Composer and detail property chips, including the ✦ AI marker |
| `NovaFilterChip` | Filter and selection chips |
| `CompletionToggle` | Task completion, with burst and haptic |
| `NovaEmptyState` | Any empty list |
| `TaskFormat` | All user-facing formatting of task metadata |

`GlassSurface` simulates frosted glass rather than blurring: `Modifier.blur` cannot sample what
is behind a composable on Android, so it uses a translucent film plus a hairline highlight over
the near-black canvas.

## Accessibility rules

- Interactive targets are at least 48dp.
- Colour is never the only carrier of meaning — priority and effort always pair colour with a
  label or glyph.
- Task rows expose one merged semantic node so TalkBack reads a sentence, not fragments; the
  checkbox stays separately actionable.
- AI chips announce their provenance: "High priority, suggested by AI, double tap to change".
- No fixed-height text containers, so large font scales do not clip.
