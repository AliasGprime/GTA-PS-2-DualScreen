"""
Minimal MIPS R5900 (PS2 EE) analysis helpers for GTA San Andreas PS2 (SLUS_209.46 v1.03).

No external dependencies. Loads the ELF, decodes the common instructions and builds
cross-references to absolute addresses formed with lui + (addiu|ori|load|store), and
to $gp-relative addresses once the program's $gp is known.

    python -I mips.py <elf> xref <hexaddr>       who references this address
    python -I mips.py <elf> dis <hexaddr> [n]      disassemble n instructions
    python -I mips.py <elf> callers <hexaddr>      jal sites calling this function
    python -I mips.py <elf> func <hexaddr>         disassemble the function containing addr
"""
import os
import pickle
import struct
import sys

REGS = ['zero', 'at', 'v0', 'v1', 'a0', 'a1', 'a2', 'a3', 't0', 't1', 't2', 't3', 't4', 't5', 't6', 't7',
        's0', 's1', 's2', 's3', 's4', 's5', 's6', 's7', 't8', 't9', 'k0', 'k1', 'gp', 'sp', 'fp', 'ra']

LOADS = {0x20: 'lb', 0x21: 'lh', 0x23: 'lw', 0x24: 'lbu', 0x25: 'lhu', 0x37: 'ld', 0x1e: 'lq', 0x31: 'lwc1',
         0x27: 'lwu', 0x1a: 'ldl', 0x1b: 'ldr', 0x22: 'lwl', 0x26: 'lwr', 0x36: 'lqc2'}
STORES = {0x28: 'sb', 0x29: 'sh', 0x2b: 'sw', 0x3f: 'sd', 0x1f: 'sq', 0x39: 'swc1', 0x2c: 'sdl', 0x2d: 'sdr',
          0x2a: 'swl', 0x2e: 'swr', 0x3e: 'sqc2'}


def s16(v):
    return v - 0x10000 if v & 0x8000 else v


class Elf:
    def __init__(self, path):
        self.path = path
        self.data = open(path, 'rb').read()
        d = self.data
        phoff, = struct.unpack_from('<I', d, 28)
        phentsize, phnum = struct.unpack_from('<HH', d, 42)
        self.segs = []
        for i in range(phnum):
            p = struct.unpack_from('<IIIIIIII', d, phoff + i * phentsize)
            if p[0] == 1 and p[4]:
                self.segs.append((p[2], p[1], p[4]))  # vaddr, offset, filesz
        self.text_start = self.segs[0][0]
        self.text_end = self.segs[0][0] + self.segs[0][2]
        self.gp = None

    def word(self, addr):
        for va, off, size in self.segs:
            if va <= addr < va + size:
                return struct.unpack_from('<I', self.data, off + addr - va)[0]
        return None

    def bytes_at(self, addr, n):
        for va, off, size in self.segs:
            if va <= addr < va + size:
                return self.data[off + addr - va:off + addr - va + n]
        return None

    def cstr(self, addr):
        b = self.bytes_at(addr, 200)
        if not b:
            return None
        return b.split(b'\0', 1)[0].decode('latin-1')


