import json,math
INK='#0D0F12';MUT='#5B6068';BG='#F1F2EE';W='#FFFFFF';LIME='#CBF542';SOFT='#E4E6E0'
D={'Food & drink':('#FF7A45','<path d="M5 9h11v5a5 5 0 0 1-5 5h-1a5 5 0 0 1-5-5zM16 10h2a2 2 0 0 1 0 5h-2M8 3v3M12 3v3"></path>'),
'Bills':('#5B7CFF','<path d="M13 3L5 14h6l-1 7 8-11h-6z"></path>'),
'Transport':('#19B58A','<path d="M4 16v-4l2-5h12l2 5v4zM4 12h16"></path><circle cx="8" cy="17" r="2"></circle><circle cx="16" cy="17" r="2"></circle>'),
'Shopping':('#B07CFF','<path d="M5 8h14l-1 12H6zM9 8a3 3 0 0 1 6 0"></path>'),
'Health':('#FF6F9C','<path d="M12 20s-7-4.500-7-10a4 4 0 0 1 7-2.500A4 4 0 0 1 19 10c0 5.500-7 10-7 10z"></path>'),
'Fun':('#F2B705','<path d="M4 8h16v3a2 2 0 0 0 0 4v3H4v-3a2 2 0 0 0 0-4zM14 8v10"></path>'),
'Other':('#9AA0A8','<path d="M6 12h.01M12 12h.01M18 12h.01"></path>'),
'Salary':('#19B58A','<path d="M12 4v13M6 11l6 6 6-6M5 20h14"></path>')}
GEAR='<path d="M4 7h10M18 7h2M4 17h2M10 17h10"></path><circle cx="16" cy="7" r="2"></circle><circle cx="8" cy="17" r="2"></circle>'
L='<path d="M15 5l-7 7 7 7"></path>';R='<path d="M9 5l7 7-7 7"></path>';UP='<path d="M12 19V5M6 11l6-6 6 6"></path>';PLUS='<path d="M12 5v14M5 12h14"></path>'
CAL='<rect x="4" y="5" width="16" height="15" rx="2"></rect><path d="M4 10h16M8 3v4M16 3v4"></path>'
esc=lambda s:s.replace('&','&amp;')
rp=lambda n:'Rp'+f'{n:,}'.replace(',','.')
def ic(d,c='currentColor',s=22): return f'<svg aria-hidden="true" width="{s}" height="{s}" viewBox="0 0 24 24" fill="none" stroke="{c}" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" style="flex: none">{d}</svg>'
def page(title,body,bg=BG,ink=INK):
    return f'''<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8">
<title>{title}</title>
<script src="./support.js"></script>
</head>
<body>
<x-dc>
<helmet>
<link rel="stylesheet" href="https://fonts.googleapis.com/css2?family=Geist:wght@400;500;600;700&display=swap">
<style>
body{{margin:0}}
a{{color:{ink}}}a:hover{{color:{MUT if ink==INK else '#C9CDD4'}}}
</style>
</helmet>
<div style="width: 390px; height: 844px; box-sizing: border-box; background: {bg}; color: {ink}; font-family: Geist, system-ui, sans-serif; font-size: 16px; line-height: 1.35; display: flex; flex-direction: column; overflow: hidden">
{body}
</div>
</x-dc>
<script type="text/x-dc" data-dc-script data-props='{{"$preview":{{"width":390,"height":844}}}}'>
class Component extends DCLogic {{
renderVals() {{
return {{}};
}}
}}
</script>
</body>
</html>
'''
def rb(label,d,href=None,bg=W,c=INK,s=48,op=''):
    st=f'flex: none; width: {s}px; height: {s}px; border-radius: {s//2}px; border: 0; padding: 0; background: {bg}; color: {c}; display: flex; align-items: center; justify-content: center; {op}'
    return f'<a href="{href}" aria-label="{label}" style="{st}">{ic(d)}</a>' if href else f'<button type="button" aria-label="{label}" style="{st}">{ic(d)}</button>'
