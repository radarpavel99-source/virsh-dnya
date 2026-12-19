# Copies web/index.html and bible/ into the Android app, with offline fonts and the Android save bridge.
import re,os,shutil
ROOT=os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
A=os.path.join(ROOT,'android/app/src/main/assets')
s=open(os.path.join(ROOT,'web/index.html')).read()
s=re.sub(r'<link rel="preconnect"[^>]*>\n<link href="https://fonts.googleapis[^>]*>\n','',s)
ff=[]
for fam,w,file in [("Cormorant Garamond",600,"cormorant-garamond"),("Manrope",400,"manrope"),("Manrope",600,"manrope"),("Manrope",700,"manrope")]:
  for sub,rng in [("cyrillic","U+0301,U+0400-045F,U+0490-0491,U+04B0-04B1,U+2116"),("latin","U+0000-00FF,U+0131,U+0152-0153,U+02BB-02BC,U+02C6,U+02DA,U+02DC,U+2000-206F,U+20AC,U+2122,U+2191,U+2193,U+2212,U+2215,U+FEFF,U+FFFD"),("latin-ext","U+0100-02BA,U+02BD-02C5,U+02C7-02CC,U+02CE-02D7,U+02DD-02FF,U+0304,U+0308,U+0329,U+1D00-1DBF,U+1E00-1E9F,U+1EF2-1EFF,U+2020,U+20A0-20AB,U+20AD-20C0,U+2113,U+2C60-2C7F,U+A720-A7FF")]:
    ff.append(f'@font-face{{font-family:"{fam}";font-weight:{w};font-display:block;src:url(fonts/{file}-{sub}-{w}-normal.woff2) format("woff2");unicode-range:{rng}}}')
s=s.replace('<style>\n','<style>\n'+"\n".join(ff)+'\n',1)
s=s.replace('<meta name="viewport" content="width=device-width,initial-scale=1">','<meta name="viewport" content="width=device-width,initial-scale=1,viewport-fit=cover">')
s=s.replace('header{padding:20px 16px 6px','header{padding:calc(20px + env(safe-area-inset-top)) 16px 6px')
s=s.replace('let dl=null;\nwindow.claude?.use?.("downloads").then(d=>dl=d).catch(()=>{});',
'''let dl=null;const AB=window.AndroidBridge;if(AB)dl={save:async({filename,data})=>{const b64=await new Promise(r=>{const fr=new FileReader();fr.onload=()=>r(fr.result.split(',')[1]);fr.readAsDataURL(data)});const res=AB.saveVideo(b64,filename,data.type);if(res!=="ok")throw new Error(res)}};
window.claude?.use?.("downloads").then(d=>{if(d)dl=d}).catch(()=>{});''')
s=s.replace('''$("status").textContent="Збережено."}''','''$("status").textContent=AB?"Збережено в Галерею (Movies/BibleVerses). Відкриваю «Поділитися»…":"Збережено.";AB&&AB.shareLast()}''')
s=s.replace('<button id="save" class="main" style="display:none">Зберегти файл</button>','<button id="save" class="main" style="display:none">Зберегти й поділитися в TikTok</button>')
upd='<p class="note" style="text-align:center;padding:0 16px 32px">Версія <span id="appver"></span> · <button id="upd" style="min-height:36px">Перевірити оновлення</button></p>\n<script>{const AB=window.AndroidBridge;if(AB){document.getElementById("appver").textContent=AB.version();document.getElementById("upd").onclick=()=>AB.checkUpdates()}}</script>\n</body>'
assert s.count('</body>')==1
s=s.replace('</body>',upd)
open(os.path.join(A,'index.html'),'w').write(s)
shutil.copytree(os.path.join(ROOT,'bible'),os.path.join(A,'bible'),dirs_exist_ok=True)
print('assets ready')
