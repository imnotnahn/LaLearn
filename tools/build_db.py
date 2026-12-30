import collections
import hashlib
import json
import os
import re
import sqlite3
import sys
import unicodedata

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
HSK_DIR = os.path.join(ROOT, 'resources', 'complete-hsk-vocabulary', 'wordlists', 'exclusive', 'newest')
VI_CACHE = os.path.join(ROOT, 'tools', 'data', 'vi_cache.json')
HANZI_GRAPHICS = os.path.join(ROOT, 'tools', 'data', 'graphics.txt')
OUT_DB = os.path.join(ROOT, 'app', 'src', 'main', 'assets', 'vocab.db')
OUT_DIR = os.path.join(ROOT, 'tools', 'out')

DB_VERSION = 4

HAN = re.compile(r'[\u3400-\u9fff]')
SURNAME = re.compile(r'^surname\b', re.I)
VARIANT = re.compile(r'^(old |archaic )?variant of\b', re.I)
VULGAR = re.compile(r'\b(vulgar|fuck|cunt)\b', re.I)

ZH_POS = {
    'n': 'n', 'nr': 'n', 'ns': 'n', 'nt': 'n', 'nz': 'n', 'ng': 'n', 's': 'n', 'f': 'n', 't': 'n', 'tg': 'n',
    'v': 'v', 'vn': 'v,n', 'vd': 'v', 'vg': 'v',
    'a': 'adj', 'an': 'adj', 'ad': 'adj', 'ag': 'adj', 'b': 'adj', 'z': 'adj',
    'd': 'adv', 'dg': 'adv',
    'r': 'pron', 'rg': 'pron',
    'c': 'conj', 'p': 'prep',
    'm': 'num', 'mq': 'num', 'mg': 'num', 'Mg': 'num',
    'q': 'mw', 'qv': 'mw', 'qt': 'mw',
    'u': 'part', 'y': 'part', 'k': 'part', 'h': 'part',
    'e': 'int', 'o': 'int',
    'i': 'idiom', 'l': 'phrase', 'j': 'abbr',
}


def stable_id(uid: str) -> int:
    return int(hashlib.sha1(uid.encode('utf-8')).hexdigest()[:13], 16)


def fold(s: str) -> str:
    s = s.replace('đ', 'd').replace('Đ', 'd')
    s = unicodedata.normalize('NFD', s)
    s = ''.join(c for c in s if unicodedata.category(c) != 'Mn')
    return re.sub(r'\s+', ' ', s.lower()).strip()


def dedupe(items):
    seen, out = set(), []
    for x in items:
        k = x.strip().lower()
        if k and k not in seen:
            seen.add(k)
            out.append(x.strip())
    return out


def short_meaning(meanings, limit=72):
    out = []
    for m in meanings:
        m2 = re.sub(r'\s*\([^)]*\)\s*', ' ', m).strip(' ;,') or m
        if m2.lower() in (o.lower() for o in out):
            continue
        if out and len('; '.join(out + [m2])) > limit:
            break
        out.append(m2)
        if len(out) == 3:
            break
    s = '; '.join(out)
    return s if len(s) <= limit + 25 else s[:limit + 22].rstrip() + '…'


def pinyin_display(p: str) -> str:
    p = p.replace('5', '').strip()
    sylls = [s for s in p.split() if s]
    merged = []
    for s in sylls:
        if s.lower() == 'r' and merged:
            merged[-1] += 'r'
        else:
            merged.append(s)
    out = ''
    for i, s in enumerate(merged):
        if i > 0 and fold(s)[:1] in 'aoe':
            out += "'"
        out += s
    return out


def load_hanzi(chars):
    if not os.path.exists(HANZI_GRAPHICS):
        print('!! graphics.txt missing:', HANZI_GRAPHICS)
        return []
    out = []
    with open(HANZI_GRAPHICS, encoding='utf-8') as f:
        for line in f:
            g = json.loads(line)
            if g['character'] in chars:
                out.append((
                    g['character'],
                    json.dumps(g['strokes'], separators=(',', ':')),
                    json.dumps(g['medians'], separators=(',', ':')),
                ))
    return out


