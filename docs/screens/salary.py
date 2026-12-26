"""Draws docs/screens/salary-dividing.png, salary-tracking.png, new-bar.png and plan-part-way.png. Needs Node with Playwright."""
import base64, math, pathlib, subprocess, tempfile

HERE = pathlib.Path(__file__).parent
FONT = base64.b64encode((HERE / '../../app/src/main/res/font/outfit.ttf').read_bytes()).decode()
I = dict(
    sliders='M4 7h10M18 7h2M4 17h2M10 17h10M14 7a2 2 0 1 0 4 0a2 2 0 1 0-4 0M6 17a2 2 0 1 0 4 0a2 2 0 1 0-4 0',
    left='M15 5l-7 7 7 7', right='M9 5l7 7-7 7', up='M12 19V5M6 11l6-6 6 6', plus='M12 5v14M5 12h14',
    eye='M2 12s3.6-7 10-7 10 7 10 7-3.6 7-10 7S2 12 2 12zM9 12a3 3 0 1 0 6 0a3 3 0 1 0-6 0',
    home='M4 11l8-7 8 7v8a1 1 0 0 1-1 1h-4v-6H9v6H5a1 1 0 0 1-1-1z',
    target='M12 3a9 9 0 1 0 0 18a9 9 0 1 0 0-18M12 8a4 4 0 1 0 0 8a4 4 0 1 0 0-8M12 12h.01',
    chat='M6 4h12a3 3 0 0 1 3 3v7a3 3 0 0 1-3 3h-6l-5 4v-4H6a3 3 0 0 1-3-3V7a3 3 0 0 1 3-3zM8 9h8M8 12.5h5',
    received='M12 4v13M6 11l6 6 6-6M5 20h14', edit='M5 19l1-4L16 5l3 3L9 18z',
    pie='M12 3a9 9 0 1 0 9 9h-9zM16 3.9A9 9 0 0 1 20.1 8H16z', history='M8 6h12M8 12h12M8 18h12M4 6h.01M4 12h.01M4 18h.01', ticket='M4 8h16v3a2 2 0 0 0 0 4v3H4v-3a2 2 0 0 0 0-4zM14 8v10',
    cup='M5 9h11v5a5 5 0 0 1-5 5h-1a5 5 0 0 1-5-5zM16 10h2a2 2 0 0 1 0 5h-2M8 3v3M12 3v3',
    car='M4 16v-4l2-5h12l2 5v4zM4 12h16M6 17a2 2 0 1 0 4 0a2 2 0 1 0-4 0M14 17a2 2 0 1 0 4 0a2 2 0 1 0-4 0',
)
ic = lambda n, s=22, c='currentColor': f'<svg width="{s}" height="{s}" viewBox="0 0 24 24" fill="none" stroke="{c}" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="{I[n]}"/></svg>'
rp = lambda n: 'Rp' + f'{n:,}'.replace(',', '.')



BILLS, FOOD, FUN, SAVE, FREE = '#8574E0', '#F9B52B', '#3DB4C2', '#8CCB98', '#8E959C'


def ring(money, spent, got, percent, parts):
    r, c, gap, a, out = 124, 140, 13, 4.5, ''
    for share, col in parts:
        span = share * (360 - len(parts) * gap)
        p = [(c + r * math.sin(math.radians(d)), c - r * math.cos(math.radians(d))) for d in (a, a + span)]
        out += f'<path d="M{p[0][0]:.1f} {p[0][1]:.1f}A{r} {r} 0 {int(span > 180)} 1 {p[1][0]:.1f} {p[1][1]:.1f}" stroke="{col}" stroke-width="16" stroke-linecap="round" fill="none"/>'
        a += span + gap
    income = f'<span class="g">+{rp(got)} in</span>' if got else ''
    return f"""<div class="ring"><svg width="280" height="280">{out}</svg><div><span class="m">Your money</span>
      <b>{rp(money)}</b><span>-{rp(spent)} spent</span>{income}<i>{percent}% spent</i></div></div>"""


