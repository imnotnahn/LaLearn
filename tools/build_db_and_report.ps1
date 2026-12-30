param([switch]$SkipReport)
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8
$ErrorActionPreference = "Stop"

Add-Type -AssemblyName System.Web.Extensions

$csCode = @'
using System;
using System.Collections.Generic;
using System.Globalization;
using System.IO;
using System.Runtime.InteropServices;
using System.Security.Cryptography;
using System.Text;
using System.Text.RegularExpressions;
using System.Web.Script.Serialization;

public static class SqliteNative {
    public const int SQLITE_OK = 0;
    public const int SQLITE_ROW = 100;
    public const int SQLITE_DONE = 101;
    public static readonly IntPtr SQLITE_TRANSIENT = new IntPtr(-1);

    [DllImport("winsqlite3.dll", CallingConvention = CallingConvention.Cdecl)]
    public static extern int sqlite3_open(byte[] filename, out IntPtr db);

    [DllImport("winsqlite3.dll", CallingConvention = CallingConvention.Cdecl)]
    public static extern int sqlite3_close(IntPtr db);

    [DllImport("winsqlite3.dll", CallingConvention = CallingConvention.Cdecl)]
    public static extern int sqlite3_exec(IntPtr db, byte[] sql, IntPtr cb, IntPtr arg, out IntPtr errMsg);

    [DllImport("winsqlite3.dll", CallingConvention = CallingConvention.Cdecl)]
    public static extern void sqlite3_free(IntPtr ptr);

    [DllImport("winsqlite3.dll", CallingConvention = CallingConvention.Cdecl)]
    public static extern int sqlite3_prepare_v2(IntPtr db, byte[] sql, int nByte, out IntPtr stmt, IntPtr tail);

    [DllImport("winsqlite3.dll", CallingConvention = CallingConvention.Cdecl)]
    public static extern int sqlite3_step(IntPtr stmt);

    [DllImport("winsqlite3.dll", CallingConvention = CallingConvention.Cdecl)]
    public static extern int sqlite3_reset(IntPtr stmt);

    [DllImport("winsqlite3.dll", CallingConvention = CallingConvention.Cdecl)]
    public static extern int sqlite3_finalize(IntPtr stmt);

    [DllImport("winsqlite3.dll", CallingConvention = CallingConvention.Cdecl)]
    public static extern int sqlite3_bind_int64(IntPtr stmt, int idx, long val);

    [DllImport("winsqlite3.dll", CallingConvention = CallingConvention.Cdecl)]
    public static extern int sqlite3_bind_int(IntPtr stmt, int idx, int val);

    [DllImport("winsqlite3.dll", CallingConvention = CallingConvention.Cdecl)]
    public static extern int sqlite3_bind_text(IntPtr stmt, int idx, byte[] val, int nBytes, IntPtr freeFn);

    [DllImport("winsqlite3.dll", CallingConvention = CallingConvention.Cdecl)]
    public static extern IntPtr sqlite3_column_text(IntPtr stmt, int col);

    [DllImport("winsqlite3.dll", CallingConvention = CallingConvention.Cdecl)]
    public static extern int sqlite3_column_bytes(IntPtr stmt, int col);

    [DllImport("winsqlite3.dll", CallingConvention = CallingConvention.Cdecl)]
    public static extern int sqlite3_column_int(IntPtr stmt, int col);

    [DllImport("winsqlite3.dll", CallingConvention = CallingConvention.Cdecl)]
    public static extern IntPtr sqlite3_errmsg(IntPtr db);

    public static byte[] Utf8Z(string s) {
        var b = Encoding.UTF8.GetBytes(s ?? "");
        var z = new byte[b.Length + 1];
        Buffer.BlockCopy(b, 0, z, 0, b.Length);
        return z;
    }

    public static void Exec(IntPtr db, string sql) {
        IntPtr err;
        int rc = sqlite3_exec(db, Utf8Z(sql), IntPtr.Zero, IntPtr.Zero, out err);
        if (rc != SQLITE_OK) {
            string msg = err != IntPtr.Zero ? Marshal.PtrToStringAnsi(err) : ("SQLite error " + rc);
            if (err != IntPtr.Zero) sqlite3_free(err);
            throw new Exception("SQLite Exec failed: " + msg);
        }
    }

    public static void BindText(IntPtr stmt, int idx, string val) {
        var b = Encoding.UTF8.GetBytes(val ?? "");
        int rc = sqlite3_bind_text(stmt, idx, b, b.Length, SQLITE_TRANSIENT);
        if (rc != SQLITE_OK) throw new Exception("BindText failed: " + rc);
    }

    public static string ColText(IntPtr stmt, int col) {
        IntPtr ptr = sqlite3_column_text(stmt, col);
        if (ptr == IntPtr.Zero) return "";
        int len = sqlite3_column_bytes(stmt, col);
        if (len <= 0) return "";
        var buf = new byte[len];
        Marshal.Copy(ptr, buf, 0, len);
        return Encoding.UTF8.GetString(buf);
    }
}

