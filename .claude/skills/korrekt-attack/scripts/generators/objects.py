"""Random programs about owning and borrowing, each one in Kotlin (with korrekt's markers) and in Rust."""
import random
PRELUDE = '''package bank.core
import korrekt.*

class A(var n: Int) {
    @Borrow fun mlook(): Int = n
    @Exclusive fun mchg(v: Int): Int { val o = n; n = v; return o }
    @Unique fun mkeep(): A { n = 41; return this }
    @Exclusive fun maddFrom(@Borrow o: A): Int { n = o.n; return 5 }
    @Borrow fun mreadThen(@Exclusive o: A): Int { o.n = n; return 6 }
    @Unique fun mtakeAnd(@Borrow o: A): Int { n = 9; return o.n }
    @Borrow fun mandTake(@Unique o: A): Int { o.n = 9; return n }
}
class B(var x: A, var y: A, var k: Int) {
    @Borrow fun mlook(): Int = comb(x.n, y.n, k)
    @Exclusive fun mchg(v: Int): Int { val o = x.n; x.n = v; k = 3; return o }
    @Exclusive fun mrepl(v: Int): Int { x = A(v); return 2 }
    @Unique fun mkeep(): B { k = 42; return this }
    @Exclusive fun mwithA(@Borrow o: A): Int { x.n = o.n; return 7 }
    @Exclusive fun msetX(@Unique o: A): Int { x = o; return 8 }
}
class C(var p: B, var q: A) {
    @Borrow fun mlook(): Int = comb(p.mlook(), q.n, 1)
    @Exclusive fun mchg(v: Int): Int { q.n = v; p.x.n = v; return 4 }
    @Unique fun mkeep(): C { q.n = 43; return this }
}
fun lim(i: Int): Int = i % 1000
fun comb(a: Int, b: Int, c: Int): Int = ((lim(a) * 7 + lim(b)) * 7 + lim(c)) % 10007
fun lookA(@Borrow a: A): Int = a.mlook()
fun lookB(@Borrow a: B): Int = a.mlook()
fun lookC(@Borrow a: C): Int = a.mlook()
fun chgA(@Exclusive a: A, v: Int): Int = a.mchg(v)
fun chgB(@Exclusive a: B, v: Int): Int = a.mchg(v)
fun chgC(@Exclusive a: C, v: Int): Int = a.mchg(v)
fun repl(@Exclusive a: B, v: Int): Int = a.mrepl(v)
fun keepA(@Unique a: A): A = a.mkeep()
fun keepB(@Unique a: B): B = a.mkeep()
fun keepC(@Unique a: C): C = a.mkeep()
fun addFrom(@Exclusive a: A, @Borrow o: A): Int = a.maddFrom(@Borrow o)
fun readThen(@Borrow a: A, @Exclusive o: A): Int = a.mreadThen(@Exclusive o)
fun takeAnd(@Unique a: A, @Borrow o: A): Int = a.mtakeAnd(@Borrow o)
fun andTake(@Borrow a: A, @Unique o: A): Int = a.mandTake(o)
fun withA(@Exclusive a: B, @Borrow o: A): Int = a.mwithA(@Borrow o)
fun setX(@Exclusive a: B, @Unique o: A): Int = a.msetX(o)
fun mkA(v: Int): A = A(lim(v))
fun mkB(v: Int, w: Int): B = B(A(lim(v)), A(lim(w)), 5)
fun mkC(v: Int, w: Int): C = C(mkB(v, w), A(6))
'''
RUST = '''#![allow(warnings)]
pub struct A { pub n: i32 }
pub struct B { pub x: A, pub y: A, pub k: i32 }
pub struct C { pub p: B, pub q: A }
impl A {
    fn look(&self) -> i32 { self.n }
    fn chg(&mut self, v: i32) -> i32 { self.n = v; 1 }
    fn keep(self) -> A { self }
    fn addFrom(&mut self, o: &A) -> i32 { 5 }
    fn readThen(&self, o: &mut A) -> i32 { 6 }
    fn takeAnd(self, o: &A) -> i32 { 1 }
    fn andTake(&self, o: A) -> i32 { 1 }
}
impl B {
    fn look(&self) -> i32 { self.k }
    fn chg(&mut self, v: i32) -> i32 { 1 }
    fn repl(&mut self, v: i32) -> i32 { 2 }
    fn keep(self) -> B { self }
    fn withA(&mut self, o: &A) -> i32 { 7 }
    fn setX(&mut self, o: A) -> i32 { 8 }
}
impl C {
    fn look(&self) -> i32 { 1 }
    fn chg(&mut self, v: i32) -> i32 { 1 }
    fn keep(self) -> C { self }
}
fn comb(a: i32, b: i32, c: i32) -> i32 { a }
fn mkA(v: i32) -> A { A { n: v } }
fn mkB(v: i32, w: i32) -> B { B { x: A { n: v }, y: A { n: w }, k: 5 } }
fn mkC(v: i32, w: i32) -> C { C { p: mkB(v, w), q: A { n: 6 } } }
'''
F = {'A': [], 'B': [('x', 'A'), ('y', 'A')], 'C': [('p', 'B'), ('q', 'A')]}
# name: type of `this`, its mode, other parameter's type and mode, takes an int
CALLS = [('look', 'A', 'b', None, None, 0), ('look', 'B', 'b', None, None, 0), ('look', 'C', 'b', None, None, 0), ('chg', 'A', 'x', None, None, 1), ('chg', 'B', 'x', None, None, 1), ('chg', 'C', 'x', None, None, 1),
         ('repl', 'B', 'x', None, None, 1), ('addFrom', 'A', 'x', 'A', 'b', 0), ('readThen', 'A', 'b', 'A', 'x', 0), ('takeAnd', 'A', 'o', 'A', 'b', 0), ('andTake', 'A', 'b', 'A', 'o', 0), ('withA', 'B', 'x', 'A', 'b', 0), ('setX', 'B', 'x', 'A', 'o', 0)]