def dot(cat,s=40): c,d=D[cat]; return f'<div style="flex: none; width: {s}px; height: {s}px; border-radius: {round(s*.35)}px; background: {c}; display: flex; align-items: center; justify-content: center">{ic(d,INK,round(s*.55))}</div>'
def money(n,s,extra=''): return f'<div style="font-size: {s}px; line-height: 1; font-weight: 600; letter-spacing: -0.045em; {extra}"><span style="font-size: 0.5em; letter-spacing: 0; font-weight: 500; vertical-align: 0.62em; margin-right: 3px">Rp</span>{f"{n:,}".replace(",",".")}</div>'
base=[('Food & drink',1100000),('Bills',750000),('Transport',320000),('Shopping',180000),('Health',60000),('Fun',40000)]
aft=[('Food & drink',1115000),('Bills',750000),('Transport',325000),('Shopping',180000),('Health',60000),('Fun',40000)]
def top(): return f'<div style="padding: 14px 16px 10px 20px; display: flex; align-items: center; justify-content: space-between"><h1 style="margin: 0; font-size: 19px; font-weight: 600; letter-spacing: -0.02em">money goes brr</h1>{rb("Settings",GEAR,"Settings.dc.html")}</div>'
def hero(rows):
    t=sum(a for _,a in rows)
    seg=''.join(f'<div style="flex: {a//1000} 1 0; min-width: 6px; border-radius: 6px; background: {D[n][0]}"></div>' for n,a in rows)
    return f'''<div style="margin: 0 12px; background: {INK}; color: {W}; border-radius: 32px; padding: 10px 10px 22px">
<div style="display: flex; align-items: center; justify-content: space-between">{rb("Previous month",L,None,"transparent",W,44)}<div style="font-weight: 500">December 2026</div>{rb("Next month",R,None,"transparent",W,44,"opacity: 0.35")}</div>
<div style="padding: 14px 12px 0"><div style="color: #B4B9C1">Spent</div>
{money(t,58,"margin-top: 6px")}
<div style="margin-top: 22px; height: 16px; display: flex; gap: 3px">{seg}</div>
<div style="margin-top: 16px; display: flex; justify-content: space-between"><span style="color: #B4B9C1">Money in</span><span style="font-weight: 600; color: {LIME}">+{rp(6000000)}</span></div></div></div>'''
def tiles(rows,small=True):
    t=sum(a for _,a in rows);o='<div style="padding: 0 12px; display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 8px">'
    for n,a in rows[:2]:
        o+=f'<a href="Entries.dc.html" style="color: {INK}; text-decoration: none; background: {D[n][0]}; border-radius: 26px; padding: 14px 16px; height: 122px; box-sizing: border-box; display: flex; flex-direction: column; justify-content: space-between"><div style="display: flex; justify-content: space-between; align-items: center">{ic(D[n][1],INK,24)}<span style="font-weight: 600">{round(100*a/t)}%</span></div><div><div style="font-size: 15px; font-weight: 500">{esc(n)}</div><div style="font-size: 22px; font-weight: 600; letter-spacing: -0.03em">{rp(a)}</div></div></a>'
    if small:
        for n,a in rows[2:]:
            o+=f'<a href="Entries.dc.html" style="color: {INK}; text-decoration: none; background: {W}; border-radius: 22px; padding: 12px; display: flex; align-items: center; gap: 10px">{dot(n)}<div><div style="font-size: 14px; color: {MUT}">{esc(n)}</div><div style="font-weight: 600; letter-spacing: -0.02em">{rp(a)}</div></div></a>'
    return o+'</div>'
