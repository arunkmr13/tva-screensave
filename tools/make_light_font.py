"""Build the thinner cut of VT323 that the phone screen saver uses.

Usage: python3 tools/make_light_font.py path/to/vt323.ttf
Needs: fonttools, shapely
"""
import sys

from fontTools.ttLib import TTFont
from fontTools.pens.recordingPen import DecomposingRecordingPen
from fontTools.pens.basePen import decomposeQuadraticSegment
from fontTools.pens.ttGlyphPen import TTGlyphPen
from shapely.geometry import Polygon
from shapely.geometry.polygon import orient
from shapely.affinity import scale


def make(src,out,name,ix,iy):
    f=TTFont(src); gs,glyf=f.getGlyphSet(),f['glyf']
    for ch,g in list(f.getBestCmap().items()):
        if not 32<ch<127: continue
        pen=DecomposingRecordingPen(gs); gs[g].draw(pen); rings=[];cur=[]
        for op,a in pen.value:
            if op in('moveTo','lineTo'):cur.append(a[0])
            elif op=='qCurveTo':
                for c,e in decomposeQuadraticSegment(a):
                    s=cur[-1]
                    cur+=[((1-u)**2*s[0]+2*u*(1-u)*c[0]+u*u*e[0],(1-u)**2*s[1]+2*u*(1-u)*c[1]+u*u*e[1]) for u in[i/6 for i in range(1,7)]]
            elif op=='closePath':rings.append(cur);cur=[]
        sh=Polygon()
        for r in rings: sh=sh.symmetric_difference(Polygon(r).buffer(0))
        # shave more off the sides of the strokes than off their tops
        t=scale(scale(sh,1/ix,1/iy,origin=(0,0)).buffer(-1,join_style='mitre'),ix,iy,origin=(0,0))
        o=TTGlyphPen(None)
        for p in getattr(t,'geoms',[t]):
            p=orient(p,-1)
            for r in(p.exterior,*p.interiors):
                pts=[(round(x),round(y)) for x,y in r.coords[:-1]]
                o.moveTo(pts[0]);[o.lineTo(q) for q in pts[1:]];o.closePath()
        adv=f['hmtx'][g][0];ng=o.glyph();ng.recalcBounds(glyf);glyf[g]=ng;f['hmtx'][g]=(adv,ng.xMin)
    for r in f['name'].names:
        if r.nameID in(1,3,4,6): r.string=name
    f.save(out)


# Most comes off the sides of the strokes. On a large screen those look the heaviest.
make(sys.argv[1], 'app/src/main/assets/nightdesk_light.ttf', 'nightdesk_light', 12, .2)