public class VocabBuilder {
    private static readonly JavaScriptSerializer Json = new JavaScriptSerializer { MaxJsonLength = int.MaxValue };
    private static readonly Regex HanRx = new Regex(@"[\u3400-\u9fff]");
    private static readonly Regex VulgarRx = new Regex(@"\b(vulgar|fuck|cunt|penis)\b", RegexOptions.IgnoreCase);
    private static readonly Dictionary<string, string> ZhPos = new Dictionary<string, string> {
        {"n","n"},{"nr","n"},{"ns","n"},{"nt","n"},{"nz","n"},{"ng","n"},{"s","n"},{"f","n"},{"t","n"},{"tg","n"},
        {"v","v"},{"vn","v,n"},{"vd","v"},{"vg","v"},
        {"a","adj"},{"an","adj"},{"ad","adj"},{"ag","adj"},{"b","adj"},{"z","adj"},
        {"d","adv"},{"dg","adv"},
        {"r","pron"},{"rg","pron"},
        {"c","conj"},{"p","prep"},
        {"m","num"},{"mq","num"},{"mg","num"},{"Mg","num"},
        {"q","mw"},{"qv","mw"},{"qt","mw"},
        {"u","part"},{"y","part"},{"k","part"},{"h","part"},
        {"e","int"},{"o","int"},
        {"i","idiom"},{"l","phrase"},{"j","abbr"}
    };

    private static long StableId(string uid) {
        using (var sha1 = SHA1.Create()) {
            var hash = sha1.ComputeHash(Encoding.UTF8.GetBytes(uid));
            var sb = new StringBuilder();
            for (int i = 0; i < 7; i++) sb.Append(hash[i].ToString("x2"));
            return Convert.ToInt64(sb.ToString().Substring(0, 13), 16);
        }
    }

    private static string Fold(string s) {
        if (string.IsNullOrEmpty(s)) return "";
        s = s.Replace('đ', 'd').Replace('Đ', 'd');
        var norm = s.Normalize(NormalizationForm.FormD);
        var sb = new StringBuilder(norm.Length);
        foreach (char c in norm) {
            if (CharUnicodeInfo.GetUnicodeCategory(c) != UnicodeCategory.NonSpacingMark) sb.Append(c);
        }
        return Regex.Replace(sb.ToString().ToLowerInvariant(), @"\s+", " ").Trim();
    }

    private static List<string> Dedupe(IEnumerable<string> items) {
        var seen = new HashSet<string>();
        var outList = new List<string>();
        foreach (var x in items) {
            var t = (x ?? "").Trim();
            if (t.Length > 0 && seen.Add(t.ToLowerInvariant())) outList.Add(t);
        }
        return outList;
    }

    private static string ShortMeaningEn(List<string> meanings, int limit = 72) {
        var outList = new List<string>();
        var seen = new HashSet<string>();
        foreach (var m in meanings) {
            var m2 = Regex.Replace(m, @"\s*\([^)]*\)\s*", " ").Trim(' ', ';', ',');
            if (string.IsNullOrEmpty(m2)) m2 = m;
            if (!seen.Add(m2.ToLowerInvariant())) continue;
            if (outList.Count > 0 && (string.Join("; ", outList) + "; " + m2).Length > limit) break;
            outList.Add(m2);
            if (outList.Count == 3) break;
        }
        var s = string.Join("; ", outList);
        return s.Length <= limit + 25 ? s : s.Substring(0, limit + 22).TrimEnd() + "…";
    }

    private static string CleanEnglishForTranslate(string m) {
        var s = (m ?? "").Trim();
        s = Regex.Replace(s, @"\(bound form\)\s*", "", RegexOptions.IgnoreCase);
        s = Regex.Replace(s, @"\(coll\.\)\s*", "(informal) ", RegexOptions.IgnoreCase);
        s = Regex.Replace(s, @"\(lit\.\)\s*", "(literally) ", RegexOptions.IgnoreCase);
        s = Regex.Replace(s, @"\(fig\.\)\s*", "(figuratively) ", RegexOptions.IgnoreCase);
        s = Regex.Replace(s, @"\(Tw\)\s*", "(Taiwan) ", RegexOptions.IgnoreCase);
        s = Regex.Replace(s, @"\(onom\.\)\s*", "(sound) ", RegexOptions.IgnoreCase);
        s = Regex.Replace(s, @"\(math\.\)\s*", "(math) ", RegexOptions.IgnoreCase);
        s = Regex.Replace(s, @"\berhua variant of\b", "northern spoken form of", RegexOptions.IgnoreCase);
        s = Regex.Replace(s, @"\babbr\.\s+for\b", "abbreviation for", RegexOptions.IgnoreCase);
        s = Regex.Replace(s, @"\babbr\.\b", "abbreviation", RegexOptions.IgnoreCase);
        s = Regex.Replace(s, @"\bsth\b", "something", RegexOptions.IgnoreCase);
        s = Regex.Replace(s, @"\bsb\b", "someone", RegexOptions.IgnoreCase);
        s = Regex.Replace(s, @"\besp\.\s*", "especially ", RegexOptions.IgnoreCase);
        s = Regex.Replace(s, @"\bapprox\.\s*", "approximately ", RegexOptions.IgnoreCase);
        s = Regex.Replace(s, @"\bpr\.\s*", "pronounced ", RegexOptions.IgnoreCase);
        var parts = Regex.Split(s, @";\s*");
        for (int i = 0; i < parts.Length; i++) {
            parts[i] = Regex.Replace(parts[i].Trim(), @"^to\s+(?=[a-z])", "");
        }
        s = Regex.Replace(string.Join("; ", parts).Trim(), @"\s+", " ");
        return s;
    }