def box(val='',extra=''):
    t=f'value="{val}"' if val else 'placeholder="coffee 15k"'
    return f'''<div style="margin-top: auto; padding: 10px 12px 16px; display: flex; flex-direction: column; gap: 8px">{extra}
<div style="background: {W}; border-radius: 34px; padding: 8px; display: flex; align-items: center; gap: 8px">{rb("Fill in a form",PLUS,"Form.dc.html",SOFT,INK,52)}<input id="entry" aria-label="What did you spend or get?" {t} style="flex: 1; min-width: 0; height: 52px; border: 0; padding: 0 4px; font: inherit; font-size: 17px; color: {INK}; background: transparent">{rb("Add",UP,"Added.dc.html",LIME,INK,52)}</div></div>'''
gap=lambda h=8:f'<div style="height: {h}px; flex: none"></div>'
F={}
F['Main']=('A. Month',page('Month',top()+hero(base)+gap()+tiles(base)+box()))
def saved(n,cat,a): return f'<div style="display: flex; align-items: center; gap: 12px; min-height: 52px">{dot(cat)}<div style="flex: 1"><div style="font-weight: 500">{n}</div><div style="font-size: 14px; color: {MUT}">{esc(cat)}</div></div><div style="font-weight: 600">{rp(a)}</div><a href="Form.dc.html" style="min-width: 44px; min-height: 44px; display: flex; align-items: center; justify-content: center; font-weight: 500">Edit</a></div>'
F['Added']=('A. After adding',page('After adding',top()+hero(aft)+gap()+f'''<div style="margin: 0 12px; background: {W}; border-radius: 26px; padding: 6px 10px 10px 16px"><div style="display: flex; align-items: center; justify-content: space-between"><h2 style="margin: 0; font-size: 17px; font-weight: 600">Saved 2 entries</h2><a href="Main.dc.html" style="min-height: 44px; padding: 0 8px; display: flex; align-items: center; font-weight: 600">Undo</a></div>{saved('coffee','Food & drink',15000)}{saved('parking','Transport',5000)}</div>'''+gap()+f'''<div style="margin: 0 12px; background: {LIME}; border-radius: 26px; padding: 12px 12px 12px 18px; display: flex; align-items: center; gap: 8px"><label for="ask" style="flex: 1; font-weight: 500">How much was “snacks”?</label><input id="ask" placeholder="10k" style="width: 76px; height: 48px; box-sizing: border-box; border: 0; border-radius: 24px; padding: 0 16px; font: inherit; background: {W}; color: {INK}">{rb('Save amount',UP,None,INK,W)}</div>'''+box()))
note=f'<div role="status" style="background: {INK}; color: {W}; border-radius: 26px; padding: 14px 20px"><div style="font-weight: 600">AI can’t be reached</div><div style="color: #C9CDD4">Check your internet. Your text is still here.</div></div>'
F['NoAI']=('A. AI can’t be reached',page('AI can’t be reached',top()+hero(base)+gap()+tiles(base)+box('makan siang sama temen abis 45rb',note)))
def bar(t): return f'<div style="padding: 14px 16px 12px; display: flex; align-items: center; gap: 14px">{rb("Back",L,"Main.dc.html")}<h1 style="margin: 0; font-size: 24px; font-weight: 600; letter-spacing: -0.03em">{t}</h1></div>'
def chip(t,on,bg=W): return f'<button type="button" style="flex: none; height: 44px; padding: 0 16px; border-radius: 22px; border: 0; font: inherit; font-weight: 500; background: {INK if on else bg}; color: {W if on else INK}">{esc(t)}</button>'
def day(d,rows):
    return f'<h2 style="margin: 16px 8px 8px; font-size: 15px; font-weight: 500; color: {MUT}">{d}</h2><div style="background: {W}; border-radius: 26px; padding: 6px 16px">'+''.join(f'<a href="Form.dc.html" style="color: {INK}; text-decoration: none; display: flex; align-items: center; gap: 12px; min-height: 60px">{dot(c)}<div style="flex: 1"><div style="font-weight: 500">{n}</div><div style="font-size: 14px; color: {MUT}">{esc(c)}</div></div><div style="font-weight: 600; letter-spacing: -0.02em; {"background: "+LIME+"; border-radius: 14px; padding: 3px 9px" if i else ""}">{"+" if i else ""}{rp(a)}</div></a>' for n,c,a,i in rows)+'</div>'
F['Entries']=('A. Entries',page('Entries',bar('December 2026')+f'<div style="padding: 0 16px; display: flex; gap: 6px; overflow: hidden">{chip("All",1)}{chip("Food & drink",0)}{chip("Bills",0)}{chip("Transport",0)}</div><div style="padding: 0 12px">'
 +day('Today, Friday 25',[('coffee','Food & drink',15000,0),('parking','Transport',5000,0)])
 +day('Thursday 24',[('groceries','Food & drink',185000,0),('gojek to office','Transport',22000,0),('movie ticket','Fun',40000,0)])
 +day('Wednesday 23',[('got paid','Salary',6000000,1),('listrik','Bills',350000,0)])+'</div>'))
