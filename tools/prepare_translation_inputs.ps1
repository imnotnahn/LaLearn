[Console]::OutputEncoding = [System.Text.Encoding]::UTF8
$ErrorActionPreference = "Stop"

$Root = "d:\Data\Code\ANDROID\Learing"
$HskDir = "$Root\resources\complete-hsk-vocabulary\wordlists\exclusive\newest"
$DataDir = "$Root\tools\data"
$OutDir = "$Root\tools\out"
New-Item -ItemType Directory -Force -Path $DataDir, $OutDir | Out-Null

# Explicit preferred pinyin (or pinyin#index when same pinyin has multiple forms) for tricky multi-form words
$FormOverrides = @{
    # HSK 1
    "吧" = "ba"
    "便宜" = "pián yi"
    "东西" = "dōng xi"
    "读" = "dú"
    "多少" = "duō shao"
    "个" = "gè"
    "好吃" = "hǎo chī"
    "号" = "hào"
    "喝" = "hē"
    "后" = "hòu#back"
    "几" = "jǐ"
    "家" = "jiā#home"
    "看" = "kàn"
    "了" = "le"
    "吗" = "ma"
    "上" = "shàng"
    "说" = "shuō"
    "岁" = "suì#classifier"
    "听" = "tīng"
    "喂" = "wèi#hello"
    "要" = "yào"
    "雨" = "yǔ"
    # HSK 2
    "打" = "dǎ"
    "地" = "dì"
    "得" = "dé"
    "高中" = "gāo zhōng"
    "告诉" = "gào su"
    "教" = "jiāo"
    "考" = "kǎo#check"
    "裤子" = "kù zi#trousers"
    "累" = "lèi"
    "离" = "lí"
    "鸟" = "niǎo"
    "跑" = "pǎo"
    "妻子" = "qī zi"
    "万" = "wàn"
    "药" = "yào#medicine"
    "游" = "yóu#swim"
    "长" = "cháng"
    "着" = "zhe"
    "正" = "zhèng"
    "周" = "zhōu#week"
    # HSK 3
    "差" = "chà"
    "地方" = "dì fang"
    "干" = "gàn"
    "更" = "gèng"
    "故事" = "gù shi"
    "节" = "jié"
    "女人" = "nǚ rén"
    "胖" = "pàng"
    "骑" = "qí"
    "扫" = "sǎo"
    "西方" = "xī fāng"
    "行" = "xíng"
    "页" = "yè"
    "脏" = "zāng"
    "照" = "zhào#according"
    "中" = "zhōng"
    # HSK 4
    "背" = "bèi"
    "场" = "chǎng"
    "答" = "dá"
    "大夫" = "dài fu"
    "待" = "dài"
    "弹" = "tán"
    "当" = "dāng#to be"
    "倒" = "dǎo"
    "底" = "dǐ"
    "咳" = "ké"
    "汗" = "hàn"
    "好处" = "hǎo chu"
    "假" = "jiǎ#fake"
    "降" = "jiàng"
    "教学" = "jiào xué"
    "结果" = "jié guǒ"
    "空" = "kōng"
    "落" = "luò"
    "弄" = "nòng"
    "片" = "piàn"
    "期" = "qī#period"
    "强" = "qiáng"
    "生意" = "shēng yi"
    "说法" = "shuō fa"
    "汤" = "tāng"
    "趟" = "tàng"
    "提" = "tí"
    "咸" = "xián#salty"
    "约" = "yuē"
    "云" = "yún#cloud"
    "证" = "zhèng#certificate"
    "重" = "zhòng"
    "重点" = "zhòng diǎn"
    "转" = "zhuǎn"
    "赚" = "zhuàn"
    "准" = "zhǔn#accurate"
    # HSK 5
    "薄" = "báo"
    "称" = "chēng"
    "处" = "chù"
    "丑" = "chǒu#ugly"
    "大爷" = "dà ye"
    "哈" = "hā"
    "合" = "hé"
    "划" = "huá#row"
    "结" = "jié"
    "尽量" = "jǐn liàng"
    "据" = "jù"
    "开通" = "kāi tōng"
    "令" = "lìng"
    "录" = "lù#record"
    "匹" = "pǐ#horse"
    "浅" = "qiǎn"
    "抢" = "qiǎng"
    "切" = "qiē"
    "扇" = "shàn"
    "挑" = "tiāo"
    "愿" = "yuàn#hope"
    "炸" = "zhà"
    "占" = "zhàn"
    "涨" = "zhǎng"
    "挣" = "zhèng"
    "追" = "zhuī"
    # HSK 6
    "逼" = "bī#force"
    "布" = "bù#cloth"
    "尺" = "chǐ"
    "刺" = "cì"
    "大都" = "dà dōu"
    "大方" = "dà fang"
    "地道" = "dì dao"
    "工夫" = "gōng fu"
    "好学" = "hào xué"
    "混" = "hùn"
    "结实" = "jiē shi"
    "尽" = "jìn"
    "局" = "jú#office"
    "看好" = "kàn hǎo"
    "空地" = "kòng dì"
    "夸" = "kuā#boast"
    "啦" = "la"
    "淋" = "lín"
    "露" = "lù"
    "率" = "lǜ"
    "嘛" = "ma"
    "泡" = "pào"
    "漂" = "piāo"
    "铺" = "pū"
    "圈" = "quān"
    "人家" = "rén jia"
    "识" = "shí"
    "拾" = "shí"
    "松" = "sōng#loose"
    "台风" = "tái fēng#typhoon"
    "吐" = "tù"
    "吓" = "xià"
    "痒" = "yǎng#itch; to tickle"
    "野" = "yě#field"
    "于" = "yú#in; at"
    "折" = "zhé#break"
    "粥" = "zhōu"
    "足" = "zú"
    # HSK 7
    "熬" = "áo"
    "把手" = "bǎ shou"
    "摆设" = "bǎi she"
    "本事" = "běn shi"
    "扁" = "biǎn"
    "裁缝" = "cái feng"
    "掺" = "chān"
    "铲" = "chǎn#shovel"
    "出息" = "chū xi"
    "揣" = "chuǎi"
    "幢" = "zhuàng"
    "创" = "chuàng"
    "蠢" = "chǔn#stupid; sluggish"
    "担" = "dān"
    "得罪" = "dé zui"
    "斗" = "dòu"
    "恶" = "è"
    "分量" = "fèn liang"
    "佛" = "Fó"
    "杆" = "gǎn"
    "公道" = "gōng dao"
    "供" = "gōng"
    "哄" = "hǒng"
    "晃" = "huàng"
    "倔" = "juè"
    "扛" = "káng"
    "口音" = "kǒu yin"
    "利害" = "lì hai"
    "麻" = "má#generic"
    "闷" = "mèn"
    "蒙" = "méng#cover"
    "眯" = "mī"
    "谜" = "mí"
    "抹" = "mǒ"
    "拟" = "nǐ#plan"
    "刨" = "páo"
    "炮" = "pào"
    "启蒙" = "qǐ méng#instruct"
    "呛" = "qiàng"
    "翘" = "qiào"
    "世故" = "shì gu"
    "踏" = "tà"
    "驮" = "tuó"
    "虾" = "xiā"
    "下场" = "xià chang"
    "下调" = "xià tiáo"
    "凶" = "xiōng#vicious"
    "哑" = "yǎ"
    "咽" = "yàn"
    "涌" = "yǒng"
    "悠闲" = "yōu xián#leisurely; carefree"
    "余" = "yú#extra"
    "熨" = "yùn"
    "攒" = "zǎn"
    "闸" = "zhá#gear"
    "榨" = "zhà#extract"
    "征" = "zhēng#recruit"
    "正当" = "zhèng dàng"
    "致" = "zhì#send"
    "钟" = "zhōng#clock"
    "筑" = "zhù#build"
    "拽" = "zhuài"
    "琢磨" = "zuó mo"
}

