(()=>{
 const must=(v,msg)=>{if(!v)throw Error(msg)};
 const expected=[
   'arsenal','weapons-verdite','weapons-rimeguard','weapons-abyssal','instruments',
   'rift_pike-right-hit','seam_hammer-left-hit','depth_gauge-right-hit','tether','icons'
 ];
 const options=[...document.querySelectorAll('[data-shot]')];
 const key=(key,target=document)=>target.dispatchEvent(new KeyboardEvent('keydown',{key,bubbles:true}));
 must(options.length===expected.length && $('view').options.length===expected.length,'expected 10 views');
 must($('before').textContent==='3.8.1' && $('after').textContent==='3.8.2','version labels');
 for(const [i,id] of expected.entries()){
   const option=options[i], current='previews/'+id+'.png', old='previews/previous/'+id+'.png';
   must(option.dataset.shot===id,'wrong order at '+id);
   option.click();
   must($('view').value===id && $('current').src.endsWith(current) && $('old').src.endsWith(old),'wrong pair '+id);
   must(option.getAttribute('aria-current')==='true' && option.textContent===$('title').textContent,'selection '+id);
   must($('current').alt.startsWith('3.8.2') && $('old').alt.startsWith('3.8.1'),'image labels '+id);
   $('before').click();
   must($('current').hidden && !$('old').hidden && $('open').href.endsWith(old),'before '+id);
   $('compare').click();
   must(!$('split').hidden && !$('divider').hidden && !$('old').hidden && !$('current').hidden,'compare '+id);
   $('after').click();
   must(!$('current').hidden && $('old').hidden && $('split').hidden && $('open').href.endsWith(current),'after '+id);
 }
 $('view').value='weapons-verdite';
 $('view').dispatchEvent(new Event('change'));
 key('ArrowLeft');
 must($('view').value==='arsenal','key nav');
 key('c');
 must(!$('split').hidden,'compare key');
 $('split').value=34;
 $('split').dispatchEvent(new Event('input'));
 must($('frame').style.getPropertyValue('--split')==='34%','divider');
 key('ArrowRight',$('split'));
 must($('view').value==='arsenal','slider key advanced gallery');
 $('prev').click();
 must($('view').value==='icons' && !$('split').hidden,'wrap to inventory while comparing');
 $('next').click();
 must($('view').value==='arsenal' && $('split').value==='34','wrap to arsenal and retain split');
 $('split').value=50;
 $('split').dispatchEvent(new Event('input'));
 key('C');
 must($('after').getAttribute('aria-pressed')==='true' && $('split').hidden,'return to current');
 return '10 image pairs, 3 view modes, navigation, keyboard and slider passed';
})()
