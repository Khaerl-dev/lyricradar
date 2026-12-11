# Design brief — why the old UI read as "AI slop"

Notes that drove the visual rewrite. This is intentionally opinionated: it lists the
tells, then the rules the app now follows.

## The tells of generated UI

1. **One gradient to rule them all** — indigo→violet→cyan washes behind everything.
2. **Neon mint/teal on pure black** — the default "AI dashboard" palette (`#2EE59D` on
   `#000000`). It signals tooling, not music.
3. **Glassmorphism everywhere** — 20 % white cards, big blur, on every surface.
4. **Uniform 24–32 dp radii** on every element, so nothing has a hierarchy of weight.
5. **Glow** — coloured drop shadows, neon borders, bloom on text.
6. **Gradient text** used for decoration rather than for a functional progress cue.
7. **Emoji as iconography** (♪, ✨) doing the job of real glyphs.
8. **Centred everything** with no optical anchor and no asymmetry.
9. **Three accents at once** (cyan + violet + pink) with no semantic job.
10. **Idle motion** — breathing glows and pulsing dots that mean nothing.
11. **Type scale of 1.2× steps** (14/16/18) — no contrast, so nothing leads.
12. **"Chips" and pills for every control**, all rounded-full, all equal.
13. **Marketing copy in the product** ("Seamless", "Supercharge").

## Rules this app follows instead

| Concern | Rule |
|---|---|
| Surface | Warm-neutral ink: `#0B0C0E` base, `#14161A` raised, `#1B1E24` highest. Never pure black. |
| Separators | 1 px hairlines at 8 % / 14 % white. No glow, no coloured shadow. |
| Accent | Exactly **one** accent, under ~10 % of pixels. Default warm amber `#E0A046` — a signal colour, not decoration. |
| Accent source | Content-driven: album artwork (median-cut + contrast clamp), or the user's own pick. |
| Type | One family, three weights. Display 30/38, title 20/26, body 15/22, caption 11/14. Large sizes get −0.4 sp tracking. |
| Radius | 10 dp cards, 8 dp controls, full round **only** for the physical scan button. |
| Motion | 240–320 ms ease-out on real state changes (accent, scroll). No idle animation. |
| Colour maths | Album colours are clamped to `S 0.18–0.92`, `V 0.62–0.98` so they stay legible on ink. |
| Layout | Left-aligned metadata, centred lyrics (the one place centring is semantic), real data density, no filler. |

The old palette (`#6EF0C8` mint, violet `#8FA7FF`, radial aurora blobs, glass cards,
every radius 22 dp, pulsing scan button) hit tells 1, 2, 3, 4, 5, 7, 10 and 12.
