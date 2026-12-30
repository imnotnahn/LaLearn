package com.example.learning.domain

data class AchievementDef(
    val id: String,
    val titleVi: String,
    val titleEn: String,
    val descVi: String,
    val descEn: String,
    val sealGlyph: String,
) {
    fun title(isEnglish: Boolean) = if (isEnglish) titleEn else titleVi
    fun desc(isEnglish: Boolean) = if (isEnglish) descEn else descVi
}

object AchievementCatalog {
    val all: List<AchievementDef> = listOf(
        AchievementDef("first_session", "Khởi bút", "First Stroke", "Hoàn thành phiên học đầu tiên", "Complete your first study session", "始"),
        AchievementDef("words_50", "50 từ thuộc", "50 Mastered", "Đóng triện thuộc 50 từ vựng", "Master 50 vocabulary words", "伍"),
        AchievementDef("words_200", "200 từ thuộc", "200 Mastered", "Đóng triện thuộc 200 từ vựng", "Master 200 vocabulary words", "百"),
        AchievementDef("words_500", "500 từ thuộc", "500 Mastered", "Đóng triện thuộc 500 từ vựng", "Master 500 vocabulary words", "五"),
        AchievementDef("words_1000", "Nghìn chữ", "1,000 Mastered", "Đóng triện thuộc 1.000 từ vựng", "Master 1,000 vocabulary words", "千"),
        AchievementDef("words_3000", "Vạn quyển", "3,000 Mastered", "Đóng triện thuộc 3.000 từ vựng", "Master 3,000 vocabulary words", "卷"),
        AchievementDef("streak_7", "Một tuần đều đặn", "7-Day Streak", "Giữ chuỗi học 7 ngày liên tiếp", "Maintain a 7-day study streak", "七"),
        AchievementDef("streak_30", "Một tháng bền bỉ", "30-Day Streak", "Giữ chuỗi học 30 ngày liên tiếp", "Maintain a 30-day study streak", "月"),
        AchievementDef("streak_100", "Trăm ngày mài mực", "100-Day Streak", "Giữ chuỗi học 100 ngày liên tiếp", "Maintain a 100-day study streak", "恒"),
        AchievementDef("streak_365", "Trọn một năm", "365-Day Streak", "Giữ chuỗi học 365 ngày liên tiếp", "Maintain a 365-day study streak", "年"),
        AchievementDef("hsk1_done", "Nhập môn HSK 1", "HSK 1 Complete", "Thuộc hết từ vựng HSK 1", "Master all HSK 1 vocabulary", "一"),
        AchievementDef("perfect_session", "Không một lỗi", "Flawless Session", "Hoàn thành một phiên ≥10 thẻ không sai câu nào", "Complete a 10+ card session with 100% accuracy", "正"),
        AchievementDef("reviews_500", "500 lượt ôn", "500 Reviews", "Hoàn thành 500 lượt ôn tập", "Complete 500 card reviews", "勤"),
        AchievementDef("reviews_2000", "2.000 lượt ôn", "2,000 Reviews", "Hoàn thành 2.000 lượt ôn tập", "Complete 2,000 card reviews", "精"),
        AchievementDef("level_sealed", "Đóng ấn cấp độ", "Level Sealed", "Thuộc 100% từ trong một cấp học", "Master 100% of any level", "印"),
    )
}
