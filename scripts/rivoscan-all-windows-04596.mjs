// Reproducible screenshot audit for RivoScan v0.45.96. No fake scan content.
// Runs against this repository's freshly built WebView assets.
import { chromium } from 'playwright';
import {readFile, mkdir, writeFile, stat} from 'node:fs/promises';
import {createHash} from 'node:crypto';
import path from 'node:path';

const pkg=JSON.parse(await readFile(new URL('../package.json',import.meta.url),'utf8'));
if(pkg.version!=='0.45.96') throw Error('Expected v0.45.96, found '+pkg.version);
const BASE=process.env.RIVO_URL||'http://127.0.0.1:4173';
const OUT=process.env.RIVO_SCREEN_OUT||'docs/rivoscan/screenshots/v0.45.96';
const tools=[
  ['scanCode','QR and barcode scanner'],
  ['idcard','ID cards'],
  ['idPhotoMaker','ID photos for print'],
  ['plateScanner','Plate scanner'],
  ['photoTranslation','Translate a photo'],
  ['formulaOcr','Read math formulas'],
  ['ocr','OCR text reader'],
  ['bookScan','Scan book pages'],
  ['convertDocument','Convert documents'],
  ['privacyShield','Privacy shield'],
  ['photoStudio','Enhance or erase photos'],
  ['combineFiles','Combine PDFs and images'],
  ['managePages','Manage pages'],
  ['annotatePdf','Write and sign PDF'],
  ['pdfPrivacy','PDF privacy'],
  ['compress','Compress scans'],
  ['peerTransfer','Direct file transfer'],
  ['shareFiles','Share any file']
];
await mkdir(OUT,{recursive:true});
const records=[],errors=[],hashes=new Map();
const browser=await chromium.launch({headless:true,args:['--no-sandbox']});
const context=await browser.newContext({
 viewport:{width:360,height:640},deviceScaleFactor:3,
 isMobile:true,hasTouch:true,locale:'en-US',colorScheme:'light',reducedMotion:'reduce'
});
await context.addInitScript(version=>{
 localStorage.setItem('rivo-language','en');
 localStorage.setItem('rivo-release-notes-read',version);
},pkg.version);
const page=await context.newPage();
page.on('pageerror',e=>errors.push({kind:'browser',error:e.message}));
const pause=ms=>new Promise(resolve=>setTimeout(resolve,ms));
async function fresh(tab='home'){
 await page.goto(BASE,{waitUntil:'domcontentloaded',timeout:45000});
 await page.locator('.rivo-compact-home').waitFor({state:'visible',timeout:25000});
 await page.waitForTimeout(500);
 if(tab!=='home'){
   const nav=page.locator('[data-tab="'+tab+'"]').first();
   await nav.waitFor({state:'visible',timeout:10000});
   await nav.evaluate(el=>el.click());
   await page.waitForTimeout(500);
 }
}
async function shot(name,where,action){
  await page.waitForTimeout(500);
  await page.evaluate(()=>document.activeElement?.blur?.());
  const file=path.join(OUT,name+'.png');
  const buffer=await page.screenshot({path:file,fullPage:false,animations:'disabled',timeout:20000});
  const size=await stat(file);
  const hash=createHash('sha256').update(buffer).digest('hex');
  const info=await page.evaluate(()=>{
   const visible=(el)=>{const r=el.getBoundingClientRect(),s=getComputedStyle(el);return r.width>1&&r.height>1&&s.visibility!=='hidden'&&s.display!=='none'};
   const overlays=[...document.querySelectorAll('[data-rivo-managed-modal="true"],[role="dialog"],.rivo-code-overlay,.rivo-id-overlay')].filter(visible);
   return {title:document.title,dialogCount:overlays.length,
    visibleButtons:[...document.querySelectorAll('button')].filter(visible).length,
    horizontalOverflow:Math.max(0,document.documentElement.scrollWidth-innerWidth)};
  });
  const dupe=hashes.get(hash)||null;
  if(!dupe) hashes.set(hash,name);
  records.push({name,where,action,filename:name+'.png',bytes:size.size,sha256:hash,duplicateOf:dupe,...info});
  console.log('CAPTURE',name,'bytes',size.size,'visible buttons',info.visibleButtons,'duplicate',dupe||'none');
}
async function attempt(name,action){
 try {await action();return true;}
 catch(e){errors.push({name,error:String(e.message||e).slice(0,500)});console.log('UNREACHABLE',name,String(e.message||e).slice(0,150));return false;}
}
try {
 await fresh();await shot('01-home','bottom navigation','home');
 for(const [idx,tab] of ['documents','scan','tools','me'].entries()){
   if(await attempt(tab,()=>fresh(tab))) await shot(String(idx+2).padStart(2,'0')+'-'+tab,'bottom navigation',tab);
 }
 let i=6;
 for(const [id,label] of tools){
   const name=String(i++).padStart(2,'0')+'-tool-'+id;
   const ok=await attempt(id,async()=>{
     await fresh('tools');
     const trigger=page.locator('[data-hub-action="'+id+'"]').first();
     await trigger.waitFor({state:'attached',timeout:8000});
     await trigger.scrollIntoViewIfNeeded({timeout:9000});
     await trigger.click({timeout:12000});
   });
   if(!ok) continue;
   await shot(name,'Tools',label);
   if(['convertDocument','annotatePdf','pdfPrivacy'].includes(id)){
     const next=page.getByRole('button',{name:/^Continue$/i}).first();
     if(await next.isVisible().catch(()=>false)){
       const success=await attempt(id+' Continue',()=>next.click({timeout:6000}));
       if(success) await shot(name+'-continue','Tools > '+label,'Continue');
     }
   }
 }
 await attempt('Me > Whats New',async()=>{
   await fresh('me');
   await page.getByRole('button',{name:/What.s New/i}).first().click({timeout:9000});
   await shot(String(i++).padStart(2,'0')+'-me-whats-new','Me','What’s New');
 });
 await attempt('Me > Privacy choices',async()=>{
   await fresh('me');
   await page.getByRole('button',{name:/Privacy choices/i}).first().click({timeout:9000});
   await shot(String(i++).padStart(2,'0')+'-me-privacy-choices','Me','Privacy choices');
 });
 for(const [tab,label] of [['pdf','PDF'],['images','Images']]){
   await attempt('Documents '+label,async()=>{
     await fresh('documents');
     await page.getByRole('button',{name:new RegExp('^'+label+'$','i')}).first().click({timeout:9000});
     await shot(String(i++).padStart(2,'0')+'-documents-'+tab,'Documents',label);
   });
 }
}finally{
 await browser.close();
 const manifest={package:'com.ribhlab.rivoscan',version:pkg.version,versionCode:211,
  source:'Repository source build on release/rivoscan-04596-contained-banner',
  rendering:'Chromium showing the actual packaged WebView interface, 360x640 CSS, 3x DPR (1080x1920 PNG)',
  warning:'WebView browser screenshots are not direct Android screenshots. Native camera, system file picker, hardware permissions, AdMob banners and sample-data-dependent screens are not verified by this audit.',
  screenshots:records,errors,generatedAt:new Date().toISOString()};
 await writeFile(path.join(OUT,'manifest.json'),JSON.stringify(manifest,null,2)+'\n');
 console.log('FINAL',JSON.stringify({screenshots:records.length,nonDuplicate:records.filter(x=>!x.duplicateOf).length,failures:errors.length}));
}
if(records.length<20)throw Error('Too few screenshots: '+records.length);
