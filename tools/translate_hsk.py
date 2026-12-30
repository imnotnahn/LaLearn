import concurrent.futures
import json
import os
import re
import sqlite3
import sys
import time
import urllib.parse
import urllib.request

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OLD_DB = os.path.join(ROOT, 'app', 'src', 'main', 'assets', 'vocab.db')
HSK_DIR = os.path.join(ROOT, 'resources', 'complete-hsk-vocabulary', 'wordlists', 'exclusive', 'newest')
CACHE_PATH = os.path.join(ROOT, 'tools', 'data', 'vi_cache.json')

SURNAME = re.compile(r'^surname\b', re.I)
VARIANT = re.compile(r'^(old |archaic )?variant of\b', re.I)


def pick_primary_en(entry):
    forms = entry.get('forms') or []
    good = []
    for f in forms:
        p = f.get('transcriptions', {}).get('pinyin', '')
        ms = [m.strip() for m in (f.get('meanings') or []) if m.strip()]
        useful = [m for m in ms if not SURNAME.match(m) and not VARIANT.match(m)]
        if useful:
            good.append((1 if (p and p[0].isupper()) else 0, useful))
    good.sort(key=lambda x: x[0])
    chosen = good[0][1] if good else (forms[0]['meanings'] if forms and forms[0].get('meanings') else [])
    # Clean concise English summary (up to 3 senses)
    short = '; '.join(chosen[:3])
    return short[:180]


def translate_batch(items):
    """Translate list of (word, en_text) via Google Translate free endpoint."""
    joined = '\n'.join(text.replace('\n', ' ') for _, text in items)
    url = 'https://translate.googleapis.com/translate_a/single?' + urllib.parse.urlencode({
        'client': 'gtx', 'sl': 'en', 'tl': 'vi', 'dt': 't', 'q': joined,
    })
    for attempt in range(4):
        try:
            req = urllib.request.Request(url, headers={'User-Agent': 'Mozilla/5.0'})
            with urllib.request.urlopen(req, timeout=20) as r:
                data = json.loads(r.read().decode('utf-8'))
            full = ''.join(seg[0] for seg in data[0] if seg and seg[0])
            lines = full.split('\n')
            if len(lines) == len(items):
                return [(w, vi.strip()) for (w, _), vi in zip(items, lines)]
            # Fallback: translate individually if line count drifted
            out = []
            for w, en in items:
                u2 = 'https://translate.googleapis.com/translate_a/single?' + urllib.parse.urlencode({
                    'client': 'gtx', 'sl': 'en', 'tl': 'vi', 'dt': 't', 'q': en,
                })
                with urllib.request.urlopen(urllib.request.Request(u2, headers={'User-Agent': 'Mozilla/5.0'}), timeout=15) as r2:
                    d2 = json.loads(r2.read().decode('utf-8'))
                out.append((w, ''.join(seg[0] for seg in d2[0] if seg and seg[0]).strip()))
            return out
        except Exception:
            time.sleep(1.0 * (attempt + 1))
    return []


def main():
    os.makedirs(os.path.dirname(CACHE_PATH), exist_ok=True)
    cache = json.load(open(CACHE_PATH, encoding='utf-8')) if os.path.exists(CACHE_PATH) else {}

    # Seed from existing vocab.db Chinese Vietnamese meanings
    if os.path.exists(OLD_DB):
        try:
            db = sqlite3.connect(OLD_DB)
            for hw, m in db.execute("SELECT headword, meaning FROM word WHERE lang='zh'"):
                if hw and m and hw not in cache:
                    cache[hw] = m
            db.close()
        except Exception as e:
            print('Old DB seed note:', e)

    # Collect all HSK 3.0 newest words
    missing = []
    seen = set()
    for lvl in range(1, 8):
        path = os.path.join(HSK_DIR, f'{lvl}.json')
        for entry in json.load(open(path, encoding='utf-8')):
            w = entry['simplified']
            if w in seen:
                continue
            seen.add(w)
            if w not in cache or not cache[w].strip():
                en = pick_primary_en(entry)
                if en:
                    missing.append((w, en))

    print(f'Total unique HSK3.0 words: {len(seen)} | cached VI: {len(seen) - len(missing)} | to translate: {len(missing)}', flush=True)
    if missing:
        batches = [missing[i:i + 25] for i in range(0, len(missing), 25)]
        done = 0
        with concurrent.futures.ThreadPoolExecutor(max_workers=8) as ex:
            futs = [ex.submit(translate_batch, b) for b in batches]
            for fut in concurrent.futures.as_completed(futs):
                res = fut.result()
                for w, vi in res:
                    if vi:
                        cache[w] = vi
                done += 1
                if done % 40 == 0 or done == len(batches):
                    print(f'  batches {done}/{len(batches)} (cached={len(cache)})', flush=True)
                    with open(CACHE_PATH, 'w', encoding='utf-8') as f:
                        json.dump(cache, f, ensure_ascii=False)
        with open(CACHE_PATH, 'w', encoding='utf-8') as f:
            json.dump(cache, f, ensure_ascii=False)
    print('Done! Cache entries:', len(cache))


if __name__ == '__main__':
    sys.stdout.reconfigure(encoding='utf-8')
    main()