def decode(pc, w):
    """Returns (text, info) where info has keys used by the scanners."""
    op = w >> 26
    rs = (w >> 21) & 31
    rt = (w >> 16) & 31
    rd = (w >> 11) & 31
    sa = (w >> 6) & 31
    fn = w & 63
    imm = w & 0xffff
    simm = s16(imm)
    info = {'op': op, 'rs': rs, 'rt': rt, 'rd': rd, 'imm': imm, 'simm': simm}
    if w == 0:
        return 'nop', info
    if op == 0:
        if fn == 0x08:
            info['jr'] = rs
            return 'jr %s' % REGS[rs], info
        if fn == 0x09:
            info['writes'] = rd
            return 'jalr %s' % REGS[rs], info
        names = {0x21: 'addu', 0x2d: 'daddu', 0x23: 'subu', 0x24: 'and', 0x25: 'or', 0x26: 'xor', 0x27: 'nor',
                 0x2a: 'slt', 0x2b: 'sltu', 0x20: 'add', 0x2f: 'dsubu', 0x0a: 'movz', 0x0b: 'movn'}
        if fn in names:
            info['writes'] = rd
            if fn in (0x21, 0x2d, 0x25) and rt == 0:
                info['move'] = (rd, rs)
                return 'move %s, %s' % (REGS[rd], REGS[rs]), info
            return '%s %s, %s, %s' % (names[fn], REGS[rd], REGS[rs], REGS[rt]), info
        shifts = {0x00: 'sll', 0x02: 'srl', 0x03: 'sra', 0x38: 'dsll', 0x3a: 'dsrl', 0x3b: 'dsra', 0x3c: 'dsll32',
                  0x3e: 'dsrl32', 0x3f: 'dsra32'}
        if fn in shifts:
            info['writes'] = rd
            return '%s %s, %s, %d' % (shifts[fn], REGS[rd], REGS[rt], sa), info
        if fn in (0x18, 0x19, 0x1a, 0x1b):
            return ['mult', 'multu', 'div', 'divu'][fn - 0x18] + ' %s, %s' % (REGS[rs], REGS[rt]), info
        if fn in (0x10, 0x12):
            info['writes'] = rd
            return ['mfhi', '', 'mflo'][fn - 0x10] + ' ' + REGS[rd], info
        return 'special.%02x' % fn, info
    if op == 0x02 or op == 0x03:
        target = (pc & 0xf0000000) | ((w & 0x3ffffff) << 2)
        info['target'] = target
        if op == 3:
            info['call'] = target
        return ('jal' if op == 3 else 'j') + ' %08x' % target, info
    if op in (0x04, 0x05, 0x14, 0x15):
        t = pc + 4 + (simm << 2)
        info['branch'] = t
        n = {0x04: 'beq', 0x05: 'bne', 0x14: 'beql', 0x15: 'bnel'}[op]
        return '%s %s, %s, %08x' % (n, REGS[rs], REGS[rt], t), info
    if op in (0x06, 0x07, 0x16, 0x17):
        t = pc + 4 + (simm << 2)
        info['branch'] = t
        n = {0x06: 'blez', 0x07: 'bgtz', 0x16: 'blezl', 0x17: 'bgtzl'}[op]
        return '%s %s, %08x' % (n, REGS[rs], t), info
    if op == 0x01:
        t = pc + 4 + (simm << 2)
        info['branch'] = t
        n = {0: 'bltz', 1: 'bgez', 2: 'bltzl', 3: 'bgezl', 0x11: 'bgezal'}.get(rt, 'regimm.%x' % rt)
        return '%s %s, %08x' % (n, REGS[rs], t), info
    if op == 0x0f:
        info['writes'] = rt
        info['lui'] = (rt, imm << 16)
        return 'lui %s, 0x%04x' % (REGS[rt], imm), info
    if op in (0x09, 0x19, 0x08, 0x18):
        info['writes'] = rt
        info['addi'] = (rt, rs, simm)
        n = {0x09: 'addiu', 0x19: 'daddiu', 0x08: 'addi', 0x18: 'daddi'}[op]
        return '%s %s, %s, %d' % (n, REGS[rt], REGS[rs], simm), info
    if op == 0x0d:
        info['writes'] = rt
        info['ori'] = (rt, rs, imm)
        return 'ori %s, %s, 0x%x' % (REGS[rt], REGS[rs], imm), info
    if op in (0x0c, 0x0e, 0x0a, 0x0b):
        info['writes'] = rt
        n = {0x0c: 'andi', 0x0e: 'xori', 0x0a: 'slti', 0x0b: 'sltiu'}[op]
        return '%s %s, %s, %d' % (n, REGS[rt], REGS[rs], simm if op in (0x0a, 0x0b) else imm), info
    if op in LOADS:
        info['mem'] = ('load', LOADS[op], rs, simm)
        if op not in (0x31, 0x36):
            info['writes'] = rt
        reg = ('$f%d' % rt) if op == 0x31 else REGS[rt]
        return '%s %s, %d(%s)' % (LOADS[op], reg, simm, REGS[rs]), info
    if op in STORES:
        info['mem'] = ('store', STORES[op], rs, simm)
        reg = ('$f%d' % rt) if op == 0x39 else REGS[rt]
        return '%s %s, %d(%s)' % (STORES[op], reg, simm, REGS[rs]), info
    if op == 0x11:
        fmt = rs
        if fmt == 0x00:
            return 'mfc1 %s, $f%d' % (REGS[rt], rd), dict(info, writes=rt)
        if fmt == 0x04:
            return 'mtc1 %s, $f%d' % (REGS[rt], rd), info
        if fmt == 0x10:
            fns = {0: 'add.s', 1: 'sub.s', 2: 'mul.s', 3: 'div.s', 4: 'sqrt.s', 5: 'abs.s', 6: 'mov.s', 7: 'neg.s',
                   0x24: 'cvt.w.s', 0x18: 'adda.s', 0x1c: 'madd.s', 0x32: 'c.eq.s', 0x34: 'c.lt.s', 0x36: 'c.le.s'}
            return '%s $f%d, $f%d, $f%d' % (fns.get(fn, 'cop1s.%x' % fn), sa, rd, rt), info
        if fmt == 0x14:
            return 'cvt.s.w $f%d, $f%d' % (sa, rd), info
        if fmt == 0x08:
            t = pc + 4 + (simm << 2)
            info['branch'] = t
            return 'bc1%s %08x' % (['f', 't', 'fl', 'tl'][rt & 3], t), info
        return 'cop1.%x' % fmt, info
    return 'op.%02x' % op, info


