# Suna website

[Visit the landing page](https://shresthashim.github.io/suna/) · [Browse the source](../site/) · [Download the Android APK](https://github.com/shresthashim/suna/releases/latest/download/suna.apk)

The first screen introduces YouTube Music, background playback and offline downloads. The feature tour includes [daily mixes and the waveform](GALLERY.md#daily-mixes-and-player-controls), [background downloads](ONLINE.md#manage-downloads), the [language mix and autoplay queue](GALLERY.md#discover-and-keep-listening), Audius and the local library. **How to stream** shows where to enable online music in Suna. The website has no search backend. Its requests stay on the Pages site until a visitor follows an external link.

## Preview locally

The **Save songs offline** feature shows the [YouTube Music format chooser](screenshots/youtube-offer.png) from an Android 14 test with synthetic audio. The [site copy](../site/assets/youtube-offer.png) ships with the static page. It shows Opus, M4A and AAC without contacting a provider.

The desktop tour keeps the phone in view beside the selected feature. On small screens each image follows its explanation. The hero, search description and social preview text stay fixed across this release. The [Library image](screenshots/library.webp) comes from the [Android 14 gallery run](https://github.com/shresthashim/suna/actions/runs/53272789621). The FAQ shows language choices, **Fast Download**, transfer speed and estimated time left. The [Android captures](GALLERY.md#search-and-save-to-your-phone) use synthetic media. Keep live timings in the [test record](TEST_REPORT.md#live-music-and-file-checks) with file size and network conditions. They vary by server and connection.

Serve the directory over HTTP so the browser can load the SVG symbols and captions from the same origin. There is no build step.

```sh
python3 -m http.server 8000 --bind 127.0.0.1 --directory site
```

Open [the local page](http://127.0.0.1:8000/). The feature tour and six widget previews use radio buttons. Use the arrow keys to change a selection. The Android recording loads when a visitor chooses **Screen-off playback → Watch the video demo**.

## Check a change

The optional [browser checks](../tools/check_site.cjs) use Node.js 20+ and the [locked Playwright package](../tools/package-lock.json). Run from the repository root with the preview server running in another terminal. Run each engine separately on a memory-constrained computer.

```sh
npm --prefix tools ci --ignore-scripts
tools/node_modules/.bin/playwright-core install chromium
npm --prefix tools run check:site -- http://127.0.0.1:8000/ chromium
```

To check another engine, replace `chromium` in the last two commands with `firefox` or `webkit`. To check a deployment, replace the local URL with `https://shresthashim.github.io/suna/`. Keep the trailing slash. You can also set `BROWSER_PATH` to the full path of an installed Chrome or Chromium executable and skip the browser installation step for Chromium.

Also check the phone edges visually, scan the release QR code from the desktop layout and download the APK from the mobile layout in a signed-out browser. Check that both download buttons reach the current release asset. The browser checks cover both links, all three descriptions, each preview’s dimensions and the FAQ screenshots without downloading the app. The repository tests also check that each control icon resolves in the SVG file.

## Publish after merging

[GitHub Pages](https://docs.github.com/en/pages/getting-started-with-github-pages/configuring-a-publishing-source-for-your-github-pages-site) serves the root of `gh-pages`. Keep the website source in `site/` on `main`. Publishing only that subtree keeps Android code, internal notes and local builds out of the site.

```sh
git fetch origin main gh-pages
pages=$(git subtree split --prefix=site origin/main)
git diff --exit-code origin/main:site "${pages}^{tree}" &&
  git merge-base --is-ancestor origin/gh-pages "$pages" &&
  git push origin "${pages}:refs/heads/gh-pages"
gh api repos/shresthashim/suna/pages/builds/latest --jq '{status, commit, error}'
```

If the ancestry check fails, review the changes on both branches before publishing. Wait for the reported build commit to match the subtree and run the public browser checks. For an app release, also refresh the version, Android minimum and size in [index.html](../site/index.html). The download URLs follow the latest stable release. The [mobile download checks](TEST_REPORT.md#mobile-downloads-for-suna-130) compare both button downloads with the signed APK.

## Artwork and media

- The Himalayan desktop and phone backgrounds are original generated illustrations. The [sharing image](../site/assets/share.jpg) uses the same composition as the site.
- The [logo](../brand/wordmark.svg), [control paths](../tools/icons.py) and [Android screenshots](GALLERY.md) come from Suna. The six widget previews use different parts of [one Android capture](screenshots/widgets.png).
- The short Watch and Listen clip pairs a screen recording with the matching instrumental excerpt from [Suna’s sample collection](../tools/make_fixtures.py). The demo includes English captions.
- The site hosts its own [Plus Jakarta Sans](../site/assets/plus-jakarta-license.txt) font subset and [GitHub Octicons](../site/assets/octicons-license.txt) mark.
