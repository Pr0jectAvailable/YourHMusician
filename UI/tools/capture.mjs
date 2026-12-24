// Deterministic screenshot capture for YourHMusician · Quiet Studio prototype.
// Usage: npm install && node capture.mjs [portrait|landscape|both]
// Requires Google Chrome or Chromium. Override the executable with CHROME_PATH.
import { chromium } from 'playwright-core';
import { mkdir } from 'node:fs/promises';
import path from 'node:path';
import { fileURLToPath, pathToFileURL } from 'node:url';

const here = path.dirname(fileURLToPath(import.meta.url));
const uiRoot = path.resolve(here, '..');
const executablePath = process.env.CHROME_PATH || 'C:/Program Files/Google/Chrome/Application/chrome.exe';
const requested = process.argv[2] || 'both';
const modes = requested === 'both' ? ['portrait', 'landscape'] : [requested];
const screens = {
  home: '01-segodnya',
  lessons: '02-zanyatiya',
  songs: '03-pesni',
  lesson: '04-trenirovka',
  song: '05-pesnya',
  result: '06-rezultat',
  progress: '07-progress',
  tuner: '08-tyuner'
};
const protoUrl = pathToFileURL(path.join(uiRoot, 'quiet-studio', 'index.html')).href;
const browser = await chromium.launch({ executablePath });

try {
  for (const mode of modes) {
    if (!['portrait', 'landscape'].includes(mode)) continue;
    const landscape = mode === 'landscape';
    const outDir = path.join(uiRoot, 'quiet-studio', 'screenshots', landscape ? 'landscape' : 'portrait');
    await mkdir(outDir, { recursive: true });
    const context = await browser.newContext({
      viewport: landscape ? { width: 844, height: 390 } : { width: 390, height: 844 },
      deviceScaleFactor: 2,
      reducedMotion: 'reduce'
    });
    const page = await context.newPage();
    await page.emulateMedia({ reducedMotion: 'reduce' });

    for (const [screen, filename] of Object.entries(screens)) {
      // A fresh document per screen keeps CSS transitions out of the capture.
      await page.goto('about:blank');
      const query = landscape ? '?still=1&orientation=landscape' : '?still=1';
      await page.goto(`${protoUrl}${query}#${screen}`);
      await page.evaluate(() => document.fonts.ready);
      await page.waitForTimeout(400);
      const destination = path.join(outDir, `${filename}.png`);
      await page.screenshot({ path: destination });
      console.log(`quiet-studio/screenshots/${landscape ? 'landscape' : 'portrait'}/${filename}.png`);
    }

    // Settings menu opened from the profile avatar over the Home screen.
    await page.goto('about:blank');
    const homeQuery = landscape ? '?still=1&orientation=landscape#home' : '?still=1#home';
    await page.goto(`${protoUrl}${homeQuery}`);
    await page.evaluate(() => document.fonts.ready);
    await page.waitForTimeout(350);
    await page.locator('.screen.active .avatar').click();
    await page.waitForTimeout(450);
    await page.screenshot({ path: path.join(outDir, '09-nastroyki.png') });
    console.log(`quiet-studio/screenshots/${landscape ? 'landscape' : 'portrait'}/09-nastroyki.png`);

    await context.close();
  }
} finally {
  await browser.close();
}
