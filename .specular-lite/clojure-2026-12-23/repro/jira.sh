#!/bin/sh
# read-only search of public CLJ tickets: jira.sh 'text query' [max]
curl -s -m 30 -G 'https://clojure.atlassian.net/rest/api/3/search/jql' --data-urlencode "jql=project = CLJ AND text ~ \"$1\" ORDER BY created DESC" --data-urlencode "maxResults=${2:-25}" --data-urlencode 'fields=summary,status,resolution,created' | python3 -I -c '
import json,sys
d=json.load(sys.stdin)
if "issues" not in d: print(d)
for i in d.get("issues",[]):
    f=i["fields"]; print(i["key"],f["created"][:10],f["status"]["name"],(f.get("resolution") or {}).get("name","-"),"|",f["summary"])'