class Analysis:
    def __init__(self, elf):
        self.elf = elf
        self.xrefs = {}   # target address -> [(pc, kind)]
        self.calls = {}   # function -> [pc]
        self.funcs = set()

    def find_gp(self):
        e = self.elf
        # the crt0 builds _gp in a register (lui + addiu) and moves it into gp
        regs = {}
        for pc in range(e.text_start, e.text_start + 0x400, 4):
            w = e.word(pc)
            if w is None:
                break
            t, i = decode(pc, w)
            if 'lui' in i:
                regs[i['lui'][0]] = i['lui'][1]
            elif 'addi' in i and i['addi'][1] in regs:
                regs[i['addi'][0]] = (regs[i['addi'][1]] + i['addi'][2]) & 0xffffffff
            elif 'move' in i and i['move'][0] == 28 and i['move'][1] in regs:
                e.gp = regs[i['move'][1]]
                return e.gp
        return None

    def scan(self):
        e = self.elf
        gp = e.gp
        regs = {}
        age = {}
        for pc in range(e.text_start, e.text_end, 4):
            w = e.word(pc)
            t, i = decode(pc, w)
            if 'call' in i:
                self.calls.setdefault(i['call'], []).append(pc)
                self.funcs.add(i['call'])
            # address from a known base register
            base_val = None
            if 'mem' in i:
                kind, name, rs, off = i['mem']
                if rs == 28 and gp is not None:
                    base_val = gp
                elif rs in regs:
                    base_val = regs[rs]
                if base_val is not None:
                    a = (base_val + off) & 0xffffffff
                    self.xrefs.setdefault(a, []).append((pc, name))
            if 'addi' in i:
                rt, rs, v = i['addi']
                src = gp if (rs == 28 and gp is not None and rt != 28) else regs.get(rs)
                if src is not None and rt != 28:
                    a = (src + v) & 0xffffffff
                    self.xrefs.setdefault(a, []).append((pc, 'addr'))
                    regs[rt] = a
                    age[rt] = pc
                    continue
            if 'ori' in i:
                rt, rs, v = i['ori']
                if rs in regs:
                    a = regs[rs] | v
                    self.xrefs.setdefault(a, []).append((pc, 'addr'))
                    regs[rt] = a
                    age[rt] = pc
                    continue
            if 'lui' in i:
                rt, v = i['lui']
                regs[rt] = v
                age[rt] = pc
                continue
            if 'move' in i:
                rd, rs = i['move']
                if rs in regs:
                    regs[rd] = regs[rs]
                    age[rd] = pc
                    continue
            if 'writes' in i:
                regs.pop(i['writes'], None)
            # forget old values (function boundaries are not known)
            if 'jr' in i:
                regs.clear()
            for r in [r for r, p in age.items() if pc - p > 0x100]:
                regs.pop(r, None)
                age.pop(r, None)
        return self

    def func_start(self, addr):
        """The nearest jal target at or below addr, or a guess from the stack frame setup."""
        best = None
        for f in self.funcs:
            if f <= addr and (best is None or f > best):
                best = f
        return best


