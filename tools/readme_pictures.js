// Puts the app's pictures in phone frames and draws the banner. Run by tools/readme_pictures.sh.
const { chromium } = require('playwright');
const fs = require('fs');
const path = require('path');

const [raw, out] = process.argv.slice(2).map(p => path.resolve(p));
const root = path.resolve(__dirname, '..');
const data = (file, type) => `data:${type};base64,${fs.readFileSync(file).toString('base64')}`;
const shot = name => data(path.join(raw, `${name}.png`), 'image/png');
const mascot = fs.readFileSync(path.join(root, 'docs/readme/mascot.svg'), 'utf8');

const style = `
@font-face { font-family: Outfit; src: url(${data(path.join(root, 'app/src/main/res/font/outfit.ttf'), 'font/ttf')}); font-weight: 100 900 }
* { box-sizing: border-box; margin: 0 }
body { font-family: Outfit; background: transparent; color: #15171A }
.phone { width: 320px; padding: 9px; border-radius: 46px; background: #0B0C0E; border: 1.5px solid #4A5056 }
.phone div { padding-top: 26px; border-radius: 37px; overflow: hidden; background: #24282B }
.phone img { display: block; width: 100% }
#page { display: inline-block }
#banner { width: 1280px; height: 560px; border-radius: 36px; background: #FFC13B; position: relative; overflow: hidden }
#banner .words { position: absolute; left: 72px; top: 0; height: 100%; width: 540px; display: flex; flex-direction: column; justify-content: center }
#banner svg { width: 330px; height: auto; margin: 0 0 14px -28px }
#banner h1 { font-size: 76px; font-weight: 600; line-height: 1; letter-spacing: -1.5px; white-space: nowrap }
#banner h1 span { color: #C81E1E }
#banner p { font-size: 29px; line-height: 1.3; margin-top: 20px }
#banner .phone { position: absolute; border-color: #0B0C0E }
#button { display: inline-block; padding: 20px 40px; border-radius: 40px; background: #DB2B2B; color: #fff; font-size: 27px; font-weight: 500 }
#widgets { display: flex; gap: 20px; align-items: center }
#widgets img { display: block; border: 1.5px solid #8884; border-radius: 34px }`;

const phone = (name, css = '') => `<div class="phone" style="${css}"><div><img src="${shot(name)}"></div></div>`;
const pages = {
    banner: `<div id="banner"><div class="words">${mascot}<h1>money goes <span>brr</span></h1>
        <p>Type “coffee 15k”. That’s it, it’s recorded.</p></div>
        ${phone('plan', 'left: 930px; top: 120px')}${phone('home', 'left: 650px; top: 52px')}</div>`,
    download: '<div id="button">Download for Android</div>',
    widget: `<div id="widgets"><img src="${shot('open-wide-DARK')}" width="340"><img src="${shot('open-small-LIGHT')}" width="150"></div>`,
};
for (const name of ['home', 'plan', 'saving', 'advice', 'history']) pages[name] = phone(name);
pages['home-light'] = phone('home-light').replace('<div><img', '<div style="background: #fff"><img');

(async () => {
    const browser = await chromium.launch();
    const page = await browser.newPage({ viewport: { width: 1400, height: 1000 }, deviceScaleFactor: 2 });
    for (const [name, html] of Object.entries(pages)) {
        await page.setContent(`<style>${style}</style><div id="page">${html}</div>`);
        await page.evaluate(() => document.fonts.ready);
        await page.locator('#page').screenshot({ path: path.join(out, `${name}.png`), omitBackground: true });
    }
    await browser.close();
})();
