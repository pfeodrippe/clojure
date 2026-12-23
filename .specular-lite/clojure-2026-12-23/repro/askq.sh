#!/bin/sh
# read-only: print text of one ask.clojure.org question
curl -s -m 30 "https://ask.clojure.org/index.php/$1" | python3 -I -c '
import sys,re,html
t=sys.stdin.read()
for x in re.findall(r"<div class=\"(?:entry-content|qa-[qac]-(?:view|item)-content[^\"]*)\"[^>]*>(.*?)</div>",t,re.S): 
    s=html.unescape(re.sub("<[^>]+>","",x)).strip()
    if s: print("----",s[:3000])'
