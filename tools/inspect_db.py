import os
import sqlite3
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
DB = os.path.join(ROOT, 'app', 'src', 'main', 'assets', 'vocab.db')

sys.stdout.reconfigure(encoding='utf-8')
db = sqlite3.connect(DB)

if len(sys.argv) > 1:
    for row in db.execute(sys.argv[1]):
        print(row)
else:
    sql = "SELECT level, headword, reading, meaning, meaning_en FROM word WHERE headword IN ('上','给','看','说','听','便宜','右','手表','兴趣')"
    for row in db.execute(sql):
        print(row)