function Fold-Str([string]$s) {
    $s = $s.Replace('đ', 'd').Replace('Đ', 'd')
    $norm = $s.Normalize([System.Text.NormalizationForm]::FormD)
    $sb = New-Object System.Text.StringBuilder
    foreach ($c in $norm.ToCharArray()) {
        if ([System.Globalization.CharUnicodeInfo]::GetUnicodeCategory($c) -ne [System.Globalization.UnicodeCategory]::NonSpacingMark) {
            [void]$sb.Append($c)
        }
    }
    return ([regex]::Replace($sb.ToString().ToLowerInvariant(), '\s+', ' ')).Trim()
}

function Format-Pinyin([string]$p) {
    $p = $p.Replace('5', '').Trim()
    $sylls = @($p -split '\s+' | Where-Object { $_ })
    $merged = New-Object System.Collections.Generic.List[string]
    foreach ($s in $sylls) {
        if ($s.ToLowerInvariant() -eq 'r' -and $merged.Count -gt 0) {
            $merged[$merged.Count - 1] += 'r'
        } else {
            $merged.Add($s)
        }
    }
    $out = ""
    for ($i = 0; $i -lt $merged.Count; $i++) {
        $s = $merged[$i]
        if ($i -gt 0) {
            $first = (Fold-Str $s)
            if ($first.Length -gt 0 -and 'aoe'.Contains($first[0])) {
                $out += "'"
            }
        }
        $out += $s
    }
    return $out
}

