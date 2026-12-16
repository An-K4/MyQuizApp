package android.kma.myquizzapp.core.common.model

/**
 * Kết quả `POST /v1/games/{code}/join` (HTTP 201).
 *
 * QUAN TRỌNG — khác host: response của join trả `socketToken` (và `guestToken` khi chơi khách)
 * PHẲNG ngay trong `data`, còn host-token trả lồng `hostToken.socketToken`.
 */
data class JoinRoomResult(
    val player: JoinedPlayer,
    /** JWT ngắn hạn để mở socket `/game`; mang sẵn psid + gsid + role. */
    val socketToken: String,
    /** Bearer token 32-byte base64url của phiên khách; null nếu người chơi đã đăng nhập. */
    val guestToken: String? = null
)

/** Kết quả xoay vòng `POST /v1/games/guest-session/rotate`. */
data class GuestSessionRotation(
    val guestToken: String,
    val expiresAt: String
)

/**
 * Bản ghi người chơi vừa được tạo trong phòng.
 *
 * Chỉ giữ những field màn lobby cần: id để biết "tôi là ai" trong danh sách,
 * tên/avatar để hiển thị, lives cho mode survival.
 */
data class JoinedPlayer(
    /** `player.id` — id của DÒNG người chơi trong phiên, không phải user id. */
    val id: Long,
    val playerName: String,
    val playerAvatar: String? = null,
    val lives: Int? = null,
    /** UUID gắn với guest session do backend cấp hoặc đối chiếu khi join. */
    val playerGuestId: String? = null
)
