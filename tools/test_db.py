import os, sqlite3, sys

DB = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), 'app', 'src', 'main', 'assets', 'vocab.db')


def main():
    assert os.path.exists(DB), 'vocab.db missing'
    db = sqlite3.connect(DB)

    langs = db.execute('SELECT DISTINCT lang FROM word').fetchall()
    assert langs == [('zh',)], f'Expected Chinese-only DB, got {langs}'

    total = db.execute('SELECT COUNT(*) FROM word').fetchone()[0]
    assert total >= 10000, f'Expected ~10,057 HSK 3.0 words, got {total}'

    levels = dict(db.execute('SELECT level, COUNT(*) FROM word GROUP BY level').fetchall())
    print('Levels:', levels)
    assert set(levels.keys()) == {1, 2, 3, 4, 5, 6, 7}, f'Expected 7 levels (HSK 1-6 + 7-9), got {levels}'

    dups = db.execute('SELECT headword, COUNT(*) c FROM word GROUP BY headword HAVING c > 1').fetchall()
    assert not dups, f'Duplicate headwords: {dups[:5]}'

    empty = db.execute("SELECT COUNT(*) FROM word WHERE TRIM(meaning) = '' OR TRIM(meaning_en) = ''").fetchone()[0]
    assert empty == 0, f'Empty meanings: {empty}'

    # FTS4 finds by Vietnamese (no accent) AND by English
    vi_res = db.execute("SELECT w.headword FROM word_fts f JOIN word w ON w.id = f.docid WHERE word_fts MATCH 'ban lam viec'").fetchall()
    en_res = db.execute("SELECT w.headword FROM word_fts f JOIN word w ON w.id = f.docid WHERE word_fts MATCH 'hobby'").fetchall()
    assert any(r[0] == '桌子' for r in vi_res), f'VI FTS failed: {vi_res[:5]}'
    assert any(r[0] == '爱好' for r in en_res), f'EN FTS failed: {en_res[:5]}'

    hanzi = db.execute('SELECT COUNT(*) FROM hanzi').fetchone()[0]
    assert hanzi > 2500, f'Expected >2500 Hanzi stroke records, got {hanzi}'

    print(f'ALL HSK 3.0 DB INVARIANTS PASSED! total={total} hanzi={hanzi}')


if __name__ == '__main__':
    sys.stdout.reconfigure(encoding='utf-8')
    main()
