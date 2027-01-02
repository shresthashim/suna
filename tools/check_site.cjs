// Run manually against a local copy or the deployed project URL. See docs/WEBSITE.md.
const assert = require('node:assert/strict');
const playwright = require('playwright-core');

const site = new URL(process.argv[2] || 'http://127.0.0.1:8000/');
const engine = process.argv[3] || 'chromium';
const apk = 'https://github.com/shresthashim/suna/releases/latest/download/suna.apk';

async function checkLayout(page) {
  for (const [width, height] of [
    [320, 640], [360, 800], [393, 852], [412, 915], [520, 800], [521, 800],
    [639, 800], [640, 800], [720, 900], [768, 1024], [820, 900], [844, 390], [1024, 768],
    [1280, 720], [1440, 900], [1920, 1080],
  ]) {
    await page.setViewportSize({ width, height });
    const issues = await page.evaluate(() => {
      const failures = [];
      if (document.documentElement.scrollWidth > innerWidth) failures.push('overflow');
      for (const side of ['left', 'right']) {
        const phone = document.querySelector('.phones .' + side);
        const frame = phone.getBoundingClientRect();
        if (frame.left < 8 || frame.right > innerWidth - 8) failures.push(side + ' phone at edge');
        // A mask clips the rotated corners even if the viewport has plenty of space.
        for (let node = phone.parentElement; node; node = node.parentElement) {
          const rect = node.getBoundingClientRect();
          const styles = getComputedStyle(node);
          if ((styles.maskImage !== 'none' || styles.overflowX !== 'visible') &&
              (frame.left < rect.left || frame.right > rect.right)) {
            failures.push(side + ' phone clipped by ' + node.className);
          }
        }
      }
      if (document.querySelector('video').currentSrc) failures.push('demo loads before a click');
      return failures;
    });
    assert.deepEqual(issues, [], width + 'px: ' + issues.join(', '));
  }
}

async function checkControls(page) {
  await page.locator('#stream-guide').click();
  const features = page.locator('.choices label');
  assert.ok(await page.locator('#online').isChecked());
  assert.equal(await page.locator('label[for="offline"]').count(), 1);
  await page.locator('#online').focus();
  for (const id of ['discover', 'autoplay', 'offline']) {
    await page.keyboard.press('ArrowDown');
    assert.ok(await page.locator('#' + id).isChecked());
    assert.ok(await page.locator('#' + id + '-text').isVisible());
  }
  for (const label of await features.all()) {
    await label.click();
    const current = page.locator('.feature:visible');
    // Firefox can defer fetching a newly visible loading="lazy" image for a frame.
    await page.waitForFunction(() => {
      const image = document.querySelector('.choices input:checked + label + .feature img');
      return image.complete && image.naturalWidth > 0;
    });
    assert.equal(await current.count(), 1);
    const image = current.locator('img');
    const source = await image.getAttribute('src');
    const [declared, decoded] = await image.evaluate(img => [
      [Number(img.getAttribute('width')), Number(img.getAttribute('height'))],
      [img.naturalWidth, img.naturalHeight],
    ]);
    assert.deepEqual(declared, decoded, source + ' needs the dimensions of the Android capture');
    const preview = await image.boundingBox();
    assert.ok(preview && preview.x >= 0 && preview.x + preview.width <= page.viewportSize().width);
    if (await current.locator('.receipt').count()) {
      const frame = await current.locator('.receipt').boundingBox();
      assert.ok(frame && frame.width >= 200 && frame.x >= 0 &&
        frame.x + frame.width <= page.viewportSize().width, 'offline screenshot is readable and in bounds');
      const message = await current.innerText();
      assert.match(message, /YouTube Music/);
      assert.match(message, /Opus, M4A or AAC/);
      assert.match(message, /Library → Downloads/);
      assert.match(message, /Choose location/);
      assert.doesNotMatch(message, /Audius/);
    }
    assert.equal(await label.getAttribute('for'), await page.locator('.choices :checked').getAttribute('id'));
    if (await current.locator('#watch-demo').count()) {
      await page.locator('#watch-demo').click();
      await page.waitForFunction(() => document.querySelector('video').currentTime > 0);
      await page.keyboard.press('Escape');
      await page.waitForFunction(() => !document.querySelector('dialog').open && document.querySelector('video').paused);
    }
  }
  await page.locator('#stream-guide').click();
  assert.ok(await page.locator('#online').isChecked());
  assert.equal(await page.locator('.picker label').count(), 6);
  for (const label of await page.locator('.picker label').all()) {
    await label.click();
    assert.equal(await page.locator('.picker figure:visible').count(), 1);
    assert.equal(await label.getAttribute('for'), await page.locator('.picker :checked').getAttribute('id'));
  }
  await page.locator('.compact').click();
  await page.locator('a[href="#install"]').click();
  assert.ok(await page.locator('#install p').first().isVisible());
  const faq = await page.locator('#faq').textContent();
  assert.match(faq, /Fast Download/);
  assert.doesNotMatch(faq, /Parallel download|Two requests may be faster/i);
  assert.match(faq, /estimated time left/);
  assert.match(faq, /Infinite autoplay/);
  assert.match(faq, /Recommended songs/);
  assert.match(faq, /Made for You/);
  assert.match(faq, /Run in background/);
  assert.doesNotMatch(faq, /keep Suna open/i);
  assert.match(await page.locator('#transfers-text').textContent(), /Wi-Fi only/);
  assert.match(await page.locator('#wave-text').textContent(), /waveform/);
  assert.match(await page.locator('#daily-text').textContent(), /Made for You/);
  assert.match(await page.locator('#discover-text').textContent(), /Nepali and English/);
  assert.match(await page.locator('#autoplay-text').textContent(), /Play next/);
  assert.match(faq, /Try another format/);
  for (const summary of await page.locator('summary').all()) {
    const before = await summary.evaluate(el => el.parentElement.open);
    await summary.click();
    assert.equal(await summary.evaluate(el => el.parentElement.open), !before);
    const screenshots = summary.locator('..').locator('img.faq-screen');
    for (const screen of await screenshots.all()) {
      if (before) continue;
      await screen.scrollIntoViewIfNeeded();
      await screen.evaluate(img => img.decode());
      const rect = await screen.boundingBox();
      assert.ok(rect && rect.width >= 200 && rect.x >= 0 && rect.x + rect.width <= page.viewportSize().width);
    }
  }
}

