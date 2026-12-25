"""Draws docs/screens/saving-screens.png. Needs Node with Playwright."""
import base64, math, pathlib, subprocess, tempfile

HERE = pathlib.Path(__file__).parent
FONT = base64.b64encode((HERE / '../../app/src/main/res/font/outfit.ttf').read_bytes()).decode()
I = dict(
    sliders='M4 7h10M18 7h2M4 17h2M10 17h10M14 7a2 2 0 1 0 4 0a2 2 0 1 0-4 0M6 17a2 2 0 1 0 4 0a2 2 0 1 0-4 0',
    left='M15 5l-7 7 7 7', right='M9 5l7 7-7 7', up='M12 19V5M6 11l6-6 6 6', plus='M12 5v14M5 12h14',
    eye='M2 12s3.6-7 10-7 10 7 10 7-3.6 7-10 7S2 12 2 12zM9 12a3 3 0 1 0 6 0a3 3 0 1 0-6 0',
    home='M4 11l8-7 8 7v8a1 1 0 0 1-1 1h-4v-6H9v6H5a1 1 0 0 1-1-1z',
    target='M12 3a9 9 0 1 0 0 18a9 9 0 1 0 0-18M12 8a4 4 0 1 0 0 8a4 4 0 1 0 0-8M12 12h.01',
    cup='M5 9h11v5a5 5 0 0 1-5 5h-1a5 5 0 0 1-5-5zM16 10h2a2 2 0 0 1 0 5h-2M8 3v3M12 3v3',
    car='M4 16v-4l2-5h12l2 5v4zM4 12h16M6 17a2 2 0 1 0 4 0a2 2 0 1 0-4 0M14 17a2 2 0 1 0 4 0a2 2 0 1 0-4 0',
)
ic = lambda n, s=22, c='currentColor': f'<svg width="{s}" height="{s}" viewBox="0 0 24 24" fill="none" stroke="{c}" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="{I[n]}"/></svg>'
rp = lambda n: 'Rp' + f'{n:,}'.replace(',', '.')


def ring():
    r, c, gap, a, out = 124, 140, 13, 4.5, ''
    for share, col in [(.45, '#FBB62D'), (.24, '#8874DE'), (.14, '#4D7EF5'), (.09, '#6CA778'), (.045, '#F5605B'), (.035, '#3DB4C2')]:
        span = share * (360 - 6 * gap)
        p = [(c + r * math.sin(math.radians(d)), c - r * math.cos(math.radians(d))) for d in (a, a + span)]
        out += f'<path d="M{p[0][0]:.1f} {p[0][1]:.1f}A{r} {r} 0 {int(span > 180)} 1 {p[1][0]:.1f} {p[1][1]:.1f}" stroke="{col}" stroke-width="16" stroke-linecap="round" fill="none"/>'
        a += span + gap
    return f'''<div class="ring"><svg width="280" height="280">{out}</svg><div><span class="m">Your money</span>
      <b>{rp(2100000)}</b><span>-{rp(2470000)} spent</span><span class="g">+{rp(6000000)} in</span><i>54% spent</i></div></div>'''


def top(title):
    return f'<header>{title}<span>{ic("eye")}{ic("sliders")}</span></header>'


def bottom(tab, hint):
    tabs = ''.join(f'<div class="{"on" if t == tab else "m"}"><u>{ic(i)}</u>{t}</div>' for t, i in [('Home', 'home'), ('Saving', 'target')])
    return f'<footer><div class="box"><s>{ic("plus")}</s><em>{hint}</em><s class="red">{ic("up")}</s></div><nav>{tabs}</nav></footer>'


def goal(name, saved, target, note):
    p = round(saved * 100 / target)
    return f'''<div class="card"><div class="row"><b>{name}</b><span>{p}%</span></div><div class="bar"><p style="width:{p}%"></p></div>
      <div>{rp(saved)} <span class="m">of {rp(target)}</span></div><small class="m">{note}</small></div>'''