function Score-Form($f, [string]$w, [string[]]$posCodes) {
    $p = [string]$f.pn
    $ms = @($f.m)
    $joined = ($ms -join '; ')
    $score = 0.0

    # Override exact match
    if ($FormOverrides.ContainsKey($w)) {
        $ov = $FormOverrides[$w]
        if ($ov.Contains('#')) {
            $parts = $ov.Split('#', 2)
            if ($p -eq $parts[0] -and $joined.ToLowerInvariant().Contains($parts[1].ToLowerInvariant())) {
                return 10000.0
            }
        } else {
            if ($p -eq $ov) {
                return 10000.0
            }
        }
    }

    # Penalize capitalized proper nouns / surnames / places / brands
    if ($p.Length -gt 0 -and [char]::IsUpper($p[0])) { $score -= 500 }

    # Penalize pure meta / cross-reference / variant / archaic forms
    $goodMeanings = 0
    foreach ($m in $ms) {
        if ($m -match '(?i)^(used in |see |abbr\.|old variant|archaic variant|unofficial variant|erroneous variant|variant of|Taiwan pr\.|Japanese variant|surname\b)') {
            $score -= 40
        } elseif ($m -match '(?i)\b(vulgar|fuck|cunt|penis)\b') {
            $score -= 300
        } elseif ($m -match '(?i)\((archaic|classical|literary|onom\.|dialect|old)\)') {
            $score -= 10
            $goodMeanings += 0.3
        } else {
            $goodMeanings += 1.0
        }
    }
    if ($goodMeanings -le 0) { $score -= 200 }
    $score += [Math]::Min($goodMeanings, 10) * 15

    # Penalize if first meaning is variant/used in/see
    if ($ms.Count -gt 0 -and $ms[0] -match '(?i)^(used in |see |variant of |old variant|archaic|erroneous variant|abbr\.)') {
        $score -= 120
    }
    # Penalize if only meaning is (bound form)
    if ($ms.Count -eq 1 -and $ms[0] -match '^\(bound form\)') {
        $score -= 60
    }
    return $score
}

