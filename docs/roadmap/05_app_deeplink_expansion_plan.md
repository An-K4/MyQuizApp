# Kế hoạch Mở rộng Deep Link An toàn — MyQuizApp (Android)

> Ghi chú kỹ thuật cho nhánh tiếp theo sau **T07** (Keystore Cookie Encryption) và **T08** (Backup/Restore Policy).
> Bám sát nguyên tắc **Cân bằng Hiệu năng/Trải nghiệm ↔ Bảo mật**: chỉ khai báo allowlist các đường dẫn Android thực sự hỗ trợ trong `AndroidManifest.xml`, tuyệt đối không bắt wildcard `/` toàn tên miền.

---

## 1. Quy tắc bảo mật chung cho mọi Deep Link (`AppDeepLinkParser`)

Áp dụng chung trước khi phân nhánh route (chi phí xử lý < 1 ms trên bộ nhớ, không tăng độ trễ):
1. **Khóa chặt Intent & URI gốc:**
   - Chỉ nhận `Intent.ACTION_VIEW`, `scheme == "https"`, `host == "myquizz.dpdns.org"` (so khớp chính xác không phân biệt hoa thường, không wildcard subdomain), `port == -1`, `userInfo == null`.
   - Từ chối URI dài > `1024` ký tự, chứa ký tự điều khiển (`\r`, `\n`, `\u0000`), khoảng trắng, hoặc chuỗi leo thư mục (`..`, `%2e`, `%2f`, `\`) trong path.
2. **Chống HTTP Parameter Pollution (HPP):**
   - Từ chối nếu cùng 1 tham số query xuất hiện lặp lại nhiều lần (VD: `?code=AAAAAA&code=BBBBBB` hoặc `?token=a&token=b`).
   - Trên các route nhạy cảm (`/reset-password/link`, `/join`), chỉ cho phép đúng tập khóa query hợp lệ (`token` hoặc `code`), từ chối query lạ.
3. **Chống phát lại (Replay) & cướp phiên đang chơi:**
   - Xóa `intent.data = null` và tiêu thụ trạng thái điều hướng **đúng 1 lần** (`onDeepLinkConsumed`), tránh kích hoạt lại khi xoay màn hình hoặc tái tạo Activity.
   - **Không cướp trận đang diễn ra:** Nếu người dùng đang ở trong màn `GamePlay`, `HostGame`, `PlayerLobby` hoặc `HostLobby`, link `/join` hoặc `/quizzes/{id}` không tự đá người chơi khỏi phòng hiện tại mà bỏ qua an toàn (hoặc yêu cầu xác nhận).
4. **Fail-closed khi bị Intent Spoofing:**
   - Mọi đường dẫn không nằm trong allowlist bị ép gửi thẳng tới `MainActivity` đều trả `null` → không điều hướng, **0 yêu cầu mạng**, không in giá trị `token` ra log.

---

## 2. Bảng Allowlist Endpoint Web (`myquizz.dpdns.org`) ↔ Màn Android

| Endpoint Web | Màn Android đích | Kiểm tra chặt chẽ trước khi điều hướng |
|---|---|---|
| `/reset-password`, `/reset-password/link?token=...` | `Route.ResetPassword(token)` | `token` khớp `^[A-Za-z0-9._~-]{8,512}$`, không có query khác; không log `token` |
| `/join?code=XXXXXX` | Khách → `Route.GuestNickname(code)`<br>Đã đăng nhập → kiểm tra `GET /games/{code}` → `Route.PlayerLobby` | **Khóa cứng đúng 6 ký tự chữ + số** `^[A-Za-z0-9]{6}$` (khớp `CODE_LENGTH = 6` trong `JoinGamePage.vue`), chuẩn hóa chữ hoa; không cướp trận đang chơi; mã phòng sai/hết hạn → về `Home` kèm thông báo |
| `/quizzes/{id}` | `Route.QuizDetail(quizId)` | `id` khớp `^[1-9][0-9]{0,18}$` (`Long > 0`), không có segment thừa phía sau |
| `/quizzes/{id}/preview` | `Route.QuizPreview(quizId)` | `id` khớp `^[1-9][0-9]{0,18}$` (`Long > 0`) |
| `/discover` | `Route.Discover(topic)` | Path chính xác `/discover`; `topic` (nếu có) ≤ 64 ký tự, không ký tự điều khiển |
| `/history/{sessionId}` | `Route.GameHistoryDetail(sessionId)` | `sessionId` khớp `^[1-9][0-9]{0,18}$` (`Long > 0`); máy chủ vẫn là chốt kiểm tra quyền `403`/`404` |
| `/library` | `Route.MyQuizzes` | Path chính xác `/library`; khách đi qua `requireAuth` |

---

## 3. Các Endpoint CHỈ WEB CÓ (cố tình KHÔNG khai báo trong `AndroidManifest.xml`)

- `/admin/users` (quản trị web)
- `/auth/callback` (chuyển hướng Google OAuth của web — nếu Android cướp sẽ làm hỏng đăng nhập web)
- `/users/:id` (hồ sơ công khai tác giả — Android chưa có màn riêng)
- `/host/new/:quizId`, `/host/:code`, `/play/:code`, `/create`, `/create/quiz`, `/quizzes/:id/edit` (cần phiên/token web hoặc luồng chỉnh sửa riêng)

→ Khi người dùng bấm các link này, Android tự động để **trình duyệt web** mở thay vì ép vào `Home` của ứng dụng.

---

## 4. Ghi chú phụ thuộc Backend (B3)

- Để bấm link trong Gmail/Messenger tự nhảy thẳng vào app mà không mở Chrome, Backend cần triển khai thêm `https://myquizz.dpdns.org/.well-known/assetlinks.json` khớp chữ ký SHA-256 của bản cài (và/hoặc nút "Mở trong ứng dụng" dùng `intent://` trên trang web đích).