F['Form']=('A. Form',page('Form',bar('Edit entry')+f'''<div style="padding: 0 12px 16px; display: flex; flex-direction: column; gap: 8px; flex: 1">
<div style="display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); background: {W}; border-radius: 28px; padding: 4px"><button type="button" aria-pressed="true" style="height: 48px; border: 0; border-radius: 24px; background: {INK}; color: {W}; font: inherit; font-weight: 600">Money out</button><button type="button" aria-pressed="false" style="height: 48px; border: 0; border-radius: 24px; background: transparent; color: {INK}; font: inherit; font-weight: 500">Money in</button></div>
<div style="background: {W}; border-radius: 28px; padding: 18px 20px"><label for="amt" style="color: {MUT}">Amount</label><input id="amt" value="Rp15.000" style="display: block; margin-top: 4px; width: 100%; box-sizing: border-box; border: 0; padding: 0; background: transparent; font: inherit; font-size: 54px; line-height: 1.1; font-weight: 600; letter-spacing: -0.045em; color: {INK}"></div>
<div style="background: {W}; border-radius: 28px; padding: 14px 20px"><label for="d" style="color: {MUT}">What was it?</label><input id="d" value="coffee" style="display: block; width: 100%; height: 36px; box-sizing: border-box; border: 0; padding: 0; background: transparent; font: inherit; font-size: 20px; font-weight: 500; color: {INK}"></div>
<div style="background: {W}; border-radius: 28px; padding: 16px 16px 18px"><div style="color: {MUT}; padding: 0 4px 10px">Category</div><div style="display: flex; flex-wrap: wrap; gap: 6px">{"".join(chip(n,n=="Food & drink",BG) for n in ["Food & drink","Transport","Bills","Shopping","Health","Fun","Other"])}</div></div>
<button type="button" style="background: {W}; border: 0; border-radius: 28px; min-height: 64px; padding: 0 20px; font: inherit; font-weight: 500; color: {INK}; display: flex; align-items: center; justify-content: space-between"><span>Today, 25 December</span>{ic(CAL)}</button>
<div style="margin-top: auto; display: flex; gap: 8px"><button type="button" style="height: 60px; padding: 0 24px; border: 0; border-radius: 30px; background: {SOFT}; color: #A3182F; font: inherit; font-weight: 600">Delete</button><a href="Main.dc.html" style="flex: 1; height: 60px; border-radius: 30px; background: {LIME}; color: {INK}; font-weight: 600; text-decoration: none; display: flex; align-items: center; justify-content: center">Save</a></div></div>'''))
cr=lambda n:f'<button type="button" style="border: 0; background: transparent; padding: 0; font: inherit; color: {INK}; text-align: left; display: flex; align-items: center; gap: 12px; min-height: 48px">{dot(n,36)}<span style="flex: 1; font-weight: 500">{esc(n)}</span>{ic(R,"#7B8089",18) if n!="Other" else ""}</button>'
pill=lambda t,bg=SOFT:f'<button type="button" style="flex: 1; height: 52px; border: 0; border-radius: 26px; background: {bg}; color: {INK}; font: inherit; font-weight: 600">{t}</button>'
F['Settings']=('A. Settings',page('Settings',bar('Settings')+f'''<div style="padding: 0 12px; display: flex; flex-direction: column; gap: 8px">
<div style="background: {W}; border-radius: 28px; padding: 8px 16px 10px; display: flex; flex-direction: column"><div style="display: flex; justify-content: space-between; align-items: center"><h2 style="margin: 0; font-size: 18px; font-weight: 600">Categories</h2><button type="button" aria-label="Add category" style="width: 48px; height: 48px; margin-right: -8px; border: 0; background: transparent; color: {INK}; padding: 0">{ic(PLUS)}</button></div>{"".join(cr(n) for n in ["Food & drink","Transport","Bills","Shopping","Health","Fun","Other"])}</div>
<div style="background: {W}; border-radius: 28px; padding: 14px 20px 16px"><div style="display: flex; align-items: center; justify-content: space-between"><h2 style="margin: 0; font-size: 18px; font-weight: 600">Gemini key</h2><button type="button" style="height: 44px; border: 0; background: transparent; padding: 0; font: inherit; font-weight: 600; color: {INK}">Change</button></div><p style="margin: 0; font-size: 15px; color: {MUT}">Key saved. On the free plan, Google uses what you type here to improve its products.</p></div>
<div style="background: {W}; border-radius: 28px; padding: 16px 16px"><h2 style="margin: 0 4px 12px; font-size: 18px; font-weight: 600">Backup</h2><div style="display: flex; gap: 8px">{pill("Save backup",LIME)}{pill("Restore")}</div></div></div>'''))
# direction B: dark, ring
tot=2450000;r=118;circ=2*math.pi*r;off=0;arcs=''
for n,a in base:
    ln=circ*a/tot; arcs+=f'<circle cx="140" cy="140" r="{r}" fill="none" stroke="{D[n][0]}" stroke-width="20" stroke-dasharray="{max(ln-4,3):.1f} {circ:.1f}" stroke-dashoffset="{-off:.1f}" transform="rotate(-90 140 140)"></circle>'; off+=ln
