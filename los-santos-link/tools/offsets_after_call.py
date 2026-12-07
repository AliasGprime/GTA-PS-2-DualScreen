"""Tally the field offsets read/written through the value a function returns (v0), right after its calls.

    python -I offsets_after_call.py <elf> <func hex> [window]
"""
import collections
import sys

sys.path.insert(0, __file__.rsplit('\\', 1)[0].rsplit('/', 1)[0])
import mips  # noqa: E402

a = mips.load(sys.argv[1])
func = int(sys.argv[2], 16)
window = int(sys.argv[3]) if len(sys.argv) > 3 else 16
tally = collections.Counter()
for site in a.calls.get(func, []):
    held = {2}  # v0 after the delay slot
    pc = site + 8
    for k in range(window):
        w = a.elf.word(pc + 4 * k)
        t, i = mips.decode(pc + 4 * k, w)
        if 'mem' in i and i['mem'][2] in held:
            tally[(i['mem'][1], i['mem'][3])] += 1
        if 'move' in i and i['move'][1] in held:
            held.add(i['move'][0])
            continue
        if 'call' in i or 'jr' in i:
            break
        if 'writes' in i and i['writes'] in held:
            held.discard(i['writes'])
        if not held:
            break
for (name, off), n in sorted(tally.items(), key=lambda x: -x[1])[:50]:
    print('%-5s +0x%03x (%4d)  x%d' % (name, off & 0xffff, off, n))
