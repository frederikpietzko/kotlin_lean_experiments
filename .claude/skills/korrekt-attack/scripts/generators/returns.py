"""Random programs about control flow in lambdas that run in place: returns to every lambda around, in every position, with something happening in every branch."""
import random
PRELUDE='''package bank.core
import korrekt.*
fun lim(x: Int): Int = x % 1000
fun comb(a: Int, b: Int, k: Int): Int = lim(lim(a) * 7 + lim(b) * 3 + k)
fun nul(x: Int): Int? = if (x % 3 == 0) null else lim(x)
class A(var n: Int)
@Exclusive fun A.bump(k: Int): Int { n = lim(n) * 2 + lim(k); return n }
internal inline fun early(x: Int, f: (Int) -> Int): Int { if (x > 5) return f(x); val y = f(2); if (y > 3) { return y + 1 } else if (y < -3) return 0; return f(3) }
internal inline fun branches(x: Int, f: (Int) -> Int, g: (Int) -> Int): Int { val r = if (x > 1) { val t = f(1); if (t > 4) return t; lim(t) + 1 } else g(2); return lim(r) + 2 }
internal inline fun side(x: Int, f: (Int) -> Unit) { if (x > 9) return; f(x); if (x > 3) { f(1); return } else { f(2) }; f(3) }
internal inline fun elvis(x: Int, f: (Int) -> Int?): Int { val a = f(x) ?: return 7; val b = f(1) ?: return 8; return lim(a) + b }
internal inline fun whens(x: Int, f: (Int) -> Int): Int { when { x > 9 -> return f(1); x > 5 -> f(2); x < 0 -> { val q = f(3); if (q > 2) return q } }; return f(4) }
'''
class Gen:
    def __init__(s,seed): s.r=random.Random(seed)
    def fresh(s,p): s.cnt+=1; return f"{p}{s.cnt}"
    def function(s,k):
        s.cnt=0; s.ints=['x','y']; s.d=0; b=['var h = 0','var g = y % 5','val a = A(x % 7)']
        for _ in range(s.r.randint(1,2)): b.append(s.lam([]))
        v=s.fresh('v'); b.append(f'val {v} = {s.value([])}')
        return [f'fun w{k}(x: Int, y: Int): Int {{']+['    '+l for l in b]+[f'    return comb(comb(h, g, 1), comb(a.n, {v}, 2), 3)','}']
    def e(s):
        r=s.r; q=r.random(); l=lambda: r.choice(s.ints+['h','g','a.n',str(r.randint(-3,9))])
        if q<.5: return l()
        if q<.8: return f'comb({l()}, {l()}, {r.randint(0,9)})'
        return f'a.bump({l()})' if q<.9 else 'run { h = lim(h) + 1; h }'
    def c(s):
        r=s.r; l=r.choice(s.ints+['h','g','a.n']); return f'{l} {r.choice("<>")} {r.randint(-1,8)}'+(f' {r.choice(["&&","||"])} {r.choice(s.ints)} > {r.randint(0,5)}' if r.random()<.15 else '')
    def eff(s):
        r=s.r; q=r.random(); return f'h = comb(h, {s.e()}, {r.randint(1,9)})' if q<.5 else f'g = comb(g, {s.e()}, {r.randint(1,9)})' if q<.75 else f'a.n = lim({s.e()})'
    def ret(s,ls):
        """leaves one of the lambdas around; ls: (label, what it returns)"""
        l,k=s.r.choice(ls[-1:]*3+ls+[(None,'int')]); w='return' if l is None else 'return@'+l
        return f'{w} {s.e()}' if k=='int' else f'{w} (if ({s.c()}) null else {s.e()})' if k=='opt' else w
    def block(s,ls,end=None):
        keep=list(s.ints); s.d+=1; b=[s.stmt(ls) for _ in range(s.r.randint(0,2) if s.d>1 else s.r.randint(1,3))]
        if end=='value': b.append(s.value(ls))
        elif end=='ret': b.append(s.ret(ls))
        elif not b or end=='eff': b.append(s.eff())
        s.d-=1; s.ints=keep; return '; '.join(b)
    def stmt(s,ls):
        r=s.r; q=r.random()
        if s.d>3: q*=.45
        if q<.2: return s.eff()
        if q<.3: return f'if ({s.c()}) {s.ret(ls)}' if ls else s.eff()
        if q<.38: return f'if ({s.c()}) {{ {s.eff()} }} else {s.ret(ls)}' if ls else s.eff()
        if q<.45: v=s.fresh('i'); t=f'val {v} = {s.e()}'; s.ints.append(v); return t
        if q<.6: a,b=(r.choice([None,None,'ret','eff']) if ls else None for _ in 'ab'); t=f'if ({s.c()}) {{ {s.block(ls,a)} }}'; return t+(f' else {{ {s.block(ls,b)} }}' if r.random()<.7 else '')
        if q<.7: n=r.randint(1,3); return 'when { '+'; '.join(f'{s.c()} -> {{ {s.block(ls,r.choice([None,"ret"]) if ls else None)} }}' for _ in range(n))+(f'; else -> {{ {s.block(ls)} }}' if r.random()<.6 else '')+' }'
        if q<.85: v=s.fresh('i'); t=f'val {v} = {s.value(ls)}'; s.ints.append(v); return t
        return s.lam(ls)
    def value(s,ls):
        r=s.r; q=r.random()
        if s.d>3: q*=.3
        if q<.2: return s.e()
        if q<.3 and ls: return r.choice([f'if ({s.c()}) {s.ret(ls)} else {s.e()}',f'if ({s.c()}) {s.e()} else {s.ret(ls)}',f'nul({s.e()}) ?: {s.ret(ls)}'])
        if q<.5: return f'if ({s.c()}) {{ {s.block(ls,"value")} }} else {{ {s.block(ls,r.choice(["value","value","ret"]) if ls else "value")} }}'
        if q<.6: return f'when {{ {s.c()} -> {{ {s.block(ls,"value")} }}; {s.c()} -> {{ {s.block(ls,"ret" if ls else "value")} }}; else -> {{ {s.block(ls,"value")} }} }}'
        if q<.63: return s.e()
        l=s.fresh('l'); p=s.fresh('p'); k=r.randint(0,6); n=ls+[(l,'int')]; keep=list(s.ints)
        def body(ls,end='value',p=p):
            if p: s.ints.append(p)
            b=s.block(ls,end); s.ints[:]=keep; return b
        if k==0: return f'({s.e()}).let {l}@{{ {p} -> {body(n)} }}'
        if k==1: return f'run {l}@{{ {body(n,p=None)} }}'
        if k==2: return f'early({s.e()}) {l}@{{ {p} -> {body(n)} }}'
        if k==3: return f'branches({s.e()}, {l}@{{ {p} -> {body(n)} }}, {{ {p} -> {body(ls) if not ls else body(ls)} }})'
        if k==4: return f'elvis({s.e()}) {l}@{{ {p} -> {body(ls+[(l,"opt")])} }}'
        if k==5: return f'whens({s.e()}) {l}@{{ {p} -> {body(n)} }}'
        return f'(nul({s.e()})?.let {l}@{{ {p} -> {body(n)} }} ?: {s.e()})'
    def lam(s,ls):
        r=s.r; l=s.fresh('l'); p=s.fresh('p'); k=r.randint(0,4); n=ls+[(l,'unit')]; keep=list(s.ints); e=s.e()
        if k!=1: s.ints.append(p)
        b=s.block(n,r.choice([None,None,'eff','ret'])); s.ints[:]=keep
        return [f'({e}).also {l}@{{ {p} -> {b} }}',f'run {l}@{{ {b}; Unit }}',f'repeat(2) {l}@{{ {p} -> {b} }}',f'side({e}) {l}@{{ {p} -> {b} }}',f'({e}).let {l}@{{ {p} -> {b}; Unit }}'][k]