total = lambda n: f'<div class="total"><span class="m">Total saved</span><b>{rp(n)}</b></div>'
BALI = goal('Bali trip', 300000, 3000000, 'No date set')
NEW = f'<div class="new">{ic("plus", 20)} New goal</div>'
entry = lambda i, col, n, c, a: f'<div class="row e"><s style="background:{col}">{ic(i, 20, "#1D2023")}</s><div>{n}<small class="m">{c}</small></div><span>-{rp(a)}</span></div>'
move = lambda d, a: f'<div class="row h"><span class="m">{d}</span><span>{a}</span></div>'
SCREENS = [
    ('Home, with the new bar', top('<span class="t">money goes <a>brr</a></span>') + ring()
     + f'<div class="month">{ic("left")}December 2026<q>{ic("right")}</q></div><div class="card"><div class="row"><b>Latest</b><a>See all</a></div>'
     + entry('cup', '#FBB62D', 'coffee', 'Food &amp; drink', 15000) + entry('car', '#4D7EF5', 'parking', 'Transport', 5000)
     + '</div>' + bottom('Home', 'coffee 15k')),
    ('Saving', top('<span class="t">Saving</span>') + total(1500000)
     + goal('Laptop', 1200000, 5000000, f'{rp(950000)} a month to get it by April') + BALI + NEW + bottom('Saving', 'add 100k to laptop')),
    ('After “add 100k to laptop”', top('<span class="t">Saving</span>') + total(1600000)
     + f'''<div class="card hi"><div class="row"><b>Saved {rp(100000)} for Laptop</b><a>Undo</a></div>
       <small class="m">You have {rp(2000000)} left to spend</small></div>'''
     + goal('Laptop', 1300000, 5000000, f'{rp(925000)} a month to get it by April') + BALI + NEW + bottom('Saving', 'add 100k to laptop')),
    ('Tap a goal to open it', f'<header><span class="t back">{ic("left")}Laptop</span><a>Edit</a></header>'
     + goal('Saved so far', 1300000, 5000000, f'{rp(925000)} a month to get it by April')
     + '<div class="two"><div class="btn red">Add money</div><div class="btn">Take out</div></div><div class="btn wide">I bought it</div>'
     + '<div class="card"><b>History</b>' + move('Today', '+' + rp(100000)) + move('20 December', '-' + rp(50000))
     + move('12 December', '+' + rp(750000)) + move('1 December', '+' + rp(500000)) + '</div>'),
]
CSS = '''*{box-sizing:border-box}body{margin:0;padding:28px;background:#ECEDEF;font:400 16px/1.35 Outfit;display:flex;gap:28px;width:max-content;color:#F5F6F7}
h2{font:500 19px Outfit;color:#1D2023;margin:0 0 14px 6px}.phone{width:390px;height:844px;border-radius:32px;background:linear-gradient(#24282B,#1D2023);padding:0 16px;position:relative;overflow:hidden}
header{display:flex;justify-content:space-between;align-items:center;height:72px;padding:8px 8px 0 4px}header span:last-child{display:flex;gap:24px}header .t{font-size:21px;font-weight:500}.back{display:flex!important;gap:10px!important;align-items:center}
b{font-weight:500}small{display:block;font-size:14.5px}a{color:#FF7069;font-weight:500}.m{color:#A6ACB2}.g{color:#8CCB98}
.ring{position:relative;width:280px;height:280px;margin:2px auto 0}.ring div{position:absolute;inset:0;display:flex;flex-direction:column;align-items:center;justify-content:center;gap:1px}.ring b{font-size:34px;font-weight:400;line-height:1.2}.ring i{font-style:normal;font-size:14.5px;background:#373C41;border-radius:14px;padding:3px 12px;margin-top:7px}
.month{display:flex;justify-content:center;gap:34px;align-items:center;height:62px;font-weight:500}.month svg{display:block}.month q{opacity:.35;quotes:none}
.card{background:#2B2F33;border-radius:20px;padding:14px 16px;margin-bottom:10px;display:flex;flex-direction:column;gap:7px}.hi{background:#373C41;gap:3px}.hi .m{color:#C6CACE}.row{display:flex;justify-content:space-between;align-items:center}.card b{font-size:17px}
.bar{height:10px;border-radius:5px;background:#43494F}.bar p{height:10px;border-radius:5px;background:#8CCB98;margin:0}
.e{gap:12px;min-height:50px}.e div{flex:1;line-height:1.25}s{text-decoration:none;width:40px;height:40px;border-radius:50%;display:grid;place-items:center;flex:none}.h{min-height:36px}
.total{padding:6px 4px 18px}.total b{display:block;font-size:36px;font-weight:400;line-height:1.2}
.new,.btn{height:52px;border-radius:26px;display:flex;align-items:center;justify-content:center;gap:8px;font-weight:500;background:#373C41}.new{background:none;border:1.5px dashed #596068}
.two{display:grid;grid-template-columns:1fr 1fr;gap:10px;margin-bottom:10px}.wide{margin-bottom:16px}.red{background:#DB2B2B!important}
footer{position:absolute;left:0;right:0;bottom:0;padding:10px 16px 10px;background:#1E2124}.box{background:#2B2F33;border-radius:32px;padding:6px;display:flex;align-items:center;gap:12px}.box s{width:48px;height:48px;background:#373C41}.box em{flex:1;font-style:normal;color:#8A9096;font-size:17px}
nav{display:flex;justify-content:space-around;padding-top:10px;font-size:13.5px}nav div{display:flex;flex-direction:column;align-items:center;gap:2px}u{text-decoration:none;display:grid;place-items:center;width:60px;height:30px;border-radius:15px}.on u{background:#DB2B2B}.on{font-weight:500}'''
html = f'<style>@font-face{{font-family:Outfit;font-weight:100 900;src:url(data:font/ttf;base64,{FONT})}}{CSS}</style>' + ''.join(
    f'<section><h2>{t}</h2><div class="phone">{b}</div></section>' for t, b in SCREENS)
SHOOT = """const {chromium} = require('playwright'); (async () => {
const [html, png] = process.argv.slice(1); const b = await chromium.launch();
const p = await b.newPage({viewport: {width: 1700, height: 940}, deviceScaleFactor: 2});
await p.goto('file://' + html); await p.evaluate(() => document.fonts.ready);
await p.screenshot({path: png, fullPage: true}); await b.close() })()"""
with tempfile.TemporaryDirectory() as folder:
    file = pathlib.Path(folder) / 'saving.html'
    file.write_text('<meta charset="utf-8">' + html)
    subprocess.run(['node', '-e', SHOOT, str(file), str(HERE / 'saving-screens.png')], check=True)