MARK = {'b': '@Borrow ', 'x': '@Exclusive ', 'o': ''}
class Gen:
    def __init__(s, seed):
        s.r = random.Random(seed); s.rust = {}
        s.nest = .25 * (seed % 3)  # how often there is code inside of an expression: not at all, sometimes, often
    def paths(s, T, only=None):
        """all places of type T: (variable, path)"""
        out = []
        def go(v, t, path):
            if t == T: out.append((v, path))
            for f, u in F[t]: go(v, u, path + [f])
        for v in s.scope:
            if only is None or v[2] in only: go(v, v[1], [])
        return out
    def place(s, T, only=None):
        ps = s.paths(T, only)
        if not ps: return None
        recent = [p for p in ps if p[0] in s.scope[-3:]]
        return s.r.choice(recent if recent and s.r.random() < .5 else ps)
    def k(s, p): return '.'.join([p[0][0]] + p[1])
    def whole(s, p): return '*' + p[0][0] if not p[1] and p[0][2] != 'o' else s.k(p) # the object itself in Rust
    def ref(s, p, m): return ('&mut ' if m == 'x' else '&' if m == 'b' else '') + s.whole(p)
    def new(s, T): e = f'mk{T}({s.r.randint(1, 9)}{"" if T == "A" else ", x"})'; return e, e
    def int_(s):
        if s.deep < 2 and s.r.random() < s.nest:
            # code inside of an expression
            s.deep += 1; keep = len(s.scope); b = []
            for _ in range(s.r.randint(1, 2)): b += s.stmt('', 0, False)
            v = s.int_(); del s.scope[keep:]; s.deep -= 1; c = s.r.choice(['c0', 'c1']); w = s.r.randint(1, 9)
            return 'if (' + c + ') { ' + '; '.join(a for a, _ in b) + f'; {v[0]} }} else {w}', 'if ' + c + ' { ' + ' '.join(a for _, a in b) + f' {v[1]} }} else {{ {w} }}'
        o = [str(s.r.randint(1, 30)), 'x', 'y']; a = s.place('A')
        if a: o += [s.k(a) + '.n'] * 2
        e = s.r.choice(o); return e, e
    def give(s, T):
        """an object to hand over"""
        q = s.r.random(); p = s.place(T, 'o' if s.r.random() < .8 else None) if q < .7 else None
        if q > .93 and s.place(T): a, b = s.place(T), s.place(T); return f'if (c0) {s.k(a)} else {s.k(b)}', f'if c0 {{ {s.whole(a)} }} else {{ {s.whole(b)} }}'
        if p is None:
            if q > .85 and s.place(T): p = s.place(T); return f'keep{T}({s.k(p)})', f'{s.k(p)}.keep()'
            return s.new(T)
        return s.k(p), s.whole(p)
    def call(s):
        n, T, m, U, mu, i = s.r.choice(CALLS); p = s.place(T, {'x': 'ox'}.get(m) if s.r.random() < .85 else None)
        if p is None: return s.int_()
        ka = []; ra = []
        if U:
            q = s.place(U, {'x': 'ox', 'o': 'o'}.get(mu) if s.r.random() < .85 else None)
            if q is None: return s.int_()
            ka.append(MARK[mu] + s.k(q)); ra.append(s.ref(q, mu))
        if i:
            e = s.int_() if s.r.random() < .85 else s.call(); ka.append(e[0]); ra.append(e[1])
        if s.r.random() < .5: kt = f'{s.k(p)}.m{n}({", ".join(ka)})'
        else: kt = f'{n + T if n in ("look", "chg") else n}({", ".join([MARK[m] + s.k(p)] + ka)})'
        return kt, f'{s.k(p)}.{n}({", ".join(ra)})'
    def fresh(s, p): s.n += 1; return f'{p}{s.n}'
    def stmt(s, ind, depth, loop):
        r = s.r; o = []
        def use(): e = s.int_() if r.random() < .5 else s.call(); return [(f'h = comb(h, {e[0]}, 1)', f'h = comb(h, {e[1]}, 1);')]
        o += [use] * 6
        def own():
            T = r.choice('AABBC'); e = s.give(T); v = s.fresh(T.lower()); var = r.random() < .5; s.scope.append((v, T, 'o', var)); return [(f'{"var" if var else "val"} {v}: {T} = {e[0]}', f'let mut {v}: {T} = {e[1]};')]
        o += [own] * 2
        def bor():
            T = r.choice('AAABBC'); p = s.place(T)
            if p is None: return use()
            var = r.random() < .5; q = s.place(T) if r.random() < .2 else None; v = s.fresh(T.lower())
            e = (s.k(p), s.ref(p, 'b')) if q is None else (f'if (c1) {s.k(p)} else {s.k(q)}', f'if c1 {{ {s.ref(p, "b")} }} else {{ {s.ref(q, "b")} }}')
            s.scope.append((v, T, 'b', var)); return [(f'@Borrow {"var" if var else "val"} {v}: {T} = {e[0]}', f'let mut {v}: &{T} = {e[1]};')]
        o += [bor] * 4
        def exc():
            T = r.choice('AABBC'); p = s.place(T, 'ox' if r.random() < .9 else None)
            if p is None: return use()
            v = s.fresh(T.lower()); s.scope.append((v, T, 'x', False)); return [(f'@Exclusive val {v}: {T} = {s.k(p)}', f'let mut {v}: &mut {T} = {s.ref(p, "x")};')]
        o += [exc] * 4
        def again():
            vs = [v for v in s.scope if v[3]]
            if not vs: return use()
            v = r.choice(vs)
            if v[2] == 'o': e = s.give(v[1]); return [(f'{v[0]} = {e[0]}', f'{v[0]} = {e[1]};')]
            p = s.place(v[1]); return [(f'{v[0]} = {s.k(p)}', f'{v[0]} = {s.ref(p, "b")};')]
        o += [again] * 3
        def seti():
            p = s.place('A', 'ox' if r.random() < .92 else None)
            if p is None: return use()
            e = s.int_(); return [(f'{s.k(p)}.n = {e[0]}', f'{s.k(p)}.n = {e[1]};')]
        o += [seti] * 4
        def seto():
            T = r.choice('BBC'); p = s.place(T, 'ox' if r.random() < .92 else None)
            if p is None: return use()
            f, U = r.choice(F[T]); e = s.give(U); return [(f'{s.k(p)}.{f} = {e[0]}', f'{s.k(p)}.{f} = {e[1]};')]
        o += [seto] * 3
        def block(n, loop):
            keep = len(s.scope); out = []
            for _ in range(n): out += s.stmt('', depth - 1, loop)
            del s.scope[keep:]; return out
        ind4 = lambda b: [('    ' + a, '    ' + c) for a, c in b]
        if depth > 0:
            def iff():
                c = r.choice(['c0', 'c1']); b = block(r.randint(1, 3), loop)
                if r.random() < .3: b += [r.choice([('return h', 'return h;')] + [('break', 'break;'), ('continue', 'continue;')] * 2 * loop)]
                out = [(f'if ({c}) {{', f'if {c} {{')] + ind4(b)
                if r.random() < .4: out += [('} else {', '} else {')] + ind4(block(r.randint(1, 2), loop))
                return out + [('}', '}')]
            def whi():
                i = s.fresh('i'); b = block(r.randint(1, 4), True)
                return [(f'var {i} = 0', f'let mut {i} = 0;'), (f'while ({i} < 2) {{', f'while {i} < 2 {{'), (f'    decreases {{ 2 - {i} }}', ''), (f'    {i}++', f'    {i} += 1;')] + ind4(b) + [('}', '}')]
            o += [iff] * 4 + [whi] * 2
        return r.choice(o)()
    def function(s, k):
        s.scope = []; s.n = 0; s.deep = 0; ps = []; rs = []; wrap = []; args = []; tail = 'r'
        for i in range(s.r.randint(1, 3)):
            T = s.r.choice('AABBC'); m = s.r.choice('xxxoob'); v = f'p{i}'; s.scope.append((v, T, m, False))
            ps.append(f'{ {"x": "@Exclusive ", "o": "@Unique ", "b": "@Borrow "}[m]}{v}: {T}'); rs.append(f'mut {v}: { {"x": "&mut ", "o": "", "b": "&"}[m]}{T}')
            mk = f'mk{T}({s.r.choice(["x", "y", "3"])}{"" if T == "A" else ", y"})'
            if m == 'o': args.append(mk)
            else: wrap.append(f'    val o{i} = {mk}'); args.append(f'{MARK[m]}o{i}'); tail = f'comb({tail}, look{T}(@Borrow o{i}), 1)'
        body = []
        for _ in range(s.r.randint(2, 7)): body += s.stmt('', 1 if s.r.random() < .6 else 2, False)
        s.rust[k] = [f'fn f{k}({", ".join(rs)}, x: i32, y: i32) -> i32 {{', '    let mut h = 1; let c0 = x > 3; let c1 = y > 2;'] + ['    ' + b for _, b in body] + ['    return h;', '}']
        return [f'fun f{k}({", ".join(ps)}, x: Int, y: Int): Int {{', '    var h = 1; val c0 = x > 3; val c1 = y > 2'] + ['    ' + a for a, _ in body] + ['    return h', '}',
                f'fun w{k}(x: Int, y: Int): Int {{'] + wrap + [f'    val r = f{k}({", ".join(args)}, x, y)', f'    return {tail}', '}']
