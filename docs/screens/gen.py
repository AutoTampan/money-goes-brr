import json,math,os
src=open('gen_v2.py').read()
ns={};exec(src.split("D={")[0]+"D={"+src.split("D={",1)[1].split("esc=lambda")[0],ns)
IC={k:v[1] for k,v in ns['D'].items()};GEAR,L,R,UP,PLUS,CAL=(ns[k] for k in('GEAR','L','R','UP','PLUS','CAL'))
C={'Food & drink':'#F9B52B','Bills':'#8574E0','Transport':'#4C7DF5','Shopping':'#6BA676','Health':'#F4615C','Fun':'#3DB4C2','Other':'#8E959C','Salary':'#6BA676'}
RED='#DB2B2B'
DARK=dict(p='',bg='#1D2023',top='#24282B',card='#2B2F33',hi='#373C41',ink='#F5F6F7',mut='#A6ACB2',line='#3A3F44',red='#FF7069',good='#8CCB98',name='Dark')
LIGHT=dict(p='Light',bg='#F3F3F4',top='#FFFFFF',card='#FFFFFF',hi='#E8E9EB',ink='#1D2023',mut='#5F656B',line='#DFE1E4',red='#BF2020',good='#2C7440',name='Light')
esc=lambda s:s.replace('&','&amp;');rp=lambda n:'Rp'+f'{n:,}'.replace(',','.')
def ic(d,c='currentColor',s=22,w=1.8): return f'<svg aria-hidden="true" width="{s}" height="{s}" viewBox="0 0 24 24" fill="none" stroke="{c}" stroke-width="{w}" stroke-linecap="round" stroke-linejoin="round" style="flex: none">{d}</svg>'
base=[('Food & drink',1100000),('Bills',750000),('Transport',320000),('Shopping',180000),('Health',60000),('Fun',40000)]
aft=[('Food & drink',1115000),('Bills',750000),('Transport',325000)]+base[3:]
def note(limb,w,anim=True):
    A=lambda k:f' class="m" style="{k}"' if anim else ''
    hand='<g transform="scale(1.3)" stroke-width="4.600"><path d="M-10 1c-5-11-4-22 3-23 7 0 8 11 7 22" fill="#FFFFFF"></path><path d="M-23 8c0-12 12-12 24-9 12 2 20 0 27-7 6-4 11 2 8 8-6 13-20 21-37 21-13 0-22-4-22-13z" fill="#FFFFFF"></path><path d="M13 5c6 0 11-2 15-5M10 12c7 0 13-2 18-6" stroke-width="3"></path></g>'
    return f'''<svg role="img" aria-label="A banknote character doing the 6 7 gesture, palms up, one hand high and one low" width="{w}" height="{round(w*.696)}" viewBox="-30 0 460 320" fill="none" stroke="#15171A" stroke-width="6" stroke-linecap="round" stroke-linejoin="round">
<ellipse cx="200" cy="302" rx="74" ry="7" fill="#000000" stroke="none" opacity="0.18"></ellipse>
<g{""}>
<path d="M172 214c-2 24-4 42-2 66M230 214c2 24 4 42 2 66" stroke="{limb}" stroke-width="8"></path>
<path d="M174 274c-18-2-34 6-36 22h42c4-8 2-18-6-22zM228 274c18-2 34 6 36 22h-42c-4-8-2-18 6-22z" fill="#FFFFFF"></path>
<g{A("transform-origin: 200px 260px; animation: sway 0.5s ease-in-out infinite alternate")}>
<g transform="rotate(16 92 160)"><g{A("transform-origin: 92px 160px; animation: armL 0.5s ease-in-out infinite alternate")}><path d="M96 158c-14 32-40 34-52 6" stroke="{limb}" stroke-width="8"></path><g transform="translate(30 150) scale(-1 1) rotate(-6)">{hand}</g></g></g>
<g transform="rotate(16 308 160)"><g{A("transform-origin: 308px 160px; animation: armR 0.5s ease-in-out infinite alternate")}><path d="M304 158c14 32 40 34 52 6" stroke="{limb}" stroke-width="8"></path><g transform="translate(370 150) rotate(-6)">{hand}</g></g></g>
<path d="M84 88c40-16 76 12 116 0s76-16 116 0c5 44-5 88 0 132-40 14-76-10-116 0s-76 14-116 0c5-44-5-88 0-132z" fill="#E5383B"></path>
<path d="M100 103c34-12 66 10 100 0s66-12 100 0c3 34-3 68 0 102-34 10-66-9-100 0s-66 10-100 0c3-34-3-68 0-102z" stroke="#FFD9D6" stroke-width="3"></path>
<ellipse cx="200" cy="153" rx="52" ry="46" fill="#FFF3EA" stroke-width="5"></ellipse>
<g fill="#FFFFFF" stroke="none" font-family="Outfit, system-ui, sans-serif" font-weight="600" font-size="24"><text x="108" y="130">Rp</text><text x="264" y="194">Rp</text></g>
<path d="M170 134l22 5M230 134l-22 5" stroke-width="5"></path><path d="M172 148h18M210 148h18" stroke-width="5"></path><circle cx="183" cy="152" r="4" fill="#15171A" stroke="none"></circle><circle cx="221" cy="152" r="4" fill="#15171A" stroke="none"></circle>
<path d="M180 171c10 12 30 12 42-3" stroke-width="5"></path>
</g></g></svg>'''
KEY='''@keyframes pop{from{transform:scale(0.2)}}
@keyframes sway{from{transform:rotate(3deg)}to{transform:rotate(-3deg)}}
@keyframes armL{from{transform:rotate(-50deg)}to{transform:rotate(18deg)}}
@keyframes armR{from{transform:rotate(-50deg)}to{transform:rotate(18deg)}}
@keyframes rise{from{transform:translateY(36px);opacity:0}}
@keyframes letter{0%{transform:scale(0.3);opacity:0}60%{transform:scale(1.12);opacity:1}100%{transform:scale(1)}}
@keyframes bX{from{transform:translateX(-0.818em)}}
@keyframes gX{from{transform:translateX(0.671em)}}
@keyframes hop{50%{transform:translateY(-0.72em) rotate(14deg)}}
@keyframes duck{50%{transform:translateY(0.5em) rotate(-10deg)}}
@keyframes appear{from{transform:scale(0)}}
@keyframes land{30%{transform:scale(1.12,0.86)}65%{transform:scale(0.95,1.07)}}
@keyframes down{from{transform:translateY(-190px)}}
@keyframes brr{from{transform:translateX(-3px) rotate(-2deg)}to{transform:translateX(3px) rotate(2deg)}}
@media (prefers-reduced-motion: reduce){.m{animation:none!important}}'''
PLAINJS='''class Component extends DCLogic {
renderVals() {
return {};
}
}'''
INTROJS='''class Component extends DCLogic {
state = { month: false };
componentDidMount() {
if (matchMedia('(prefers-reduced-motion: reduce)').matches) return;
const next = () => {
this.timer = setTimeout(() => { this.setState({ month: !this.state.month }); next(); }, this.state.month ? 2500 : 2900);
};
next();
}
componentWillUnmount() { clearTimeout(this.timer); }
renderVals() {
return { intro: !this.state.month, month: this.state.month };
}
}'''
def build(T):
    p=T['p'];ink,mut,card,hi=T['ink'],T['mut'],T['card'],T['hi'];H=lambda n:f'{p}{n}.dc.html'
    sh='' if T is DARK else ' box-shadow: 0 1px 2px #1D202314;'
    def page(t,b): return f'''<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8">
<title>{t}</title>
<script src="./support.js"></script>
</head>
<body>
<x-dc>
<helmet>
<link rel="stylesheet" href="https://fonts.googleapis.com/css2?family=Outfit:wght@300;400;500;600&display=swap">
<style>
body{{margin:0}}
a{{color:{ink}}}a:hover{{color:{mut}}}
{KEY if t=='Intro' else ''}
</style>
</helmet>
<div style="width: 390px; height: 844px; box-sizing: border-box; background: linear-gradient(180deg, {T['top']}, {T['bg']}); color: {ink}; font-family: Outfit, system-ui, sans-serif; font-size: 16px; line-height: 1.35; display: flex; flex-direction: column; overflow: hidden">
{b}
</div>
</x-dc>
<script type="text/x-dc" data-dc-script data-props='{{"$preview":{{"width":390,"height":844}}}}'>
{INTROJS if t=='Intro' else PLAINJS}
</script>
</body>
</html>
'''
    def rb(label,d,href=None,bg='transparent',c=ink,s=48,op='',r=None):
        st=f'flex: none; width: {s}px; height: {s}px; border-radius: {r or s//2}px; border: 0; padding: 0; background: {bg}; color: {c}; display: flex; align-items: center; justify-content: center; {op}'
        return f'<a href="{href}" aria-label="{label}" style="{st}">{ic(d)}</a>' if href else f'<button type="button" aria-label="{label}" style="{st}">{ic(d)}</button>'
    top=f'<div style="padding: 10px 12px 0 20px; display: flex; align-items: center; justify-content: space-between"><h1 style="margin: 0; font-size: 20px; font-weight: 500">money goes <span style="color: {T["red"]}">brr</span></h1>{rb("Settings",GEAR,H("Settings"))}</div>'
    def ring(rows):
        tot=sum(a for _,a in rows);r=128;w=17;circ=2*math.pi*r;need=w+9;free=circ-need*len(rows);off=0;o=''
        for n,a in rows:
            ln=free*a/tot
            o+=f'<circle cx="145" cy="145" r="{r}" fill="none" stroke="{C[n]}" stroke-width="{w}" stroke-linecap="round" stroke-dasharray="{ln+.1:.1f} {circ:.1f}" stroke-dashoffset="{-off:.1f}" transform="rotate(-84 145 145)"></circle>';off+=ln+need
        return f'''<div style="position: relative; width: 290px; height: 290px; margin: 0 auto"><svg role="img" aria-label="Spending by category" width="290" height="290" viewBox="0 0 290 290">{o}</svg><div style="position: absolute; inset: 0; display: flex; flex-direction: column; align-items: center; justify-content: center"><div style="color: {mut}; font-size: 15px">Spent this month</div><div style="font-size: 33px; line-height: 1.3; font-weight: 400">{rp(tot)}</div><div style="color: {T['good']}; font-size: 15px">+{rp(6000000)} in</div></div></div>
<div style="display: flex; align-items: center; justify-content: center; gap: 10px">{rb("Previous month",L)}<div style="font-weight: 500; min-width: 130px; text-align: center">December 2026</div>{rb("Next month",R,op="opacity: 0.35")}</div>'''
    def tiles(rows):
        t=sum(a for _,a in base)
        return f'<h2 style="margin: 2px 20px 10px; font-size: 18px; font-weight: 500">Spending categories</h2><div style="padding: 0 16px; display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 8px">'+''.join(f'<a href="{H("Entries")}" style="color: {ink}; text-decoration: none; background: {card}; border-radius: 16px; padding: 11px 14px;{sh} display: flex; flex-direction: column; gap: 5px"><div style="display: flex; justify-content: space-between"><span style="font-weight: 500">{rp(a)}</span><span style="color: {mut}">{round(100*a/t)}%</span></div><div style="display: flex; align-items: center; gap: 8px; font-size: 15px; color: {mut}"><div style="width: 11px; height: 11px; border-radius: 6px; background: {C[n]}"></div>{esc(n)}</div></a>' for n,a in rows)+'</div>'
    def box(val='',extra=''):
        t=f'value="{val}"' if val else 'placeholder="coffee 15k"'
        return f'''<div style="margin-top: auto; padding: 10px 16px 16px; display: flex; flex-direction: column; gap: 8px">{extra}<div style="background: {card}; border-radius: 32px; padding: 6px;{sh} display: flex; align-items: center; gap: 6px">{rb("Fill in a form",PLUS,H("Form"),hi,ink,50)}<input id="entry" aria-label="What did you spend or get?" {t} style="flex: 1; min-width: 0; height: 50px; border: 0; padding: 0 6px; font: inherit; font-size: 17px; color: {ink}; background: transparent">{rb("Add",UP,H("Added"),RED,"#FFFFFF",50)}</div></div>'''
    cd=lambda b,pad='16px 18px':f'<div style="background: {card}; border-radius: 20px; padding: {pad};{sh}">{b}</div>'
    def dot(n,s=40): return f'<div style="flex: none; width: {s}px; height: {s}px; border-radius: {s//2}px; background: {C[n]}; display: flex; align-items: center; justify-content: center">{ic(IC[n],"#15171A",round(s*.52))}</div>'
    def row(n,c,a,i=0,edit=0):
        tail=f'<span aria-hidden="true" style="color: {T["red"]}; font-weight: 500; margin-left: 4px">Edit</span>' if edit else ''
        return f'<a href="{H("Form")}" style="color: {ink}; text-decoration: none; display: flex; align-items: center; gap: 12px; min-height: 58px">{dot(c)}<div style="flex: 1"><div style="font-weight: 500">{n}</div><div style="font-size: 14px; color: {mut}">{esc(c)}</div></div><div style="font-weight: 500{"; color: "+T["good"] if i else ""}">{"+" if i else ""}{rp(a)}</div>{tail}</a>'
    bar=lambda t:f'<div style="padding: 12px 16px 10px 8px; display: flex; align-items: center; gap: 4px">{rb("Back",L,H("Main"))}<h1 style="margin: 0; font-size: 22px; font-weight: 500">{t}</h1></div>'
    chip=lambda t,on,bg=card:f'<button type="button" style="flex: none; height: 44px; padding: 0 16px; border-radius: 22px; border: 0; font: inherit; background: {RED if on else bg}; color: {"#FFFFFF" if on else ink}">{esc(t)}</button>'
    F={}
    word=lambda t,d,x='':f'<span class="m" style="display: inline-block; animation: rise 0.35s ease-out {d}s backwards">{x or t}</span>'
    brr=f'<span class="m" style="display: inline-block; color: {T["red"]}; animation: brr 0.08s linear infinite alternate">brr</span>'
    E='cubic-bezier(0.5,0,0.3,1)'
    def letter(l,pop,x='',y='',c=ink):
        an=lambda k:f' class="m" style="display: inline-block; animation: {k}"' if k else ' style="display: inline-block"'
        return f'<span{an(x)}><span{an(y)}><span{an(f"letter 0.3s ease-out {pop}s backwards")}><span style="color: {c}">{l}</span></span></span></span>'
    mgb=letter('M',0.02)+letter('G',0.18,f'gX 0.55s {E} 0.65s backwards','duck 0.55s ease-in-out 0.65s')+letter('B',0.1,f'bX 0.55s {E} 0.65s backwards','hop 0.55s ease-in-out 0.65s',T['red'])
    F['Intro']=('Intro',f'<sc-if value="{{{{ intro }}}}" hint-placeholder-val="{{{{ true }}}}"><div style="flex: 1; display: flex; flex-direction: column; align-items: center; justify-content: center; padding-bottom: 40px"><div class="m" style="animation: appear 0.45s cubic-bezier(0.2,1.5,0.4,1) 1.35s backwards; transform-origin: 50% 90%">{note(ink,386)}</div><div class="m" style="margin-top: 14px; animation: down 0.4s {E} 1.25s backwards"><div class="m" aria-label="MGB" style="font-size: 100px; line-height: 1; font-weight: 600; display: flex; gap: 0.04em; animation: land 0.3s ease-out 1.15s">{mgb}</div></div><h1 style="margin: 10px 0 0; font-size: 30px; line-height: 1.1; font-weight: 500; display: flex; gap: 8px">{word("money",1.5)}{word("goes",1.6)}{word("",1.7,brr)}</h1></div></sc-if><sc-if value="{{{{ month }}}}" hint-placeholder-val="{{{{ false }}}}"><dc-import name="{p}Main" hint-size="390px,844px"></dc-import></sc-if>')
    F['Main']=('Month',top+ring(base)+tiles(base)+box())
    F['Added']=('After adding',top+ring(aft)+f'<div style="padding: 4px 16px 0; display: flex; flex-direction: column; gap: 8px">'+cd(f'<div style="display: flex; align-items: center; justify-content: space-between"><h2 style="margin: 0; font-size: 18px; font-weight: 500">Saved 2 entries</h2><a href="{H("Main")}" style="min-height: 44px; display: flex; align-items: center; font-weight: 500; color: {T["red"]}">Undo</a></div>'+row('coffee','Food & drink',15000,0,1)+row('parking','Transport',5000,0,1),'4px 16px 6px')
      +cd(f'<div style="display: flex; align-items: center; gap: 8px"><label for="ask" style="flex: 1; font-weight: 500">How much was “snacks”?</label><input id="ask" placeholder="10k" style="width: 78px; height: 48px; box-sizing: border-box; border: 0; border-radius: 24px; padding: 0 16px; font: inherit; background: {hi}; color: {ink}">{rb("Save amount",UP,None,RED,"#FFFFFF")}</div>','10px 10px 10px 16px')+'</div>'+box())
    F['NoAI']=('AI can’t be reached',top+ring(base)+tiles(base[:4])+box('makan siang sama temen abis 45rb',f'<div role="status" style="background: {hi}; border-radius: 20px; padding: 12px 18px"><div style="font-weight: 500">AI can’t be reached</div><div style="color: {mut if T is LIGHT else "#C3C8CC"}; font-size: 15px">Check your internet. Your text is still here.</div></div>'))
    day=lambda d,rows:f'<h2 style="margin: 14px 4px 8px; font-size: 15px; font-weight: 400; color: {mut}">{d}</h2>'+cd(''.join(row(*r) for r in rows),'4px 16px')
    F['Entries']=('Entries',bar('December 2026')+f'<div style="padding: 0 16px; display: flex; gap: 8px; overflow: hidden">{chip("All",1)}{chip("Food & drink",0)}{chip("Bills",0)}{chip("Transport",0)}</div><div style="padding: 0 16px">'+day('Today, Friday 25',[('coffee','Food & drink',15000),('parking','Transport',5000)])+day('Thursday 24',[('groceries','Food & drink',185000),('gojek to office','Transport',22000),('movie ticket','Fun',40000)])+day('Wednesday 23',[('got paid','Salary',6000000,1),('listrik','Bills',350000)])+'</div>')
    def seg(items,lab):
        o=''
        for t,on,href in items:
            st=f'flex: 1; height: 46px; border: 0; border-radius: 23px; font: inherit; font-weight: 500; text-decoration: none; display: flex; align-items: center; justify-content: center; background: {RED if on else "transparent"}; color: {"#FFFFFF" if on else ink}'
            o+=f'<a href="{href}" style="{st}">{t}</a>' if href else f'<button type="button" aria-pressed="{"true" if on else "false"}" style="{st}">{t}</button>'
        return f'<div role="group" aria-label="{lab}" style="display: flex; background: {hi if lab=="Theme" else card}; border-radius: 27px; padding: 4px">{o}</div>'
    F['Form']=('Form',bar('Edit entry')+f'<div style="padding: 0 16px 16px; display: flex; flex-direction: column; gap: 8px; flex: 1">{seg([("Money out",1,None),("Money in",0,None)],"Direction")}'
      +cd(f'<label for="amt" style="color: {mut}">Amount</label><input id="amt" value="Rp15.000" style="display: block; width: 100%; box-sizing: border-box; border: 0; padding: 0; background: transparent; font: inherit; font-size: 48px; line-height: 1.2; font-weight: 400; color: {ink}">')
      +cd(f'<label for="d" style="color: {mut}">What was it?</label><input id="d" value="coffee" style="display: block; width: 100%; height: 36px; box-sizing: border-box; border: 0; padding: 0; background: transparent; font: inherit; font-size: 20px; color: {ink}">','14px 18px 10px')
      +cd(f'<div style="color: {mut}; padding: 0 2px 10px">Category</div><div style="display: flex; flex-wrap: wrap; gap: 8px">'+''.join(chip(n,n=="Food & drink",hi) for n in ["Food & drink","Transport","Bills","Shopping","Health","Fun","Other"])+'</div>','14px 16px 16px')
      +f'<button type="button" style="background: {card}; border: 0; border-radius: 20px; min-height: 60px; padding: 0 18px;{sh} font: inherit; color: {ink}; display: flex; align-items: center; justify-content: space-between"><span>Today, 25 December</span>{ic(CAL)}</button><div style="margin-top: auto; display: flex; gap: 8px"><button type="button" style="height: 58px; padding: 0 24px; border: 0; border-radius: 29px; background: {hi}; color: {ink}; font: inherit; font-weight: 500">Delete</button><a href="{H("Main")}" style="flex: 1; height: 58px; border-radius: 29px; background: {RED}; color: #FFFFFF; font-weight: 500; text-decoration: none; display: flex; align-items: center; justify-content: center">Save</a></div></div>')
    h=lambda t:f'<h2 style="margin: 0; font-size: 18px; font-weight: 500">{t}</h2>'
    cr=lambda n:f'<button type="button" style="border: 0; background: transparent; padding: 0; font: inherit; color: {ink}; text-align: left; display: flex; align-items: center; gap: 12px; min-height: 44px; width: 100%">{dot(n,32)}<span style="flex: 1">{esc(n)}</span>{ic(R,mut,18) if n!="Other" else ""}</button>'
    F['Settings']=('Settings',bar('Settings')+'<div style="padding: 0 16px; display: flex; flex-direction: column; gap: 8px">'
      +cd(h('Theme')+'<div style="height: 10px"></div>'+seg([('Auto',0,None),('Light',T is LIGHT,'LightSettings.dc.html'),('Dark',T is DARK,'Settings.dc.html')],'Theme'),'14px 14px')
      +cd(f'<div style="display: flex; align-items: center; justify-content: space-between">{h("Categories")}<button type="button" aria-label="Add category" style="width: 44px; height: 44px; margin-right: -12px; border: 0; background: transparent; color: {ink}; padding: 0">{ic(PLUS)}</button></div>'+''.join(cr(n) for n in ["Food & drink","Transport","Bills","Shopping","Health","Fun","Other"]),'4px 18px 8px')
      +cd(f'<div style="display: flex; align-items: center; justify-content: space-between">{h("Gemini key")}<button type="button" style="height: 44px; border: 0; background: transparent; padding: 0; font: inherit; font-weight: 500; color: {T["red"]}">Change</button></div><p style="margin: 0; font-size: 15px; color: {mut}">Key saved. On the free plan, Google uses what you type here to improve its products.</p>','6px 18px 14px')
      +cd(f'{h("Backup")}<div style="margin-top: 10px; display: flex; gap: 8px">'+''.join(f'<button type="button" style="flex: 1; height: 46px; border: 0; border-radius: 23px; background: {hi}; color: {ink}; font: inherit; font-weight: 500">{t}</button>' for t in('Save backup','Restore'))+'</div>','14px 14px')+'</div>')
    return {p+k:(f'{T["name"]}: {t}',page(t,b)) for k,(t,b) in F.items()}