HOME = f'<header><span class="t">money goes <a>brr</a></span><span>{ic("eye")}{ic("sliders")}</span></header>'
page = lambda t, right='': f'<header><span class="t back">{ic("left")}{t}</span><span>{right}</span></header>'
month = lambda t: f'<div class="month">{ic("left")}{t}<q>{ic("right")}</q></div>'
box = lambda hint, plus=True: f'<div class="box">{"<s>" + ic("plus") + "</s>" if plus else "<span></span>"}<em>{hint}</em><s class="red">{ic("up")}</s></div>'
TABS = [('Plan', 'pie'), ('Saving', 'target'), ('Home', 'home'), ('Advice', 'chat'), ('History', 'history')]


def nav(tab, big=False):
    items = ''.join(f'<div class="{"on" if t == tab else "m"} {"big" if big and t == "Home" else ""}"><u>{ic(i, 26 if big and t == "Home" else 22)}</u>{"" if big and t == "Home" else t}</div>' for t, i in TABS)
    return f'<nav>{items}</nav>'


top = lambda t: f'<header><span class="t">{t}</span><span>{ic("eye")}{ic("sliders")}</span></header>'
FOOT = f'<footer>{box("coffee 15k")}{nav("Home")}</footer>'
bar = lambda tab: f'<footer>{nav(tab)}</footer>'
entry = lambda i, col, n, c, a: f'<div class="row e"><s style="background:{col}">{ic(i, 20, "#1D2023")}</s><div>{n}<small class="m">{c}</small></div><span class="{"g" if a[0] == "+" else ""}">{a}</span></div>'
latest = lambda rows: '<div class="card"><div class="row"><b>Latest</b><a>See all</a></div>' + rows + '</div>'
total = lambda label, n: f'<div class="sum"><span class="m">{label}</span><b>{rp(n)}</b></div>'


def split(parts):
    return '<div class="split">' + ''.join(f'<p style="flex:{n};background:{c}"></p>' for c, _, n, *_ in parts) + '</div>'


def plan(parts, salary=5000000):
    assert sum(p[2] for p in parts) == salary
    rows = ''.join(
        f'<div class="part"><i style="background:{c}"></i><div><div class="row"><b>{n}</b><b class="{"now" if new else ""}">{rp(a)}</b></div><small class="m">{why}</small></div></div>'
        for c, n, a, why, new in parts)
    return split(parts) + f'<div class="card list">{rows}</div>'


def left(col, name, spent, whole, note='', warn=False):
    p = round(spent * 100 / whole)
    return f"""<div class="part"><i style="background:{col}"></i><div><div class="row"><b>{name}</b><b>{rp(whole - spent)} left</b></div>
      <div class="bar"><p style="width:{p}%;background:{col}"></p></div><small class="{"warn" if warn else "m"}">{note or f"{rp(spent)} of {rp(whole)} spent"}</small></div></div>"""


def went(col, name, spent, whole, note, cls='m'):
    return f'<div class="part"><i style="background:{col}"></i><div><div class="row"><b>{name}</b><span>{rp(spent)}</span></div><small class="{cls}">{note}</small></div></div>'


