[Console]::OutputEncoding = [System.Text.Encoding]::UTF8
$ErrorActionPreference = "Stop"

Add-Type -AssemblyName System.Web
Add-Type -AssemblyName System.Web.Extensions

$csCode = @"
using System;
using System.Collections.Concurrent;
using System.Collections.Generic;
using System.IO;
using System.Net;
using System.Text;
using System.Threading;
using System.Threading.Tasks;
using System.Web;
using System.Web.Script.Serialization;

public class BatchTranslator {
    private static readonly JavaScriptSerializer Json = new JavaScriptSerializer { MaxJsonLength = int.MaxValue };

    private static string TranslateRaw(string text, string sl, string tl) {
        string url = "https://translate.googleapis.com/translate_a/single?client=gtx&sl="
            + Uri.EscapeDataString(sl) + "&tl=" + Uri.EscapeDataString(tl)
            + "&dt=t&q=" + Uri.EscapeDataString(text);
        for (int attempt = 0; attempt < 4; attempt++) {
            try {
                var req = (HttpWebRequest)WebRequest.Create(url);
                req.UserAgent = "Mozilla/5.0";
                req.Timeout = 20000;
                using (var resp = (HttpWebResponse)req.GetResponse())
                using (var sr = new StreamReader(resp.GetResponseStream(), Encoding.UTF8)) {
                    string body = sr.ReadToEnd();
                    var arr = Json.DeserializeObject(body) as object[];
                    if (arr == null || arr.Length == 0) continue;
                    var segs = arr[0] as object[];
                    if (segs == null) continue;
                    var sb = new StringBuilder();
                    foreach (var s in segs) {
                        var pair = s as object[];
                        if (pair != null && pair.Length > 0 && pair[0] != null) {
                            sb.Append(pair[0].ToString());
                        }
                    }
                    return sb.ToString();
                }
            } catch {
                Thread.Sleep(600 * (attempt + 1));
            }
        }
        return null;
    }

    private static void TranslateChunk(List<string> items, string sl, string tl, ConcurrentDictionary<string, string> cache) {
        if (items.Count == 0) return;
        // Join with newline; ensure no internal newlines
        var sb = new StringBuilder();
        for (int i = 0; i < items.Count; i++) {
            if (i > 0) sb.Append('\n');
            sb.Append(items[i].Replace("\r", " ").Replace("\n", " "));
        }
        string raw = TranslateRaw(sb.ToString(), sl, tl);
        if (raw != null) {
            var lines = raw.Split(new[] { "\r\n", "\n" }, StringSplitOptions.None);
            if (lines.Length == items.Count) {
                for (int i = 0; i < items.Count; i++) {
                    string v = lines[i].Trim();
                    if (!string.IsNullOrEmpty(v)) cache[items[i]] = v;
                }
                return;
            }
        }
        // If line count drifted or failed, split in half recursively
        if (items.Count == 1) {
            string single = TranslateRaw(items[0], sl, tl);
            if (!string.IsNullOrEmpty(single)) cache[items[0]] = single.Trim();
            return;
        }
        int mid = items.Count / 2;
        TranslateChunk(items.GetRange(0, mid), sl, tl, cache);
        TranslateChunk(items.GetRange(mid, items.Count - mid), sl, tl, cache);
    }

    public static int Run(string inputPath, string cachePath, string sl, string tl, int batchSize, int maxChars, int concurrency) {
        ServicePointManager.DefaultConnectionLimit = 32;
        ServicePointManager.SecurityProtocol = SecurityProtocolType.Tls12;

        var cache = new ConcurrentDictionary<string, string>();
        if (File.Exists(cachePath)) {
            var existing = Json.Deserialize<Dictionary<string, string>>(File.ReadAllText(cachePath, Encoding.UTF8));
            if (existing != null) {
                foreach (var kv in existing) {
                    if (!string.IsNullOrWhiteSpace(kv.Value)) cache[kv.Key] = kv.Value;
                }
            }
        }

        var allItems = File.ReadAllLines(inputPath, Encoding.UTF8);
        var missing = new List<string>();
        var seen = new HashSet<string>();
        foreach (var line in allItems) {
            string s = line.Trim();
            if (string.IsNullOrEmpty(s) || !seen.Add(s)) continue;
            if (!cache.ContainsKey(s)) missing.Add(s);
        }

        Console.WriteLine(string.Format("[{0}->{1}] total={2} cached={3} missing={4}", sl, tl, seen.Count, seen.Count - missing.Count, missing.Count));
        if (missing.Count == 0) return cache.Count;

        var batches = new List<List<string>>();
        var cur = new List<string>();
        int curChars = 0;
        foreach (var item in missing) {
            if (cur.Count >= batchSize || (cur.Count > 0 && curChars + item.Length + 1 > maxChars)) {
                batches.Add(cur);
                cur = new List<string>();
                curChars = 0;
            }
            cur.Add(item);
            curChars += item.Length + 1;
        }
        if (cur.Count > 0) batches.Add(cur);

        int done = 0;
        object saveLock = new object();
        var opts = new ParallelOptions { MaxDegreeOfParallelism = concurrency };
        Parallel.ForEach(batches, opts, batch => {
            TranslateChunk(batch, sl, tl, cache);
            int d = Interlocked.Increment(ref done);
            if (d % 40 == 0 || d == batches.Count) {
                Console.WriteLine(string.Format("  [{0}->{1}] batches {2}/{3} (cached={4})", sl, tl, d, batches.Count, cache.Count));
                lock (saveLock) {
                    File.WriteAllText(cachePath, Json.Serialize(new Dictionary<string, string>(cache)), Encoding.UTF8);
                }
            }
        });

        File.WriteAllText(cachePath, Json.Serialize(new Dictionary<string, string>(cache)), Encoding.UTF8);
        return cache.Count;
    }
}
"@

Add-Type -TypeDefinition $csCode -ReferencedAssemblies System.Web, System.Web.Extensions

$DataDir = "d:\Data\Code\ANDROID\Learing\tools\data"
$c1 = [BatchTranslator]::Run("$DataDir\to_translate_zh.txt", "$DataDir\short_vi_cache.json", "zh-CN", "vi", 45, 1400, 10)
Write-Output "Finished zh-CN->vi: $c1 entries"
$c2 = [BatchTranslator]::Run("$DataDir\to_translate_en_senses.txt", "$DataDir\sense_vi_cache.json", "en", "vi", 35, 1400, 10)
Write-Output "Finished en->vi senses: $c2 entries"
