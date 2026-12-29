// This expects the locally generated guide in a browser or an isolated Qt page.
(()=>{
 const must=(valid,key)=>{if(!valid)throw Error("Guide failed "+key)};
 const totals=[
   {verdite_shard:3,copper_ingot:1},
   {rime_shard:2,violet_opal_shard:2,gold_ingot:1},
   {echo_opal_shard:4,bloodstone_shard:1,ghostglass_shard:1,sunheart_shard:1,obsidian:1}];
 let tested=0,previews=new Set();
 for(let family=0;family<3;family++)for(let mask=0;mask<512;mask++)for(let gauge=0;gauge<2;gauge++){
    let ids=new Set(D.kinds.map((_,i)=>i).filter(i=>mask&(1<<i)));
    const n=ids.size,b=Math.ceil(n/4),parts={};
    if(n){
       parts.copper_ingot=b;parts.redstone=b;parts.paper=b;
       for(const [key,qty] of Object.entries(totals[family]))parts[key]=(parts[key]||0)+qty*n;
    }
    if(gauge){parts.iron_ingot=2;parts.string=2;parts.redstone=(parts.redstone||0)+1}
    const r=plan(family,ids,gauge);
    must(r.n===n && r.batches===b && r.spare===b*4-n && r.items.length===n,"batches");
    must(Object.keys(r.raw).length===Object.keys(parts).length,"count");
    for(const key in parts)must(r.raw[key]===parts[key],"ingredient "+key);
    tested++;
 }
 for(let t=0;t<4;t++){
   by('tabs').children[t].click();
   if(t<3)by('clear').click();
   for(const el of Array.from(by('slots').children)){
     el.click();
     previews.add(chosenId);
     must(!by('bill').innerText.includes("undefined"),"missing ingredient");
     if(t===3 && index<4){
        must(by('copy').checked,"pattern checked");
        by('copy').click();
        must(!by('raw').innerText.includes("Paper"),"copied pattern");
        by('copy').click();
        must(by('raw').innerText.includes("Paper"),"pattern missing");
     }
   }
   if(t<3){
      must(selected.size===9,"all pieces");
      by('gauge').click();must(withGauge,"gauge");by('gauge').click();
      by('armour').click();must(selected.size===4,"armour");
   }
 }
 must(previews.size===32,"all previews");
 const was=motion;
 by('motion').click();must(was!==motion,"motion");by('motion').click();
 choose(2);by('all').click();inspect(4);turn(.78);
 return tested+" plans, "+previews.size+" models, copy and motion controls passed";
})()