GEMINI = [
    (BILLS, 'Bills', 1500000, f'Kos {rp(1200000)}, and electricity is about {rp(300000)}', 0),
    (FOOD, 'Food and transport', 1500000, f'You usually spend about {rp(1450000)}', 0),
    (SAVE, 'Laptop goal', 1000000, 'Gets you there by April', 0),
    (FUN, 'Fun', 500000, f'A bit less than last month’s {rp(620000)}', 0),
    (FREE, 'Kept free', 500000, 'For surprises', 0),
]
CHANGED = GEMINI[:3] + [(FUN, 'Fun', 300000, f'Was {rp(500000)}', 1), (FREE, 'Kept free', 700000, f'Was {rp(500000)}', 1)]
SIMPLE = [
    (FOOD, 'Needs, 50%', 2500000, 'Bills, Food &amp; drink, Transport, Health', 0),
    (FUN, 'Wants, 30%', 1500000, 'Shopping, Fun, Other', 0),
    (SAVE, 'Saving, 20%', 1000000, 'Laptop', 0),
]
USE = '<div class="btn red">Use this plan</div>'
DIVIDING = [
    ('1. Your salary comes in', HOME + ring(5200000, 2600000, 5000000, 33, [(.42, FOOD), (.35, BILLS), (.23, FUN)]) + month('December 2026')
     + f"""<div class="card pay"><b>Divide your salary?</b><span class="m">{rp(5000000)} came in today. Plan what it’s for until 25 January.</span>
       <div class="two"><div class="btn red">Divide it</div><div class="btn">Not now</div></div></div>"""
     + latest(entry('received', '#6BA676', 'gaji', 'Salary', '+' + rp(5000000))) + FOOT),
    ('2. Without a key', page('Divide salary') + total('Salary', 5000000)
     + '<div class="chips"><span class="red">50/30/20</span><span>By hand</span></div>' + plan(SIMPLE)
     + '<div class="new" style="margin-bottom:12px">' + ic('plus', 20) + ' Add a part</div>'
     + '<div class="card"><div class="row"><b>Want a plan made for you?</b><a>Add key</a></div><small class="m">With your own Gemini key, the AI plans from your bills, spending and goals.</small></div>'
     + '<div class="act"><small class="m">Tap a part to change it. All of it is divided.</small>' + USE + '</div>'),
    ('3. With your Gemini key', page('Divide salary') + total('Salary', 5000000) + plan(GEMINI)
     + '<div class="act">' + box('make fun 300k', False) + USE + '</div>'),
    ('4. Change it by chatting', page('Divide salary', '<a>Undo</a>') + total('Salary', 5000000) + plan(CHANGED)
     + f'<div class="me">make fun 300k</div><div class="card">Done. The other {rp(200000)} is kept free now.</div>'
     + '<div class="act">' + box('Change something', False) + USE + '</div>'),
]
SPENT = [(BILLS, 'Bills', 1200000, 1500000), (FOOD, 'Food and transport', 640000, 1500000), (FUN, 'Fun', 234000, 300000), (FREE, 'Kept free', 0, 700000)]
LEFT = sum(w - s for _, _, s, w in SPENT)
TRACKING = [
    ('5. Home, during the month', HOME + ring(3126000, 1750000, 0, 36, [(.69, BILLS), (.16, FOOD), (.08, FUN), (.07, '#4C7DF5')]) + month('January 2027')
     + f"""<div class="card"><div class="row"><b>Salary plan</b><a>See plan</a></div><div class="row"><span>{rp(LEFT)} left</span><span class="m">17 days to go</span></div>
       <small class="warn">Fun has {rp(66000)} left</small></div>"""
     + latest(entry('cup', FOOD, 'lunch', 'Food &amp; drink', '-' + rp(20000))) + FOOT),
    ('6. What’s left in each part', top('Plan') + f'<div class="row">{total("Left until 25 January", LEFT)}<a style="padding-right:6px">Edit</a></div>'
     + '<div class="card list">' + left(*SPENT[0]) + left(*SPENT[1])
     + left(*SPENT[2], f'{rp(234000)} of {rp(300000)} spent, 17 days to go', True) + left(*SPENT[3], 'Spending that fits no other part comes from here')
     + '</div>'
     + f'<div class="card list"><div class="part"><i style="background:{SAVE}"></i><div><div class="row"><b>Laptop goal</b><a>Put it in</a></div><small class="m">{rp(1000000)} is waiting to go to your goal</small></div></div></div>' + bar('Plan')),
    ('7. Next salary, with your key', page('Divide salary') + '<div class="card list">'
     + '<div class="part"><div><b>How the last one went</b></div></div>'
     + went(BILLS, 'Bills', 1500000, 1500000, 'As planned') + went(FOOD, 'Food and transport', 1420000, 1500000, f'{rp(80000)} under')
     + went(FUN, 'Fun', 380000, 300000, f'{rp(80000)} over', 'warn') + went(SAVE, 'Laptop goal', 1000000, 1000000, 'Saved', 'g') + '</div>'
     + f'<div class="card">Fun was too tight, and food had room. I’d move {rp(80000)} from food and transport to fun. The rest worked, so keep it.</div>'
     + '<div class="act"><div class="btn red" style="margin-bottom:10px">Use the new plan</div><div class="btn">Same as last time</div></div>'),
]
JANUARY = (HOME + ring(3126000, 1750000, 0, 36, [(.69, BILLS), (.16, FOOD), (.08, FUN), (.07, '#4C7DF5')]) + month('January 2027') + TRACKING[0][1].split('<q>' + ic('right') + '</q></div>')[1])
day = lambda t, rows: f'<div class="m day">{t}</div><div class="card list">{rows}</div>'
BAR = [
    ('A. Home in the middle', JANUARY),
    ('B. Bigger Home button', JANUARY.replace(nav('Home'), nav('Home', True))),
    ('Plan, before you divide', top('Plan') + f"""<div class="card pay"><b>Divide your salary</b><span class="m">{rp(5000000)} came in on 25 December. Plan what it’s for until 25 January.</span>
       <div class="btn red" style="margin-top:8px">Divide it</div></div>""" + bar('Plan')),
    ('History', top('History') + month('January 2027')
     + '<div class="chips"><span class="red">All</span><span>Food &amp; drink</span><span>Transport</span><span>Bills</span></div>'
     + day('Today, Friday 8', entry('cup', FOOD, 'lunch', 'Food &amp; drink', '-' + rp(20000)) + entry('car', '#4C7DF5', 'parking', 'Transport', '-' + rp(5000)))
     + day('Thursday 7', entry('cup', FOOD, 'groceries', 'Food &amp; drink', '-' + rp(95000)) + entry('ticket', FUN, 'movie ticket', 'Fun', '-' + rp(50000)))
     + bar('History')),
]
line = lambda name, note, n, cls='': f'<div class="part"><div><div class="row"><b>{name}</b><b class="{cls}">{n}</b></div><small class="m">{note}</small></div></div>'
pick = lambda n, d, a: f'<div class="row e"><s style="background:#6BA676">{ic("received", 20, "#1D2023")}</s><div>{n}<small class="m">{d}</small></div><span class="g">+{rp(a)}</span></div>'
bar5 = lambda tab: f'<footer>{nav(tab, True)}</footer>'
PART_WAY = [
    ('1. It finds your salary', top('Plan') + '<div class="card"><b>Which one is your salary?</b><span class="m">Tap the money that you want to divide.</span>'
     + pick('masuk', '1 December', 2000000) + pick('jual sepatu', '14 December', 250000) + '</div>'
     + '<div class="btn">My salary isn’t here</div>' + bar5('Plan')),
    ('2. It takes off what you spent', page('Divide salary') + '<div class="card list">'
     + line('Salary', 'Came in on 1 December', rp(2000000)) + line('Already spent', f'Transport {rp(1000000)}, Food &amp; drink {rp(300000)}', '-' + rp(1300000))
     + line('Left to divide', 'Until 1 January', rp(700000), 'g') + '</div>'
     + '<div class="chips"><span class="red">50/30/20</span><span>By hand</span></div>'
     + plan([(FOOD, 'Needs, 50%', 350000, 'Food &amp; drink, Transport, Bills, Health', 0), (FUN, 'Wants, 30%', 210000, 'Shopping, Fun, Other', 0),
             (SAVE, 'Saving, 20%', 140000, 'Laptop', 0)], 700000)
     + f'<div class="act"><small class="m">Tap a part to change it. All of it is divided.</small>{USE}</div>'),
    ('3. New spending counts from here', top('Plan') + f'<div class="row">{total("Left until 1 January", 510000)}<a style="padding-right:6px">Edit</a></div>'
     + '<div class="card list">' + left(FOOD, 'Needs', 50000, 350000) + left(FUN, 'Wants', 0, 210000) + '</div>'
     + f'<div class="card list"><div class="part"><i style="background:{SAVE}"></i><div><div class="row"><b>Saving</b><a>Put it in</a></div><small class="m">{rp(140000)} is waiting to go to Laptop</small></div></div></div>'
     + '<div class="card list">' + line('Before this plan', 'Already spent from this salary', rp(1300000)) + '</div>' + bar5('Plan')),
    ('4. If nothing is left', top('Plan') + f"""<div class="card pay"><b>This salary is all spent</b><span class="m">{rp(2000000)} came in on 1 December, and {rp(2000000)} is already spent. You can divide the next one when it comes in.</span>
       <div class="btn red" style="margin-top:8px">Record my salary every month</div></div>""" + bar5('Plan')),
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
nav{display:flex;justify-content:space-around;padding-top:10px;font-size:13.5px}nav div{display:flex;flex-direction:column;align-items:center;gap:2px}u{text-decoration:none;display:grid;place-items:center;width:60px;height:30px;border-radius:15px}.on u{background:#DB2B2B}.on{font-weight:500}
nav div{width:72px}.big u{width:52px;height:52px;border-radius:50%;margin-top:-1px;background:#373C41;color:#F5F6F7}.on.big u{background:#DB2B2B}.day{padding:6px 4px 8px;font-size:15px}.chips{white-space:nowrap}.pay{background:#373C41;gap:4px}.pay .m{color:#C6CACE}.pay .two{margin:8px 0 0}.pay .btn{background:#4A5057;height:46px}
.sum{padding:0 4px 12px}.sum b{display:block;font-size:34px;font-weight:400;line-height:1.2}
.split{display:flex;gap:4px;height:12px;margin:0 4px 14px}.split p{margin:0;border-radius:6px}
.part{display:flex;gap:12px;padding:9px 0}.part+.part{border-top:1px solid #3A3F44}.part>i{width:11px;height:11px;border-radius:50%;margin-top:6px;flex:none}.part>div{flex:1}.part small{line-height:1.3}.part b{font-size:16.5px}
.list{padding:5px 16px;gap:0}.chips{display:flex;gap:8px;margin-bottom:12px}.chips span{height:42px;padding:0 17px;border-radius:21px;background:#373C41;display:grid;place-items:center;font-weight:500}
.act{position:absolute;left:0;right:0;bottom:0;padding:10px 16px 16px;background:#1E2124}.act .box{margin-bottom:10px}.act .btn{margin:0}.act small{text-align:center;margin-bottom:9px}
.me{align-self:flex-end;background:#373C41;border-radius:20px 20px 4px 20px;padding:10px 16px;margin:0 0 10px auto;width:max-content}
.now{color:#8CCB98}.warn{color:#F9B52B}.bar{height:8px;margin:7px 0 6px}.bar p{height:8px}.part .row{gap:8px}'''
SHOOT = '''const {chromium} = require('playwright'); (async () => {
const [html, png] = process.argv.slice(1); const b = await chromium.launch();
const p = await b.newPage({viewport: {width: 1200, height: 940}, deviceScaleFactor: 2});
await p.goto('file://' + html); await p.evaluate(() => document.fonts.ready);
const over = await p.evaluate(() => [...document.querySelectorAll('.phone')].map(f => {
  const foot = f.querySelector('.act,footer'), above = [...f.children].filter(c => c !== foot).pop();
  return Math.round((foot ? foot.offsetTop : f.clientHeight) - above.offsetTop - above.offsetHeight) }));
console.log('room above the bottom, in px:', over.join(' '));
await (await p.$('main')).screenshot({path: png}); await b.close() })()'''
with tempfile.TemporaryDirectory() as folder:
    for name, screens in [('salary-dividing', DIVIDING), ('salary-tracking', TRACKING), ('new-bar', BAR), ('plan-part-way', PART_WAY)]:
        html = f'<meta charset="utf-8"><style>@font-face{{font-family:Outfit;font-weight:100 900;src:url(data:font/ttf;base64,{FONT})}}{CSS}body{{padding:0}}main{{display:flex;gap:28px;padding:28px;background:#ECEDEF}}</style><main>' + ''.join(
            f'<section><h2>{t}</h2><div class="phone">{b}</div></section>' for t, b in screens) + '</main>'
        file = pathlib.Path(folder) / f'{name}.html'
        file.write_text(html)
        subprocess.run(['node', '-e', SHOOT, str(file), str(HERE / f'{name}.png')], check=True)