def main():
    os.makedirs(OUT_DIR, exist_ok=True)
    os.makedirs(os.path.dirname(OUT_DB), exist_ok=True)
    vi_map = json.load(open(VI_CACHE, encoding='utf-8')) if os.path.exists(VI_CACHE) else {}

    rows = []
    seen_words = set()
    level_counts = collections.Counter()
    vi_hits = 0

    for lvl in range(1, 8):
        path = os.path.join(HSK_DIR, f'{lvl}.json')
        entries = json.load(open(path, encoding='utf-8'))
        for entry in entries:
            w = entry['simplified'].strip()
            if not w or w in seen_words:
                continue
            seen_words.add(w)

            primary, others = [], []
            for f in (entry.get('forms') or []):
                raw_p = f.get('transcriptions', {}).get('pinyin', '').strip()
                p_disp = pinyin_display(raw_p)
                trad = f.get('traditional', w).strip()
                ms = dedupe([m.strip() for m in (f.get('meanings') or []) if m.strip() and 'Kangxi radical' not in m])
                cls = f.get('classifiers') or []
                if not ms:
                    continue
                if all(SURNAME.match(m) for m in ms):
                    others.append({'p': p_disp, 'pn': raw_p, 't': trad, 'm': ms, 'c': cls, 'k': 'surname'})
                elif all(VARIANT.match(m) for m in ms):
                    others.append({'p': p_disp, 'pn': raw_p, 't': trad, 'm': ms, 'c': cls, 'k': 'variant'})
                elif all(VULGAR.search(m) for m in ms):
                    others.append({'p': p_disp, 'pn': raw_p, 't': trad, 'm': ms, 'c': cls, 'k': 'vulgar'})
                else:
                    primary.append({'p': p_disp, 'pn': raw_p, 't': trad, 'm': ms, 'c': cls})

            primary.sort(key=lambda f: (1 if (f['p'] and f['p'][0].isupper()) else 0))
            if not primary and others:
                primary = [others.pop(0)]
            if not primary:
                continue

            main_f = primary[0]
            clean_en = [m for m in main_f['m'] if not VULGAR.search(m)]
            meaning_en = short_meaning(clean_en or main_f['m'])
            meaning_vi = vi_map.get(w, '').strip()
            if meaning_vi:
                vi_hits += 1
            else:
                meaning_vi = meaning_en

            pos_codes = entry.get('pos') or []
            pos = ','.join(dedupe(sum([ZH_POS.get(c, '').split(',') for c in pos_codes], [])))
            pos = ','.join(p for p in pos.split(',') if p)

            detail = {
                's': [{'p': f['p'], 't': f['t'], 'm': f['m'], 'c': f['c']} for f in primary],
                'o': [{'p': f['p'], 't': f['t'], 'm': f['m'], 'k': f.get('k', '')} for f in others],
                'r': entry.get('radical', ''),
                'vi': meaning_vi,
                'en': meaning_en,
            }

            uid = f'zh:{w}'
            freq = int(entry.get('frequency') or 0)
            all_en = ' ; '.join(m for f in primary for m in f['m'])
            rows.append(dict(
                id=stable_id(uid),
                uid=uid,
                lang='zh',
                level=lvl,
                ord=0,
                headword=w,
                reading=main_f['p'],
                roman=main_f['pn'],
                pos=pos,
                meaning=meaning_vi,
                meaning_en=meaning_en,
                topic='',
                detail=json.dumps(detail, ensure_ascii=False),
                quiz=1 if clean_en else 0,
                freq=freq,
                s_head=w + ' ' + ''.join(dedupe([f['t'] for f in primary])),
                s_read=' '.join(dedupe([re.sub(r"[\s']", '', fold(f['p'])) for f in primary + others])),
                s_mean=fold(meaning_vi + ' ' + all_en),
            ))
            level_counts[lvl] += 1

    rows.sort(key=lambda r: (r['level'], r['freq'] or 10 ** 9, r['headword']))
    ord_c = collections.Counter()
    for r in rows:
        ord_c[r['level']] += 1
        r['ord'] = ord_c[r['level']]

    chars = {c for r in rows for c in r['headword'] if HAN.match(c)}
    hanzi = load_hanzi(chars)

    if os.path.exists(OUT_DB):
        os.remove(OUT_DB)
    db = sqlite3.connect(OUT_DB)
    db.executescript(f'''
        PRAGMA user_version = {DB_VERSION};
        CREATE TABLE word (
            id INTEGER PRIMARY KEY, uid TEXT NOT NULL, lang TEXT NOT NULL, level INTEGER NOT NULL,
            ord INTEGER NOT NULL, headword TEXT NOT NULL, reading TEXT NOT NULL, roman TEXT NOT NULL,
            pos TEXT NOT NULL, meaning TEXT NOT NULL, meaning_en TEXT NOT NULL, topic TEXT NOT NULL,
            detail TEXT NOT NULL, quiz INTEGER NOT NULL, freq INTEGER NOT NULL,
            s_head TEXT NOT NULL, s_read TEXT NOT NULL, s_mean TEXT NOT NULL);
        CREATE INDEX word_lang_level ON word(lang, level, ord);
        CREATE INDEX word_headword ON word(headword);
        CREATE VIRTUAL TABLE word_fts USING fts4(content="word", s_head, s_read, s_mean);
        CREATE TABLE hanzi (ch TEXT PRIMARY KEY, strokes TEXT NOT NULL, medians TEXT NOT NULL);
        CREATE TABLE meta (k TEXT PRIMARY KEY, v TEXT NOT NULL);
    ''')
    cols = ['id', 'uid', 'lang', 'level', 'ord', 'headword', 'reading', 'roman', 'pos', 'meaning', 'meaning_en',
            'topic', 'detail', 'quiz', 'freq', 's_head', 's_read', 's_mean']
    db.executemany(
        f'INSERT INTO word ({",".join(cols)}) VALUES ({",".join("?" * len(cols))})',
        [[r[c] for c in cols] for r in rows],
    )
    db.execute('INSERT INTO word_fts(docid, s_head, s_read, s_mean) SELECT id, s_head, s_read, s_mean FROM word')
    db.executemany('INSERT INTO hanzi VALUES (?,?,?)', hanzi)
    db.execute('INSERT INTO meta VALUES (?,?)', ('version', str(DB_VERSION)))
    db.commit()
    db.execute('VACUUM')
    db.close()

    with open(os.path.join(OUT_DIR, 'data_report.md'), 'w', encoding='utf-8') as f:
        f.write('# HSK 3.0 (newest) Build Report\n\n')
        f.write(f'- Total Chinese words: {len(rows)}\n')
        f.write(f'- Vietnamese + English bilingual coverage: {vi_hits}/{len(rows)}\n')
        f.write(f'- Hanzi stroke data: {len(hanzi)}/{len(chars)} characters\n')
        f.write(f'- DB size: {os.path.getsize(OUT_DB) / 1e6:.2f} MB\n\n')
        for k in range(1, 8):
            lbl = 'HSK 7-9' if k == 7 else f'HSK {k}'
            f.write(f'- {lbl}: {level_counts[k]}\n')

    print(f'Built HSK 3.0 DB: words={len(rows)} vi={vi_hits}/{len(rows)} hanzi={len(hanzi)}/{len(chars)} db={os.path.getsize(OUT_DB)/1e6:.2f}MB')
    for k in range(1, 8):
        print(f'  Level {k}: {level_counts[k]}')


if __name__ == '__main__':
    sys.stdout.reconfigure(encoding='utf-8')
    main()
