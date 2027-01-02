# Suna visual system

![The Suna wordmark and sun over the stylized grooves of a record](../brand/feature.png)

## Direction

- Product — a local library with video listening and an optional, clearly labeled online catalog.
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
| Shape | 8 dp row covers, 12 dp grid covers, 16 dp sleeves, 24 dp hero and panels, round transport |
| Depth | Canvas 0 dp, player 2 dp, modal 6 dp. Avoid decorative shadows |
| Motion | Press 120 ms, enter 240 ms, artwork 360 ms, system animation scale |
| Accessibility | Named 48 dp controls, semantic selection and progress, scalable text, alternate actions for gestures. Verify truncation and contrast on-device |

## Listening and discovery

- Keep Online in the main navigation once enabled. Put the service switch and download queue in one row. Keep search and filters above the first song. Discovery and chart shortcuts belong on the landing view.
- Round the artwork on [Home and Library cards](../app/src/main/java/com/suna/player/ui/Home.kt). Keep the lower corners of the text area square so the first letter of the artist’s name stays visible. The [Android card test](../app/src/androidTest/java/com/suna/player/TileTest.kt) compares the pixels with a reference line.
- Keep rows still during a refresh. Show cover and text placeholders only when there is no list to keep. Honor reduced motion and Battery Saver.
- Sample the album image once for both the player gradient and the accent. Preserve control contrast, respect the artwork color switch and keep the AMOLED canvas black. Missing covers use the selected theme.
- Keep taps and gestures interchangeable. A drag up from the seek bar slows scrubbing. On artwork the same horizontal movement changes songs. Timed lyrics center the active line and yield to manual scrolling.
- Give each pending song a visible state and a labeled action. A paused file says it will restart. Show file sizes, speed and time remaining only when known.

## Masters

Run `python3 tools/identity.py` to rebuild vector sources and Android paths. Keep wordmarks unmodified and leave one letter height around the lockup where possible. The feature graphic uses the bundled [Plus Jakarta Sans](https://github.com/google/fonts/tree/main/ofl/plusjakartasans) under its included OFL. Review informed by [unslop, Damir Sokolovsky](https://heydamir.design/unslop), CC BY 4.0.

The onboarding illustration is a built-in ImageGen asset, converted to WebP for the app at `app/src/main/res/drawable-nodpi/horizon.webp`. Generation brief follows.

> Use case: illustration-story. Create one original, polished, square, full-bleed editorial illustration for an offline music player's welcome screen, like a limited-edition hand-pulled print on a record sleeve. A single huge, perfectly circular flat persimmon-orange sun, just off center at 55% width and 43% height, rises behind a dramatic off-center craggy Himalayan peak. Layered, near-black mountains with crisp warm-ivory engraved snow highlights, receding silhouettes, then dark foreground ridges at the bottom that curve into beautifully spaced fine persimmon etched lines suggestive of the grooves on a record or a long sound wave. Muted charcoal sky with large quiet space on top. Restrained graphic composition, intimate, analog, detailed engraved texture, sophisticated modern print art. Rich persimmon, warm black and ivory inks only. The sun covers about half the width. Quiet and near-black at the bottom. No text or letters, no logos, no vinyl disc, no music symbols, no frames or borders, no people, no watermark. 1024x1024.
![Custom Suna glyphs](../brand/glyphs.svg)

## Discovery and widgets

- **Device and Online** have separate search contexts. Inside Online, YouTube Music comes first and Audius is one tap away. The selected tab, search hint, category labels and song credit name the source. The record illustration invites exploration before a chart request. A sign-in prompt offers an external link and a separate Audius search.
- **Discover** pairs a sunrise in the current accent with song language controls. Use the English label and native name in the picker. Wrap filters on narrow displays. Keep **Play all** visible alongside labeled shuffle, queue and playlist icons.
- **Infinite autoplay** uses a continuous infinity stroke in Queue. Mark the suggested song with a text label. Use the compact switch in short windows or with large fonts and keep the full setting in Playback.
- **Song options** keeps the handle and song details visible while the actions scroll. The sheet uses up to 78% of the window height on phones in portrait and 86% in windows under 500 dp tall. When space is tight the details scroll with the actions. A downward swipe from the handle always dismisses the sheet.
- **Download audio** comes first in the YouTube Music song menu. Use the same arrow on the result row. Show the format controls when multiple options are available. Keep the bitrate near the format and use an approximate size for Opus. Show **Fast Download** only for eligible formats and restore its setting. Use one progress bar, a live transfer rate, time left when known and one **Cancel** action. **Download original** belongs to Audius.
- **Try another format** identifies the song and the failed request. Remove the declined format from this attempt and highlight AAC when available. Wait for a second tap on **Save to Music** or a fresh **Choose location** selection.
- Brief confirmations share the current screen’s content area. The mini-player and navigation controls stay visible and tappable even while a message is showing.
- **Song radio** explains each suggestion in the space usually used for artist details. The picker displays suggestions above the library, never twice in the same list. Action rows wrap when space runs out.
- **Listening stats** uses a graduated accent fill for time and a stronger selection color for the chosen day. Each day exposes a full date and a spoken duration. The selected day also displays numeric totals.
- **Widgets** use Android RemoteViews and a single playback session. Minimal and AMOLED prioritize transport, Artwork and Vinyl emphasize the cover, Lyrics shows text and Quick mix starts a collection. [Compare the six styles](GALLERY.md#six-home-screen-widgets).

## Adaptive behavior

From 700 dp, navigation moves to a rail. Home and list view use two columns from 880 dp, or 1100 dp at larger font scales. The player puts artwork and transport side by side in wide windows. Portrait layouts measure the title, controls and optional lyric preview before sizing artwork. Two preview lines keep the play button still when the last line becomes active. A narrow phone can present the mode names without icons, give the track title its own lines and scroll the full control deck. A tall title never shares space with the welcome illustration. Large text switches the listening chart to seven horizontal rows.

In short, wide windows, empty screens place the explanation beside its action. The decorative record shrinks or disappears to leave room for large text. Lists scroll their own content. A standalone message can scroll when its text and button exceed the remaining height.

Each frequency control is at least 48 dp wide. Its range spans −8 to +8 dB. A horizontal swipe scrolls the strip before any gain change. The queue handle provides tap actions, drag with edge scrolling and named accessibility actions. The seek control describes elapsed and total time in spoken units. Available gesture alternatives matter when the user disables gestures.

The [contrast checks](../app/src/test/java/com/suna/player/ContrastTest.kt) combine each accent with dark, light and AMOLED palettes. They include 216 sRGB samples for cover-derived highlights and a white frame under the video overlay. Small text targets a contrast ratio of at least 4.5 to 1. Transport icons target at least 3 to 1. These samples supplement screenshot review and assistive technology testing.
