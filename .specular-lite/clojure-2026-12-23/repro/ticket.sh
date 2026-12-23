#!/bin/sh
# read-only: print one public CLJ ticket with its comments
curl -s -m 30 "https://clojure.atlassian.net/rest/api/2/issue/$1?fields=summary,description,comment,status,resolution" | python3 -I -c '
import json,sys
d=json.load(sys.stdin); f=d["fields"]
print("#",d["key"],f["summary"],"|",f["status"]["name"],(f.get("resolution") or {}).get("name"))
print((f.get("description") or "")[:int(sys.argv[1])])
for c in f["comment"]["comments"]: print("--",c["author"].get("displayName"),c["created"][:10],":",c["body"][:900])' "${2:-3500}"
