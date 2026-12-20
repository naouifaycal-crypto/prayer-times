"""جدول الجزائر اليومي: الصف بتاريخه المطبوع، والخلايا بمطابقة القيمة مع قاعدة الرزنامة."""
import csv, io, json, re, subprocess
from datetime import date, timedelta
from PIL import Image, ImageOps
import pcalc
import extract2 as E
from algiers_ocr import PAGES

SC = 3
OURS = [0, 0, 0, 1, 4, 1]
RULE = [0, 0, 0, 0, 3, 0]


def rule(y, m, d):
    t = pcalc.times(y, m, d, *pcalc.ALGIERS)
    out = []
    for i in range(6):
        v = (t[i] * 60 - OURS[i] + RULE[i]) * 60.0
        out.append(int((round(v) + 59) // 60))
    return out


def page_rows(img):
    c = img.crop((95, 120, 1466, 905))
    c = c.resize((c.width * SC, c.height * SC), Image.LANCZOS)
    c = ImageOps.autocontrast(c)
    c.save('_pg.png')
    r = subprocess.run(['tesseract', '_pg.png', 'stdout', '--psm', '6', 'tsv'],
                       capture_output=True, text=True, errors='replace')
    buckets = {}
    rd = csv.DictReader(io.StringIO(r.stdout), delimiter='\t', quoting=csv.QUOTE_NONE)
    for w in rd:
        t = (w.get('text') or '').strip()
        if not t or float(w.get('conf') or -1) < 20:
            continue
        y = 120 + (int(w['top']) + int(w['height']) / 2.0) / SC
        key = round(y / 3.0)
        md = re.fullmatch(r'(\d{4})[/.-](\d{1,2})[/.-](\d{1,2})', t)
        mt = re.fullmatch(r'(\d{1,2}):(\d{2})', t)
        if md:
            buckets.setdefault(key, {'times': []})
            buckets[key]['date'] = (int(md.group(1)), int(md.group(2)), int(md.group(3)))
        elif mt:
            h, mm = int(mt.group(1)), int(mt.group(2))
            if h <= 23 and mm <= 59:
                buckets.setdefault(key, {'times': []})['times'].append(h * 60 + mm)
    return [buckets[k] for k in sorted(buckets)]


def main():
    out = {}
    for pi, (start, nd) in enumerate(PAGES, 1):
        img = Image.open(f'{E.PDFDIR}/p{pi:02d}.jpg').convert('L')
        rows = page_rows(img)
        rows = [r for r in rows if len(r.get('times', [])) >= 5]
        # تواريخ الصفوف: نأخذها من الطباعة، ونستنبط الناقص من الجيران
        dates = [None] * len(rows)
        for k, r in enumerate(rows):
            dt = r.get('date')
            if not dt:
                continue
            try:
                dates[k] = date(dt[0], dt[1], dt[2])
            except ValueError:
                pass
        first = next((k for k, v in enumerate(dates) if v), None)
        if first is None:
            print(f'p{pi:02d} NO DATES', flush=True)
            continue
        base = dates[first] - timedelta(days=first)
        for k in range(len(rows)):
            d = dates[k] or (base + timedelta(days=k))
            dates[k] = d
        # معايرة: نُعيد حساب الأساس من أكثر تاريخ متكرر
        from collections import Counter
        cnt = Counter((dates[k] - timedelta(days=k)) for k in range(len(rows)) if rows[k].get('date'))
        base = cnt.most_common(1)[0][0] if cnt else base
        for k in range(len(rows)):
            if not rows[k].get('date'):
                dates[k] = base + timedelta(days=k)
        bestsh = 0
        print(f'p{pi:02d} rows {len(rows)} base {base}', flush=True)
        good = weak = 0
        for k, r in enumerate(rows):
            d = dates[k]
            y, m, dd = d.timetuple()[:3]
            exp = rule(y, m, dd)
            toks = r['times']
            delta, ok = [0] * 6, 0
            for i in range(6):
                cand = [v for v in toks if abs(v - exp[i]) <= 1]
                if cand:
                    dv = min(cand, key=lambda v: abs(v - exp[i])) - exp[i]
                    ok += 1
                    if dv:
                        delta[i] = dv
            if ok >= 5:
                good += 1
                out[d.isoformat()] = delta
            else:
                weak += 1
                print(f'  {d} weak ok={ok} exp={exp} toks={sorted(toks)}', flush=True)
        print(f'p{pi:02d} good {good} weak {weak}', flush=True)
        json.dump(out, open('algiers_delta.json', 'w'), indent=0, sort_keys=True)
    nz = sum(1 for v in out.values() for x in v if x)
    print('DAYS', len(out), 'nonzero cells', nz, flush=True)


if __name__ == '__main__':
    main()