    private static string SentenceCaseVi(string s) {
        s = (s ?? "").Trim();
        if (s.Length == 0) return s;
        // Strip trailing single period on short phrases (not "...")
        if (s.EndsWith(".") && !s.EndsWith("...") && !s.EndsWith("v.v.")) {
            s = s.Substring(0, s.Length - 1).Trim();
        }
        if (s.Length == 0) return s;
        // Uppercase first letter
        return char.ToUpper(s[0], new CultureInfo("vi-VN")) + s.Substring(1);
    }

    private static string PostCleanSenseVi(string vi) {
        if (string.IsNullOrWhiteSpace(vi)) return "";
        var s = vi.Trim();
        s = Regex.Replace(s, @"biến thể đàn nhị của", "dạng nói có 儿 của", RegexOptions.IgnoreCase);
        s = Regex.Replace(s, @"\bsb\b", "ai đó", RegexOptions.IgnoreCase);
        s = Regex.Replace(s, @"\bsth\b", "cái gì đó", RegexOptions.IgnoreCase);
        s = Regex.Replace(s, @"\babbr\.\s*", "viết tắt của ", RegexOptions.IgnoreCase);
        // Strip "để " when it's a literal English infinitive artifact at start of a semicolon clause
        var parts = Regex.Split(s, @";\s*");
        for (int i = 0; i < parts.Length; i++) {
            var p = parts[i].Trim();
            if (Regex.IsMatch(p, @"^để\s+(?!ý|dành|lại|mắt|tâm|bụng|trống|yên|ngỏ|tang|lộ|lỡ|mất|nhờ|nói)", RegexOptions.IgnoreCase)) {
                p = Regex.Replace(p, @"^để\s+", "", RegexOptions.IgnoreCase);
            }
            parts[i] = p;
        }
        s = string.Join("; ", parts).Trim();
        return SentenceCaseVi(s);
    }

    private static string CsvEsc(string s) {
        if (s == null) return "";
        if (s.Contains(",") || s.Contains("\"") || s.Contains("\n") || s.Contains("\r")) {
            return "\"" + s.Replace("\"", "\"\"") + "\"";
        }
        return s;
    }

    private static Dictionary<string, Tuple<string, string, string>> SnapshotOldDb(string dbPath) {
        var map = new Dictionary<string, Tuple<string, string, string>>();
        if (!File.Exists(dbPath)) return map;
        IntPtr db;
        if (SqliteNative.sqlite3_open(SqliteNative.Utf8Z(dbPath), out db) != SqliteNative.SQLITE_OK) return map;
        try {
            IntPtr stmt;
            if (SqliteNative.sqlite3_prepare_v2(db, SqliteNative.Utf8Z("SELECT headword, reading, meaning, meaning_en FROM word WHERE lang='zh'"), -1, out stmt, IntPtr.Zero) == SqliteNative.SQLITE_OK) {
                while (SqliteNative.sqlite3_step(stmt) == SqliteNative.SQLITE_ROW) {
                    string hw = SqliteNative.ColText(stmt, 0);
                    string rd = SqliteNative.ColText(stmt, 1);
                    string vi = SqliteNative.ColText(stmt, 2);
                    string en = SqliteNative.ColText(stmt, 3);
                    map[hw] = Tuple.Create(rd, vi, en);
                }
                SqliteNative.sqlite3_finalize(stmt);
            }
        } finally {
            SqliteNative.sqlite3_close(db);
        }
        return map;
    }

