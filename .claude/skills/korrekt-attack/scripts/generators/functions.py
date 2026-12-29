"""Random programs with function values: passed, stored, returned, chosen, nullable, nested, with captures. Kotlin only. All numbers stay small."""
import random
PRELUDE='''package bank.core
import korrekt.*
fun lim(x: Int): Int = x % 1000
fun comb(a: Int, b: Int, k: Int): Int = lim(lim(a) * 7 + lim(b) * 3 + k)
data class P(val v: Int, val w: Int)
data class Op(val f: (Int) -> Int, val k: Int)
data class Two(val g: (Int, Int) -> Int, val h: (() -> Int)?)
sealed interface S
data class SF(val f: (Int) -> Int) : S
data class SK(val k: Int) : S
class M(val id: Int, var n: Int, var f: (Int) -> Int) { val start = f(1); var g: () -> Int = { comb(id, 3, 5) } }
fun dbl(x: Int): Int = lim(x) * 2
fun add(x: Int, y: Int): Int = lim(x) + lim(y)
fun mk(v: Int): P = P(v, 3)
fun ap(x: Int, f: (Int) -> Int): Int = f(x)
fun ap2(x: Int, f: (Int) -> Int): Int = f(f(x))
fun both(x: Int, f: (Int) -> Int, g: (Int) -> Int): Int = comb(f(x), g(x), 2)
fun fold(n: Int, z: Int, f: (Int, Int) -> Int): Int { var a = z; for (i in 0 until n) { invariant { true }; a = f(a, i) }; return a }
fun first(n: Int, f: (Int) -> Boolean): Int { for (i in 0 until n) if (f(i)) return i; return -1 }
fun opt(x: Int, f: ((Int) -> Int)?): Int = f?.invoke(x) ?: comb(x, 1, 1)
fun optMust(x: Int, f: ((Int) -> Int)?): Int = if (f != null) f(x) else 4
fun thunk(f: () -> Int): Int = lim(f()) + 1
fun adder(k: Int): (Int) -> Int = { lim(it) + lim(k) }
fun comp(f: (Int) -> Int, g: (Int) -> Int): (Int) -> Int = { f(g(it)) }
fun curry(k: Int): (Int) -> (Int) -> Int = { a -> { b -> comb(a, b, lim(k)) } }
fun pr(f: (P) -> P): Int { val p = f(P(1, 2)); return comb(p.v, p.w, 3) }
fun runS(s: S, x: Int): Int = when (s) { is SF -> s.f(x); is SK -> lim(s.k) }
@Exclusive fun M.step(x: Int): Int { n = lim(n) + 1; val r = f(x); n = lim(n) + lim(r) % 5; return comb(r, n, 1) }
@Exclusive fun M.swap(h: (Int) -> Int): Int { val old = f(2); f = h; return comb(old, f(2), 7) }
@Borrow fun M.look(x: Int): Int = comb(f(x), g(), start)
@Borrow fun M.idf(): () -> Int = { lim(id) + 1 }
'''
class Gen:
    def __init__(s,seed): s.r=random.Random(seed)
    def fresh(s,p): s.c+=1; return f'{p}{s.c}'
    def function(s,k):
        s.c=0; s.ints=['x','y']; s.vars=[]; s.fs=[]; s.fs2=[]; s.ths=[]; s.ops=[]; s.ms=[]; s.bools=['t0']; s.lam=0; s.depth=0
        b=['val t0 = x > y','var h = 0']; s.vars=['h']
        for _ in range(s.r.randint(3,8)): b+=s.stmt()
        return [f'fun w{k}(x: Int, y: Int): Int {{']+['    '+l for l in b]+[f'    return comb({s.int_()}, h, {s.r.randint(0,9)})','}']
    def leaf(s): 
        o=[str(s.r.randint(-9,30))]+s.ints*2+([v for v in s.vars] if s.lam==0 or s.inplace else [])
        return s.r.choice(o)
    inplace=False; noit=False
    def typed(s,f):
        old=s.noit; s.noit=True
        try: return f()
        finally: s.noit=old
    def int_(s):
        r=s.r; s.depth+=1
        try:
            if s.depth>4 or r.random()<.3: return s.leaf()
            k=r.randint(0,15)
            if k<3: return f'comb({s.int_()}, {s.int_()}, {r.randint(0,9)})'
            if k==3: return f'ap({s.int_()}, {s.fun()})' if r.random()<.5 else f'ap({s.int_()}) {s.lit(1)}'
            if k==4: return f'ap2({s.int_()}, {s.fun()})'
            if k==5: return f'both({s.int_()}, {s.fun()}, {s.fun()})'
            if k==6: return f'fold({r.randint(0,4)}, {s.int_()}, {s.fun2()})'
            if k==7: return f'first({r.randint(0,6)}) {{ i -> '+s.with_(["i"],lambda: s.bool_(),'i')+' }'
            if k==8: return r.choice([f'opt({s.int_()}, {s.nfun()})',f'optMust({s.int_()}, {s.nfun()})'])
            if k==9: return f'thunk({s.th()})'
            if k==10: return f'{s.callee()}({s.int_()})'
            if k==11: return f'curry({s.int_()})({s.int_()})({s.int_()})'
            if k==12: return f'pr {{ p -> '+s.with_(['p.v','p.w'],lambda: r.choice(['p',f'mk({s.int_()})',f'P({s.int_()}, p.v)',f'p.copy(w = {s.int_()})']))+' }'
            if k==13: return f'runS({r.choice([f"SF({s.fun()})",f"SK({s.int_()})"])}, {s.int_()})'
            if k==14: return f'(if ({s.bool_()}) {s.int_()} else {s.int_()})'
            if s.ms and s.lam==0:
                m=r.choice(s.ms); return r.choice([f'{m}.step({s.int_()})',f'{m}.look({s.leaf()})',f'{m}.swap({s.fun()})',f'{m}.start',f'{m}.f({s.leaf()})',f'{m}.g()',f'thunk({m}.idf())',f'ap(3) {{ comb(it, {m}.id, 4) }}'])
            if s.ops: o=r.choice(s.ops); return r.choice([f'{o}.f({s.int_()})',f'{o}.k'])
            return s.leaf()
        finally: s.depth-=1
    def bool_(s): return s.r.choice([f'{s.int_()} > {s.int_()}',f'{s.int_()} % 3 == 0','t0',f'!t0 && {s.leaf()} < {s.leaf()}'])
    def with_(s,names,f,*_):
        keep=s.ints[:]; s.ints+=names*2; s.lam+=1; old=s.inplace; s.inplace=False
        try: return f()
        finally: s.ints=keep; s.lam-=1; s.inplace=old
    def lit(s,n):
        r=s.r; ps=[s.fresh('p') for _ in range(n)] if n!=1 or s.noit or r.random()<.5 else ['it']
        def body():
            q=r.random()
            if q<.2:
                v=s.fresh('v'); a=s.int_(); s.ints.append(v); return f'val {v} = {a}; {s.int_()}'
            if q<.3: v=s.fresh('u'); return f'var {v} = {s.leaf()}; repeat(2) {{ {v} = comb({v}, it, 1) }}; {v}'
            if q<.42 and n==1 and ps!=['it']: return f'if ({s.bool_()}) {s.int_()} else {s.int_()}'
            return s.int_()
        t=s.with_(ps,body); return '{ '+(', '.join(p+': Int' if s.noit else p for p in ps)+' -> ' if ps!=['it'] and ps else '')+t+' }'
    def callee(s): return s.r.choice(s.fs) if s.fs and s.r.random()<.7 else s.r.choice([f'adder({s.leaf()})',f'curry({s.leaf()})({s.leaf()})'])
    def fun(s):
        r=s.r; s.depth+=1
        try:
            q=r.random()
            if s.fs and q<.3: return r.choice(s.fs)
            if s.depth>4: return '::dbl'
            if q<.5: return s.lit(1)
            if q<.6: return f'adder({s.int_()})'
            if q<.7: return f'comp({s.fun()}, {s.fun()})'
            if q<.76: return f'curry({s.int_()})({s.int_()})'
            if s.ops and q<.84: return f'{r.choice(s.ops)}.f'
            if q<.92: return f'(if ({s.bool_()}) {s.typed(s.fun)} else {s.typed(s.fun)})'
            return r.choice(['::dbl','::lim'])
        finally: s.depth-=1
    def fun2(s): return s.r.choice(['::add',s.lit(2),s.lit(2)]+s.fs2)
    def nfun(s): return s.r.choice(['null',s.fun(),f'(if ({s.bool_()}) {s.typed(s.fun)} else null)'])
    def th(s): return s.r.choice(s.ths) if s.ths and s.r.random()<.4 else '{ '+s.with_([],s.int_)+' }'
    def stmt(s):
        r=s.r; k=r.randint(0,11)
        if k==0: v=s.fresh('a'); e=s.int_(); s.ints.append(v); return [f'val {v} = {e}']
        if k in(1,2): v=s.fresh('f'); e=s.fun(); s.fs.append(v); return [f'val {v}: (Int) -> Int = {e}' if e[0] in '{(:' else f'val {v} = {e}']
        if k==3: v=s.fresh('g'); e=s.lit(2); s.fs2.append(v); return [f'val {v}: (Int, Int) -> Int = {e}']
        if k==4: v=s.fresh('t'); e=s.th(); s.ths.append(v); return [f'val {v}: () -> Int = {e}']
        if k==5: v=s.fresh('o'); e=f'Op({s.fun()}, {s.int_()})'; s.ops.append(v); return [f'val {v} = {e}']
        if k in(6,7): v=s.fresh('m'); e=f'M({s.int_()}, {s.int_()}, {s.fun()})'; s.ms.append(v); return [f'val {v} = {e}']
        if k==8 and s.fs: v=s.fresh('q'); e=s.fun(); return [f'var {v}: (Int) -> Int = {e}',f'if ({s.bool_()}) {v} = {s.fun()}',f'h = comb(h, {v}({s.int_()}), 6)']
        if k==9:
            i=s.fresh('i'); keep=s.ints[:]; s.ints.append(i); e=s.int_(); s.ints=keep; return [f'repeat(3) {{ {i} -> h = comb(h, {e}, 2) }}']
        if k==10 and s.ms: m=r.choice(s.ms); return [r.choice([f'{m}.f = {s.fun()}',f'{m}.g = {s.th()}',f'{m}.n = {s.int_()}'])]
        return [f'h = {s.int_()}']
if __name__=='__main__':
    g=Gen(1); print('\n'.join('\n'.join(g.function(k)) for k in range(3)))
