import test from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';

const read = path => readFileSync(new URL('../'+path,import.meta.url),'utf8');
const main = read('src/main.js');
const css = read('src/rivo-visual-polish-04596.css');
const row = main.split('function renderSavedFileRow(item,index)')[1]?.split('function recentDocuments(')[0] || '';

test('Visual hotfix is the last CSS layer; existing JavaScript handlers remain unmodified',()=>{
 const theme = "import './rivo-centered-header-04593.css'";
 const fix = "import './rivo-visual-polish-04596.css'";
 assert.ok(main.includes(theme) && main.includes(fix));
 assert.ok(main.indexOf(fix)>main.indexOf(theme));
 assert.match(main,/function renderSavedFileRow\(item,index\)/);
});

test('RivoScan version and Android publishing identity are NOT changed',()=>{
 assert.match(read('rivoscan-version.properties'),/^versionCode=211$/m);
 assert.match(read('rivoscan-version.properties'),/^versionName=0\.45\.96$/m);
 assert.equal(JSON.parse(read('package.json')).version,'0.45.96');
 assert.match(read('src/rivo-native-ad-geometry.js'),/AD_WIDTH=320,AD_HEIGHT=50/);
});

test('All original single-file controls and event hooks stay in the same order',()=>{
 const actions=['data-doc-external','data-doc-shield','data-doc-edges','data-doc-share','data-doc-rename','data-doc-delete'];
 let last=-1;
 for(const key of actions){const index=row.indexOf(key);assert.ok(index>last,'missing or reordered '+key);last=index;}
 assert.match(row,/bulkUI\.checkbox\(item,index\)/);
 assert.match(row,/data-thumb-uri/);
 assert.match(css,/\.rivo-file-quick-actions/);
});

test('Long words do not break arbitrarily, quick actions keep accessible targets, and settings select remains visible',()=>{
 assert.match(css,/grid-template-columns:repeat\(2,minmax\(0,1fr\)\)!important/);
 assert.match(css,/word-break:normal!important/);
 assert.match(css,/overflow-wrap:break-word!important/);
 assert.match(css,/grid-template-columns:repeat\(3,40px\)!important/);
 assert.match(css,/min-height:40px!important/);
 assert.match(css,/\.settings-row\.settings-lang>#language/);
 assert.match(css,/min-height:44px!important/);
});

test('Modal restoration is narrow: no modification to native advertisement geometry or camera behavior',()=>{
 assert.match(css,/\.rivo-code-overlay:not\(\.rivo-live-overlay\):has\(\.rivo-shared-preview-dialog\)/);
 assert.doesNotMatch(css,/\.rivo-ad-banner-slot|\.rivo-ad-banner-frame|banner-bottom|AdMob|\.rivo-camera-fab/);
});
