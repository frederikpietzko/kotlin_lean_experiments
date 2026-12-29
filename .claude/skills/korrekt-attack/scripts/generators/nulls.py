"""Random programs that check nullable values and use them later, while names and objects change in between."""
import random
R=None
PRELUDE='''package bank.core

// Generated at random, except for the first part. Every f function checks nullable values and uses them later, while names and objects change in between.
// A check that is remembered for too long would show up here: the JVM throws a NullPointerException, and Lean would go on.

import korrekt.*

data class L(val v: Int, val next: L?)
class Q(var n: Int, var next: Q?)
sealed interface S
data class A(val n: Int) : S
data object B : S
fun mkS(n: Int): S = if (n > 1) A(n) else B
fun comb(a: Int, b: Int, c: Int): Int = (((a % 1000) * 7 + b % 1000) * 7 + c % 1000) % 10007
fun mkL(n: Int): L? = if (n < 0) null else if (n < 3) L(n, null) else if (n < 6) L(n, L(n - 1, null)) else L(n, L(n - 1, L(n - 2, null)))
fun mkQ(n: Int): Q = if (n < 2) Q(n, null) else if (n < 5) Q(n, Q(n - 1, null)) else Q(n, Q(n - 1, Q(n - 2, null)))
fun lookQ(@Borrow q: Q): Int { @Borrow val x = q.next; if (x == null) return q.n; @Borrow val y = x.next; return if (y == null) comb(q.n, x.n, 1) else comb(q.n, x.n, y.n) }
fun cut(@Exclusive q: Q): Int { q.next = null; return 2 }
fun grow(@Exclusive q: Q, v: Int): Int { q.next = Q(v, null); return 3 }
'''
class F:
    def __init__(s,i): s.i=i; s.vals=['a','b']; s.vars=[]; s.k=0; s.out=[]; s.depth=0; s.isA=False
    def fresh(s,p): s.k+=1; return f'{p}{s.k}'
    def name(s): return R.choice(s.vals+s.vars*2)
    def ref(s):
        n=s.name(); r=R.random()
        return n if r<.6 else f'{n}!!.next' if r<.85 else f'{n}?.next'
    def cond(s,d=0):
        r=R.random()
        if d<2 and r<.3: return f'{s.cond(d+1)} {R.choice(["||","&&"])} {s.cond(d+1)}' if d==0 else f'({s.cond(d+1)} {R.choice(["||","&&"])} {s.cond(d+1)})'
        if r<.45: return R.choice(['x > 3','y > 2','h % 2 == 0'])
        if r<.65: return f'{R.choice(["q.next","q.next!!.next"])} {R.choice(["==","!="])} null'
        return f'{s.ref()} {R.choice(["==","!="])} null'
    def use(s):
        r=R.random()
        if r<.35: return f'{s.name()}!!.v'
        if r<.5: return f'{s.name()}!!.next!!.v'
        if r<.6: return f'({s.name()}?.v ?: {R.randint(0,9)})'
        if r<.8: return 'q.next!!.n'
        if r<.87: return 'q.next!!.next!!.n'
        return R.choice(['q.n','x','y']+(['s.n']*3 if s.isA else []))
    def leave(s,ind,k):
        """An early return, often with several statements. The first ones say nothing about the last one."""
        r=f'return comb(h, {R.randint(0,9)}, {k})'
        if R.random()<.45: return r
        p='    '*ind; b=[R.choice(['q.n = 4','q.next = null','if (x > 2) { return 3 }',f'h = comb(h, {s.use()}, 6)','require(h == h)','h = comb(h, grow(@Exclusive q, x), 7)']) for _ in range(R.randint(1,2))]
        return '{\n'+''.join(f'{p}    {x}\n' for x in b)+f'{p}    {r}\n{p}}}'
    def stmts(s,n,ind,loop):
        vs,vr=list(s.vals),list(s.vars)
        for _ in range(n): s.stmt(ind,loop)
        s.vals,s.vars=vs,vr
    def stmts0(s,n):
        for _ in range(n): s.stmt(1,False)
    def stmt(s,ind,loop):
        p='    '*ind; r=R.random(); o=s.out
        if r<.2: o.append(f'{p}if ({s.cond()}) {s.leave(ind,1)}')
        elif r<.28:
            c=[f'{s.ref()} == null' for _ in range(R.randint(2,3))]; o.append(f'{p}if ({" || ".join(c)}) {s.leave(ind,2)}')
        elif r<.5: o.append(f'{p}h = comb(h, {s.use()}, {R.randint(0,9)})')
        elif r<.58: n=s.fresh('v'); o.append(f'{p}val {n}: L? = {s.ref()}'); s.vals.append(n)
        elif r<.66: n=s.fresh('m'); o.append(f'{p}var {n}: L? = {s.ref()}'); s.vars.append(n)
        elif r<.76 and s.vars: o.append(f'{p}{R.choice(s.vars)} = {R.choice([s.ref(),s.ref(),"null","L(h, null)"])}')
        elif r<.86: o.append(p+R.choice(['q.next = null','q.next = Q(x, null)','h = comb(h, cut(@Exclusive q), 1)','h = comb(h, grow(@Exclusive q, y), 1)','q.next!!.n = 5','q.next!!.next = null','q.n = h']))
        elif s.depth<2:
            s.depth+=1
            if r<.94 or loop:
                o.append(f'{p}if ({s.cond()}) {{'); s.stmts(R.randint(1,3),ind+1,loop)
                if R.random()<.5: o.append(p+'} else {'); s.stmts(R.randint(1,3),ind+1,loop)
                o.append(p+'}')
            else:
                i=s.fresh('i'); o.append(f'{p}var {i} = 0'); o.append(f'{p}while ({i} < 2) {{'); o.append(f'{p}    decreases {{ 2 - {i} }}')
                s.stmts(R.randint(1,3),ind+1,True); o.append(f'{p}    {i}++'); o.append(p+'}')
            s.depth-=1
        else: o.append(f'{p}h = comb(h, {s.use()}, 4)')
    def text(s):
        k=R.randint(1,5); s.stmts0(k)
        if R.random()<.5: s.out.append('    if (s !is A) '+s.leave(1,3)); s.isA=True
        s.stmts0(R.randint(2,5))
        return f'fun f{s.i}(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {{\n    var h = 1\n'+'\n'.join(s.out)+f'\n    return h\n}}\nfun w{s.i}(x: Int, y: Int): Int {{ val q = mkQ(y); val r = f{s.i}(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }}\n'
class Gen:
    def __init__(s,seed):
        global R
        R=random.Random(seed)
    def function(s,k): return F(k).text().rstrip('\n').split('\n')
