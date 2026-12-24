# rejected.py DATA.tla OUT.txt [how many]: for each rejected episode the first event of each thread that the model cannot take, and what was around it
import re, sys
D = open(sys.argv[1]).read().split('\n'); o = open(sys.argv[2]).read()
print(re.findall(r'<<"episodes".*?>>', o))
rej = re.findall(r'"rejected",\s*(\d+),\s*"consumed",\s*<<\s*(\d+),\s*<<([^>]*)>>,\s*<<([^>]*)>>,\s*<<([^>]*)>>', o)
kinds = {}
for n, c, i, k, pc in rej:
    l = [x for x in D if x.startswith('Ep%s ' % n)][0]; e = l.split(', evs |-> ')[1]
    ths = [re.findall(r'E\("(\w+)",(-?\d+),(-?\d+),(-?\d+),(\d+),(\d+)\)', t) for t in re.split(r'>>,<<', e)]
    idx = [int(x) for x in i.split(',')]
    nxt = [(int(t[j-1][4]), int(t[j-1][5]), u + 1) + t[j-1][:4] for u, (t, j) in enumerate(zip(ths, idx)) if j <= len(t)]
    # the threads whose next event had to come now
    ready = [x for x in nxt if all(y is x or y[1] > x[0] for y in nxt)]
    pcs = [x.strip(' "\n') for x in pc.split(',')]
    key = ' / '.join(sorted('%s at %s' % (x[3], pcs[x[2]-1]) for x in ready)); kinds.setdefault(key, []).append((n, ready))
for key, v in sorted(kinds.items(), key=lambda x: -len(x[1])): print(len(v), key, 'e.g. episode', v[0])
