// Run with the Figma connector's use_figma on file a1YZ3x5R4I2hTJYic0LvaX.
// Builds section "🚨 5 · Overlays & Widgets" (node 5:39): X1 lock overlay, X2 floating bubble,
// X3 reel recall quiz, X4 "Pip stopped counting", X5 home-screen widgets.
await figma.setCurrentPageAsync(await figma.getNodeByIdAsync('1:4'));
const V={};for(const v of await figma.variables.getLocalVariablesAsync())V[v.name]=v;
const S={};for(const s of await figma.getLocalTextStylesAsync())S[s.name]=s;
for(const f of [['Bricolage Grotesque','ExtraBold'],['Bricolage Grotesque','Bold'],['Instrument Sans','SemiBold'],['Instrument Sans','Medium'],['Instrument Sans','Regular'],['Caveat','Bold']])await figma.loadFontAsync({family:f[0],style:f[1]});
const N=id=>figma.getNodeByIdAsync(id);
const P=n=>figma.variables.setBoundVariableForPaint({type:'SOLID',color:{r:0,g:0,b:0}},'color',V[n]);
const C={btn:await N('2:12'),opt:await N('2:19'),pip:await N('3:100'),sb:await N('4:2'),stars:await N('4:2351')};
const vr=(set,name)=>set.children.find(c=>c.name===name);
const setP=(inst,map)=>{const o={};for(const [k,v] of Object.entries(map)){const key=Object.keys(inst.componentProperties).find(x=>x.split('#')[0]===k);if(key)o[key]=v;}inst.setProperties(o);return inst;};
const T=(par,chars,st,col,o={})=>{const t=figma.createText();t.textStyleId=S[st].id;t.characters=chars;t.fills=[P(col)];if(o.align)t.textAlignHorizontal=o.align;par.appendChild(t);if(o.fill!==false&&par.layoutMode&&par.layoutMode!=='NONE'){t.layoutSizingHorizontal='FILL';t.textAutoResize='HEIGHT';}return t;};
const hl=(t,word,col)=>{const i=t.characters.indexOf(word);if(i>=0)t.setRangeFills(i,i+word.length,[P(col)]);};
const AL=(par,dir='VERTICAL',o={})=>{const f=figma.createAutoLayout(dir,{itemSpacing:o.gap??12});f.fills=o.fill?[P(o.fill)]:[];if(o.pad!=null){f.paddingLeft=f.paddingRight=f.paddingTop=f.paddingBottom=o.pad;}if(o.r)f.cornerRadius=o.r;if(o.center){f.counterAxisAlignItems='CENTER';}if(o.name)f.name=o.name;par.appendChild(f);if(par.layoutMode&&par.layoutMode!=='NONE'&&o.fillW!==false)f.layoutSizingHorizontal='FILL';return f;};
const SP=par=>{const f=figma.createFrame();f.name='spacer';f.fills=[];f.resize(1,1);par.appendChild(f);f.layoutGrow=1;f.layoutSizingHorizontal='FILL';return f;};
const BTN=(par,label,variant='Primary')=>{const i=vr(C.btn,'variant='+variant).createInstance();par.appendChild(i);i.layoutSizingHorizontal='FILL';setP(i,{Label:label});return i;};
const PIP=(par,mood,scale)=>{const i=vr(C.pip,'mood='+mood).createInstance();i.rescale(scale);par.appendChild(i);return i;};
const OPT=(par,label,sel)=>{const i=vr(C.opt,'state='+(sel?'Selected':'Default')).createInstance();par.appendChild(i);i.layoutSizingHorizontal='FILL';setP(i,{Label:label});return i;};
const ICON=(par,inner,color,size=24)=>{const n=figma.createNodeFromSvg(`<svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="${color}" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" xmlns="http://www.w3.org/2000/svg">${inner}</svg>`);n.resize(size,size);par.appendChild(n);return n;};
const s=await N('5:39');
function SCREEN(name,i,o={}){const f=figma.createAutoLayout('VERTICAL',{itemSpacing:o.gap??14});f.name=name;f.resize(360,800);f.primaryAxisSizingMode='FIXED';f.counterAxisSizingMode='FIXED';f.paddingLeft=f.paddingRight=20;f.paddingTop=48;f.paddingBottom=28;f.fills=o.fills??[P('bg/base')];f.clipsContent=true;s.appendChild(f);f.x=60+i*420;f.y=100;if(o.stars){const st=C.stars.createInstance();f.appendChild(st);st.layoutPositioning='ABSOLUTE';st.x=0;st.y=0;}const sb=C.sb.createInstance();f.appendChild(sb);sb.layoutPositioning='ABSOLUTE';sb.x=0;sb.y=6;return f;}
const out=[];
// X1 Lock overlay
{const f=SCREEN('X1 · Limit reached (lock overlay)',0,{fills:[{type:'GRADIENT_LINEAR',gradientTransform:[[0,1,0],[-1,0,1]],gradientStops:[{position:0,color:{r:0.23,g:0.07,b:0.08,a:1}},{position:0.55,color:{r:0.043,g:0.039,b:0.035,a:1}}]}],stars:true});f.counterAxisAlignItems='CENTER';
const chip=AL(f,'HORIZONTAL',{fill:'danger/tint',r:14,fillW:false});chip.paddingLeft=chip.paddingRight=12;chip.paddingTop=chip.paddingBottom=6;T(chip,'🔒 Instagram Reels locked','Label/Caption','danger/coral',{fill:false});SP(f);PIP(f,'Dizzy',0.5);
const t=T(f,"That's 60 reels for today",'Display/L','text/primary',{align:'CENTER'});hl(t,'60 reels','danger/coral');T(f,'Pip needs a break. Reels unlock at midnight — your DMs and feed still work.','Body/L','text/secondary',{align:'CENTER'});
SP(f);BTN(f,'Close Instagram');BTN(f,'5 more reels · wait 15s','Secondary');BTN(f,'Unlock with NFC tag','Ghost');out.push(f.id);}
// X2 Floating bubble over reel
{const f=SCREEN('X2 · Floating counter over a reel',1,{fills:[{type:'GRADIENT_LINEAR',gradientTransform:[[0.5,0.9,0],[-0.9,0.5,0.7]],gradientStops:[{position:0,color:{r:0.16,g:0.24,b:0.3,a:1}},{position:0.5,color:{r:0.35,g:0.22,b:0.3,a:1}},{position:1,color:{r:0.08,g:0.07,b:0.09,a:1}}]}]});
const toast=AL(f,'HORIZONTAL',{fill:'bg/raised',r:20,pad:12,gap:10});toast.counterAxisAlignItems='CENTER';toast.strokes=[P('stroke/strong')];toast.strokeWeight=1;PIP(toast,'Dizzy',0.1);const tt=T(toast,"You're 20 reels ahead of yesterday 👀",'Body/S','text/primary');hl(tt,'20 reels ahead','accent/amber');
const bub=figma.createAutoLayout('HORIZONTAL',{itemSpacing:6});bub.name='Floating bubble';bub.counterAxisAlignItems='CENTER';bub.paddingLeft=6;bub.paddingRight=14;bub.paddingTop=bub.paddingBottom=6;bub.cornerRadius=24;bub.fills=[P('bg/raised')];bub.strokes=[P('accent/amber')];bub.strokeWeight=1.5;f.appendChild(bub);bub.layoutPositioning='ABSOLUTE';PIP(bub,'Happy',0.08);T(bub,'42/60','Label/Button','accent/amber',{fill:false});bub.x=16;bub.y=150;
const rail=figma.createAutoLayout('VERTICAL',{itemSpacing:22});rail.fills=[];rail.counterAxisAlignItems='CENTER';f.appendChild(rail);rail.layoutPositioning='ABSOLUTE';rail.x=306;rail.y=430;for(const p of ['<path d="M12 21s-8-5-8-11a5 5 0 0 1 8-3 5 5 0 0 1 8 3c0 6-8 11-8 11z"/>','<path d="M21 12a8 8 0 0 1-12 7l-5 1 1-4a8 8 0 1 1 16-4z"/>','<path d="m22 3-9 18-2-8-8-2z"/>'])ICON(rail,p,'#FFFFFF',28);
SP(f);T(f,'@creator · original audio','Label/Button','text/primary');T(f,'This reel is part of your 42nd today…','Body/S','text/secondary');out.push(f.id);}
// X3 Reel recall
{const f=SCREEN('X3 · Reel recall quiz (overlay)',2,{stars:true});const top=AL(f,'HORIZONTAL',{gap:12});top.counterAxisAlignItems='CENTER';PIP(top,'Happy',0.16);const q=T(top,'Pop quiz! What was your 3rd-last reel about?','Heading/H2','text/primary');hl(q,'3rd-last reel','accent/amber');
T(f,'You watched 38 reels in the last hour.','Body/M','text/secondary');for(const [l,sel] of [['A cooking hack',0],['A dance trend',0],['Cricket highlights',0],["I honestly don't remember",1]])OPT(f,l,sel);
const card=AL(f,'VERTICAL',{fill:'accent/amber-tint',r:18,pad:14,gap:4});T(card,"93% of people can't remember either.",'Label/Button','accent/amber');T(card,"That's why Pip is here 💛",'Body/S','text/secondary');SP(f);BTN(f,'Take a 5-min break');BTN(f,'Keep scrolling','Ghost');out.push(f.id);}
// X4 Pip stopped
{const f=SCREEN('X4 · Pip stopped counting',3);f.counterAxisAlignItems='CENTER';SP(f);PIP(f,'Dizzy',0.42);T(f,'Pip stopped counting 😵','Heading/H1','text/primary',{align:'CENTER'});T(f,"Your phone turned off Pip's Accessibility to save battery. This happens a lot on Vivo & Xiaomi.",'Body/M','text/secondary',{align:'CENTER'});
const st=AL(f,'VERTICAL',{fill:'bg/card',r:20,pad:16,gap:12});for(const [k,ok] of [['Accessibility',0],['Battery: no restrictions',0],['Display over apps',1]]){const r=AL(st,'HORIZONTAL');r.primaryAxisAlignItems='SPACE_BETWEEN';T(r,k,'Body/M','text/primary',{fill:false});T(r,ok?'✓ OK':'✕ Off','Label/Button',ok?'success/mint':'danger/coral',{fill:false});}
SP(f);BTN(f,'Fix in 30 seconds');T(f,"We'll guide you step by step",'Label/Caption','text/muted',{align:'CENTER'});out.push(f.id);}
// X5 Widgets on home screen
{const f=SCREEN('X5 · Home-screen widgets',4,{fills:[{type:'GRADIENT_LINEAR',gradientTransform:[[0.3,1,0],[-1,0.3,0.6]],gradientStops:[{position:0,color:{r:0.2,g:0.16,b:0.28,a:1}},{position:1,color:{r:0.07,g:0.06,b:0.1,a:1}}]}],gap:16});
T(f,'Widgets','Label/Caption','text/secondary');const row=AL(f,'HORIZONTAL',{gap:16});
const w1=AL(row,'VERTICAL',{fill:'bg/raised',r:28,pad:14,gap:2,center:true,fillW:false});w1.resize(152,152);w1.primaryAxisSizingMode='FIXED';w1.counterAxisSizingMode='FIXED';w1.primaryAxisAlignItems='CENTER';w1.name='Widget 2×2 · counter';PIP(w1,'Happy',0.17);T(w1,'42/60','Heading/H2','accent/amber',{fill:false});T(w1,'reels today','Label/Caption','text/muted',{fill:false});
const w2=AL(row,'VERTICAL',{fill:'accent/amber-tint',r:28,pad:14,gap:4,center:true,fillW:false});w2.resize(152,152);w2.primaryAxisSizingMode='FIXED';w2.counterAxisSizingMode='FIXED';w2.primaryAxisAlignItems='CENTER';w2.name='Widget 2×2 · buddy';PIP(w2,'Proud',0.2);T(w2,'🔥 12 days','Label/Button','accent/amber',{fill:false});
const w3=AL(f,'VERTICAL',{fill:'bg/raised',r:28,pad:16,gap:10});w3.name='Widget 4×2 · week';const h=AL(w3,'HORIZONTAL');h.primaryAxisAlignItems='SPACE_BETWEEN';h.counterAxisAlignItems='CENTER';const hc=AL(h,'VERTICAL',{gap:0,fillW:false});T(hc,'This week','Label/Caption','text/muted',{fill:false});T(hc,'412 reels','Heading/H2','text/primary',{fill:false});T(h,'▼ 23%','Label/Button','success/mint',{fill:false});
let svg='';[72,58,64,41,55,88,34].forEach((v,i)=>{const hh=v*0.8;svg+=`<rect x="${i*42+4}" y="${72-hh}" width="26" height="${hh}" rx="7" fill="${v>60?'#FF5A5F':i===6?'#FFB45E':'#40382F'}"/>`;});w3.appendChild(figma.createNodeFromSvg(`<svg width="292" height="72" viewBox="0 0 292 72" xmlns="http://www.w3.org/2000/svg">${svg}</svg>`));
SP(f);const dock=AL(f,'HORIZONTAL',{gap:0});dock.primaryAxisAlignItems='SPACE_BETWEEN';for(let i=0;i<4;i++){const d=figma.createRectangle();d.resize(56,56);d.cornerRadius=16;d.fills=[{type:'SOLID',color:{r:1,g:1,b:1},opacity:0.12}];dock.appendChild(d);}out.push(f.id);}
return out;