async function run() {
  const settings = process.env.BROWSER_PATH ? { executablePath: process.env.BROWSER_PATH } : {};
  const browser = await playwright[engine].launch(settings);
  try {
    const errors = [];
    const page = await browser.newPage({ reducedMotion: 'reduce' });
    page.setDefaultTimeout(12000);
    page.on('pageerror', error => errors.push(error.message));
    page.on('response', response => {
      const url = new URL(response.url());
      if (/^https?:$/.test(url.protocol) &&
          (!url.href.startsWith(site.href) || response.status() >= 400)) {
        errors.push(response.status() + ' ' + url.href);
      }
    });
    await page.goto(site.href, { waitUntil: 'load' });
    await page.evaluate(() => document.fonts.ready);
    await checkLayout(page);
    assert.doesNotMatch(await page.locator('body').textContent(), /Find a download on Audius|SHA-?256/i);
    assert.equal(await page.getByRole('link', { name: 'Suna सुन, back to top' }).count(), 1);
    const description = page.locator('meta[name="description"]');
    assert.equal(await description.getAttribute('content'),
      'Stream YouTube Music, discover songs in 20 languages and keep listening with infinite autoplay. Download songs for offline playback on Android. Free, with no ads.');
    assert.equal(await page.locator('meta[property="og:description"]').getAttribute('content'),
      'Stream YouTube Music on Android. Mix songs in up to three languages, try infinite autoplay and save music for offline listening. No ads or account.');
    const hero = await page.locator('.hero p').textContent();
    assert.equal(hero.trim(), 'Stream YouTube Music with the screen off. Save songs for offline listening. No accounts. No ads.');
    for (const width of [1440, 393, 320]) {
      await page.setViewportSize({ width, height: 852 });
      await page.reload();
      await checkControls(page);
    }
    assert.deepEqual(errors, []);
    const basic = await browser.newPage({ javaScriptEnabled: false, viewport: { width: 360, height: 800 } });
    await basic.goto(site.href);
    assert.deepEqual(await basic.locator('a[href$=".apk"]').evaluateAll(links => links.map(a => a.href)), [apk, apk]);
    await basic.locator('label[for="vinyl"]').click();
    assert.ok(await basic.locator('.vinyl').isVisible());
    await basic.locator('summary').first().click();
    assert.ok(await basic.locator('#install p').first().isVisible());
    console.log(engine, browser.version(), 'passed layout, controls, playback, links and script-free checks');
  } finally {
    await browser.close();
  }
}

run().catch(error => {
  console.error(error);
  process.exitCode = 1;
});
