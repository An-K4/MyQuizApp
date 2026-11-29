# Lô 4 — Upload, chống gian lận và socket

> Tri thức chuẩn bị T14–T17 trong [roadmap hai môn](../roadmap/04_security_performance_plan.md); nội dung sau là nhận định theo source, không phải kết quả kiểm thử mới.

## Bối cảnh và bẫy

- `ImageCompressor` của quiz có thể trả kết quả lớn hơn ngưỡng khi chạm chất lượng tối thiểu. Kiểm tra byte cuối, MIME, chữ ký và lỗi decode trước presign/PUT; thử file giả và ranh giới.
- Theo Backend `37038f6`, kiểm tra sở hữu/metadata và một số magic bytes khi gắn file sau upload; không kết luận file chưa bao giờ vào storage hoặc quét malware.
- Server quyết định quyền, deadline và grading; client không thay thế server. ACK timeout là kết quả chưa chắc chắn: không tự gửi lại gây duplicate.
- Socket ở nền có thể ảnh hưởng presence/reconnect/trận; chỉ tối ưu sau khi đo và có chính sách, không ngắt mặc định.

## Khi thực hiện

Ghi contract được xác minh với Backend, fixture an toàn và kết quả kỹ thuật có thể tái hiện; không lưu payload nhạy cảm hoặc biến bài học thành sổ tiến độ.

### Đã kiểm chứng sau T14, T15 & T17 (`work/t14`, `work/t15`, `work/t17`)

- **T14 (`bbd3bfd`):** `ImageCompressor` đã bổ sung kiểm tra magic bytes đầu vào (JPEG/PNG/WebP), vòng lặp downscale 0,75x khi chạm `MIN_QUALITY=40` mà vẫn vượt 2 MiB, và kiểm tra chữ ký JPEG đầu ra (`FF D8 FF`). `UploadImageUseCase` chặn folder sai, payload rỗng, >2 MiB hoặc sai chữ ký JPEG trước khi gọi `presignUpload`/`uploadBytes` (`UploadImageUseCaseValidationTest` PASS).
- **T15 (`0c1dccd`):** `AvatarImagePreparer` kiểm tra magic bytes JPEG/PNG/WebP trước decode; `UpdateAvatarUseCase` kiểm tra kích thước ≤2 MiB và chữ ký JPEG (`FF D8 FF`) trước presign/PUT/PATCH (`ProfileUseCasesTest`, `AvatarImagePreparerUriPolicyTest` PASS). Lưu ý: kiểm tra phía client không thay thế server quarantine/cleanup (B4).
- **T17 (`9710a30`):** Sửa `BUG-ANDROID-01` bằng cách tách `PublicGameSessionDto` (cho phép `quiz_snapshot_id` vắng mặt trên `GET /games/{code}`) khỏi `GameSessionDto` của `POST /games`; bổ sung regression `GameDtosTest` và kiểm thử `emitWithAck` payload/timeout trong `GameSocketClientLifecycleTest` PASS. Đo ACK thực tế trên thiết bị thực hiện sau khi merge.
