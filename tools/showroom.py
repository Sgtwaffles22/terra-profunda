"""Generate the offline model gallery. Keep showroom.html beside equipment.html and previews/."""
from pathlib import Path
import json

ROOT = Path(__file__).resolve().parents[1]
# Every entry uses a matching pair of captures, one from each Minecraft build.
VIEWS = [
    ("Models & grips", "arsenal", "All 19 items",
     "Three rows of matching weapons and tools, with four unique items below.",
     "Follow a column to see how the same tool changes from Verdite to Rimeguard to Abyssal."),
    ("Models & grips", "weapons-verdite", "Verdite",
     "Verdite sword, pickaxe, axe, shovel and hoe above five main-hand poses.",
     "Look for green inlays and copper fittings where the blades meet the grips."),
    ("Models & grips", "weapons-rimeguard", "Rimeguard",
     "Five Rimeguard items and their main-hand grips in matching armour.",
     "Compare the cool blue edges of the sword and pickaxe against the darker handles."),
    ("Models & grips", "weapons-abyssal", "Abyssal",
     "The Abyssal sword and four tools, each shown alone and in hand.",
     "Trace the gold trim around the axe head and along the sword guard."),
    ("Models & grips", "instruments", "Unique gear",
     "The Belay Reel, Rift Pike, Seam Hammer and Depth Gauge with offhand poses.",
     "The lower row shows all four items in the offhand of a left-handed player."),
    ("First person", "rift_pike-right-hit", "Rift Pike",
     "A right-handed thrust with the Rift Pike.",
     "Follow the point of the pike toward the crosshair during a thrust."),
    ("First person", "seam_hammer-left-hit", "Seam Hammer",
     "A left-handed swing with the Seam Hammer.",
     "This left-handed swing puts the striking face and the sides of the hammer in view."),
    ("First person", "depth_gauge-right-hit", "Depth Gauge",
     "The face of the Depth Gauge in the player’s right hand.",
     "Compare the markings on the dial and the shape of the brass case."),
    ("First person", "tether", "Belay Reel",
     "The Belay Reel anchored to a stone block, with the line under tension.",
     "Once the line is anchored, hold Use to descend and sneak to brake."),
    ("Inventory", "icons", "All icons",
     "The inventory icons for 32 pieces of equipment and ten crafting items.",
     "The weapons and tools fill the last five slots of each set. The unique gear sits in row four."),
]

