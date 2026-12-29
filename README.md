# DeepTrace Client
Client mod cho Minecraft 1.21.11 · Fabric · Java 21 · MIT

## Phím
- `Right Shift`: mở/đóng ClickGUI. `R`: Camera tự do (đổi được bằng chuột giữa).
- Trong GUI: chuột trái bật/tắt, chuột phải chỉnh cài đặt, chuột giữa gán phím.

## Chức năng
- **Truy vết**: ước lượng tuổi thực thể từ Entity ID và khoanh vùng 3×3 chunk.
- **Tìm căn cứ**: quét chunk tìm đồ chứa, máy móc, đèn ngầm, dấu vết nhân tạo.
- **Camera tự do**, **Đánh dấu người chơi**, **Vật tổ tự động**.

## Giới hạn cần biết
- "Tuổi" của Truy vết là phỏng đoán: `tuổi ≈ Δ ID / tốc độ tăng ID`. Tốc độ được đo sau ít nhất 30 giây
  có thực thể mới xuất hiện; server đông, farm mob hoặc plugin có thể làm sai lệch nhiều.
- Tắt Truy vết sẽ xoá mẫu đã gom.
- Đèn ngầm được tính khi ở dưới Y=50. Hầm mỏ, làng và công trình tự nhiên có thể bị báo nhầm.
- "Độ cao vùng" là chiều cao khối đánh dấu, tính từ vật thể thấp nhất trong chunk.
- Cấu hình lưu ở `config/deeptrace.json`.
- ESP, Freecam, auto totem thường bị cấm trên server công cộng. Chỉ dùng ở nơi được phép.

## Cài đặt
Cài Fabric Loader cho 1.21.11, bỏ Fabric API và file `.jar` của mod vào thư mục `mods`.

## Build
GitHub Actions build mỗi lần push; tải jar ở **Actions > Artifacts**. Tag bắt đầu bằng `v` sẽ tạo Release.
Build máy nhà: Java 21 + Gradle 9.2.1, chạy `gradle build`.
