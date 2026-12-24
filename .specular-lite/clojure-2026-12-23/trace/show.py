# show.py DATA.tla EPISODE FROM TO: the events of one episode in time order (start, end, thread, kind, ref, value, point/size)
import re, sys
l = [x for x in open(sys.argv[1]).read().split('\n') if x.startswith('Ep%s ' % sys.argv[2])][0]; p, e = l.split(', evs |-> '); print(p)
a = sorted((int(x[4]), int(x[5]), i + 1) + tuple(x[:4]) for i, t in enumerate(re.split(r'>>,<<', e)) for x in re.findall(r'E\("(\w+)",(-?\d+),(-?\d+),(-?\d+),(\d+),(\d+)\)', t))
for x in a:
    if int(sys.argv[3]) <= x[0] <= int(sys.argv[4]): print('  ', *x)