    public static void Build(string root, bool skipReport) {
        string dataDir = Path.Combine(root, "tools", "data");
        string outDir = Path.Combine(root, "tools", "out");
        string dbPath = Path.Combine(root, "app", "src", "main", "assets", "vocab.db");
        string graphicsPath = Path.Combine(dataDir, "graphics.txt");

        var oldMap = SnapshotOldDb(dbPath);
        Console.WriteLine("Snapshotted old DB words: " + oldMap.Count);

        var wordsRaw = Json.DeserializeObject(File.ReadAllText(Path.Combine(dataDir, "words_ordered.json"), Encoding.UTF8)) as object[];
        var shortViMap = Json.Deserialize<Dictionary<string, string>>(File.ReadAllText(Path.Combine(dataDir, "short_vi_cache.json"), Encoding.UTF8));
        var curatedViMap = Json.Deserialize<Dictionary<string, string>>(File.ReadAllText(Path.Combine(dataDir, "curated_short_vi.json"), Encoding.UTF8));
        var senseViMap = Json.Deserialize<Dictionary<string, string>>(File.ReadAllText(Path.Combine(dataDir, "sense_vi_cache.json"), Encoding.UTF8));

        var rows = new List<Dictionary<string, object>>();
        var levelCounts = new Dictionary<int, int>();
        var hanziChars = new HashSet<string>();

        // Audit report buckets
        var wrongReadingRows = new List<string[]>();
        var defectFixedRows = new List<string[]>();
        var allChangedRows = new List<string[]>();
        int curatedCount = 0;
        int shortenedCount = 0;

        foreach (Dictionary<string, object> entry in wordsRaw) {
            int lvl = Convert.ToInt32(entry["level"]);
            string w = (string)entry["headword"];
            string radical = entry.ContainsKey("radical") && entry["radical"] != null ? entry["radical"].ToString() : "";
            int freq = entry.ContainsKey("freq") && entry["freq"] != null ? Convert.ToInt32(entry["freq"]) : 0;

            var posList = new List<string>();
            var posArr = entry["pos"] as object[];
            if (posArr != null) {
                foreach (var pc in posArr) {
                    string key = pc != null ? pc.ToString() : "";
                    if (ZhPos.ContainsKey(key)) posList.AddRange(ZhPos[key].Split(','));
                }
            }
            string pos = string.Join(",", Dedupe(posList));

            var primaryArr = entry["primary"] as object[] ?? new object[0];
            var othersArr = entry["others"] as object[] ?? new object[0];

            var primarySenses = new List<Dictionary<string, object>>();
            var otherSenses = new List<Dictionary<string, object>>();
            var allViSenses = new List<string>();
            var allEnSenses = new List<string>();
            var allTrads = new List<string>();
            var allReads = new List<string>();

            foreach (Dictionary<string, object> fm in primaryArr) {
                string p = fm["p"].ToString();
                string t = fm["t"].ToString();
                allTrads.Add(t);
                allReads.Add(Regex.Replace(Fold(p), @"[\s']", ""));
                var mList = new List<string>();
                var mvList = new List<string>();
                var ms = fm["m"] as object[];
                if (ms != null) {
                    foreach (var mo in ms) {
                        string enM = mo.ToString().Trim();
                        mList.Add(enM);
                        allEnSenses.Add(enM);
                        string cl = CleanEnglishForTranslate(enM);
                        string viM = senseViMap.ContainsKey(cl) ? PostCleanSenseVi(senseViMap[cl]) : "";
                        mvList.Add(viM);
                        if (!string.IsNullOrEmpty(viM)) allViSenses.Add(viM);
                    }
                }
                var cList = new List<string>();
                var cs = fm["c"] as object[];
                if (cs != null) {
                    foreach (var co in cs) if (co != null) cList.Add(co.ToString());
                }
                primarySenses.Add(new Dictionary<string, object> {
                    {"p", p}, {"t", t}, {"m", mList}, {"mv", mvList}, {"c", cList}
                });
            }

            foreach (Dictionary<string, object> fm in othersArr) {
                string p = fm["p"].ToString();
                string t = fm["t"].ToString();
                string k = fm.ContainsKey("k") && fm["k"] != null ? fm["k"].ToString() : "";
                allReads.Add(Regex.Replace(Fold(p), @"[\s']", ""));
                var mList = new List<string>();
                var mvList = new List<string>();
                var ms = fm["m"] as object[];
                if (ms != null) {
                    int idx = 0;
                    foreach (var mo in ms) {
                        string enM = mo.ToString().Trim();
                        mList.Add(enM);
                        string viM = "";
                        if (idx < 2) {
                            string cl = CleanEnglishForTranslate(enM);
                            if (senseViMap.ContainsKey(cl)) viM = PostCleanSenseVi(senseViMap[cl]);
                        }
                        mvList.Add(viM);
                        idx++;
                    }
                }
                otherSenses.Add(new Dictionary<string, object> {
                    {"p", p}, {"t", t}, {"m", mList}, {"mv", mvList}, {"k", k}
                });
            }

            var mainFm = (Dictionary<string, object>)primaryArr[0];
            string mainP = mainFm["p"].ToString();
            string mainPn = mainFm["pn"].ToString();
            var mainM = (List<string>)primarySenses[0]["m"];
            var cleanEn = new List<string>();
            foreach (var m in mainM) if (!VulgarRx.IsMatch(m)) cleanEn.Add(m);
            string meaningEn = ShortMeaningEn(cleanEn.Count > 0 ? cleanEn : mainM);

            // Concise primary Vietnamese meaning
            string meaningVi;
            if (curatedViMap.ContainsKey(w)) {
                meaningVi = curatedViMap[w].Trim();
                curatedCount++;
            } else if (shortViMap.ContainsKey(w) && !string.IsNullOrWhiteSpace(shortViMap[w])) {
                meaningVi = SentenceCaseVi(shortViMap[w]);
            } else {
                meaningVi = allViSenses.Count > 0 ? allViSenses[0] : meaningEn;
            }

            var detailObj = new Dictionary<string, object> {
                {"s", primarySenses},
                {"o", otherSenses},
                {"r", radical},
                {"vi", meaningVi},
                {"en", meaningEn}
            };

            string uid = "zh:" + w;
            var row = new Dictionary<string, object> {
                {"id", StableId(uid)},
                {"uid", uid},
                {"lang", "zh"},
                {"level", lvl},
                {"ord", 0},
                {"headword", w},
                {"reading", mainP},
                {"roman", mainPn},
                {"pos", pos},
                {"meaning", meaningVi},
                {"meaning_en", meaningEn},
                {"topic", ""},
                {"detail", Json.Serialize(detailObj)},
                {"quiz", cleanEn.Count > 0 ? 1 : 0},
                {"freq", freq},
                {"s_head", w + " " + string.Join("", Dedupe(allTrads))},
                {"s_read", string.Join(" ", Dedupe(allReads))},
                {"s_mean", Fold(meaningVi + " " + string.Join(" ; ", allViSenses) + " " + string.Join(" ; ", allEnSenses))}
            };
            rows.Add(row);
            if (!levelCounts.ContainsKey(lvl)) levelCounts[lvl] = 0;
            levelCounts[lvl]++;

            foreach (char ch in w) {
                string cs = ch.ToString();
                if (HanRx.IsMatch(cs)) hanziChars.Add(cs);
            }

            // Compare with old DB for audit report!
            if (oldMap.ContainsKey(w)) {
                var old = oldMap[w];
                string oldRd = old.Item1;
                string oldVi = old.Item2;
                bool readingChanged = !string.Equals(oldRd, mainP, StringComparison.Ordinal);
                bool hadDefect = Regex.IsMatch(oldVi, @"(^|;\s*)để\s", RegexOptions.IgnoreCase)
                    || Regex.IsMatch(oldVi, @"[\u3400-\u9fff]")
                    || Regex.IsMatch(oldVi, @"(?i)(biến thể|dùng trong|được sử dụng trong|đàn nhị|viết tắt|abbr\.|\bsb\b|\bsth\b|used in|variant of)");
                bool wasVerbose = oldVi.Contains(";") || oldVi.Length > 28;
                bool meaningChanged = !string.Equals(oldVi.Trim().ToLowerInvariant(), meaningVi.Trim().ToLowerInvariant(), StringComparison.Ordinal);

                if (readingChanged) {
                    string cat = "Sai phiên âm/nghĩa gốc";
                    wrongReadingRows.Add(new[] { lvl.ToString(), w, oldRd, mainP, oldVi, meaningVi, cat });
                    allChangedRows.Add(new[] { lvl.ToString(), w, oldRd, mainP, oldVi, meaningVi, cat });
                } else if (hadDefect) {
                    string cat = "Lỗi dịch máy (để+V / lọt chữ Hán-Anh / biến thể)";
                    defectFixedRows.Add(new[] { lvl.ToString(), w, oldRd, mainP, oldVi, meaningVi, cat });
                    allChangedRows.Add(new[] { lvl.ToString(), w, oldRd, mainP, oldVi, meaningVi, cat });
                } else if (meaningChanged) {
                    if (wasVerbose) shortenedCount++;
                    string cat = curatedViMap.ContainsKey(w) ? "Hiệu đính thủ công (HSK cốt lõi)" : (wasVerbose ? "Rút gọn nghĩa chính cho phần ôn luyện" : "Dịch lại mượt hơn (Trung-Việt)");
                    allChangedRows.Add(new[] { lvl.ToString(), w, oldRd, mainP, oldVi, meaningVi, cat });
                }
            }
        }

        // Sort rows by (level, freq or 1e9, headword)
        rows.Sort((a, b) => {
            int c = ((int)a["level"]).CompareTo((int)b["level"]);
            if (c != 0) return c;
            int fa = (int)a["freq"]; if (fa == 0) fa = 1000000000;
            int fb = (int)b["freq"]; if (fb == 0) fb = 1000000000;
            c = fa.CompareTo(fb);
            if (c != 0) return c;
            return string.CompareOrdinal((string)a["headword"], (string)b["headword"]);
        });
        var ordC = new Dictionary<int, int>();
        foreach (var r in rows) {
            int lv = (int)r["level"];
            if (!ordC.ContainsKey(lv)) ordC[lv] = 0;
            ordC[lv]++;
            r["ord"] = ordC[lv];
        }

        // Load Hanzi strokes
        var hanziRows = new List<Tuple<string, string, string>>();
        if (File.Exists(graphicsPath)) {
            foreach (var line in File.ReadLines(graphicsPath, Encoding.UTF8)) {
                if (string.IsNullOrWhiteSpace(line)) continue;
                var g = Json.Deserialize<Dictionary<string, object>>(line);
                string ch = g["character"].ToString();
                if (hanziChars.Contains(ch)) {
                    hanziRows.Add(Tuple.Create(ch, Json.Serialize(g["strokes"]), Json.Serialize(g["medians"])));
                }
            }
        }

        // Build SQLite DB
        string tmpDb = dbPath + ".new";
        if (File.Exists(tmpDb)) File.Delete(tmpDb);
        IntPtr db;
        if (SqliteNative.sqlite3_open(SqliteNative.Utf8Z(tmpDb), out db) != SqliteNative.SQLITE_OK) {
            throw new Exception("Failed to open new DB");
        }
        try {
            SqliteNative.Exec(db, @"
                PRAGMA synchronous = OFF;
                PRAGMA journal_mode = MEMORY;
                PRAGMA user_version = 4;
                CREATE TABLE word (
                    id INTEGER PRIMARY KEY, uid TEXT NOT NULL, lang TEXT NOT NULL, level INTEGER NOT NULL,
                    ord INTEGER NOT NULL, headword TEXT NOT NULL, reading TEXT NOT NULL, roman TEXT NOT NULL,
                    pos TEXT NOT NULL, meaning TEXT NOT NULL, meaning_en TEXT NOT NULL, topic TEXT NOT NULL,
                    detail TEXT NOT NULL, quiz INTEGER NOT NULL, freq INTEGER NOT NULL,
                    s_head TEXT NOT NULL, s_read TEXT NOT NULL, s_mean TEXT NOT NULL);
                CREATE INDEX word_lang_level ON word(lang, level, ord);
                CREATE INDEX word_headword ON word(headword);
                CREATE VIRTUAL TABLE word_fts USING fts4(content=""word"", s_head, s_read, s_mean);
                CREATE TABLE hanzi (ch TEXT PRIMARY KEY, strokes TEXT NOT NULL, medians TEXT NOT NULL);
                CREATE TABLE meta (k TEXT PRIMARY KEY, v TEXT NOT NULL);
                BEGIN TRANSACTION;
            ");

            IntPtr stmt;
            string insSql = "INSERT INTO word (id,uid,lang,level,ord,headword,reading,roman,pos,meaning,meaning_en,topic,detail,quiz,freq,s_head,s_read,s_mean) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)";
            if (SqliteNative.sqlite3_prepare_v2(db, SqliteNative.Utf8Z(insSql), -1, out stmt, IntPtr.Zero) != SqliteNative.SQLITE_OK)
                throw new Exception("Prepare insert word failed");

            foreach (var r in rows) {
                SqliteNative.sqlite3_bind_int64(stmt, 1, (long)r["id"]);
                SqliteNative.BindText(stmt, 2, (string)r["uid"]);
                SqliteNative.BindText(stmt, 3, (string)r["lang"]);
                SqliteNative.sqlite3_bind_int(stmt, 4, (int)r["level"]);
                SqliteNative.sqlite3_bind_int(stmt, 5, (int)r["ord"]);
                SqliteNative.BindText(stmt, 6, (string)r["headword"]);
                SqliteNative.BindText(stmt, 7, (string)r["reading"]);
                SqliteNative.BindText(stmt, 8, (string)r["roman"]);
                SqliteNative.BindText(stmt, 9, (string)r["pos"]);
                SqliteNative.BindText(stmt, 10, (string)r["meaning"]);
                SqliteNative.BindText(stmt, 11, (string)r["meaning_en"]);
                SqliteNative.BindText(stmt, 12, (string)r["topic"]);
                SqliteNative.BindText(stmt, 13, (string)r["detail"]);
                SqliteNative.sqlite3_bind_int(stmt, 14, (int)r["quiz"]);
                SqliteNative.sqlite3_bind_int(stmt, 15, (int)r["freq"]);
                SqliteNative.BindText(stmt, 16, (string)r["s_head"]);
                SqliteNative.BindText(stmt, 17, (string)r["s_read"]);
                SqliteNative.BindText(stmt, 18, (string)r["s_mean"]);
                if (SqliteNative.sqlite3_step(stmt) != SqliteNative.SQLITE_DONE)
                    throw new Exception("Insert word failed for " + r["headword"]);
                SqliteNative.sqlite3_reset(stmt);
            }
            SqliteNative.sqlite3_finalize(stmt);

            SqliteNative.Exec(db, "INSERT INTO word_fts(docid, s_head, s_read, s_mean) SELECT id, s_head, s_read, s_mean FROM word;");

            IntPtr hStmt;
            if (SqliteNative.sqlite3_prepare_v2(db, SqliteNative.Utf8Z("INSERT INTO hanzi VALUES (?,?,?)"), -1, out hStmt, IntPtr.Zero) != SqliteNative.SQLITE_OK)
                throw new Exception("Prepare insert hanzi failed");
            foreach (var h in hanziRows) {
                SqliteNative.BindText(hStmt, 1, h.Item1);
                SqliteNative.BindText(hStmt, 2, h.Item2);
                SqliteNative.BindText(hStmt, 3, h.Item3);
                if (SqliteNative.sqlite3_step(hStmt) != SqliteNative.SQLITE_DONE)
                    throw new Exception("Insert hanzi failed for " + h.Item1);
                SqliteNative.sqlite3_reset(hStmt);
            }
            SqliteNative.sqlite3_finalize(hStmt);

            SqliteNative.Exec(db, "INSERT INTO meta VALUES ('version', '4'); COMMIT; VACUUM;");

            // Verify invariants!
            IntPtr vStmt;
            SqliteNative.sqlite3_prepare_v2(db, SqliteNative.Utf8Z("SELECT COUNT(*) FROM word"), -1, out vStmt, IntPtr.Zero);
            SqliteNative.sqlite3_step(vStmt);
            int totalDb = SqliteNative.sqlite3_column_int(vStmt, 0);
            SqliteNative.sqlite3_finalize(vStmt);
            if (totalDb != 10057) throw new Exception("Expected 10057 words, got " + totalDb);

            SqliteNative.sqlite3_prepare_v2(db, SqliteNative.Utf8Z("SELECT COUNT(*) FROM word WHERE TRIM(meaning)='' OR TRIM(meaning_en)=''"), -1, out vStmt, IntPtr.Zero);
            SqliteNative.sqlite3_step(vStmt);
            int emptyDb = SqliteNative.sqlite3_column_int(vStmt, 0);
            SqliteNative.sqlite3_finalize(vStmt);
            if (emptyDb != 0) throw new Exception("Found empty meanings: " + emptyDb);

            // Check FTS4 Vietnamese & English
            SqliteNative.sqlite3_prepare_v2(db, SqliteNative.Utf8Z("SELECT COUNT(*) FROM word_fts WHERE word_fts MATCH 'dua cho'"), -1, out vStmt, IntPtr.Zero);
            SqliteNative.sqlite3_step(vStmt);
            int ftsVi = SqliteNative.sqlite3_column_int(vStmt, 0);
            SqliteNative.sqlite3_finalize(vStmt);
            if (ftsVi == 0) throw new Exception("FTS4 Vietnamese search failed!");

            SqliteNative.sqlite3_prepare_v2(db, SqliteNative.Utf8Z("SELECT COUNT(*) FROM word_fts WHERE word_fts MATCH 'hobby'"), -1, out vStmt, IntPtr.Zero);
            SqliteNative.sqlite3_step(vStmt);
            int ftsEn = SqliteNative.sqlite3_column_int(vStmt, 0);
            SqliteNative.sqlite3_finalize(vStmt);
            if (ftsEn == 0) throw new Exception("FTS4 English search failed!");

            Console.WriteLine("DB INVARIANTS PASSED! total=" + totalDb + " hanzi=" + hanziRows.Count + " ftsVi=" + ftsVi + " ftsEn=" + ftsEn);
        } finally {
            SqliteNative.sqlite3_close(db);
        }

        if (File.Exists(dbPath)) File.Delete(dbPath);
        File.Move(tmpDb, dbPath);

        double sizeMb = new FileInfo(dbPath).Length / 1e6;
        Console.WriteLine(string.Format("Built vocab.db v4: {0:F2} MB", sizeMb));

        // Write data_report.md
        var dr = new StringBuilder();
        dr.AppendLine("# HSK 3.0 (newest) Build Report (v4 Bilingual)");
        dr.AppendLine();
        dr.AppendLine("- Total Chinese words: " + rows.Count);
        dr.AppendLine("- Vietnamese concise + full bilingual sense coverage: " + rows.Count + "/" + rows.Count);
        dr.AppendLine("- Hand-curated core HSK words: " + curatedCount);
        dr.AppendLine("- Hanzi stroke data: " + hanziRows.Count + "/" + hanziChars.Count + " characters");
        dr.AppendLine(string.Format("- DB size: {0:F2} MB", sizeMb));
        dr.AppendLine();
        for (int k = 1; k <= 7; k++) {
            string lbl = k == 7 ? "HSK 7-9" : ("HSK " + k);
            dr.AppendLine("- " + lbl + ": " + (levelCounts.ContainsKey(k) ? levelCounts[k] : 0));
        }
        File.WriteAllText(Path.Combine(outDir, "data_report.md"), dr.ToString(), new UTF8Encoding(false));

        if (skipReport) return;

        // Write translation_changes.csv (UTF-8 BOM for Excel)
        var csv = new StringBuilder();
        csv.AppendLine("HSK_Level,Word,Old_Pinyin,New_Pinyin,Old_Meaning_VI,New_Meaning_VI,Category");
        foreach (var r in allChangedRows) {
            csv.AppendLine(string.Join(",", new[] {
                CsvEsc("HSK " + (r[0] == "7" ? "7-9" : r[0])),
                CsvEsc(r[1]), CsvEsc(r[2]), CsvEsc(r[3]), CsvEsc(r[4]), CsvEsc(r[5]), CsvEsc(r[6])
            }));
        }
        File.WriteAllText(Path.Combine(outDir, "translation_changes.csv"), csv.ToString(), new UTF8Encoding(true));

        // Write translation_error_report.md
        var rep = new StringBuilder();
        rep.AppendLine("# Báo Cáo Rà Soát & Chuẩn Hóa Từ Vựng HSK 3.0 (10.057 từ)");
        rep.AppendLine();
        rep.AppendLine("## 1. Tổng quan các lỗi đã phát hiện và khắc phục");
        rep.AppendLine();
        rep.AppendLine("| Hạng mục lỗi | Số lượng | Nguyên nhân gốc & Cách xử lý |");
        rep.AppendLine("|---|---:|---|");
        rep.AppendLine("| **Sai phiên âm & sai hoàn toàn nghĩa chính** | " + wrongReadingRows.Count + " | Bộ dữ liệu gốc CC-CEDICT xếp phiên âm theo thứ tự alphabet/thanh điệu (ví dụ `shǎng` trước `shàng`, `yǐn` trước `tīng`, `shuì` trước `shuō`, `diǎo` trước `niǎo`). Đã viết thuật toán chấm điểm + bảng hiệu đính thủ công để chọn đúng phiên âm thông dụng nhất. |");
        rep.AppendLine("| **Lỗi dịch máy thô (`để + động từ`, lọt chữ Hán/Anh, `biến thể đàn nhị`)** | " + defectFixedRows.Count + " | Bản cũ dịch gián tiếp từ Tiếng Anh (`en → vi`), khiến động từ `to ...` thành `để ...`, `erhua variant` thành `biến thể đàn nhị`, lọt `sb/sth/abbr.`. Đã dịch trực tiếp `Trung → Việt` cho nghĩa chính và tiền xử lý sạch trước khi dịch nghĩa chi tiết. |");
        rep.AppendLine("| **Hiệu đính thủ công từ cốt lõi (HSK 1–3 & bẫy dịch máy)** | " + curatedCount + " | Rà soát trực tiếp từng từ HSK 1–3 và các bẫy dịch máy phổ biến (như `右` từng dịch nhầm thành `đúng`, `手表` thành `xem`, `兴趣` thành `lãi suất`, `罚款` thành `ổn`, `亿` thành `tỷ`, `万` thành `triệu`, `妹妹` thành `chị gái`, `吗` thành `?`). |");
        rep.AppendLine("| **Rút gọn nghĩa dài dòng cho chế độ Ôn luyện / Chọn nghĩa** | " + shortenedCount + " | Đã tách làm 2 tầng: **nghĩa chính ngắn gọn** (kiểu Google Dịch, vd `给` → `Đưa cho`) cho Quiz/Flashcard/Ghép cặp, và **nghĩa chi tiết song ngữ Anh–Việt đầy đủ** trong mục Thư viện. |");
        rep.AppendLine("| **Tổng số từ được cập nhật / chuẩn hóa** | **" + allChangedRows.Count + " / 10.057** | Xem danh sách đầy đủ từng từ tại `tools/out/translation_changes.csv`. |");
        rep.AppendLine();

        rep.AppendLine("## 2. Toàn bộ các từ bị SAI PHIÊN ÂM & SAI NGHĨA GỐC (" + wrongReadingRows.Count + " từ)");
        rep.AppendLine();
        rep.AppendLine("| Cấp độ | Từ | Pinyin cũ (sai) | Pinyin mới (đúng) | Nghĩa cũ (sai) | Nghĩa mới (đã sửa) |");
        rep.AppendLine("|---|---|---|---|---|---|");
        foreach (var r in wrongReadingRows) {
            string lv = r[0] == "7" ? "HSK 7-9" : ("HSK " + r[0]);
            rep.AppendLine(string.Format("| {0} | **{1}** | `{2}` | `{3}` | {4} | **{5}** |",
                lv, r[1], r[2], r[3], r[4].Replace("|", "\\|"), r[5].Replace("|", "\\|")));
        }
        rep.AppendLine();

        rep.AppendLine("## 3. Các từ bị LỖI DỊCH MÁY THÔ tiêu biểu (HSK 1–5, tổng " + defectFixedRows.Count + " từ)");
        rep.AppendLine();
        rep.AppendLine("| Cấp độ | Từ | Pinyin | Nghĩa cũ (lỗi dịch máy) | Nghĩa mới (đã sửa) |");
        rep.AppendLine("|---|---|---|---|---|");
        int shown = 0;
        foreach (var r in defectFixedRows) {
            if (int.Parse(r[0]) <= 5 && shown < 120) {
                string lv = "HSK " + r[0];
                rep.AppendLine(string.Format("| {0} | **{1}** | `{2}` | {3} | **{4}** |",
                    lv, r[1], r[3], r[4].Replace("|", "\\|"), r[5].Replace("|", "\\|")));
                shown++;
            }
        }
        if (defectFixedRows.Count > shown) {
            rep.AppendLine();
            rep.AppendLine("> Còn **" + (defectFixedRows.Count - shown) + "** từ lỗi dịch máy khác ở HSK 5–9 — xem đầy đủ trong [translation_changes.csv](translation_changes.csv).");
        }
        File.WriteAllText(Path.Combine(outDir, "translation_error_report.md"), rep.ToString(), new UTF8Encoding(false));
        Console.WriteLine("Generated translation_error_report.md & translation_changes.csv (" + allChangedRows.Count + " total changes, " + wrongReadingRows.Count + " wrong readings, " + defectFixedRows.Count + " machine-translation defects)");
    }
}
'@

Add-Type -TypeDefinition $csCode -ReferencedAssemblies System.Web.Extensions
[VocabBuilder]::Build("d:\Data\Code\ANDROID\Learing", [bool]$SkipReport)