PAGE = r'''<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<meta http-equiv="Content-Security-Policy" content="default-src 'none'; img-src 'self' file: data:; style-src 'unsafe-inline'; script-src 'unsafe-inline'; base-uri 'none'">
<title>Weapons &amp; tools · The Long Descent 3.8.2</title>
<style>
:root{color-scheme:dark;--page:#10141b;--panel:#19212c;--line:#303d49;--ink:#f3f6fa;--muted:#afbfcf;--teal:#83e6cf;--copper:#ffbe84;--mono:ui-monospace,Consolas,monospace}
*{box-sizing:border-box}body{margin:0;background:var(--page);color:var(--ink);font:14px/1.45 system-ui,sans-serif}
button,select,a{font:inherit;color:inherit}button,select{cursor:pointer}button{background:none;border:none;padding:0}
a{text-decoration:none}a:hover{color:var(--teal)}:focus-visible{outline:3px solid var(--copper);outline-offset:3px}
[hidden]{display:none!important}h1,h2,p,figure{margin:0}h1,h2{letter-spacing:-.035em;line-height:1.2}
h1{font-size:clamp(20px,1.65vw,24px)}h2{font-size:clamp(21px,1.7vw,25px)}
svg{flex:none;vertical-align:middle}.symbol{stroke:currentColor;stroke-linecap:round;stroke-linejoin:round;stroke-width:1.8;fill:none;width:18px;height:18px}
.wrap{width:calc(100% - 48px);max-width:clamp(1000px,calc(156.52vh - 78px),1660px);margin-inline:auto}
header{border-bottom:1px solid var(--line);background:#141a23}
.bar,.brand,.link,.controls,.nav,.details,.choices,.index,.mode,.entry{display:flex;align-items:center}
.bar,.controls,.details{justify-content:space-between;gap:14px}
.bar{min-height:60px}.brand{font-weight:720;letter-spacing:-.03em;gap:12px;font-size:16px}
.version,.section,.counter,.mark{font:600 12px/1.25 var(--mono)}
.version{color:var(--copper);letter-spacing:.02em;border-left:1px solid #435263;padding-left:12px}
.link{font-weight:550;color:var(--muted);gap:7px;font-size:13px;white-space:nowrap}
main{display:grid;grid-template-columns:clamp(207px,17.6vw,238px) minmax(0,1fr);gap:clamp(20px,2vw,30px);padding-block:20px 22px}
#catalogue{display:flex;flex-direction:column;gap:4px}
aside h1{min-height:39px;display:flex;align-items:center}
.section{text-transform:uppercase;color:var(--copper);letter-spacing:.11em;font-size:11px;margin:17px 0 5px 1px}
.entry{border-radius:8px;gap:12px;width:100%;background:transparent;color:#c1ccd8;border:1px solid transparent;text-align:left;padding:5px 9px;font-weight:570;font-size:14px}
.thumb{width:38px;aspect-ratio:1;flex:none;display:grid;border-radius:5px;overflow:hidden;outline:1px solid #405161}
.thumb.grid{grid-template-columns:repeat(2,1fr)}
.thumb span{background:url("previews/icons.png") no-repeat;background-size:900% auto}
.entry:hover,.nav button:hover,.mode button:hover{background:#202b38;color:var(--ink)}
.entry[aria-current=true]{border-color:#438078;background:#173530;color:var(--teal)}
.entry[aria-current=true] .thumb{outline-color:#68b5a6}
.keys{color:#9cadbf;font-size:12px;display:flex;align-items:center;gap:5px;flex-wrap:wrap;margin-top:20px}
kbd{font:600 12px/1.25 var(--mono);padding:2px 4px;color:#cedae6;background:#1c2733;border-radius:4px;border:1px solid #354452;border-bottom-width:2px}
.keys kbd:last-of-type{margin-left:7px}section{min-width:0}.controls{min-height:40px;margin-bottom:12px}
.index{gap:12px}.counter{color:var(--teal);white-space:nowrap;letter-spacing:.02em}
.mode{padding:3px;gap:2px;border:1px solid var(--line);border-radius:9px;background:#151b25}
.mode button{font-size:13px;line-height:1.2;padding:8px 13px;border-radius:6px;color:var(--muted);font-weight:630}
.mode button[aria-pressed=true]{background:#24423f;color:#95f6df}
#before[aria-pressed=true]{background:#523727;color:#ffd2a8}
#frame{position:relative;isolation:isolate;background:#181f29;border-radius:10px;box-shadow:0 0 0 1px var(--line);overflow:hidden;aspect-ratio:36/23}
#frame img{position:absolute;inset:0;display:block;width:100%;height:100%;object-fit:contain;user-select:none;pointer-events:none}
#old{clip-path:inset(0 calc(100% - var(--split)) 0 0)}
#divider{position:absolute;inset:0;pointer-events:none}
.mark{position:absolute;top:10px;left:10px;border-radius:4px;color:var(--copper);background:#10141be8;padding:6px 9px}
.mark:last-child{left:auto;right:10px;color:var(--teal)}
.seam{position:absolute;left:var(--split);top:0;bottom:0;width:2px;background:white;box-shadow:0 0 5px #000a;transform:translateX(-50%)}
.grip{position:absolute;top:50%;left:50%;display:grid;place-items:center;transform:translate(-50%,-50%);width:38px;height:38px;border-radius:50%;background:#10151e;border:2px solid #fff;box-shadow:0 2px 12px #0007}
#split{position:absolute;inset:0;width:100%;height:100%;cursor:ew-resize;opacity:0;margin:0;appearance:none;background:transparent;touch-action:pan-y}
#split::-webkit-slider-thumb{appearance:none;width:1px;height:100%}#split::-moz-range-thumb{border:none;width:1px;height:100%}
#frame:focus-within{outline:3px solid var(--copper);outline-offset:3px}
#error{background:var(--panel);position:absolute;inset:0;display:grid;place-content:center;color:var(--ink);padding:20px;text-align:center}
.details{padding:13px 0 10px}.details p{font-size:13px;color:var(--muted);max-width:80ch}
.nav{gap:6px}.nav button,.nav a{background:var(--panel);display:grid;place-items:center;width:36px;height:36px;border:1px solid #354252;border-radius:7px}
.nav a{margin-right:7px;color:var(--teal)}
#view{display:none;width:100%;font-weight:600;font-size:16px;color:var(--ink);background:#1b2530;border:1px solid #394a5b;border-radius:7px;padding:10px}
@media(max-height:820px) and (min-width:901px){main{padding-top:14px}.section{margin-top:10px}.keys{margin-top:13px}.entry{padding-block:3px}.thumb{width:32px}.bar{min-height:54px}}
@media(max-width:900px){
 .wrap{width:calc(100% - 32px)}main{display:block;padding:16px 0}
 #catalogue,.keys,.index h2{display:none}#view{display:block;width:auto;max-width:62%}
 aside{display:flex;align-items:center;justify-content:space-between;gap:10px;margin-bottom:14px}
 .bar{min-height:54px}.controls{margin-bottom:10px}
}
@media(max-width:560px){
 .wrap{width:calc(100% - 24px)}.brand{gap:7px;font-size:14px}.version{padding-left:7px;font-size:11px}.brand svg{width:23px}
 .link{gap:5px;font-size:12px}.wide{display:none}aside{display:block}#view{max-width:none;width:100%;margin-top:9px}
 aside h1{min-height:27px;font-size:23px}.controls{min-height:42px;gap:6px}.mode button{font-size:12px;padding:9px}
 .details{display:grid;gap:12px}.nav{grid-row:1;justify-content:end;gap:10px}.nav a{margin-right:auto}
 .nav button,.nav a{width:46px;height:42px}
 .mark{font-size:10px;top:5px;left:5px;padding:4px 6px}.mark:last-child{right:5px}.grip{width:31px;height:31px}
}
</style>
</head>
<body>
<header><div class="wrap bar">
 <div class="brand">
 <svg aria-hidden="true" width="29" height="28" viewBox="0 0 30 28">
 <path fill="#7edec6" d="M0 1h11v5H8v4H3V6H0zm19 0h11v5h-3v4h-5V6h-3z"/>
 <path fill="#50a4a2" d="M5 13h6v4h3v5h-4v-4H5zm14 0h6v5h-5v4h-4v-5h3z"/>
 <path fill="#ffca81" d="M13 6h4v8h-4zm0 18h4v4h-4z"/></svg>
 The Long Descent <span class="version">3.8.2</span></div>
 <a href="equipment.html" class="link"><span><span class="wide">Equipment </span>Guide</span>
 <svg class="symbol" viewBox="0 0 20 20" aria-hidden="true"><path d="M4 10h12m-5-5 5 5-5 5"/></svg></a>
</div></header>
<main class="wrap">
 <aside>
  <h1>Weapons &amp; tools</h1>
  <nav id="catalogue" aria-label="In-game screenshots"></nav>
  <select id="view" aria-label="Choose an in-game screenshot"></select>
  <p class="keys"><kbd>←</kbd><kbd>→</kbd> Browse <kbd>C</kbd> Compare</p>
 </aside>
 <section aria-label="Version comparison">
  <div class="controls">
   <div class="index" aria-live="polite"><span class="counter" id="counter"></span><h2 id="title"></h2></div>
   <div class="mode" id="mode" role="group" aria-label="Model comparison">
    <button id="before" aria-pressed="false">3.8.1</button>
    <button id="compare" aria-pressed="false" aria-keyshortcuts="C">Compare</button>
    <button id="after" aria-pressed="true">3.8.2</button>
   </div>
  </div>
  <figure>
   <div id="frame" style="--split:50%">
    <img id="current" width="1440" height="920" alt="">
    <img id="old" width="1440" height="920" alt="" hidden>
    <div id="divider" hidden aria-hidden="true">
      <span class="mark">3.8.1</span>
      <span class="seam"><span class="grip">
       <svg class="symbol" viewBox="0 0 20 20"><path d="m7 6-4 4 4 4m6-8 4 4-4 4"/></svg>
      </span></span>
      <span class="mark">3.8.2</span>
    </div>
    <input id="split" type="range" min="0" max="100" value="50" hidden aria-label="Share of view showing 3.8.1">
    <div id="error" role="alert" hidden>Keep the previews folder beside showroom.html to see this screenshot.</div>
    <noscript>Enable JavaScript to browse the gallery, or open the PNG files in the previews folder.</noscript>
   </div>
   <figcaption class="details">
    <p id="caption"></p>
    <div class="nav">
     <a id="open" href="previews/arsenal.png" target="_blank" rel="noopener" aria-label="Open full-size PNG in a new tab" title="Open full-size PNG">
      <svg class="symbol" aria-hidden="true" viewBox="0 0 20 20"><path d="M7 3H3v4m10-4h4v4M3 13v4h4m10-4v4h-4"/></svg>
     </a>
     <button id="prev" aria-label="Previous screenshot" title="Previous screenshot" aria-keyshortcuts="ArrowLeft">
      <svg class="symbol" aria-hidden="true" viewBox="0 0 20 20"><path d="m12 4-6 6 6 6"/></svg></button>
     <button id="next" aria-label="Next screenshot" title="Next screenshot" aria-keyshortcuts="ArrowRight">
      <svg class="symbol" aria-hidden="true" viewBox="0 0 20 20"><path d="m8 4 6 6-6 6"/></svg></button>
    </div>
   </figcaption>
  </figure>
 </section>
</main>
<script>
'use strict';
const views=__VIEWS__;
const $=id=>document.getElementById(id);
const pad=i=>String(i).padStart(2,'0');
const path=(i,old=false)=>'previews/'+(old?'previous/':'')+views[i][1]+'.png';
// The inventory capture has nine 160px columns and a 60px margin above row one.
// Use its own in-game icons for the index so each entry stays legible at small sizes.
const slots={
 arsenal:[4,14,24,27], 'weapons-verdite':[4], 'weapons-rimeguard':[14], 'weapons-abyssal':[24],
 instruments:[27,28,30,31], 'rift_pike-right-hit':[28], 'seam_hammer-left-hit':[30],
 'depth_gauge-right-hit':[31], tether:[27], icons:[0,9,18,29]
};
function thumbnail(id){
 const thumb=document.createElement('span');
 thumb.className=slots[id].length===1?'thumb':'thumb grid';
 thumb.setAttribute('aria-hidden','true');
 for(const slot of slots[id]){
  const cell=document.createElement('span');
  const x=(slot%9)*160, y=60+Math.floor(slot/9)*160;
  cell.style.backgroundPosition=(100*x/(1440-160))+'% '+(100*y/(920-160))+'%';
  thumb.append(cell);
 }
 return thumb;
}
const buttons=[];
let index=0, mode='after', group;
for(const [i,[label,id,name]] of views.entries()){
 if(!group || group.label!==label){
  const heading=document.createElement('div');
  heading.className='section';heading.textContent=label;
  $('catalogue').append(heading);
  group=document.createElement('optgroup');group.label=label;$('view').append(group);
 }
 group.append(new Option(name,id));
 const b=document.createElement('button');
 b.className='entry';b.dataset.shot=id;
 b.append(thumbnail(id),name);b.onclick=()=>show(i);buttons.push(b);$('catalogue').append(b);
}
function split(){
 const p=$('split').valueAsNumber;
 $('frame').style.setProperty('--split',p+'%');
 $('split').setAttribute('aria-valuetext',p+'% version 3.8.1, '+(100-p)+'% version 3.8.2');
}
function missing(){
 $('error').hidden=!['old','current'].some(id=>{
  const img=$(id);
  return !img.hidden && img.complete && img.naturalWidth===0;
 });
}
function display(value){
 const caption=views[index][4];
 mode=value;
 const comparing=mode==='compare',previous=mode==='before';
 for(const id of ['before','compare','after'])$(id).setAttribute('aria-pressed',id===mode);
 $('divider').hidden=$('split').hidden=!comparing;
 $('current').hidden=previous;
 $('old').hidden=mode==='after';
 $('old').style.clipPath=previous?'none':'';
 $('caption').textContent=comparing?'Drag the divider or use its arrow keys to compare the same view in both versions.':caption;
 $('open').href=path(index,previous);
 const title='Open '+(previous?'3.8.1':'3.8.2')+' PNG at full size';
 $('open').title=title;
 $('open').setAttribute('aria-label',title+' in a new tab');
 missing();
}
function show(i){
 index=(i+views.length)%views.length;
 const [,id,name,description]=views[index];
 $('title').textContent=name;
 $('view').value=id;
 $('counter').textContent=pad(index+1)+' / '+pad(views.length);
 buttons.forEach((b,n)=>b.setAttribute('aria-current',n===index));
 $('current').alt='3.8.2 · '+description;
 $('current').src=path(index);
 $('old').alt='3.8.1 · '+description;
 $('old').src=path(index,true);
 display(mode);
}
for(const id of ['old','current'])$(id).onload=$(id).onerror=missing;
for(const id of ['before','compare','after'])$(id).onclick=()=>display(id);
$('prev').onclick=()=>show(index-1);
$('next').onclick=()=>show(index+1);
$('split').oninput=split;
$('view').onchange=()=>show($('view').selectedIndex);
document.addEventListener('keydown',e=>{
 if(e.altKey||e.ctrlKey||e.metaKey||e.target===$('view'))return;
 if(e.key.toLowerCase()==='c' && !e.repeat){
  e.preventDefault();
  if(e.target===$('split'))$('compare').focus();
  display(mode==='compare'?'after':'compare');
 }else if((e.key==='ArrowLeft'||e.key==='ArrowRight') && e.target!==$('split')){
  e.preventDefault();
  const inMenu=buttons.includes(e.target);
  show(index+(e.key==='ArrowRight'?1:-1));
  if(inMenu)buttons[index].focus();
 }
});
split();show(0);
</script>
</body>
</html>
'''


def main():
    output = ROOT / 'build' / 'showroom.html'
    output.parent.mkdir(exist_ok=True)
    data = json.dumps(VIEWS, ensure_ascii=False, separators=(',', ':')).replace('<', r'\u003c')
    output.write_text(PAGE.replace('__VIEWS__', data), encoding='utf-8')
    print(f'Gallery includes {len(VIEWS)} pairs of screenshots')


if __name__ == '__main__':
    main()