function Clean-EnglishForTranslate([string]$m) {
    $s = $m.Trim()
    # Expand CC-CEDICT shorthand so English->Vietnamese translation is smooth & accurate
    $s = [regex]::Replace($s, '\(bound form\)\s*', '', 'IgnoreCase')
    $s = [regex]::Replace($s, '\(coll\.\)\s*', '(informal) ', 'IgnoreCase')
    $s = [regex]::Replace($s, '\(lit\.\)\s*', '(literally) ', 'IgnoreCase')
    $s = [regex]::Replace($s, '\(fig\.\)\s*', '(figuratively) ', 'IgnoreCase')
    $s = [regex]::Replace($s, '\(Tw\)\s*', '(Taiwan) ', 'IgnoreCase')
    $s = [regex]::Replace($s, '\(onom\.\)\s*', '(sound) ', 'IgnoreCase')
    $s = [regex]::Replace($s, '\(math\.\)\s*', '(math) ', 'IgnoreCase')
    $s = [regex]::Replace($s, '\berhua variant of\b', 'northern spoken form of', 'IgnoreCase')
    $s = [regex]::Replace($s, '\babbr\.\s+for\b', 'abbreviation for', 'IgnoreCase')
    $s = [regex]::Replace($s, '\babbr\.\b', 'abbreviation', 'IgnoreCase')
    $s = [regex]::Replace($s, '\bsth\b', 'something', 'IgnoreCase')
    $s = [regex]::Replace($s, '\bsb\b', 'someone', 'IgnoreCase')
    $s = [regex]::Replace($s, '\besp\.\s*', 'especially ', 'IgnoreCase')
    $s = [regex]::Replace($s, '\bapprox\.\s*', 'approximately ', 'IgnoreCase')
    $s = [regex]::Replace($s, '\bpr\.\s*', 'pronounced ', 'IgnoreCase')
    # Strip leading "to " on semicolon-separated verb infinitives so Google Translate doesn't output "để ..."
    $parts = $s -split ';\s*'
    $cleaned = foreach ($pt in $parts) {
        $pt2 = [regex]::Replace($pt.Trim(), '^to\s+(?=[a-z])', '')
        $pt2
    }
    $s = ($cleaned -join '; ').Trim()
    $s = [regex]::Replace($s, '\s+', ' ')
    return $s
}

$seen = @{}
$wordsOut = New-Object System.Collections.ArrayList
$zhList = New-Object System.Collections.Generic.List[string]
$enSenseMap = @{} # raw -> cleaned
$uniqueCleanedSenses = New-Object 'System.Collections.Generic.HashSet[string]'
$overrideHits = 0