def load(path):
    cache = path + '.analysis.pickle'
    e = Elf(path)
    a = Analysis(e)
    if os.path.exists(cache) and os.path.getmtime(cache) > os.path.getmtime(__file__):
        with open(cache, 'rb') as f:
            a.xrefs, a.calls, a.funcs, e.gp = pickle.load(f)
        return a
    a.find_gp()
    a.scan()
    with open(cache, 'wb') as f:
        pickle.dump((a.xrefs, a.calls, a.funcs, e.gp), f)
    return a


def dis(a, start, n):
    out = []
    for k in range(n):
        pc = start + 4 * k
        w = a.elf.word(pc)
        if w is None:
            break
        t, i = decode(pc, w)
        note = ''
        if 'mem' in i and i['mem'][2] == 28 and a.elf.gp:
            note = '  ; %08x' % ((a.elf.gp + i['mem'][3]) & 0xffffffff)
        if 'addi' in i and i['addi'][1] == 28 and a.elf.gp:
            note = '  ; %08x' % ((a.elf.gp + i['addi'][2]) & 0xffffffff)
        xs = a.xrefs_from_pc.get(pc) if hasattr(a, 'xrefs_from_pc') else None
        if xs:
            s = a.elf.cstr(xs) if xs >= 0x500000 else None
            note += '  ; -> %08x' % xs + (' "%s"' % s if s and len(s) >= 3 and s.isprintable() else '')
        mark = '>' if pc in a.funcs else ' '
        out.append('%s%08x: %08x  %s%s' % (mark, pc, w, t, note))
    return out


def index_from_pc(a):
    m = {}
    for tgt, lst in a.xrefs.items():
        for pc, k in lst:
            m[pc] = tgt
    a.xrefs_from_pc = m


if __name__ == '__main__':
    a = load(sys.argv[1])
    index_from_pc(a)
    cmd = sys.argv[2]
    if cmd == 'gp':
        print('gp = %08x' % a.elf.gp)
    elif cmd == 'xref':
        for arg in sys.argv[3:]:
            t = int(arg, 16)
            for pc, k in sorted(a.xrefs.get(t, [])):
                print('%08x %-5s func %08x' % (pc, k, a.func_start(pc) or 0))
    elif cmd == 'dis':
        print('\n'.join(dis(a, int(sys.argv[3], 16), int(sys.argv[4]) if len(sys.argv) > 4 else 40)))
    elif cmd == 'callers':
        for pc in sorted(a.calls.get(int(sys.argv[3], 16), [])):
            print('%08x func %08x' % (pc, a.func_start(pc) or 0))
    elif cmd == 'func':
        f = a.func_start(int(sys.argv[3], 16))
        n = int(sys.argv[4]) if len(sys.argv) > 4 else 200
        print('\n'.join(dis(a, f, n)))
