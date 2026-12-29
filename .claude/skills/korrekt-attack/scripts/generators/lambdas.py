"""Random programs with lambdas that run in place, on top of objects.py. Kotlin only."""
import objects as B
PRELUDE = B.PRELUDE + '''
internal inline fun twiceDo(f: (Int) -> Unit) { f(1); f(2) }
internal inline fun upTo(n: Int, f: (Int) -> Unit) { var i = 0; while (i < n) { decreases { n - i }; f(i); i++ } }
internal inline fun lendX(@Exclusive a: A, f: (A) -> Int): Int { a.n = lim(a.n) + 1; val r = f(a); a.n = lim(a.n) + r % 5; return r }
internal inline fun lookAt(@Borrow b: B, f: (A) -> Int): Int { if (b.k > 4) return f(b.x); return f(b.y) }
internal inline fun giveA(@Unique a: A, f: (A) -> A): A { val x = f(a); x.n = lim(x.n) + 1; return x }
internal inline fun <T> pickOne(c: Boolean, a: () -> T, b: () -> T): T = if (c) a() else b()
'''
F=B.F; MARK=B.MARK
class Gen(B.Gen):
    def __init__(s, seed): super().__init__(seed); s.infn=0; s.lamlevel=0
    def inner(s, n, extra=(), loop=False):
        """statements of a lambda, joined; [extra] are its parameters"""
        keep=len(s.scope); s.scope+=list(extra); s.lamlevel+=1; b=[]
        for _ in range(n): b+=s.stmt('',0,loop)
        return keep,b
    def close(s, keep): del s.scope[keep:]; s.lamlevel-=1
    def intlam(s, extra=(), n=None):
        keep,b=s.inner(s.r.randint(0,2) if n is None else n, extra); v=s.int_()[0]; s.close(keep)
        return b,v
    def int_(s):
        q=s.r.random()
        if s.lamlevel<2 and q<.16:
            r=s.r; k=r.choice(['run','let','plet','with','lend','look','pick','inv','takeIf','early','hset'])
            if k=='hset': return ('run { h = lim(h) + '+str(r.randint(1,9))+'; h }','0')
            if k=='run': b,v=s.intlam(); return ('run { '+'; '.join([a for a,_ in b]+[v])+' }','0')
            if k=='early': b,v=s.intlam(); w=s.int_()[0]; return ('run { if ('+r.choice(['c0','h > 5'])+') return@run '+w+'; '+'; '.join([a for a,_ in b]+[v])+' }','0')
            if k=='let': x=s.int_()[0]; i=s.fresh('j'); b,v=s.intlam(); return (f'({x}).let {{ {i} -> '+'; '.join([a for a,_ in b]+[f'comb({v}, {i}, 1)'])+' }','0')
            if k=='pick': b,v=s.intlam(); c,w=s.intlam(); return (f'pickOne({r.choice(["c0","c1"])}, {{ '+'; '.join([a for a,_ in b]+[v])+' }, { '+'; '.join([a for a,_ in c]+[w])+' })','0')
            if k=='takeIf': x=s.int_()[0]; return (f'(({x}).takeIf {{ h = lim(h) + 1; it > {r.randint(0,9)} }} ?: {s.int_()[0]})','0')
            T='A' if k!='look' else 'B'; p=s.place(T, 'ox' if k=='lend' else None)
            if p is None: return super().int_()
            m=p[0][2]; v=s.fresh('l')
            if k=='plet': b,e=s.intlam([(v,T,m,False)]); return (f'{s.k(p)}.let {{ {v} -> '+'; '.join([a for a,_ in b]+[e])+' }','0')
            if k=='with': return (f'with({s.k(p)}) {{ n = lim(n) + 1; n }}' if m!='b' else f'with({s.k(p)}) {{ n + 1 }}','0')
            if k=='lend': b,e=s.intlam([(v,T,'x',False)]); return (f'lendX(@Exclusive {s.k(p)}) {{ {v} -> '+'; '.join([a for a,_ in b]+[e])+' }','0')
            if k=='look': b,e=s.intlam([(v,'A','b',False)]); return (f'lookAt(@Borrow {s.k(p)}) {{ {v} -> '+'; '.join([a for a,_ in b]+[e])+' }','0')
            a,c=s.intlam(); d=s.r.choice(['&&','||']); w=s.int_()[0]; return ('(if ('+w+f' > 3 {d} run {{ '+'; '.join([x for x,_ in a]+[c])+f' }} > 4) {s.int_()[0]} else 5)','0')
        return super().int_()
    def give(s, T):
        q=s.r.random()
        if q<.22 and s.lamlevel<2:
            if q<.06 and T=='A':
                e=super().give('A')[0]; v=s.fresh('l'); keep,b=s.inner(s.r.randint(0,2),[(v,'A','o',False)]); s.close(keep); return (f'giveA({e}) {{ {v} -> '+'; '.join([a for a,_ in b]+[v])+' }','0')
            e=super().give(T)[0]; v=s.fresh('l'); keep,b=s.inner(s.r.randint(0,2),[(v,T,'o',False)]); s.close(keep)
            if q<.14: return (f'{e}.also {{ {v} -> '+'; '.join(a for a,_ in b)+' }','0')
            if q<.18: return (f'{e}.let {{ {v} -> '+'; '.join([a for a,_ in b]+[v])+' }','0')
            if T=='A': return (f'{e}.apply {{ n = lim(n) + {s.r.randint(1,9)} }}','0')
            return ('run { '+'; '.join([a for a,_ in b if v not in a]+[e])+' }','0')
        return super().give(T)
    def stmt(s, ind, depth, loop):
        q=s.r.random()
        if q<.17 and s.lamlevel<2:
            r=s.r; k=r.choice(['repeat','named','twice','upTo','also','run','skip'])
            if k=='run' or k=='skip':
                keep,b=s.inner(r.randint(1,3)); s.close(keep); f=[('if ('+r.choice(['c0','c1','h > 9'])+') return@run','')] if k=='skip' else []
                return [('run {','')]+[('    '+a,'') for a,_ in f+b]+[('    Unit','') ,('}','')]
            if k=='also':
                T=r.choice('AAB'); p=s.place(T)
                if p is None: return super().stmt(ind,depth,loop)
                v=s.fresh('l'); keep,b=s.inner(r.randint(1,3),[(v,T,p[0][2],False)]); s.close(keep)
                return [(f'{s.k(p)}.also {{ {v} ->','')]+[('    '+a,'') for a,_ in b]+[('}','')]
            i=s.fresh('j'); keep,b=s.inner(r.randint(1,3)); s.close(keep)
            if r.random()<.5: b=[(f'h = comb(h, {i}, 1)','')]+b
            if r.random()<.25: b.insert(r.randint(0,len(b)),('if ('+r.choice(['c0','c1'])+') return h',''))
            if k!='named' and r.random()<.3: b=[(f'if ({i} == 1) return@'+{'repeat':'repeat','twice':'twiceDo','upTo':'upTo'}[k],'')]+b
            head={'repeat':'repeat(3)','twice':'twiceDo','upTo':'upTo(2)'}.get(k)
            if k=='named':
                f=s.fresh('f'); return [(f'val {f} = {{ {i}: Int ->','')]+[('    '+a,'') for a,_ in b]+[('    Unit',''),('}','')]+[(f'{f}(3)',''),(f'{f}(h)','')][:r.randint(1,2)]
            return [(f'{head} {{ {i} ->','')]+[('    '+a,'') for a,_ in b]+[('}','')]
        return super().stmt(ind,depth,loop)
