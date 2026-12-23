#!/bin/sh
# read-only search of ask.clojure.org
curl -s -m 30 -G 'https://ask.clojure.org/index.php/search' --data-urlencode "q=$1" | python3 -I -c '
import sys,re,html
t=sys.stdin.read()
r=re.findall(r"<div class=\"qa-q-item-title\">\s*<a href=\"([^\"]+)\"[^>]*>(.*?)</a>",t,re.S)
print(len(r),"results") 
for u,x in r: print(" ",u.replace("..","").replace("./","")[:90],"|",html.unescape(re.sub("<[^>]+>","",x)).strip()[:110])'
