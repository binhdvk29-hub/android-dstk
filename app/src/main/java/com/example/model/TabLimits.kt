package com.example.model

/**
 * Trần và mặc định của số tab (docs/DESIGN-TAB-COUNT.md §1).
 *
 * `SLOT_COUNT` là KÍCH THƯỚC MẢNG, không phải số tab đang chạy. Mọi mảng nội bộ của
 * `GameTabManager` cấp phát đúng `SLOT_COUNT` phần tử một lần và KHÔNG bao giờ cấp lại:
 * `onRenderProcessGone`, các `Runnable` retry và coroutine watchdog giữ index đã chụp trước
 * khi người dùng đổi số tab, nên cấp lại mảng sẽ làm chúng trỏ sai hoặc ném.
 *
 * `DEFAULT = 2` giữ nguyên giới hạn 2 acc / 1 IP.
 */
object TabLimits {

    const val MIN = 1

    /** Mặc định 2 tab (tuân thủ tối đa 2 tài khoản / 1 IP). */
    const val DEFAULT = 2

    /** Trần khuyến nghị: 2 tab / 1 IP. */
    const val RECOMMENDED_MAX = 2

    /** Giới hạn tối đa 2 tab / 2 tài khoản trên 1 IP. */
    const val HARD_MAX = 2

    /** Kích thước cố định của mọi mảng theo index tab. */
    const val SLOT_COUNT = 8

    fun clamp(requested: Int): Int = requested.coerceIn(MIN, HARD_MAX)
}
