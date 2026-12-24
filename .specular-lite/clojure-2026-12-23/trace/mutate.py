# mutate.py DATA.tla SEED: changes one recorded observation in every episode, to see that the checker notices
import re, sys, random
R = random.Random(int(sys.argv[2])); out = []; n = 0
for l in open(sys.argv[1]).read().split('\n'):
    if re.match(r'Ep\d+ ', l):
        ms = [m for m in re.finditer(r'E\("(get|cwrite|commute|clock|cpoint|begin|conv|take|start|svallock|lock)",(\d+),(-?\d+),(-?\d+),', l)]
        if ms:
            m = R.choice(ms); k, r, v, p = m.group(1), m.group(2), int(m.group(3)), int(m.group(4)); n += 1
            if k in ("cpoint", "begin"): p += 1
            elif k == "conv": p += 1000
            elif k == "take": v = (v + 1) % 3
            elif k in ("start", "svallock", "lock"): v = 1 - v
            else: v += 1
            l = l[:m.start()] + 'E("%s",%s,%d,%d,' % (k, r, v, p) + l[m.end():]
    out.append(l)
open(sys.argv[1], 'w').write('\n'.join(out)); print("changed one event in", n, "episodes")