DK='#0E1014';P='#1B1E25';T='#F4F5F7';M2='#A7ADB8'
F['DarkMonth']=('B. Month, dark',page('Month, dark',f'''<div style="padding: 14px 16px 0; display: flex; align-items: center; justify-content: space-between">{rb("Previous month",L,None,P,T)}<h1 style="margin: 0; font-size: 18px; font-weight: 600">December 2026</h1>{rb("Settings",GEAR,None,P,T)}</div>
<div style="position: relative; width: 280px; height: 280px; margin: 18px auto 0"><svg role="img" aria-label="Spending by category" width="280" height="280" viewBox="0 0 280 280">{arcs}</svg><div style="position: absolute; inset: 0; display: flex; flex-direction: column; align-items: center; justify-content: center; gap: 6px"><div style="color: {M2}">Spent</div>{money(tot,37)}<div style="color: {M2}; font-size: 15px">In {rp(6000000)}</div></div></div>
<div style="margin: 14px 20px 0">'''+''.join(f'<div style="display: flex; align-items: center; gap: 12px; min-height: 52px"><div style="width: 12px; height: 12px; border-radius: 6px; background: {D[n][0]}"></div><span style="flex: 1">{esc(n)}</span><span style="color: {M2}">{round(100*a/tot)}%</span><span style="width: 112px; text-align: right; font-weight: 600">{rp(a)}</span></div>' for n,a in base)+f'''</div>
<div style="margin-top: auto; padding: 10px 12px 16px"><div style="background: {P}; border-radius: 34px; padding: 8px; display: flex; align-items: center; gap: 8px">{rb("Fill in a form",PLUS,None,"#2A2E37",T,52)}<input id="entry" aria-label="What did you spend or get?" placeholder="coffee 15k" style="flex: 1; min-width: 0; height: 52px; border: 0; padding: 0 4px; font: inherit; font-size: 17px; color: {T}; background: transparent">{rb("Add",UP,None,"#5B7CFF",DK,52)}</div></div>''',DK,T))
b={};o=[]
pos={'Main':(0,0),'Added':(470,0),'NoAI':(940,0),'Entries':(0,964),'Form':(470,964),'Settings':(940,964),'DarkMonth':(1530,0)}
for k,(t,h) in F.items():
    open(f'project/{k}.dc.html','w').write(h); x,y=pos[k]
    b[k+'.dc.html']={'x':x,'y':y,'w':390,'h':844,'title':t,'radius':28,**({'is_interactive':True} if k!='DarkMonth' else {})}; o.append(k+'.dc.html')
j=json.load(open('project/canvas.json'));j['boards']=b;j['order']=o;json.dump(j,open('project/canvas.json','w'))