for f in os.listdir('project'):
    if f.endswith('.dc.html'): os.remove('project/'+f)
b={};o=[]
for y,T in((0,DARK),(1360,LIGHT)):
    for i,(k,(t,h)) in enumerate(build(T).items()):
        open(f'project/{k}.dc.html','w').write(h);b[k+'.dc.html']=dict(x=i*470,y=y,w=390,h=844,title=t,radius=28,is_interactive=True);o.append(k+'.dc.html')
def icon(size,r):
    return f'<div style="width: {size}px; height: {size}px; border-radius: {r}px; background: #FFC23D; display: flex; align-items: center; justify-content: center; overflow: hidden">{note("#15171A",round(size*1.0),False)}</div>'
ih=f'''<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8">
<title>Logo</title>
<script src="./support.js"></script>
</head>
<body>
<x-dc>
<helmet>
<link rel="stylesheet" href="https://fonts.googleapis.com/css2?family=Outfit:wght@400;500;600&display=swap">
<style>
body{{margin:0}}
</style>
</helmet>
<div style="width: 390px; height: 844px; box-sizing: border-box; background: #1D2023; color: #F5F6F7; font-family: Outfit, system-ui, sans-serif; display: flex; flex-direction: column; align-items: center; justify-content: center; gap: 56px">
<h1 style="margin: 0; font-size: 22px; font-weight: 500">App icon</h1>{icon(280,72)}
<div style="display: flex; align-items: flex-end; gap: 36px"><div style="display: flex; flex-direction: column; align-items: center; gap: 8px">{icon(72,36)}<span style="font-size: 14px">MGB</span></div><div style="display: flex; flex-direction: column; align-items: center; gap: 8px">{icon(72,20)}<span style="font-size: 14px">MGB</span></div></div>
</div>
</x-dc>
<script type="text/x-dc" data-dc-script data-props='{{"$preview":{{"width":390,"height":844}}}}'>
{PLAINJS}
</script>
</body>
</html>
'''
open('project/Icon.dc.html','w').write(ih);b['Icon.dc.html']=dict(x=-550,y=0,w=390,h=844,title='Logo and app icon',radius=28);o.append('Icon.dc.html')
j=json.load(open('project/canvas.json'));j['boards']=b;j['order']=o
j['notes']={'dark':dict(x=0,y=-230,text='Dark',kind='title1',maxW=1840),'light':dict(x=0,y=1130,text='Light',kind='title1',maxW=1840)}
json.dump(j,open('project/canvas.json','w'))
print(json.dumps([{'as':'project/'+f,'path':'/home/user/design/project/'+f} for f in sorted(os.listdir('project'))]))
