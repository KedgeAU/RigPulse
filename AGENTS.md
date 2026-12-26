# RigPulse Repository Guidelines

## UI Design System: Tokyo Storm UI

Whenever styling, theming, or refactoring any UI in this repository, apply the **Tokyo Storm UI** design system (Apple HIG clarity + Fluent 2 spacing + Material 3 adaptive states), also saved globally as the `tokyo-storm-ui` skill:

### Color Tokens (Tokyo Night Storm)
- **Background base (page):** `#24283b`
- **Background deep (nav rails, headers, code):** `#1a1b26`
- **Surface (cards, panels, hover):** `#292e42`
- **Subtle border (1px dividers/outlines):** `#414868`
- **Primary text (headings, values):** `#c0caf5`
- **Body text:** `#a9b1d6`
- **Muted text (metadata/disabled only):** `#565f89`
- **Primary accent (actions, focus rings):** `#7aa2f7`
- **Cyan (info/highlights):** `#7dcfff`
- **macOS accent (purple):** `#bb9af7`
- **Windows accent (neutral grey):** `#a9b1d6`
- **Android / healthy accent (green):** `#9ece6a`
- **Warning (amber):** `#ff9e64`
- **Error / offline (coral):** `#f7768e`

### Typography
- Crisp sans-serif for UI text.
- **JetBrains Mono Nerd Font** (or bundled `jetbrains_mono.ttf` in Android) with tabular numerals for metrics, code, and terminal output.

### Layout, Spacing & Accessibility
- **4dp/px base spacing scale only:** `4, 8, 12, 16, 24, 32, 48`.
- **Tonal layering + subtle 1px borders (`#414868`)** instead of heavy drop shadows.
- **Corner radii:** `6–8dp` chips/inputs, `12–16dp` cards/panels, `20dp` modals/sheets.
- **Adaptive breakpoints:** compact/phone (`4` cols), medium/tablet (`8` cols), expanded/desktop (`12` cols).
- **Minimum `44×44dp` touch targets** on mobile and tablet.
- **Explicit interactive states:** default, hover, pressed, focus ring (`#7aa2f7`), and disabled (`#565f89`).
- **Status clarity & motion:** Never rely on color alone for status (pair with a label or icon), and respect reduced-motion preferences.
- **Calm canvas:** Keep the canvas grounded in Storm slate/navy so semantic accents stand out cleanly.
