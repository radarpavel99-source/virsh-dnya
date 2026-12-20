# Copies web/index.html, bible/, web/img/ and web/lib/ into the Android app, with offline fonts.
import re,os,shutil
ROOT=os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
A=os.path.join(ROOT,'android/app/src/main/assets')
s=open(os.path.join(ROOT,'web/index.html')).read()
s=re.sub(r'<link rel="preconnect"[^>]*>\n<link href="https://fonts.googleapis[^>]*>\n','',s)
ff=[]
for fam,w,file in [("Caveat",600,"caveat"),("Ruslan Display",400,"ruslan-display"),("Unbounded",700,"unbounded"),("Cormorant Garamond",600,"cormorant-garamond"),("Manrope",400,"manrope"),("Manrope",600,"manrope"),("Manrope",700,"manrope")]:
  for sub,rng in [("cyrillic","U+0301,U+0400-045F,U+0490-0491,U+04B0-04B1,U+2116"),("latin","U+0000-00FF,U+0131,U+0152-0153,U+02BB-02BC,U+02C6,U+02DA,U+02DC,U+2000-206F,U+20AC,U+2122,U+2191,U+2193,U+2212,U+2215,U+FEFF,U+FFFD"),("latin-ext","U+0100-02BA,U+02BD-02C5,U+02C7-02CC,U+02CE-02D7,U+02DD-02FF,U+0304,U+0308,U+0329,U+1D00-1DBF,U+1E00-1E9F,U+1EF2-1EFF,U+2020,U+20A0-20AB,U+20AD-20C0,U+2113,U+2C60-2C7F,U+A720-A7FF")]:
    if not os.path.exists(os.path.join(A,'fonts',f"{file}-{sub}-{w}-normal.woff2")): continue
    ff.append(f'@font-face{{font-family:"{fam}";font-weight:{w};font-display:block;src:url(fonts/{file}-{sub}-{w}-normal.woff2) format("woff2");unicode-range:{rng}}}')
s=s.replace('<style>\n','<style>\n'+"\n".join(ff)+'\n',1)
s=s.replace('<meta name="viewport" content="width=device-width,initial-scale=1">','<meta name="viewport" content="width=device-width,initial-scale=1,viewport-fit=cover">')
s=s.replace('header{padding:22px 16px 4px','header{padding:calc(22px + env(safe-area-inset-top)) 16px 4px')
open(os.path.join(A,'index.html'),'w').write(s)
shutil.rmtree(os.path.join(A,'bible'),ignore_errors=True)
shutil.copytree(os.path.join(ROOT,'bible'),os.path.join(A,'bible'))
shutil.copytree(os.path.join(ROOT,'web/img'),os.path.join(A,'img'),dirs_exist_ok=True)
shutil.copytree(os.path.join(ROOT,'web/lib'),os.path.join(A,'lib'),dirs_exist_ok=True)
print('assets ready')
