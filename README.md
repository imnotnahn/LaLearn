# LaLearn

Ứng dụng Android học từ vựng tiếng Trung theo chuẩn **HSK 3.0** (từ HSK 1 đến HSK 7–9, hơn 10.000 từ), hỗ trợ nghĩa song ngữ **Tiếng Việt – Tiếng Anh** và hoạt động hoàn toàn **offline**.

## Tính năng chính

- **Trọn bộ từ vựng HSK 3.0:** Phân chia đầy đủ theo 7 cấp độ (HSK 1 – HSK 6 và HSK 7–9), hiển thị nghĩa ngắn gọn dễ nhớ khi ôn tập và nghĩa chi tiết song ngữ Việt – Anh trong Thư viện.
- **Nhiều chế độ luyện tập:**
  - Lật thẻ ghi nhớ (Flashcard) theo lịch ôn tập ngắt quãng
  - Trắc nghiệm chọn nghĩa & nhìn nghĩa chọn từ
  - Gõ đáp án (hỗ trợ gõ chữ Hán hoặc Pinyin số như `ni3 hao3` → `nǐ hǎo`)
  - Nghe phát âm chọn từ & luyện thanh điệu
  - Ghép cặp từ – nghĩa tính giờ
- **Thứ tự nét viết & Tập viết chữ Hán:** Xem mô phỏng từng nét viết và luyện viết trực tiếp trên màn hình cho gần 3.000 chữ Hán.
- **Tra từ nhanh:** Tìm kiếm tức thì theo chữ Hán (giản thể/phồn thể), Pinyin, nghĩa tiếng Việt (có dấu hoặc không dấu) và tiếng Anh.
- **Tiện ích học tập cá nhân:**
  - Theo dõi chuỗi ngày học, lịch sử hoạt động, thành tích và widget màn hình chính
  - Tự động gom các từ hay sai vào *Sổ lỗi sai*, đánh dấu sao từ quan trọng, thêm ghi chú cá nhân
  - Phát âm ngoại tuyến tốc độ thường và chậm
  - Nhắc nhở học tập hằng ngày, hỗ trợ giao diện Sáng / Tối, đổi ngôn ngữ Việt / Anh và sao lưu tiến độ ra file JSON

## Cài đặt & Build

Yêu cầu Android Studio (Android SDK 37, JDK 21+).

```bash
git clone https://github.com/imnotnahn/LaLearn.git
cd LaLearn
./gradlew assembleRelease
```

File cài đặt được xuất tại `app/build/outputs/apk/release/app-release.apk`.

## Nguồn tham khảo & Lời cảm ơn

Dự án được hoàn thiện nhờ dữ liệu mở và ý tưởng từ các dự án cộng đồng tuyệt vời sau:

- [**complete-hsk-vocabulary**](https://github.com/drkameleon/complete-hsk-vocabulary) của *drkameleon* — bộ danh sách từ vựng HSK 3.0 kết hợp dữ liệu từ điển CC-CEDICT.
- [**Make Me a Hanzi**](https://github.com/skishore/makemeahanzi) của *skishore* — dữ liệu vector thứ tự nét viết chữ Hán (dựa trên Arphic字体).
- [**Open Spaced Repetition (FSRS)**](https://github.com/open-spaced-repetition/fsrs4anki) — nghiên cứu lịch lặp lại ngắt quãng mở giúp tối ưu việc ghi nhớ từ vựng.
- [**CC-CEDICT**](https://cc-cedict.org/) — từ điển Trung – Anh mở từ cộng đồng MDBG.
- [**Noto Serif**](https://fonts.google.com/noto/specimen/Noto+Serif) — bộ phông chữ mã nguồn mở từ Google Fonts.

Xin gửi lời cảm ơn chân thành tới các tác giả và cộng đồng mã nguồn mở đã chia sẻ các tài nguyên quý giá này.
