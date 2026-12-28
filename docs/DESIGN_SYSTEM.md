# Suna visual system

![The Suna wordmark and sun over the stylized grooves of a record](../brand/feature.png)

## Direction

- Product — a library that lets a local video become a song with a tap.
- Character — intimate, tactile, unhurried.
- World — a Himalayan sunset printed on an independent record sleeve.
- Moments — the orange sun on first launch and the listener's own cover art during playback.
- Signature — three offset sound contours, repeated in missing artwork and the monochrome launcher silhouette.

## Exploration

![Record](../brand/concept_1.svg) ![Signal](../brand/concept_2.svg) ![Contours](../brand/concept_3.svg)

Concentric grooves read well on sleeves but resemble a target at launcher size. The angular signal suggests a pulse monitor. The third direction keeps the warmth of the first, follows the illustration's ridges and survives single-color rendering. The period of the custom **suna.** wordmark borrows the sun from the cover. Use **सुन** in welcome and product identity. Keep the precise line **Just listen.**

## Tokens

| Role | Specification |
| --- | --- |
| Dark | Ink #131210, raised charcoal, warm paper #FFF7EA, persimmon #FF7849 |
| Light | Ivory ground, ink type, deep burnt orange controls |
| AMOLED | Pure black canvas, sparse charcoal raised surfaces |
| Adaptive | Follow system brightness and pull a bounded tint from artwork |
| Typography | Bundled Plus Jakarta Sans, native fallback for Devanagari. Display 34 sp, title 24, section 20, body 16, secondary 14, metadata 12 |
| Rhythm | 4 dp unit, 8 dp icon gap, 12 dp row gap, 20–24 dp page edge |
| Shape | 8 dp row covers, 16 dp sleeves, 24 dp hero and panels, round transport |
| Depth | Canvas 0 dp, player 2 dp, modal 6 dp. Avoid decorative shadows |
| Motion | Press 120 ms, enter 240 ms, artwork 360 ms, system animation scale |
| Accessibility | Named 48 dp controls, semantic selection and progress, scalable text, alternate actions for gestures. Verify truncation and contrast on-device |

## Masters

Run `python3 tools/identity.py` to rebuild vector sources and Android paths. Keep wordmarks unmodified and leave one letter height around the lockup where possible. The feature graphic uses the bundled [Plus Jakarta Sans](https://github.com/google/fonts/tree/main/ofl/plusjakartasans) under its included OFL. Review informed by [unslop, Damir Sokolovsky](https://heydamir.design/unslop), CC BY 4.0.

The onboarding illustration is a built-in ImageGen asset, converted to WebP for the app at `app/src/main/res/drawable-nodpi/horizon.webp`. Generation brief follows.

> Use case: illustration-story. Create one original, polished, square, full-bleed editorial illustration for an offline music player's welcome screen, like a limited-edition hand-pulled print on a record sleeve. A single huge, perfectly circular flat persimmon-orange sun, just off center at 55% width and 43% height, rises behind a dramatic off-center craggy Himalayan peak. Layered, near-black mountains with crisp warm-ivory engraved snow highlights, receding silhouettes, then dark foreground ridges at the bottom that curve into beautifully spaced fine persimmon etched lines suggestive of the grooves on a record or a long sound wave. Muted charcoal sky with large quiet space on top. Restrained graphic composition, intimate, analog, detailed engraved texture, sophisticated modern print art. Rich persimmon, warm black and ivory inks only. The sun covers about half the width. Quiet and near-black at the bottom. No text or letters, no logos, no vinyl disc, no music symbols, no frames or borders, no people, no watermark. 1024x1024.
![Custom Suna glyphs](../brand/glyphs.svg)
