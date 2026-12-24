"""توليد OfficialDelta.java من algiers_delta.json (تصحيحات مواقيت الجزائر ±1 دقيقة)."""
import json, os
from datetime import date, timedelta

START = date(2026, 6, 16)
N = 355
HERE = os.path.dirname(os.path.abspath(__file__))
DATA = os.path.join(HERE, 'algiers_delta.json')
SRC = os.environ.get(
    'OFFICIAL_DELTA_JAVA',
    os.path.normpath(os.path.join(HERE, '..', 'src', 'com', 'flash', 'prayer', 'OfficialDelta.java')),
)


def main():
    data = {}
    if os.path.exists(DATA):
        with open(DATA, encoding='utf-8') as f:
            data = json.load(f)
    chars = []
    nz = 0
    for k in range(N):
        d = START + timedelta(days=k)
        v = data.get(d.isoformat())
        if not v:
            chars.extend(['1'] * 6)
            continue
        for x in v:
            x = x if x in (-1, 0, 1) else 0
            if x:
                nz += 1
            chars.append(str(x + 1))
    s = ''.join(chars)
    lines = []
    for i in range(0, len(s), 60):
        lines.append('            "' + s[i:i + 60] + '"')
    body = ' +\n'.join(lines)
    src = f'''package com.flash.prayer;

/**
 * تصحيح مواقيت الجزائر العاصمة مقابل قاعدة الرزنامة: قيم ±1 دقيقة مأخوذة
 * حرفيًا من جدول الرزنامة الرسمية (355 يومًا × 6 أوقات).
 * كل محرف يمثّل (d + 1) حيث d ∈ {{-1, 0, +1}}، أي '1' = بلا تصحيح.
 */
final class OfficialDelta {{

    private OfficialDelta() {{}}

    private static final String D =
{body};

    /** تصحيحات اليوم (6 أوقات) أو null إن كان خارج الجدول. */
    static int[] get(int dayIndex) {{
        if (dayIndex < 0 || dayIndex * 6 + 6 > D.length()) return null;
        int[] r = new int[6];
        for (int i = 0; i < 6; i++) r[i] = D.charAt(dayIndex * 6 + i) - '1';
        return r;
    }}
}}
'''
    with open(SRC, 'w', encoding='utf-8') as f:
        f.write(src)
    print('wrote', SRC, 'chars', len(s), 'nonzero', nz)


if __name__ == '__main__':
    main()