for ($lvl = 1; $lvl -le 7; $lvl++) {
    $entries = Get-Content "$HskDir\$lvl.json" -Raw -Encoding UTF8 | ConvertFrom-Json
    foreach ($e in $entries) {
        $w = [string]$e.simplified
        if (-not $w) { continue }
        $w = $w.Trim()
        if ($seen.ContainsKey($w)) { continue }
        $seen[$w] = $true

        $primary = New-Object System.Collections.ArrayList
        $others = New-Object System.Collections.ArrayList

        foreach ($f in @($e.forms)) {
            $rawP = [string]$f.transcriptions.pinyin
            if ($rawP) { $rawP = $rawP.Trim() } else { $rawP = "" }
            $pDisp = Format-Pinyin $rawP
            $trad = if ($f.traditional) { ([string]$f.traditional).Trim() } else { $w }

            # Dedupe meanings & drop Kangxi radical
            $mSeen = New-Object 'System.Collections.Generic.HashSet[string]'
            $ms = New-Object System.Collections.Generic.List[string]
            foreach ($m in @($f.meanings)) {
                $mt = ([string]$m).Trim()
                if (-not $mt -or $mt -match 'Kangxi radical') { continue }
                if ($mSeen.Add($mt.ToLowerInvariant())) { $ms.Add($mt) }
            }
            if ($ms.Count -eq 0) { continue }

            $cls = @($f.classifiers | Where-Object { $_ })
            $allSurname = (@($ms | Where-Object { $_ -notmatch '(?i)^surname\b' }).Count -eq 0)
            $allVariant = (@($ms | Where-Object { $_ -notmatch '(?i)^(old |archaic |unofficial |erroneous )?variant of\b' }).Count -eq 0)
            $allVulgar = (@($ms | Where-Object { $_ -notmatch '(?i)\b(vulgar|fuck|cunt|penis)\b' }).Count -eq 0)

            $obj = [PSCustomObject]@{
                p = $pDisp
                pn = $rawP
                t = $trad
                m = @($ms)
                c = $cls
                k = ""
            }
            if ($allSurname) { $obj.k = "surname"; [void]$others.Add($obj) }
            elseif ($allVariant) { $obj.k = "variant"; [void]$others.Add($obj) }
            elseif ($allVulgar) { $obj.k = "vulgar"; [void]$others.Add($obj) }
            else { [void]$primary.Add($obj) }
        }

        if ($primary.Count -eq 0 -and $others.Count -gt 0) {
            [void]$primary.Add($others[0])
            $others.RemoveAt(0)
        }
        if ($primary.Count -eq 0) { continue }

        # Score and sort primary forms!
        $posCodes = @($e.pos | Where-Object { $_ })
        $scored = @($primary | ForEach-Object {
            $sc = Score-Form $_ $w $posCodes
            [PSCustomObject]@{ form = $_; score = $sc }
        })
        $sorted = @($scored | Sort-Object -Property score -Descending)
        if ($sorted[0].score -ge 9000) { $overrideHits++ }

        # Keep primary forms in sorted order; demote pure "used in"/"see"/"abbr."/vulgar forms to others if we have a real primary form
        $finalPrimary = New-Object System.Collections.ArrayList
        for ($i = 0; $i -lt $sorted.Count; $i++) {
            $fm = $sorted[$i].form
            if ($i -gt 0 -and $sorted[$i].score -lt 0) {
                if (-not $fm.k) { $fm.k = "other" }
                [void]$others.Add($fm)
            } else {
                # Filter out leading redundant "variant of X" if other meanings exist in same form
                $nonVar = @($fm.m | Where-Object { $_ -notmatch '(?i)^(old |archaic |unofficial |erroneous )?variant of\b' -and $_ -notmatch '(?i)\b(vulgar|fuck|cunt|penis)\b' })
                if ($nonVar.Count -gt 0) { $fm.m = $nonVar }
                [void]$finalPrimary.Add($fm)
            }
        }

        # Collect English senses to translate (all primary senses + first 2 meanings of each other form)
        foreach ($fm in $finalPrimary) {
            foreach ($m in $fm.m) {
                $cl = Clean-EnglishForTranslate $m
                if ($cl) { [void]$uniqueCleanedSenses.Add($cl) }
            }
        }
        foreach ($fm in $others) {
            foreach ($m in ($fm.m | Select-Object -First 2)) {
                $cl = Clean-EnglishForTranslate $m
                if ($cl) { [void]$uniqueCleanedSenses.Add($cl) }
            }
        }

        $zhList.Add($w)
        [void]$wordsOut.Add([PSCustomObject]@{
            level = $lvl
            headword = $w
            pos = $posCodes
            radical = [string]$e.radical
            freq = [int]($e.frequency)
            primary = @($finalPrimary)
            others = @($others)
        })
    }
}

$wordsOut | ConvertTo-Json -Depth 6 -Compress | Set-Content "$DataDir\words_ordered.json" -Encoding UTF8
[System.IO.File]::WriteAllLines("$DataDir\to_translate_zh.txt", $zhList, [System.Text.Encoding]::UTF8)
[System.IO.File]::WriteAllLines("$DataDir\to_translate_en_senses.txt", [string[]]$uniqueCleanedSenses, [System.Text.Encoding]::UTF8)

Write-Output "Prepared $($wordsOut.Count) words | Override hits: $overrideHits | Unique cleaned EN senses: $($uniqueCleanedSenses.Count)"

# Spot check key words!
$check = @("上", "给", "看", "说", "听", "要", "便宜", "读", "个", "号", "几", "家", "打", "离", "鸟", "跑", "万", "药", "正", "钟", "虾")
Write-Output "`n=== SPOT CHECK PRIMARY FORM ==="
foreach ($item in $wordsOut) {
    if ($check -contains $item.headword) {
        $f0 = $item.primary[0]
        Write-Output "HSK$($item.level) $($item.headword) -> $($f0.p) : $($f0.m[0])"
    }
}
