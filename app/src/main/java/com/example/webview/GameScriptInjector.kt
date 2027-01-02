package com.example.webview

import org.json.JSONObject

object GameScriptInjector {

    fun quote(str: String): String {
        return "\"" + str
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\n", "\\n")
            .replace("\r", "\\r")
            .replace("\t", "\\t")
            .replace("\b", "\\b") + "\""
    }

    fun buildClearStorageScript(): String {
        return """
        (function() {
            try { localStorage.clear(); } catch(e) {}
            try { sessionStorage.clear(); } catch(e) {}
            try {
                if (window.indexedDB) {
                    indexedDB.deleteDatabase('volam-sqlite-outbox');
                    if (typeof indexedDB.databases === 'function') {
                        indexedDB.databases().then(function(dbs) {
                            if (Array.isArray(dbs)) {
                                dbs.forEach(function(d) {
                                    if (d && d.name) {
                                        try { indexedDB.deleteDatabase(d.name); } catch(eDb) {}
                                    }
                                });
                            }
                        }).catch(function() {});
                    }
                }
            } catch(eIdb) {}
            try {
                if (window.caches && typeof window.caches.keys === 'function') {
                    caches.keys().then(function(keys) {
                        if (Array.isArray(keys)) {
                            keys.forEach(function(k) { caches.delete(k).catch(function() {}); });
                        }
                    }).catch(function() {});
                }
            } catch(eCache) {}
            try {
                if (navigator.serviceWorker && typeof navigator.serviceWorker.getRegistrations === 'function') {
                    navigator.serviceWorker.getRegistrations().then(function(regs) {
                        if (Array.isArray(regs)) {
                            regs.forEach(function(r) { r.unregister().catch(function() {}); });
                        }
                    }).catch(function() {});
                }
            } catch(eSw) {}
        })();
        """.trimIndent()
    }

    private const val REAL_IN_GAME_HELPER_JS = """
        var __vlmIsVisEl = function(el) {
            if (!el || el.hidden) return false;
            try {
                var cs = window.getComputedStyle(el);
                if (!cs || cs.display === 'none' || cs.visibility === 'hidden' || Number(cs.opacity) === 0) return false;
                if (el.getBoundingClientRect) {
                    var r = el.getBoundingClientRect();
                    return r.width > 0 && r.height > 0;
                }
            } catch (e) {}
            return true;
        };
        var __vlmGetVnDayKey = function() {
            var d = new Date(Date.now() + 7 * 3600000);
            return d.getUTCFullYear() + '-' + (d.getUTCMonth() + 1) + '-' + d.getUTCDate();
        };
        var __vlmGetRecoveryCount = function() {
            try {
                return parseInt(sessionStorage.getItem('__vlm_rec_cnt_' + __vlmGetVnDayKey()) || '0', 10) || 0;
            } catch (eRecG) {
                return window.__vlmRecoveryCount || 0;
            }
        };
        var __vlmBumpRecoveryCount = function() {
            var next = __vlmGetRecoveryCount() + 1;
            window.__vlmRecoveryCount = next;
            try {
                sessionStorage.setItem('__vlm_rec_cnt_' + __vlmGetVnDayKey(), String(next));
            } catch (eRecS) {}
            return next;
        };
        var __vlmFindRewardBlocker = function() {
            var isDeadlockText = function(t) {
                return t.indexOf('Nhân vật đã thay đổi trong lúc nhận thưởng') >= 0 ||
                    t.indexOf('Tài khoản, nhân vật hoặc dữ liệu đã thay đổi') >= 0 ||
                    t.indexOf('Tài khoản đã đổi trong lúc nhận thưởng') >= 0 ||
                    t.indexOf('Save đã thay đổi ở nơi khác') >= 0 ||
                    t.indexOf('Nhân vật chưa có hồ sơ máy chủ') >= 0;
            };
            var retryBtn = document.getElementById('localRewardRetry') ||
                           document.getElementById('christmasRewardRetry') ||
                           document.getElementById('christmasRetry');
            if (retryBtn && __vlmIsVisEl(retryBtn)) {
                var ov = (retryBtn.parentElement && retryBtn.parentElement.parentElement) || retryBtn.parentElement || retryBtn;
                var ovTxt = (ov && ov.textContent) || '';
                return { overlay: ov, retryBtn: retryBtn, text: ovTxt, isDeadlock: isDeadlockText(ovTxt) };
            }
            var xmBtns = document.querySelectorAll('.christmas-warning button, #mBody button');
            for (var xi = 0; xi < xmBtns.length; xi++) {
                var xb = xmBtns[xi];
                if (__vlmIsVisEl(xb) && /xác nhận giao dịch phần thưởng|thử xác nhận lại/i.test(xb.textContent || '')) {
                    var xov = (xb.closest && xb.closest('.christmas-warning, #mBody, div')) || xb.parentElement || xb;
                    return { overlay: xov, retryBtn: xb, text: (xov && xov.textContent) || '', isDeadlock: false };
                }
            }
            if (document.body && document.body.children) {
                for (var bi = document.body.children.length - 1; bi >= 0; bi--) {
                    var ch = document.body.children[bi];
                    if (!ch || ch.tagName !== 'DIV' || !__vlmIsVisEl(ch)) continue;
                    var zi = '';
                    try { zi = (ch.style && ch.style.zIndex) || window.getComputedStyle(ch).zIndex || ''; } catch (eZ) {}
                    if (String(zi) === '2147483647') {
                        var txt = (ch.textContent || '');
                        if (isDeadlockText(txt) ||
                            txt.indexOf('Giao dịch chưa xác nhận') >= 0 ||
                            txt.indexOf('Đang xác nhận lại giao dịch') >= 0 ||
                            txt.indexOf('Save phần thưởng chưa đồng bộ') >= 0 ||
                            txt.indexOf('chờ máy chủ xác nhận phần thưởng') >= 0 ||
                            txt.indexOf('Phản hồi máy chủ không hợp lệ') >= 0) {
                            return {
                                overlay: ch,
                                retryBtn: ch.querySelector ? ch.querySelector('#localRewardRetry') : null,
                                text: txt,
                                isDeadlock: isDeadlockText(txt),
                                isStaleStopped: false
                            };
                        }
                        if (/tab hoặc thiết bị khác|đã dừng đồng bộ/i.test(txt)) {
                            return {
                                overlay: ch,
                                retryBtn: null,
                                text: txt,
                                isDeadlock: false,
                                isStaleStopped: true
                            };
                        }
                    }
                }
            }
            return null;
        };
        var __vlmIsReallyInGame = function() {
            var app = document.getElementById('app');
            var hero = document.getElementById('heroName');
            var loading = document.getElementById('appLoading');
            var gate = document.getElementById('accountGate');
            var csel = document.getElementById('csel');
            var tabLock = document.getElementById('tabLockBox');
            if (!app || !hero) return false;
            if (document.getElementById('sessionEndedNotice')) return false;
            if (document.getElementById('equipmentRecoveryNotice')) return false;
            if (__vlmFindRewardBlocker()) return false;
            if (__vlmIsVisEl(loading) || __vlmIsVisEl(gate) || __vlmIsVisEl(csel) || __vlmIsVisEl(tabLock)) return false;
            if (window.localGameLoading && window.localGameLoading.active) return false;
            var sqlEl = document.getElementById('sqliteStatus');
            if (sqlEl && !sqlEl.hidden && __vlmIsVisEl(sqlEl)) {
                var sqlTxt = (sqlEl.textContent || '').trim();
                if (/không thể mở game|yêu cầu xóa nhân vật|đã khóa ghi/i.test(sqlTxt)) return false;
            }
            var hasLiveGame = !!(window.__VLM_GAME_STATE__ && typeof window.__VLM_GAME_STATE__.getLive === 'function' && window.__VLM_GAME_STATE__.getLive());
            if (hasLiveGame) return true;
            var heroTxt = (hero.textContent || '').trim();
            return heroTxt.length > 0 && heroTxt !== 'Võ Lâm Idle';
        };
    """

    private fun buildBootstrapNoticeHandlerJs(fromWatchdog: Boolean): String {
        val kickHook = if (fromWatchdog) {
            """
                if (window.AndroidBridge && window.AndroidBridge.onGameKickedDetected) {
                    window.AndroidBridge.onGameKickedDetected(tabIdx);
                }
            """.trimIndent()
        } else ""
        return """
            $REAL_IN_GAME_HELPER_JS
            var sessionNotice = document.getElementById('sessionEndedNotice');
            if (sessionNotice && __vlmIsVisEl(sessionNotice)) {
                $kickHook
                var nowTs = Date.now();
                if (!window.__vlmSessionSeenAt) window.__vlmSessionSeenAt = nowTs;
                if (nowTs - window.__vlmSessionSeenAt < 1500) return "SESSION_ENDED_PRESERVING";
                var lastRelAt = 0, relCnt = 0, winStart = 0;
                try {
                    lastRelAt = parseInt(sessionStorage.getItem('__vlm_session_reload_at') || '0', 10) || 0;
                    relCnt = parseInt(sessionStorage.getItem('__vlm_session_reload_cnt') || '0', 10) || 0;
                    winStart = parseInt(sessionStorage.getItem('__vlm_session_reload_win_start') || '0', 10) || 0;
                } catch (eSs) {}
                if (!winStart || nowTs - winStart > 120000) {
                    winStart = nowTs;
                    relCnt = 0;
                }
                var cooldownMs = relCnt >= 4 ? 60000 : 8000;
                if (nowTs - lastRelAt < cooldownMs) {
                    if (relCnt >= 4 && !window.__vlmSessionWarnedLoop) {
                        window.__vlmSessionWarnedLoop = true;
                        if (window.AndroidBridge && window.AndroidBridge.onGameLog) {
                            window.AndroidBridge.onGameLog(tabIdx, "⚠️ Phiên bị kết thúc liên tục — tạm nghỉ 60s (kiểm tra tài khoản có đang mở trên Brave/tab khác không)");
                        }
                    }
                    return "SESSION_ENDED_COOLDOWN";
                }
                try {
                    sessionStorage.setItem('__vlm_session_reload_at', String(nowTs));
                    sessionStorage.setItem('__vlm_session_reload_cnt', String(relCnt + 1));
                    sessionStorage.setItem('__vlm_session_reload_win_start', String(winStart));
                } catch (eSs2) {}
                if (window.AndroidBridge && window.AndroidBridge.onGameLog) {
                    window.AndroidBridge.onGameLog(tabIdx, "🔄 Phiên chơi đã kết thúc — tự bấm [Đăng nhập lại]...");
                }
                __vlmBumpRecoveryCount();
                var relBtn = null;
                var btns = sessionNotice.querySelectorAll('button');
                for (var bi = 0; bi < btns.length; bi++) {
                    if (/đăng nhập lại/i.test(btns[bi].textContent || '')) { relBtn = btns[bi]; break; }
                }
                if (!relBtn) relBtn = btns[0] || null;
                if (relBtn && typeof relBtn.click === 'function') relBtn.click();
                else try { location.reload(); } catch (eRel) {}
                return "SESSION_ENDED_RELOAD";
            }
            var eqNotice = document.getElementById('equipmentRecoveryNotice');
            if (eqNotice && __vlmIsVisEl(eqNotice)) {
                $kickHook
                var nowEq = Date.now();
                if (!window.__vlmEquipSeenAt) window.__vlmEquipSeenAt = nowEq;
                if (nowEq - window.__vlmEquipSeenAt < 400) return "EQUIPMENT_RECOVERY_WAIT";
                var sqlEl = document.getElementById('sqliteStatus');
                var sqlTxt = sqlEl ? (sqlEl.textContent || '').replace(/\s+/g, ' ').trim() : '';
                var hasFatalEqErr = /dữ liệu nhân vật nén.*không hợp lệ|trùng trang bị|đã bị xóa|danh tính nhân vật đã đổi|rương đã thay đổi|thế hệ save đã đổi|không thể tự khôi phục|không còn uid|phiên chơi đã kết thúc/i.test(sqlTxt);
                if (hasFatalEqErr) {
                    var prevLogged = '';
                    try { prevLogged = sessionStorage.getItem('__vlm_equip_err_logged') || ''; } catch (eEq0) {}
                    if (prevLogged !== sqlTxt) {
                        try { sessionStorage.setItem('__vlm_equip_err_logged', sqlTxt); } catch (eEq1) {}
                        if (window.AndroidBridge && window.AndroidBridge.onGameLog) {
                            window.AndroidBridge.onGameLog(tabIdx, "❌ Không thể tự khôi phục trang bị: " + sqlTxt.slice(0, 120));
                        }
                    }
                    return "EQUIPMENT_RECOVERY_ERROR";
                }
                var lastEqAt = 0, eqCnt = 0, eqWinStart = 0;
                try {
                    lastEqAt = parseInt(sessionStorage.getItem('__vlm_equip_recover_at') || '0', 10) || 0;
                    eqCnt = parseInt(sessionStorage.getItem('__vlm_equip_recover_cnt') || '0', 10) || 0;
                    eqWinStart = parseInt(sessionStorage.getItem('__vlm_equip_recover_win_start') || '0', 10) || 0;
                } catch (eEq2) {}
                if (!eqWinStart || nowEq - eqWinStart > 600000) {
                    eqWinStart = nowEq;
                    eqCnt = 0;
                }
                if (eqCnt >= 4) {
                    if (nowEq - lastEqAt < 90000) {
                        if (!window.__vlmEquipMaxWarned) {
                            window.__vlmEquipMaxWarned = true;
                            if (window.AndroidBridge && window.AndroidBridge.onGameLog) {
                                window.AndroidBridge.onGameLog(tabIdx, "⚠️ Khôi phục trang bị 4 lần chưa xong — tạm nghỉ 90s trước khi thử lại");
                            }
                        }
                        return "EQUIPMENT_RECOVERY_PAUSE_WAIT";
                    }
                    eqWinStart = nowEq;
                    eqCnt = 0;
                    window.__vlmEquipMaxWarned = false;
                }
                var eqCooldownMs = eqCnt === 0 ? 0 : (eqCnt === 1 ? 10000 : (eqCnt === 2 ? 20000 : 35000));
                if (lastEqAt && nowEq - lastEqAt < eqCooldownMs) return "EQUIPMENT_RECOVERY_COOLDOWN";
                var eqBtn = null;
                var eqBtns = eqNotice.querySelectorAll('button');
                for (var ei = 0; ei < eqBtns.length; ei++) {
                    var bt = eqBtns[ei].textContent || '';
                    if (/lưu bản gốc và khôi phục trang bị/i.test(bt)) { eqBtn = eqBtns[ei]; break; }
                    if (!eqBtn && /khôi phục trang bị/i.test(bt)) { eqBtn = eqBtns[ei]; }
                }
                if (eqBtn && typeof eqBtn.click === 'function') {
                    try {
                        sessionStorage.setItem('__vlm_equip_recover_at', String(nowEq));
                        sessionStorage.setItem('__vlm_equip_recover_cnt', String(eqCnt + 1));
                        sessionStorage.setItem('__vlm_equip_recover_win_start', String(eqWinStart));
                    } catch (eEq3) {}
                    if (window.AndroidBridge && window.AndroidBridge.onGameLog) {
                        window.AndroidBridge.onGameLog(tabIdx, "⚠️ Lệch dữ liệu trang bị (#equipmentRecoveryNotice) — tự bấm [Lưu bản gốc và khôi phục trang bị]...");
                    }
                    __vlmBumpRecoveryCount();
                    eqBtn.click();
                    return "EQUIPMENT_RECOVERY_CLICKED";
                }
                return "EQUIPMENT_RECOVERY_WAIT";
            } else {
                window.__vlmEquipSeenAt = 0;
                window.__vlmEquipMaxWarned = false;
            }
            var rwBlocker = __vlmFindRewardBlocker();
            if (rwBlocker) {
                var nowRw = Date.now();
                if (!window.__vlmRewardBlockerSince) {
                    window.__vlmRewardBlockerSince = nowRw;
                    window.__vlmRewardRetryClickAt = 0;
                    window.__vlmRewardRetryClicks = 0;
                }
                var elapsedRw = nowRw - window.__vlmRewardBlockerSince;
                var rwCnt = 0, rwWinStart = 0, rwLastRelAt = 0;
                try {
                    rwCnt = parseInt(sessionStorage.getItem('__vlm_rw_reload_cnt') || '0', 10) || 0;
                    rwWinStart = parseInt(sessionStorage.getItem('__vlm_rw_reload_win_start') || '0', 10) || 0;
                    rwLastRelAt = parseInt(sessionStorage.getItem('__vlm_rw_reload_at') || '0', 10) || 0;
                } catch (eRwSs) {}
                if (!rwWinStart || nowRw - rwWinStart > 600000) {
                    rwWinStart = nowRw;
                    rwCnt = 0;
                }
                var rwClearStalePendingKeys = function() {
                    var cleared = 0;
                    try {
                        var keys = [];
                        for (var ri = 0; ri < localStorage.length; ri++) {
                            var rk = localStorage.key(ri);
                            if (rk && rk.indexOf('vltk_reward_pending:') === 0) keys.push(rk);
                        }
                        for (var rj = 0; rj < keys.length; rj++) {
                            localStorage.removeItem(keys[rj]);
                            cleared++;
                        }
                    } catch (eRwClr) {}
                    // Intentionally do NOT call localGameStorage.unfreeze() before reload so stale local save cannot overwrite server
                    return cleared;
                };
                var rwRecordReload = function() {
                    try {
                        sessionStorage.setItem('__vlm_rw_reload_cnt', String(rwCnt + 1));
                        sessionStorage.setItem('__vlm_rw_reload_at', String(nowRw));
                        sessionStorage.setItem('__vlm_rw_reload_win_start', String(rwWinStart));
                    } catch (eRwSave) {}
                    window.__vlmRewardBlockerSince = 0;
                    window.__vlmRewardRetryClickAt = 0;
                    window.__vlmRewardRetryClicks = 0;
                };
                var rwTriggerHealthReload = function(logMsg) {
                    if (window.__vlmRwHealthPending) return;
                    window.__vlmRwHealthPending = true;
                    fetch('/api/health', { cache: 'no-store' }).then(function(r) {
                        window.__vlmRwHealthPending = false;
                        if (r && r.ok) {
                            rwClearStalePendingKeys();
                            rwRecordReload();
                            __vlmBumpRecoveryCount();
                            if (window.AndroidBridge && window.AndroidBridge.onGameLog) {
                                window.AndroidBridge.onGameLog(tabIdx, logMsg);
                            }
                            if (window.AndroidBridge && window.AndroidBridge.onGameKickedDetected) {
                                window.AndroidBridge.onGameKickedDetected(tabIdx);
                            }
                            try { location.reload(); } catch (eRwRelOk) {}
                        } else if (!window.__vlmRw502Warned || (Date.now() - window.__vlmRw502Warned > 15000)) {
                            window.__vlmRw502Warned = Date.now();
                            if (window.AndroidBridge && window.AndroidBridge.onGameLog) {
                                window.AndroidBridge.onGameLog(tabIdx, "⏳ Máy chủ đang 502/bảo trì — giữ tab chờ kết nối lại...");
                            }
                        }
                    }).catch(function() {
                        window.__vlmRwHealthPending = false;
                    });
                };
                var __vlmLiveRw = (window.__VLM_GAME_STATE__ && typeof window.__VLM_GAME_STATE__.getLive === 'function')
                    ? window.__VLM_GAME_STATE__.getLive()
                    : null;
                var __vlmProtectedRw = Boolean(__vlmLiveRw && (__vlmLiveRw.inVa || __vlmLiveRw.inVuotAi || __vlmLiveRw.vaPreparing || __vlmLiveRw.inWorldBossArena));
                if (rwCnt >= 3) {
                    if (!__vlmProtectedRw) {
                        var rwMaxWaitMs = 180000;
                        var rwSinceMaxRel = rwLastRelAt ? (nowRw - rwLastRelAt) : rwMaxWaitMs;
                        if (rwSinceMaxRel >= rwMaxWaitMs) {
                            try {
                                sessionStorage.setItem('__vlm_rw_reload_cnt', '0');
                                sessionStorage.setItem('__vlm_rw_reload_at', String(nowRw));
                                sessionStorage.setItem('__vlm_rw_reload_win_start', String(nowRw));
                            } catch (eRwRst) {}
                            rwCnt = 0;
                            rwWinStart = nowRw;
                            rwTriggerHealthReload("🔄 Tự dọn khóa giao dịch cũ (vltk_reward_pending) & tải lại tab...");
                            return "REWARD_BLOCKER_DEADLOCK_RELOAD";
                        }
                        if (!window.__vlmRewardMaxWarned) {
                            window.__vlmRewardMaxWarned = true;
                            if (window.AndroidBridge && window.AndroidBridge.onGameLog) {
                                window.AndroidBridge.onGameLog(tabIdx, "⚠️ Khóa giao dịch lặp lại 3 lần/10 phút — tự dọn & tải lại sau 3 phút...");
                            }
                        }
                        return "REWARD_BLOCKER_MAXED";
                    }
                }
                if (rwBlocker.isStaleStopped) {
                    if (!window.__vlmStaleStoppedWarned) {
                        window.__vlmStaleStoppedWarned = true;
                        if (window.AndroidBridge && window.AndroidBridge.onGameLog) {
                            window.AndroidBridge.onGameLog(tabIdx, "⚠️ Tab dừng đồng bộ (nhân vật đang mở ở tab/thiết bị khác) — không tự reload.");
                        }
                    }
                    return "STALE_STOPPED";
                }
                if (rwBlocker.isDeadlock) {
                    if (!__vlmProtectedRw) {
                        var rwBackoffMs = rwCnt === 0 ? 6000 : (rwCnt === 1 ? 15000 : 30000);
                        var rwWaitMs = rwBackoffMs > 6000 ? rwBackoffMs : 6000;
                        var rwSinceRel = rwLastRelAt ? (nowRw - rwLastRelAt) : rwWaitMs;
                        if (elapsedRw >= rwWaitMs && rwSinceRel >= rwBackoffMs) {
                            if (rwCnt >= 1) rwClearStalePendingKeys();
                            rwTriggerHealthReload("⚠️ Lỗi khóa giao dịch (nhân vật đã thay đổi) — tự tải lại tab...");
                            return "REWARD_BLOCKER_DEADLOCK_RELOAD";
                        }
                        return "REWARD_BLOCKER_DEADLOCK_WAIT";
                    }
                }
                if (!__vlmProtectedRw && elapsedRw >= 75000 && (!rwLastRelAt || nowRw - rwLastRelAt >= 15000)) {
                    if (window.__vlmRwHealthPending) return "REWARD_BLOCKER_WAIT";
                    window.__vlmRwHealthPending = true;
                    fetch('/api/health', { cache: 'no-store' }).then(function(r) {
                        window.__vlmRwHealthPending = false;
                        if (r && r.ok) {
                            rwRecordReload();
                            __vlmBumpRecoveryCount();
                            if (window.AndroidBridge && window.AndroidBridge.onGameLog) {
                                window.AndroidBridge.onGameLog(tabIdx, "⚠️ Giao dịch chưa xác nhận quá 75s — tự tải lại tab...");
                            }
                            if (window.AndroidBridge && window.AndroidBridge.onGameKickedDetected) {
                                window.AndroidBridge.onGameKickedDetected(tabIdx);
                            }
                            try { location.reload(); } catch (eRwRelOk2) {}
                        }
                    }).catch(function() { window.__vlmRwHealthPending = false; });
                    return "REWARD_BLOCKER_RELOAD_TIMEOUT";
                }
                var rwBtn = rwBlocker.retryBtn;
                if (rwBtn && __vlmIsVisEl(rwBtn) && !rwBtn.disabled && typeof rwBtn.click === 'function') {
                    if ((window.__vlmRewardRetryClicks || 0) < 3 && nowRw - (window.__vlmRewardRetryClickAt || 0) >= 6000) {
                        window.__vlmRewardRetryClickAt = nowRw;
                        fetch('/api/health', { cache: 'no-store' }).then(function(r) {
                            if (r && r.ok) {
                                var lvRwNow = (window.__VLM_GAME_STATE__ && typeof window.__VLM_GAME_STATE__.getLive === 'function')
                                    ? window.__VLM_GAME_STATE__.getLive() : null;
                                if (lvRwNow && !lvRwNow.town && !lvRwNow.inVa && !lvRwNow.inWorldBossArena && !lvRwNow.inWb && !lvRwNow.dead) {
                                    var gaRwRetry = window.__VLM_GAME_ACTIONS__;
                                    if (gaRwRetry && typeof gaRwRetry.goTown === 'function') {
                                        try { gaRwRetry.goTown(); } catch (eGt) {}
                                    }
                                    if (window.AndroidBridge && window.AndroidBridge.onGameLog) {
                                        window.AndroidBridge.onGameLog(tabIdx, "🔄 Về thành trước khi thử xác nhận lại giao dịch...");
                                    }
                                    return;
                                }
                                window.__vlmRewardRetryClicks = (window.__vlmRewardRetryClicks || 0) + 1;
                                if (window.AndroidBridge && window.AndroidBridge.onGameLog) {
                                    window.AndroidBridge.onGameLog(tabIdx, "🔄 Giao dịch chưa xác nhận — tự bấm [Thử xác nhận lại] (" + window.__vlmRewardRetryClicks + "/3)");
                                }
                                try { rwBtn.click(); } catch (eClk) {}
                            }
                        }).catch(function() {});
                        return "REWARD_BLOCKER_RETRY_CLICKED";
                    }
                }
                return "REWARD_BLOCKER_WAITING";
            } else {
                window.__vlmRewardBlockerSince = 0;
                window.__vlmRewardRetryClickAt = 0;
                window.__vlmRewardRetryClicks = 0;
                window.__vlmRewardMaxWarned = false;
                if (__vlmIsReallyInGame()) {
                    if (!window.__vlmInGameCleanSince) window.__vlmInGameCleanSince = Date.now();
                    else {
                        var cleanMs = Date.now() - window.__vlmInGameCleanSince;
                        if (cleanMs >= 60000) {
                            try {
                                sessionStorage.removeItem('__vlm_equip_recover_cnt');
                                sessionStorage.removeItem('__vlm_equip_recover_win_start');
                                sessionStorage.removeItem('__vlm_equip_err_logged');
                            } catch (eEqClr) {}
                        }
                        if (cleanMs >= 120000) {
                            try {
                                if (sessionStorage.getItem('__vlm_rw_reload_cnt') !== '0') {
                                    sessionStorage.setItem('__vlm_rw_reload_cnt', '0');
                                }
                            } catch (eRwClr) {}
                        }
                    }
                } else {
                    window.__vlmInGameCleanSince = 0;
                }
            }
        """.trimIndent()
    }

    fun buildGracefulExitGameScript(): String {
        return """
        (function () {
            try {
                if (window.__vlmExitingGame) return 'ALREADY_EXITING';
                var isVis = function (el) {
                    if (!el || el.hidden) return false;
                    var cs = window.getComputedStyle(el);
                    if (!cs || cs.display === 'none' || cs.visibility === 'hidden' || Number(cs.opacity) === 0) return false;
                    var r = el.getBoundingClientRect();
                    return r.width > 0 && r.height > 0;
                };
                $REAL_IN_GAME_HELPER_JS
                var csOut = document.getElementById('csOut');
                var onCharSelect = isVis(csOut);
                var inGame = __vlmIsReallyInGame();
                if (!inGame && !onCharSelect) return 'NOT_IN_GAME';
                window.__vlmExitingGame = true;

                var sleep = function (ms) { return new Promise(function (r) { setTimeout(r, ms); }); };
                var waitForEl = async function (sel, timeoutMs) {
                    var endAt = Date.now() + (timeoutMs || 1500);
                    while (Date.now() < endAt) {
                        var el = document.querySelector(sel);
                        if (el && isVis(el)) return el;
                        await sleep(80);
                    }
                    return null;
                };
                (async function () {
                    try {
                        if (onCharSelect) {
                            csOut.click();
                        } else {
                            var existingConfirm = document.getElementById('loY');
                            if (!isVis(existingConfirm)) {
                                var modal = document.getElementById('modal');
                                if (modal && !modal.classList.contains('hidden')) {
                                    var mClose = document.getElementById('mClose');
                                    if (mClose) mClose.click(); else modal.classList.add('hidden');
                                    await sleep(100);
                                }
                                var logoutBtn = document.getElementById('bLogout');
                                if (!isVis(logoutBtn)) {
                                    if (document.body && document.body.classList.contains('compact')) {
                                        var compactBtn = document.getElementById('compactBtn');
                                        if (compactBtn) {
                                            compactBtn.click();
                                            await sleep(150);
                                        }
                                    }
                                    var u20Sys = document.querySelector('#u20menu button[data-u="more"]');
                                    var classicSys = document.querySelector('#tabs button[data-t="more"]');
                                    var sysBtn = isVis(u20Sys) ? u20Sys : (isVis(classicSys) ? classicSys : (u20Sys || classicSys));
                                    if (sysBtn) {
                                        sysBtn.click();
                                        logoutBtn = await waitForEl('#bLogout', 1500);
                                    }
                                    if (!isVis(logoutBtn)) {
                                        var fallbackIds = ['u20more', 'moreBtn', 'sysBtn', 'heThongBtn', 'btnSys'];
                                        for (var fi = 0; fi < fallbackIds.length; fi++) {
                                            var fb = document.getElementById(fallbackIds[fi]);
                                            if (fb && isVis(fb)) {
                                                fb.click();
                                                logoutBtn = await waitForEl('#bLogout', 1000);
                                                if (isVis(logoutBtn)) break;
                                            }
                                        }
                                    }
                                }
                                if (isVis(logoutBtn)) logoutBtn.click();
                            }
                        }
                        var confirmBtn = await waitForEl('#loY', 1600);
                        if (confirmBtn) {
                            confirmBtn.click();
                            return;
                        }
                    } catch (eEx) {}
                    window.__vlmExitingGame = false;
                })();
                return 'TRIGGERED';
            } catch (e) {
                window.__vlmExitingGame = false;
                return 'NOT_IN_GAME';
            }
        })();
        """.trimIndent()
    }

    private const val BASE_LAYOUT_FIX_CSS = """
        body.u20 #panel {
            max-width: calc(100% - 12px) !important;
            max-height: calc(100% - 16px) !important;
            overflow: auto !important;
            box-sizing: border-box !important;
        }
        body.u20 #panel .tab,
        body.u2m #panel .tab {
            height: auto !important;
            min-height: 100%;
            overflow: visible !important;
        }
        body.u2m #panel {
            overflow: auto !important;
        }
        body.u2m #tabs button {
            font-size: 9px !important;
            text-overflow: ellipsis !important;
        }
        body #modal .mbox {
            max-width: calc(100vw - 16px) !important;
            max-height: calc(100vh - 16px) !important;
            overflow: auto !important;
        }
        @media (max-width: 780px) {
            body.u20.u20win[data-u2t=inv] #panel {
                left: 50% !important;
                right: auto !important;
                transform: translateX(-50%) !important;
            }
        }
        @media (max-height: 620px) {
            body.u20 #panel {
                top: 8px !important;
                max-height: calc(100% - 16px) !important;
            }
        }
        @media (max-width: 540px) {
            body #panel .u2char,
            body #panel .u2forge,
            body #panel .u2quest {
                grid-template-columns: minmax(0, 1fr) !important;
            }
        }
    """

    fun buildAutoCombatGuardScript(): String {
        return """
        (function() {
            try {
                if (window.__vlmAutoCombatGuardInstalled) return;
                window.__vlmAutoCombatGuardInstalled = true;

                $REAL_IN_GAME_HELPER_JS
                var isInGameNow = function() {
                    return __vlmIsReallyInGame();
                };

                var isCtrlOn = function(btn) {
                    if (!btn) return false;
                    if (btn.classList && btn.classList.contains('on')) return true;
                    if (btn.getAttribute && btn.getAttribute('aria-pressed') === 'true') return true;
                    return false;
                };

                var wasAutoActiveBeforeTouch = false;
                var restoreTimer = 0;

                var scheduleAutoRestoreIfDropped = function() {
                    if (restoreTimer) clearTimeout(restoreTimer);
                    restoreTimer = setTimeout(function() {
                        restoreTimer = 0;
                        try {
                            if (!wasAutoActiveBeforeTouch) return;
                            if (window.__vlmUserManualOff || window.__vlmAntiLagRunning) return;
                            if (!isInGameNow()) return;
                            var btn = document.getElementById('ctrlBtn');
                            if (btn && !btn.disabled && !isCtrlOn(btn)) {
                                btn.click();
                            }
                        } catch (eR) {}
                    }, 360);
                };

                var onPreTouch = function(e) {
                    if (!e || e.isTrusted === false) return;
                    try {
                        var t = e.target;
                        if (t && t.closest) {
                            var lbl = t.closest('#t-quest label');
                            var cb = t.closest('#t-quest input[type="checkbox"]') || (lbl ? lbl.querySelector('input[type="checkbox"]') : null);
                            if (cb) {
                                cb.__vlmWasChecked = !!cb.checked;
                            }
                        }
                        var btn = document.getElementById('ctrlBtn');
                        if (btn && isInGameNow()) {
                            var hittingCtrl = t && (t === btn || (btn.contains && btn.contains(t)));
                            if (!hittingCtrl && isCtrlOn(btn) && !window.__vlmUserManualOff) {
                                wasAutoActiveBeforeTouch = true;
                            } else if (!hittingCtrl && !isCtrlOn(btn)) {
                                wasAutoActiveBeforeTouch = false;
                            }
                        }
                    } catch (ePre) {}
                };

                document.addEventListener('pointerdown', onPreTouch, true);
                document.addEventListener('touchstart', onPreTouch, { capture: true, passive: true });

                var onPostTouch = function(e) {
                    if (!e || e.isTrusted === false) return;
                    if (wasAutoActiveBeforeTouch) {
                        scheduleAutoRestoreIfDropped();
                    }
                };
                document.addEventListener('pointerup', onPostTouch, true);
                document.addEventListener('touchend', onPostTouch, { capture: true, passive: true });

                document.addEventListener('click', function(e) {
                    if (!e || e.isTrusted === false) return;
                    try {
                        var t = e.target;
                        var now = Date.now();

                        // 1. Bao ve cac o tich tu dong trong #t-quest (chong cham nham lam mat tich)
                        var lbl = (t && t.closest) ? t.closest('#t-quest label') : null;
                        var cb = ((t && t.closest) ? t.closest('#t-quest input[type="checkbox"]') : null) ||
                            (lbl ? lbl.querySelector('input[type="checkbox"]') : null);
                        if (cb) {
                            var wasChecked = (typeof cb.__vlmWasChecked === 'boolean') ? cb.__vlmWasChecked : !cb.checked;
                            delete cb.__vlmWasChecked;
                            if (wasChecked) {
                                var lastCbTap = cb.__vlmLastTapAt || 0;
                                if (now - lastCbTap > 550) {
                                    cb.__vlmLastTapAt = now;
                                    e.preventDefault();
                                    e.stopPropagation();
                                    e.stopImmediatePropagation();
                                    return;
                                }
                                cb.__vlmLastTapAt = 0;
                            }
                        }

                        // 2. Bao ve nut Auto ingame (#ctrlBtn) khoi cham nham 1 lan lam dung auto
                        var ctrlBtn = document.getElementById('ctrlBtn');
                        if (ctrlBtn && t && (t === ctrlBtn || (ctrlBtn.contains && ctrlBtn.contains(t)))) {
                            if (isCtrlOn(ctrlBtn)) {
                                var lastTap = window.__vlmCtrlGuardTapAt || 0;
                                if (now - lastTap > 550) {
                                    window.__vlmCtrlGuardTapAt = now;
                                    e.preventDefault();
                                    e.stopPropagation();
                                    e.stopImmediatePropagation();
                                    return;
                                }
                                window.__vlmCtrlGuardTapAt = 0;
                                window.__vlmUserManualOff = true;
                                wasAutoActiveBeforeTouch = false;
                            } else {
                                window.__vlmCtrlGuardTapAt = 0;
                                window.__vlmUserManualOff = false;
                                wasAutoActiveBeforeTouch = true;
                            }
                        }
                    } catch (eClk) {}
                }, true);
            } catch (eGuard) {}
        })();
        """.trimIndent()
    }

    fun buildAdjustViewportScript(): String {
        val layoutFixCssEscaped = BASE_LAYOUT_FIX_CSS.trimIndent()
        return """
        try {
            const headOrDoc = document.head || document.documentElement;
            if (headOrDoc) {
                let vp = document.querySelector('meta[name="viewport"]');
                if (!vp) {
                    vp = document.createElement('meta');
                    vp.name = 'viewport';
                    headOrDoc.appendChild(vp);
                }
                const targetVp = 'width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no';
                if (vp.getAttribute('content') !== targetVp) {
                    vp.setAttribute('content', targetVp);
                }
            }
            if (!document.getElementById('__vl_mobile_opt_style') && headOrDoc) {
                const st = document.createElement('style');
                st.id = '__vl_mobile_opt_style';
                st.textContent = `
                    *, *::before, *::after {
                        backdrop-filter: none !important;
                        -webkit-backdrop-filter: none !important;
                        box-shadow: none !important;
                        text-shadow: none !important;
                    }
                    .floating-text, .damage-text, .damage-number, .particle, .fx {
                        animation: none !important;
                        transition: none !important;
                        filter: none !important;
                    }
                    input:not([type="checkbox"]):not([type="radio"]):not([type="button"]):not([type="submit"]) {
                        min-width: 44px !important;
                    }
                    @media (max-width: 280px) {
                        input:not([type="checkbox"]):not([type="radio"]):not([type="button"]):not([type="submit"]) {
                            min-width: 36px !important;
                            width: 100% !important;
                        }
                    }
                `;
                headOrDoc.appendChild(st);
            }
            if (!document.getElementById('__vlm_base_layout_fix_css') && headOrDoc) {
                const fixEl = document.createElement('style');
                fixEl.id = '__vlm_base_layout_fix_css';
                fixEl.textContent = `$layoutFixCssEscaped`;
                headOrDoc.appendChild(fixEl);
            }
            window.dispatchEvent(new Event('resize'));
            if (document.body) {
                document.body.style.width = '100%';
                document.body.style.height = '100%';
            }
        } catch(e) {}
        """.trimIndent()
    }

    fun buildGamePatchFlagsScript(
        targetPriority: String,
        towerKiteMode: String,
        combatRange: String
    ): String {
        val safePrio = when (targetPriority.trim().lowercase()) {
            "quest" -> "quest"
            "boss" -> "boss"
            else -> "near"
        }
        val safeKite = when (towerKiteMode.trim().lowercase()) {
            "melee" -> "melee"
            "ranged" -> "ranged"
            "corner" -> "corner"
            "off" -> "off"
            else -> "auto"
        }
        val safeRange = when (combatRange.trim().uppercase()) {
            "MELEE" -> "MELEE"
            "CORNER" -> "CORNER"
            "OFF" -> "OFF"
            else -> "RANGED"
        }
        return """
        (function(){
            try {
                window.__VLM_TARGET_PRIO__ = '$safePrio';
                window.__VLM_TOWER_KITE__ = '$safeKite';
                window.__VLM_COMBAT_RANGE__ = '$safeRange';
            } catch(e) {}
        })();
        """.trimIndent()
    }

    /**
     * Vá trực tiếp mã nguồn /app/game.js (bản v622):
     * - Loại trừ Boss Sát Thủ khi không làm nhiệm vụ Sát Thủ (__vlmIsSatThu / __vlmDoingSatThu)
     * - Ưu tiên mục tiêu near / quest / boss 3 tầng (boss3tier)
     * - Né vòng tròn quanh quái khi Leo Tháp tránh góc/tường (__vlmTowerKiteStep / __vlmIsSafeTowerPos)
     * - Cầu nối đọc/dùng/mua KTC bình buff Tiên Thảo Lộ / ĐB / Quế Hoa Tửu (window.__VLM_GAME_BUFFS__)
     */
    fun patchGameScriptSource(code: String): String {
        var patched = code.replace("\r\n", "\n")

        val isSatThuHelper = """
var __vlmIsSatThu = (s) => Boolean(s && (s.sat || s.satG || /sát thủ/i.test(s.n || "") || /^hộ vệ\s*·/i.test(s.n || "")));
var __vlmDoingSatThu = () => o.mode === "quest" && !!l.sat && !l.dg && !l.tower && !l.battlefield;
""".trimStart()

        val oDAnchor = "  const A = l.P,\n    n = _1().filter(target => !(typeof arenaSimulator !== \"undefined\" && arenaSimulator?.isHidden?.(target)));\n  if (!n.length) return 0.3;"
        val oDRepl = "  const A = l.P,\n" +
            "    n = _1().filter(target => !(typeof arenaSimulator !== \"undefined\" && arenaSimulator?.isHidden?.(target)) && (__vlmDoingSatThu() || !__vlmIsSatThu(target)));\n" +
            "  if (!n.length) { if (l.moveTo && !__vlmDoingSatThu() && __vlmIsSatThu(l.moveTo)) l.moveTo = null; return 0.3; }"
        if (patched.contains(oDAnchor)) {
            patched = patched.replace(oDAnchor, oDRepl)
        }

        val qsSatAnchor = "  if (A && (A.sat || A.satG)) return !0;"
        val qsSatRepl = "  if (A && (A.sat || A.satG)) return __vlmDoingSatThu();"
        if (patched.contains(qsSatAnchor)) {
            patched = patched.replace(qsSatAnchor, qsSatRepl)
        }

        val iDAnchor = "  let a = A,\n    i = !1;"
        val iDRepl = "  let a = __vlmDoingSatThu() ? A : A.filter((w) => !__vlmIsSatThu(w)),\n    i = !1;\n  if (!a.length) a = A;"
        if (patched.contains(iDAnchor)) {
            patched = patched.replace(iDAnchor, iDRepl)
        }

        val questAnchor = "if (n && o.mode === \"quest\" && typeof Qs == \"function\") {"
        val questRepl = "if (n && (window.__VLM_TARGET_PRIO__ === \"quest\" || (window.__VLM_TARGET_PRIO__ !== \"boss\" && o.mode === \"quest\")) && typeof Qs == \"function\") {"
        if (patched.contains(questAnchor)) {
            patched = patched.replace(questAnchor, questRepl)
        }

        val questConcatAnchor = "((a = w.length ? u.concat(w) : u), (i = !0));"
        val questConcatRepl = "((a = window.__VLM_TARGET_PRIO__ === \"quest\" ? u : (w.length ? u.concat(w) : u)), (i = !0));"
        if (patched.contains(questConcatAnchor)) {
            patched = patched.replace(questConcatAnchor, questConcatRepl)
        }

        val jdAnchor = "var jd = () => (o.tgtPri === \"near\" ? \"near\" : o.tgtPri || o.bossFirst ? \"hk\" : \"near\");"
        val jdRepl = isSatThuHelper +
            "var jd = () => { const p = window.__VLM_TARGET_PRIO__; if (p === \"boss\") return \"boss3tier\"; if (p === \"quest\") return \"near\"; if (p === \"near\") return \"near\"; return (o.tgtPri === \"near\" ? \"near\" : o.tgtPri || o.bossFirst ? \"hk\" : \"near\"); };"
        if (patched.contains(jdAnchor)) {
            patched = patched.replace(jdAnchor, jdRepl)
        }

        val jDAnchor = "  hk: (s) => (s.goldBoss ? 2 : s.cls === \"boss\" ? 1 : 0),"
        val jDRepl = "  boss3tier: (s) => (s.goldBoss ? 3 : s.cls === \"boss\" ? 2 : s.cls === \"elite\" ? 1 : 0),\n  hk: (s) => (s.goldBoss ? 2 : s.cls === \"boss\" ? 1 : 0),"
        if (patched.contains(jDAnchor)) {
            patched = patched.replace(jDAnchor, jDRepl)
        }

        val compAnchor = "if (inReach && actor.t <= 1e-9) {"
        val compRepl = "if (inReach && actor.t <= 1e-9 && !window.__VLM_VA_BLOCK_COMPANION__) {"
        if (patched.contains(compAnchor)) {
            patched = patched.replace(compAnchor, compRepl)
        }

        val towerKiteHelper = """
window.__VLM_GAME_PATCHED__ = true;
window.__VLM_TOWER_KITE_NATIVE__ = true;
var __vlmGetTowerCorners = function () {
  const g = typeof Z0 !== "undefined" && Z0 ? Z0.g : null;
  const key = (typeof Z0 !== "undefined" && Z0 && Z0.key) || (g ? (g.gw + "x" + g.gh) : "default");
  if (l.__vlmCornerCache && l.__vlmCornerCache.key === key && l.__vlmCornerCache.corners.length === 4) {
    return l.__vlmCornerCache.corners;
  }
  const canPlace = (x, y) => {
    if (typeof wt !== "function") return true;
    return wt(x, y) && wt(x + 14, y) && wt(x - 14, y) && wt(x, y + 8) && wt(x, y - 8);
  };
  let corners = [];
  if (g && g.ok && g.gw > 0 && g.gh > 0) {
    let sumX = 0, sumY = 0, cnt = 0;
    let minY = 1e9, maxY = -1, minX = 1e9, maxX = -1;
    let minSum = 1e9, maxSum = -1e9, minDiff = 1e9, maxDiff = -1e9;
    let ptT = null, ptB = null, ptL = null, ptR = null;
    let ptTL = null, ptTR = null, ptBL = null, ptBR = null;
    for (let r = 0; r < g.gh; r++) {
      const rowOff = r * g.gw;
      const y = (r + 0.5) * g.ch;
      for (let c = 0; c < g.gw; c++) {
        if (g.ok[rowOff + c] !== 1) continue;
        const x = (c + 0.5) * g.cw;
        sumX += x; sumY += y; cnt++;
        if (y < minY) { minY = y; ptT = { x, y }; }
        if (y > maxY) { maxY = y; ptB = { x, y }; }
        if (x < minX) { minX = x; ptL = { x, y }; }
        if (x > maxX) { maxX = x; ptR = { x, y }; }
        if (x + y < minSum) { minSum = x + y; ptTL = { x, y }; }
        if (x + y > maxSum) { maxSum = x + y; ptBR = { x, y }; }
        if (x - y < minDiff) { minDiff = x - y; ptBL = { x, y }; }
        if (x - y > maxDiff) { maxDiff = x - y; ptTR = { x, y }; }
      }
    }
    if (cnt > 0) {
      const cx = sumX / cnt, cy = sumY / cnt;
      const isDiamond = ptT && ptB && ptL && ptR &&
        Math.hypot(ptT.x - ptL.x, ptT.y - ptL.y) >= 200 &&
        Math.hypot(ptB.x - ptR.x, ptB.y - ptR.y) >= 200 &&
        Math.hypot(ptT.x - ptR.x, ptT.y - ptR.y) >= 200;
      const raw = isDiamond ? [ptT, ptR, ptB, ptL] : [ptTL, ptTR, ptBR, ptBL];
      corners = raw.filter(Boolean).map((p) => {
        const dx = cx - p.x, dy = cy - p.y;
        const len = Math.hypot(dx, dy) || 1;
        const ux = dx / len, uy = dy / len;
        for (const stepIn of [20, 32, 48, 64, 80]) {
          const tx = p.x + ux * stepIn, ty = p.y + uy * stepIn;
          if (canPlace(tx, ty)) return { x: Math.round(tx), y: Math.round(ty) };
        }
        return { x: Math.round(p.x + ux * 32), y: Math.round(p.y + uy * 32) };
      });
    }
  }
  if (corners.length < 4) {
    const bw = (typeof O0 !== "undefined" && O0 && O0.w) || (Z0 && Z0.bounds && Z0.bounds.w) || 3584;
    const bh = (typeof O0 !== "undefined" && O0 && O0.h) || (Z0 && Z0.bounds && Z0.bounds.h) || 3584;
    const padX = Math.min(180, bw * 0.14), padY = Math.min(180, bh * 0.14);
    corners = [
      { x: Math.round(bw * 0.5), y: Math.round(padY) },
      { x: Math.round(bw - padX), y: Math.round(bh * 0.5) },
      { x: Math.round(bw * 0.5), y: Math.round(bh - padY) },
      { x: Math.round(padX), y: Math.round(bh * 0.5) }
    ];
  }
  l.__vlmCornerCache = { key, corners };
  return corners;
};

var __vlmGetTowerArena = function () {
  const g = typeof Z0 !== "undefined" && Z0 ? Z0.g : null;
  const key = (typeof Z0 !== "undefined" && Z0 && Z0.key) || (g ? (g.gw + "x" + g.gh) : "default");
  if (l.__vlmArenaCache && l.__vlmArenaCache.key === key) {
    return l.__vlmArenaCache;
  }
  let cx = null, cy = null, wallIsoR = 900;
  if (g && g.ok && g.gw > 0 && g.gh > 0) {
    let sumX = 0, sumY = 0, cnt = 0;
    for (let r = 0; r < g.gh; r++) {
      const rowOff = r * g.gw;
      const y = (r + 0.5) * g.ch;
      for (let c = 0; c < g.gw; c++) {
        if (g.ok[rowOff + c] !== 1) continue;
        sumX += (c + 0.5) * g.cw;
        sumY += y;
        cnt++;
      }
    }
    if (cnt > 0) {
      cx = sumX / cnt;
      cy = sumY / cnt;
      let minWallIso = Infinity;
      for (let r = 0; r < g.gh; r++) {
        const rowOff = r * g.gw;
        const y = (r + 0.5) * g.ch;
        for (let c = 0; c < g.gw; c++) {
          if (g.ok[rowOff + c] === 1) continue;
          const x = (c + 0.5) * g.cw;
          const dIso = Math.hypot(x - cx, (y - cy) * 2) / QA;
          if (dIso < minWallIso) minWallIso = dIso;
        }
      }
      if (Number.isFinite(minWallIso) && minWallIso > 120) wallIsoR = minWallIso;
    }
  }
  if (cx == null || cy == null) {
    const fw = (typeof O0 !== "undefined" && O0 && O0.w) ? O0.w * 0.5 : 1792;
    const fh = (typeof O0 !== "undefined" && O0 && O0.h) ? O0.h * 0.5 : 1792;
    if (typeof X0 === "function") {
      const resolved = X0(fw, fh);
      cx = resolved && Number.isFinite(resolved[0]) ? resolved[0] : fw;
      cy = resolved && Number.isFinite(resolved[1]) ? resolved[1] : fh;
    } else {
      cx = fw;
      cy = fh;
    }
  }
  const arena = { key, cx, cy, wallIsoR };
  l.__vlmArenaCache = arena;
  return arena;
};

var __vlmIsSafeTowerPos = function (x, y) {
  const arena = __vlmGetTowerArena();
  if (q0({ x, y }, { x: arena.cx, y: arena.cy }) > Math.max(220, arena.wallIsoR - 140)) return false;
  if (typeof wt === "function") {
    if (!wt(x, y)) return false;
    if (!wt(x + 26, y) || !wt(x - 26, y) || !wt(x, y + 16) || !wt(x, y - 16)) return false;
  }
  return true;
};

var __vlmTowerAuthMode = function () {
  return {
    auth: typeof localEquipmentSourceAuthoritative === "function" && localEquipmentSourceAuthoritative(),
    pred: typeof localEquipmentSourcePredicting === "function" && localEquipmentSourcePredicting()
  };
};

var __vlmBlockTowerMount = function () {
  const km = window.__VLM_TOWER_KITE__ || "off";
  if (!l.tower || l.town || km === "off" || km === "corner") return false;
  const ms = l.P && l.P.main;
  return Boolean(ms && typeof T !== "undefined" && T[ms.id] && typeof E3 === "function" && !E3(T[ms.id], true));
};

var __vlmClearOwnMoveTarget = function () {
  if (typeof Y !== "undefined" && Y && Y.__vlmAutoTarget) {
    Y.target = null;
    Y.tmp = false;
    Y.__vlmAutoTarget = false;
  }
};

var __vlmSetAuthMoveTarget = function (x, y) {
  if (typeof Y !== "undefined" && Y) {
    Y.target = { x: Math.round(x), y: Math.round(y) };
    Y.tmp = true;
    Y.__vlmAutoTarget = true;
  }
};

var __vlmTowerKiteStep = function (dt) {
  const kiteMode = window.__VLM_TOWER_KITE__ || "off";
  if (kiteMode === "off" || !l.tower || l.town || l.dg || l.battlefield || l.deadT > 0 || l.stunT > 0) {
    __vlmClearOwnMoveTarget();
    l.__vlmKiteGoal = null;
    return;
  }
  if (typeof Y !== "undefined" && Y) {
    if (Y.__vlmAutoTarget && !Y.target) {
      Y.tmp = false;
      Y.__vlmAutoTarget = false;
    }
    const userMoving = (Y.active && Y.moved) ||
      (typeof T1 !== "undefined" && (T1.v[0] || T1.v[1])) ||
      !!(Y.keys && (Y.keys.ArrowRight || Y.keys.d || Y.keys.ArrowLeft || Y.keys.a || Y.keys.ArrowDown || Y.keys.s || Y.keys.ArrowUp || Y.keys.w)) ||
      (Y.target && !Y.__vlmAutoTarget && Math.hypot(Y.target.x - v.x, Y.target.y - v.y) >= 6);
    if (userMoving) {
      Y.__vlmAutoTarget = false;
      l.__vlmKiteGoal = null;
      return;
    }
  }
  const authMode = __vlmTowerAuthMode();
  const live = _1().filter((e) => !e.dead && e.hp > 0);
  if (kiteMode === "corner") {
    if (${'$'}1() || hA() || actorActionLocked(v)) return;
    const corners = __vlmGetTowerCorners();
    if (!corners.length) return;
    const mapKey = (typeof Z0 !== "undefined" && Z0 && Z0.key) || "tower";
    if (l.__vlmCornerKey !== mapKey || l.__vlmCornerIdx == null || !corners[l.__vlmCornerIdx]) {
      let bestIdx = 0;
      let bestScore = Infinity;
      for (let i = 0; i < corners.length; i++) {
        const c = corners[i];
        let sc = Math.hypot(c.x - v.x, c.y - v.y);
        for (const e of live) {
          if (Math.hypot(e.x - c.x, e.y - c.y) < 160) sc += 220;
        }
        if (sc < bestScore) {
          bestScore = sc;
          bestIdx = i;
        }
      }
      l.__vlmCornerIdx = bestIdx;
      l.__vlmCornerKey = mapKey;
    }
    const corner = corners[l.__vlmCornerIdx];
    const distCorner = Math.hypot(corner.x - v.x, corner.y - v.y);
    if (live.length) {
      const mainSkillC = l.P && l.P.main;
      const rawReachC = mainSkillC
        ? (mainSkillC.geo && mainSkillC.geo.k === "self" ? (mainSkillC.geo.r || mainSkillC.rad) : mainSkillC.rad)
        : 140;
      const effSkillRC = Math.max(85, rawReachC || 180);
      let minDC = Infinity;
      for (const e of live) {
        const d = q0(v, e);
        if (d < minDC) minDC = d;
      }
      if (minDC > effSkillRC * 0.96 && (l.clock || 0) - (l.tgtHitT || 0) >= 4.5) {
        __vlmClearOwnMoveTarget();
        l.moveTo = null;
        return;
      }
    }
    if (distCorner <= 18) {
      __vlmClearOwnMoveTarget();
      l.moveTo = null;
      return;
    }
    l.moveTo = null;
    if (authMode.auth) {
      __vlmSetAuthMoveTarget(corner.x, corner.y);
      if (!authMode.pred) return;
    }
    const stepC = 150 * Ra() * dt;
    const bx = v.x, by = v.y;
    if (typeof wa === "function") wa(v, corner.x, corner.y, stepC);
    if (Math.hypot(v.x - bx, v.y - by) < 0.1 && typeof gt === "function") {
      const uxC = (corner.x - v.x) / distCorner;
      const uyC = (corner.y - v.y) / distCorner;
      gt(v, v.x + uxC * stepC, v.y + uyC * stepC);
    }
    const dxC = corner.x - v.x;
    v.face = dxC >= 0 ? 1 : -1;
    if (typeof kn === "function" && v.act !== "at") v.dir = kn(dxC, corner.y - v.y);
    return;
  }

  const arena = __vlmGetTowerArena();
  const arenaCx = arena.cx;
  const arenaCy = arena.cy;
  const dCenterNow = q0(v, { x: arenaCx, y: arenaCy });

  const mainSkill = l.P && l.P.main;
  const rawReach = mainSkill
    ? (mainSkill.geo && mainSkill.geo.k === "self" ? (mainSkill.geo.r || mainSkill.rad) : mainSkill.rad)
    : 140;

  let isRanged = false;
  if (kiteMode === "melee") isRanged = false;
  else if (kiteMode === "ranged") isRanged = true;
  else isRanged = mainSkill ? (!mainSkill.melee && rawReach >= 130) : (window.__VLM_COMBAT_RANGE__ !== "MELEE");

  // Với cận chiến: giữ nguyên nhịp Hit & Run, khi sắp ra chiêu thì dừng chạy để áp sát đánh
  if (live.length > 0 && !isRanged && l.atkT <= 0.08) {
    __vlmClearOwnMoveTarget();
    l.__vlmKiteGoal = null;
    return;
  }

  if (typeof Y !== "undefined" && Y && Y.__vlmAutoTarget && Y.target) {
    const remOwn = Math.hypot(Y.target.x - v.x, Y.target.y - v.y);
    const goalAge = (l.clock || 0) - (l.__vlmKiteGoalAt || 0);
    const staleBetweenFloors = !live.length && (dCenterNow <= 220 || Math.hypot(Y.target.x - arenaCx, Y.target.y - arenaCy) > 60);
    if (remOwn < 14 || goalAge >= 2.4 || goalAge < -0.5 || staleBetweenFloors) {
      __vlmClearOwnMoveTarget();
      l.__vlmKiteGoal = null;
      if (remOwn < 14 && live.length > 0) {
        l.__vlmKiteLastEndAt = l.clock || 0;
        l.__vlmKiteLastHitRef = l.tgtHitT || 0;
        return;
      }
    } else if (!actorActionLocked(v)) {
      if (l.__vlmKiteLastX == null) {
        l.__vlmKiteLastX = v.x;
        l.__vlmKiteLastY = v.y;
      }
      l.__vlmKiteStuckT = (l.__vlmKiteStuckT || 0) + dt;
      if (l.__vlmKiteStuckT >= 0.55) {
        const movedS = Math.hypot(v.x - l.__vlmKiteLastX, v.y - l.__vlmKiteLastY);
        l.__vlmKiteLastX = v.x;
        l.__vlmKiteLastY = v.y;
        l.__vlmKiteStuckT = 0;
        if (movedS < 6) {
          l.__vlmKiteDir = -(l.__vlmKiteDir || 1);
          l.__vlmKiteFlipT = l.clock || 0;
          l.__vlmKiteEscapeT = 0.7;
          __vlmClearOwnMoveTarget();
          l.__vlmKiteGoal = null;
        } else {
          return;
        }
      } else {
        return;
      }
    } else {
      return;
    }
  }

  if (${'$'}1() || hA() || actorActionLocked(v)) return;
  if (l.__vlmKiteEscapeT > 0) l.__vlmKiteEscapeT = Math.max(0, l.__vlmKiteEscapeT - dt);

  if (!live.length) {
    if (dCenterNow > 220) {
      const dxC = arenaCx - v.x;
      const dyC = arenaCy - v.y;
      const distC = Math.hypot(dxC, dyC);
      if (distC >= 14) {
        l.__vlmKiteGoal = { x: arenaCx, y: arenaCy, at: l.clock || 0 };
        l.__vlmKiteGoalAt = l.clock || 0;
        l.__vlmKiteLastX = v.x;
        l.__vlmKiteLastY = v.y;
        l.__vlmKiteStuckT = 0;
        __vlmSetAuthMoveTarget(arenaCx, arenaCy);
        return;
      }
    }
    __vlmClearOwnMoveTarget();
    l.__vlmKiteGoal = null;
    return;
  }

  if (l.mounted && __vlmBlockTowerMount() && (l.rideCd || 0) <= 0 && typeof Ka === "function") {
    Ka(false, true);
  }

  let sumX = 0, sumY = 0, minD = Infinity, nearest = live[0], maxMReach = 60;
  for (const e of live) {
    sumX += e.x;
    sumY += e.y;
    const d = q0(v, e);
    const mr = e.ranged ? (e.reach || 200) : Math.max(((e.r || 17) + 24) / QA, Math.min(e.reach || 0, 90));
    if (d < minD) {
      minD = d;
      nearest = e;
      maxMReach = mr;
    }
  }

  const focusTgt = (l.tgt && !l.tgt.dead && l.tgt.hp > 0 && live.includes(l.tgt)) ? l.tgt : nearest;
  const cx = sumX / live.length;
  const cy = sumY / live.length;

  const effSkillR = Math.max(135, rawReach || 220);
  const orbitR = isRanged
    ? Math.max(105, Math.min(effSkillR * 0.85, Math.max(maxMReach + 55, effSkillR * 0.72)))
    : Math.max(95, Math.min(145, maxMReach + 42));
  const safeMin = isRanged
    ? Math.min(orbitR - 12, maxMReach + 34)
    : Math.max(70, maxMReach + 22);

  const ringR = isRanged
    ? Math.min(arena.wallIsoR * 0.40, Math.max(290, Math.min(355, effSkillR * 1.25)))
    : Math.min(arena.wallIsoR * 0.34, Math.max(210, Math.min(265, orbitR * 1.85)));
  const homeMaxR = Math.min(arena.wallIsoR - 240, ringR + 115);
  const chaseStray = (l.clock || 0) - (l.tgtHitT || 0) >= 4.0 && q0(v, focusTgt) > effSkillR * 0.96;
  const effHomeMaxR = chaseStray ? arena.wallIsoR - 180 : homeMaxR;

  // Neo tâm vòng tròn chặt quanh trung tâm thật của bản đồ (tránh bị kéo sát tường qua nhiều tầng)
  let ox, oy;
  if (!chaseStray) {
    const packX = focusTgt.x * 0.6 + cx * 0.4;
    const packY = focusTgt.y * 0.6 + cy * 0.4;
    let offX = (packX - arenaCx) * 0.15;
    let offY = (packY - arenaCy) * 0.15;
    const offIso = Math.hypot(offX, offY * 2) / QA;
    const maxOffIso = Math.min(85, arena.wallIsoR * 0.10);
    if (offIso > maxOffIso && offIso > 0) {
      const sc = maxOffIso / offIso;
      offX *= sc;
      offY *= sc;
    }
    ox = arenaCx + offX;
    oy = arenaCy + offY;
  } else {
    ox = (arenaCx + focusTgt.x) * 0.5;
    oy = (arenaCy + focusTgt.y) * 0.5;
  }

  // Nếu quái áp sát quá gần vòng nguy hiểm, không để l.moveTo kéo nhân vật lao thẳng vào quái
  if (isRanged && l.moveTo && minD < safeMin && q0(v, focusTgt) <= effSkillR * 0.94) {
    l.moveTo = null;
  }

  // Chỉ di chuyển né vòng khi quái áp sát mức nguy hiểm cao hoặc dạt khỏi vùng trung tâm;
  // sau mỗi bước né luôn đảm bảo đánh ít nhất 1 chiêu (trừ khi quái áp sát quá gần)
  const dangerR = isRanged
    ? (nearest.ranged
      ? Math.min(effSkillR * 0.65, Math.max(115, safeMin * 0.72))
      : Math.max(115, Math.min(155, maxMReach + 65)))
    : safeMin;
  if (isRanged) {
    const nowC = l.clock || 0;
    const sinceEnd = nowC - (l.__vlmKiteLastEndAt || -99);
    const hitSinceLastStride = (l.tgtHitT || 0) > (l.__vlmKiteLastHitRef || -1) + 0.01;
    const pointBlank = minD < Math.max(62, maxMReach + 12);
    if (!hitSinceLastStride && sinceEnd < 1.15 && !pointBlank && !chaseStray) {
      __vlmClearOwnMoveTarget();
      l.__vlmKiteGoal = null;
      return;
    }
    if (minD >= dangerR && dCenterNow <= homeMaxR && !chaseStray) {
      __vlmClearOwnMoveTarget();
      l.__vlmKiteGoal = null;
      return;
    }
  } else if (minD >= dangerR && dCenterNow <= homeMaxR && !chaseStray) {
    __vlmClearOwnMoveTarget();
    l.__vlmKiteGoal = null;
    return;
  }

  l.__vlmKiteDir = l.__vlmKiteDir || 1;
  l.__vlmKiteFlipT = l.__vlmKiteFlipT || 0;
  l.__vlmKiteStuckT = l.__vlmKiteStuckT || 0;

  let goalX = null, goalY = null;
  if (goalX == null) {
    const ix = (v.x - ox) / QA;
    const iy = ((v.y - oy) * 2) / QA;
    const baseAng = Math.atan2(iy, ix);
    const targetStepPx = isRanged ? 275 : 165;
    const pxPerRad = ringR * QA * Math.hypot(Math.sin(baseAng), 0.5 * Math.cos(baseAng));
    const stepAng = Math.max(0.85, Math.min(1.60, targetStepPx / Math.max(70, pxPerRad)));
    const outerR = Math.min(effHomeMaxR - 20, ringR + 65);
    const desiredR = minD < safeMin ? Math.min(outerR, ringR + 35) : ringR;
    const dir = l.__vlmKiteDir;

    const candidates = [
      { tx: ox + Math.cos(baseAng + dir * stepAng) * desiredR * QA, ty: oy + Math.sin(baseAng + dir * stepAng) * desiredR * QA * 0.5, dir: dir, bias: 22 },
      { tx: ox + Math.cos(baseAng + dir * Math.min(1.75, stepAng * 1.15)) * outerR * QA, ty: oy + Math.sin(baseAng + dir * Math.min(1.75, stepAng * 1.15)) * outerR * QA * 0.5, dir: dir, bias: 14 },
      { tx: ox + Math.cos(baseAng + dir * (stepAng * 0.78)) * desiredR * QA, ty: oy + Math.sin(baseAng + dir * (stepAng * 0.78)) * desiredR * QA * 0.5, dir: dir, bias: 8 },
      { tx: ox + Math.cos(baseAng - dir * stepAng) * desiredR * QA, ty: oy + Math.sin(baseAng - dir * stepAng) * desiredR * QA * 0.5, dir: -dir, bias: 2 },
      { tx: ox + Math.cos(baseAng - dir * Math.min(1.75, stepAng * 1.15)) * outerR * QA, ty: oy + Math.sin(baseAng - dir * Math.min(1.75, stepAng * 1.15)) * outerR * QA * 0.5, dir: -dir, bias: -2 }
    ];

    // Ứng viên kéo cong về vùng trung tâm bản đồ nếu đang dạt ra xa tâm hoặc bị kẹt
    const toCx = arenaCx - v.x;
    const toCy = arenaCy - v.y;
    const toCDist = Math.hypot(toCx, toCy) || 1;
    const retAng = Math.atan2(toCy, toCx) + dir * 0.35;
    const retDist = Math.min(targetStepPx, Math.max(60, toCDist));
    candidates.push({
      tx: v.x + Math.cos(retAng) * retDist,
      ty: v.y + Math.sin(retAng) * retDist,
      dir: dir,
      bias: dCenterNow > homeMaxR || l.__vlmKiteEscapeT > 0 ? 36 : -8
    });

    let best = null;
    let bestScore = -1e9;
    const maxSkillCap = isRanged ? effSkillR * 0.95 : orbitR * 1.3;

    for (const c of candidates) {
      const tx = c.tx;
      const ty = c.ty;
      if (typeof wt === "function" && !wt(tx, ty)) continue;
      if (typeof ${'$'}5 === "function" && !${'$'}5(v.x, v.y, tx, ty)) continue;

      let score = c.bias;
      if (__vlmIsSafeTowerPos(tx, ty)) score += 45;
      else score -= 60;

      let segMinD = Infinity;
      for (const frac of [0.35, 0.65, 1.0]) {
        const px = v.x + (tx - v.x) * frac;
        const py = v.y + (ty - v.y) * frac;
        for (const e of live) {
          const d = q0({ x: px, y: py }, e);
          if (d < segMinD) segMinD = d;
        }
      }
      if (segMinD >= safeMin) score += 48;
      else score -= (safeMin - segMinD) * 2.2;

      const dCandCenter = q0({ x: tx, y: ty }, { x: arenaCx, y: arenaCy });
      if (dCandCenter <= effHomeMaxR) score += 65 - Math.abs(dCandCenter - ringR) * 0.12;
      else score -= 130 + (dCandCenter - effHomeMaxR) * 1.4;

      const stepPx = Math.hypot(tx - v.x, ty - v.y);
      if (stepPx >= targetStepPx * 0.72) score += 24;
      else if (stepPx < targetStepPx * 0.45) score -= 40;

      const dFoc = q0({ x: tx, y: ty }, focusTgt);
      if (dFoc <= maxSkillCap) score += 12;
      else score -= Math.min(35, (dFoc - maxSkillCap) * 0.15);

      if (score > bestScore) {
        bestScore = score;
        best = { tx, ty, dir: c.dir };
      }
    }

    if (best) {
      if (best.dir !== l.__vlmKiteDir && (l.clock || 0) - l.__vlmKiteFlipT > 0.7) {
        l.__vlmKiteDir = best.dir;
        l.__vlmKiteFlipT = l.clock || 0;
      }
      goalX = best.tx;
      goalY = best.ty;
    } else {
      const toDist = Math.hypot(arenaCx - v.x, arenaCy - v.y) || 1;
      const pullDist = Math.min(targetStepPx, toDist);
      goalX = v.x + ((arenaCx - v.x) / toDist) * pullDist;
      goalY = v.y + ((arenaCy - v.y) / toDist) * pullDist;
    }

    const distCheck = Math.hypot(goalX - v.x, goalY - v.y);
    if (distCheck < 4) {
      __vlmClearOwnMoveTarget();
      l.__vlmKiteGoal = null;
      return;
    }
    l.__vlmKiteGoal = { x: goalX, y: goalY, at: l.clock || 0 };
    l.__vlmKiteGoalAt = l.clock || 0;
    l.__vlmKiteLastX = v.x;
    l.__vlmKiteLastY = v.y;
    l.__vlmKiteStuckT = 0;

    __vlmSetAuthMoveTarget(goalX, goalY);
    return;
  }
};
""".trimIndent()

        val buffBridgeHelper = """
window.__VLM_GAME_BUFFS__ = {
  getState: function () {
    if (typeof o === "undefined" || !o || !o.fac) return null;
    const now = Date.now();
    const buf = o.buf || {};
    const remSec = function (k) {
      const e = buf[k];
      return e && e.until > now ? Math.max(0, Math.round((e.until - now) / 1000)) : 0;
    };
    const countInv = function (k) {
      if (!Array.isArray(o.inv)) return 0;
      let total = 0;
      for (const it of o.inv) {
        if (it && it.ktc && it.ktc.k === k) total += (it.ktc.c | 0);
      }
      return total;
    };
    return {
      ttRem: remSec("tt"),
      tt2Rem: remSec("tt2"),
      luckRem: remSec("luck"),
      ttCount: countInv("tt"),
      ttspCount: countInv("ttsp"),
      qhtCount: countInv("qht")
    };
  },
  useBuffBottle: function (itemKey) {
    if (typeof o === "undefined" || !o || !o.fac || !Array.isArray(o.inv)) {
      return { ok: false, reason: "no_char" };
    }
    if (typeof localTownOnlyEnabled === "function" && localTownOnlyEnabled() && typeof localTownReady === "function" && !localTownReady() &&
        !(typeof localTownCombatTokens !== "undefined" && localTownCombatTokens && typeof localTownCombatTokens.has === "function" && localTownCombatTokens.has(itemKey))) {
      return { ok: false, reason: "need_town" };
    }
    if ((typeof localRewardBusy !== "undefined" && localRewardBusy) ||
        (typeof localRewardPending === "function" && localRewardPending()) ||
        (window.localGameStorage && window.localGameStorage.frozen) ||
        (typeof localEquipmentJobs !== "undefined" && localEquipmentJobs && localEquipmentJobs.size > 0)) {
      return { ok: false, reason: "reward_busy" };
    }
    if (typeof c6 !== "function") return { ok: false, reason: "no_fn" };
    const item = o.inv.find(function (a) {
      return a && a.ktc && a.ktc.k === itemKey && (a.ktc.c | 0) > 0;
    });
    if (!item) return { ok: false, reason: "empty" };
    return { ok: !!c6(item) };
  },
  buyAndUseFromKtc: async function (itemKey, reqQty) {
    if (typeof o === "undefined" || !o || !o.fac) {
      return { ok: false, reason: "no_char" };
    }
    if ((itemKey === "tt" || itemKey === "ttsp" || itemKey === "qht") &&
        typeof localTownOnlyEnabled === "function" && localTownOnlyEnabled() && typeof localTownReady === "function" && !localTownReady()) {
      return { ok: false, reason: "need_town" };
    }
    if (window.__vlmKtcBuyBusy) return { ok: false, reason: "busy" };
    if (typeof localRewardBusy !== "undefined" && localRewardBusy) return { ok: false, reason: "reward_busy" };
    if (typeof localRewardPending === "function" && localRewardPending()) return { ok: false, reason: "reward_pending" };
    if (window.localGameStorage && window.localGameStorage.frozen) return { ok: false, reason: "storage_frozen" };
    if (typeof J0 === "undefined" || (typeof Ba !== "function" && typeof u6 !== "function")) {
      return { ok: false, reason: "no_fn" };
    }
    const entry = J0.find(function (x) {
      return x && x.k === itemKey;
    });
    if (!entry) return { ok: false, reason: "not_found" };
    const inShop = typeof e5 !== "undefined" && Array.isArray(e5)
      ? e5.some(function (cat) {
          return Array.isArray(cat[1]) && cat[1].includes(itemKey);
        })
      : false;
    if (entry.hide || !inShop || !(entry.knb > 0 || entry.gold > 0)) {
      return { ok: false, reason: "not_in_ktc" };
    }
    if (typeof es === "function" && !es(entry)) {
      return { ok: false, reason: "restricted" };
    }
    const want = Math.max(1, Math.min(100, Math.floor(Number(reqQty) || 1)));
    const affordable = entry.knb
      ? Math.floor((o.knb || 0) / entry.knb)
      : Math.floor((o.gold || 0) / entry.gold);
    const actualQty = Math.min(want, affordable);
    if (actualQty <= 0) {
      return { ok: false, reason: "not_enough_currency" };
    }
    if (typeof ie === "function" && !ie(entry, actualQty)) {
      return { ok: false, reason: "cannot_buy" };
    }
    window.__vlmKtcBuyBusy = true;
    try {
      if (entry.knb && typeof Ba === "function" && window.localGameAuth && window.localGameStorage) {
        const beforeQty = typeof E4 === "function" ? E4(itemKey) : 0;
        const res = await Ba(itemKey, actualQty);
        const afterQty = typeof E4 === "function" ? E4(itemKey) : beforeQty;
        const delta = Math.max(0, afterQty - beforeQty);
        return { ok: Boolean(res || delta > 0), bought: delta || (res ? actualQty : 0) };
      }
      const bought = entry.knb && typeof AB === "function" && !window.localGameAuth
        ? await AB(entry.knb * actualQty, function () {
            return u6(itemKey, actualQty, true);
          }, "KTC " + itemKey)
        : (entry.knb && typeof Ba === "function" ? await Ba(itemKey, actualQty) : u6(itemKey, actualQty, true));
      return { ok: Boolean(bought && (typeof bought !== "number" || bought > 0)), bought: typeof bought === "number" ? bought : (bought ? actualQty : 0) };
    } catch (err) {
      return { ok: false, reason: String(err && err.message ? err.message : err) };
    } finally {
      window.__vlmKtcBuyBusy = false;
    }
  }
};

window.__VLM_GAME_STATE__ = {
  getLive: function () {
    if (typeof o === "undefined" || !o || !o.fac) return null;
    const curZone = typeof DA === "function" && typeof d0 !== "undefined"
      ? DA(Math.min(o.stage || 1, d0))
      : null;
    const curAlt = curZone !== null && o.zalt ? (Number(o.zalt[curZone]) || 0) : 0;
    const safe = function (fn, fallback) {
      try {
        const res = fn();
        return res === undefined ? fallback : res;
      } catch (_) {
        return fallback;
      }
    };
    const minDtLv = typeof kA === "number" ? kA : 20;
    const hasDtClockFn = typeof localDaTauClockDay === "function";
    const dtClockDay = safe(function () { return hasDtClockFn ? (localDaTauClockDay() || "") : ""; }, "");
    const dtClockReady = !hasDtClockFn || Boolean(dtClockDay);
    const dtProg = safe(function () { return typeof nA === "function" ? nA() : (o.dt || {}); }, o.dt || {});
    const dtLimit = safe(function () { return typeof Qe === "function" ? (Number(Qe()) || 40) : 40; }, 40);
    const dtToday = dtProg && dtProg.today != null ? (Number(dtProg.today) || 0) : 0;
    const ldtCount = safe(function () { return typeof N === "function" ? (N("misc", "ldt") | 0) : 0; }, 0);
    const ldtUsed = safe(function () {
      if (typeof localDaTauTokenUses === "function") return Number(localDaTauTokenUses(dtProg)) || 0;
      const byDay = (dtProg && dtProg.ldtDay && dtProg.ldtDay === dtProg.day) ? (Number(dtProg.ldtUsed) || 0) : 0;
      const byExtra = Math.ceil((Number(dtProg && dtProg.extra) || 0) / 20);
      return Math.max(byDay, byExtra);
    }, 0);
    const dtHardCap = 140;
    const ldtCap = (typeof T4 === "number" && T4 > 0) ? (T4 | 0) : 100;
    const dthtCount = safe(function () { return typeof N === "function" ? (N("misc", "dtht") | 0) : 0; }, 0);
    const dtFinishUsed = safe(function () { return dtProg ? (Number(dtProg.finishUsed) || 0) : 0; }, 0);
    const dtTaskSig = safe(function () {
      const t = dtProg && (dtProg.task || dtProg.cur);
      if (!t) return "";
      return [dtProg.today | 0, t.t || "", t.zi != null ? t.zi : (t.z != null ? t.z : ""), t.za != null ? t.za : "", t.tid || "", t.need || 0, t.cost || 0].join("|");
    }, "");
    const dtTaskType = safe(function () {
      const t = dtProg && (dtProg.task || dtProg.cur);
      return t ? String(t.t || "") : "";
    }, "");
    const dtGoldCost = safe(function () {
      const t = dtProg && (dtProg.task || dtProg.cur);
      return t && t.t === "gold" ? (Number(t.cost) || 0) : 0;
    }, 0);
    const dtGoldReady = safe(function () {
      return Boolean(dtTaskType === "gold" && dtGoldCost > 0 && (Number(o.gold) || 0) >= dtGoldCost);
    }, false);
    const dtAuto = Boolean(dtProg && dtProg.auto !== false);
    const autoLdt = o.autoLdt !== false;
    const dtCanUseLdt = (o.lvl >= minDtLv) && (ldtCount > 0) && (ldtUsed < ldtCap) && (dtToday < dtHardCap);
    const dtRemaining = (o.lvl >= minDtLv) && ((dtToday < dtLimit) || dtCanUseLdt);
    const lb = safe(function () { return typeof N === "function" ? (Number(N("misc", "lb")) || 0) : 0; }, 0);
    const serverAuthority = safe(function () {
      return typeof localEquipmentSourceActive === "function" && !!localEquipmentSourceActive();
    }, false);
    const assassinBudgetKnown = safe(function () {
      return Boolean(typeof sourceAssassinBudget !== "undefined" && sourceAssassinBudget && sourceAssassinBudget.characterId === o.characterId);
    }, false);
    const assassinRemaining = safe(function () {
      if (!assassinBudgetKnown) return -1;
      if (Date.now() >= (Number(sourceAssassinBudget.resetAt) || 0)) return 20;
      return Math.max(0, Number(sourceAssassinBudget.remaining) || 0);
    }, -1);
    const satUsed = safe(function () {
      if (typeof satUsedToday === "function") {
        const u = satUsedToday();
        if (u !== null && Number.isFinite(Number(u))) return Math.max(0, Number(u) | 0);
      }
      if (typeof localDaTauClockDay === "function" && typeof localAssassinUsage === "function") {
        const day = localDaTauClockDay();
        if (day) return Math.max(0, Number(localAssassinUsage(day)) | 0);
      }
      return 0;
    }, 0);
    const dongSon = safe(function () {
      const p = typeof Q === "function" ? Q() : null;
      const tokens = Math.max(0, Number(p && p.stat && p.stat.tokens) || 0);
      const used = (typeof localEventDailyItems === "function" && p) ? localEventDailyItems(p) : [];
      const arr = typeof mc !== "undefined" && Array.isArray(mc) ? mc : [];
      const total = arr.length || 8;
      const opened = Array.isArray(used) ? used.length : 0;
      const nextCost = (opened < total && arr[opened]) ? (Number(arr[opened][0]) || 0) : 0;
      const prices = arr.map(function (x) { return Number(x && x[0]) || 0; });
      return { tokens: tokens, opened: opened, total: total, nextCost: nextCost, prices: prices };
    }, { tokens: 0, opened: 0, total: 8, nextCost: 0, prices: [] });
    const lbOk = safe(function () {
      if (o.lvl < 20) return false;
      if (serverAuthority) {
        if (assassinBudgetKnown && assassinRemaining <= 0) return false;
        return true;
      }
      if (hasDtClockFn && typeof localAssassinCanUse === "function") {
        if (!dtClockDay) return true;
        if (!localAssassinCanUse(dtClockDay, true)) return false;
      }
      return true;
    }, false);
    const boatLeft = safe(function () {
      return (typeof Xo === "function" && Xo() && typeof y0 === "function" && y0() && typeof Ve === "function") ? Ve() : 0;
    }, 0);
    const dgAvailable = safe(function () { return typeof qo === "function" && !!qo(); }, false);
    const dgRunsLeft = safe(function () {
      if (typeof l2 === "undefined" || !Array.isArray(l2) || typeof Io !== "function" || typeof So !== "function") return -1;
      let total = 0;
      for (let i = 0; i < l2.length; i++) {
        const d = l2[i];
        if (d && Io(d) && !(typeof l !== "undefined" && l && l.dgSkip && l.dgSkip[d.id])) {
          total += Math.max(0, Number(So(d)) || 0);
        }
      }
      return total;
    }, -1);
    const wb = safe(function () {
      const r = I1();
      return { tries: r.wbTries | 0, rank: r.wbRank || "", claimed: !!r.wbClaimed };
    }, null);
    const wbMax = safe(function () { return typeof qe === "number" ? qe : 3; }, 3);
    const reborn = safe(function () { return Q().stat.reborn | 0; }, 0);
    const invCount = Array.isArray(o.inv) ? o.inv.length : 0;
    const invMax = safe(function () { return typeof INV_MAX === "number" ? INV_MAX : 0; }, 0);
    const pendingTx = safe(function () { return typeof localRewardPending === "function" && !!localRewardPending(); }, false);
    const rewardBusy = safe(function () { return typeof localRewardBusy !== "undefined" && !!localRewardBusy; }, false);
    const storageFrozen = safe(function () { return !!(window.localGameStorage && window.localGameStorage.frozen); }, false);
    const storagePending = safe(function () { return Boolean(window.localGameStorage && window.localGameStorage.pending > 0); }, false);
    const aroundActive = safe(function () { return typeof localAroundEnabled === "function" && !!localAroundEnabled(); }, false);
    const enemyCount = safe(function () {
      return typeof _1 === "function"
        ? _1().filter(function (e) { return e && !e.dead && e.hp > 0; }).length
        : -1;
    }, -1);
    const rawEnemyCount = safe(function () {
      return typeof l !== "undefined" && l && Array.isArray(l.enemies) ? l.enemies.length : -1;
    }, -1);
    const inTransition = Boolean(
      (document.getElementById("sceneTransition") && !document.getElementById("sceneTransition").hidden) ||
      (window.localGameLoading && window.localGameLoading.active)
    );
    const isInVaNow = function () {
      return safe(function () {
        const room = typeof vuotAi !== "undefined" && vuotAi && typeof vuotAi.room === "function" ? vuotAi.room() : null;
        if (room && room.phase === "active" && room.solo !== true) return true;
        const b = typeof worldBossNativeClient !== "undefined" && worldBossNativeClient && typeof worldBossNativeClient.battle === "function" ? worldBossNativeClient.battle() : null;
        if (b && String((b.worldBoss && b.worldBoss.eventId) || "").startsWith("vuotai-")) return true;
        const hud = document.getElementById("vuotAiHud");
        return Boolean(hud && !hud.hidden && hud.offsetParent !== null);
      }, false);
    };
    const inVaNow = isInVaNow();
    const inWorldBossArena = Boolean(
      !inVaNow && (
        document.querySelector(".world-boss-native-hud") ||
        (typeof worldBossNativeClient !== "undefined" && worldBossNativeClient && typeof worldBossNativeClient.active === "function" && worldBossNativeClient.active())
      )
    );
    const posX = safe(function () {
      return typeof v !== "undefined" && v && typeof v.x === "number" ? Math.round(v.x) : null;
    }, null);
    const posY = safe(function () {
      return typeof v !== "undefined" && v && typeof v.y === "number" ? Math.round(v.y) : null;
    }, null);
    const totalKills = safe(function () { return Number(o.totalKills) || 0; }, 0);
    const deadNow = Boolean(typeof l !== "undefined" && l && (l.deadT > 0 || l.trongThuong));
    const wbCanChallenge = safe(function () {
      return typeof d2 === "function" && !d2() &&
        !(typeof l !== "undefined" && l && (l.sat || (l.town && (l.tpCd || 0) > 0) || l.battlefield)) &&
        !inVaNow && !inWorldBossArena && !rewardBusy &&
        (o.lvl >= 20 || (typeof Q === "function" && Q().stat && Q().stat.reborn > 0)) &&
        typeof I1 === "function" && (I1().wbTries | 0) < (typeof qe === "number" ? qe : 3);
    }, false);
    const inBoatNow = Boolean(typeof l !== "undefined" && l && l.dg && l.dg.kind === "boat");
    const jobsBusyNow = Boolean(typeof localEquipmentJobs !== "undefined" && localEquipmentJobs && localEquipmentJobs.size > 0);
    const mapAvailableNow = safe(function () {
      if (typeof MapsEngine === "undefined" || typeof MapsEngine.isMapAvailable !== "function") return true;
      if (curZone === null || typeof k0 === "undefined" || !k0[curZone]) return true;
      const z = (curAlt > 0 && typeof Un !== "undefined" && Un[curZone] && Un[curZone][curAlt - 1]) ? Un[curZone][curAlt - 1] : k0[curZone];
      return z ? MapsEngine.isMapAvailable(z.id) !== false : true;
    }, true);
    const qua = safe(function () {
      if (typeof yh !== "function") return null;
      const y = yh();
      return { login: y.login | 0, lvms: y.lvms | 0, chest: y.chest | 0 };
    }, null);
    const ldtMua = safe(function () { return typeof C4 === "function" ? (C4().n | 0) : 0; }, 0);
    const ldtMax = safe(function () { return typeof T4 === "number" ? (T4 | 0) : 100; }, 100);
    const knbBoughtToday = safe(function () { return typeof Ji === "function" ? (Ji().n | 0) : 0; }, 0);
    const knbDailyLimit = safe(function () { return typeof q7 === "number" ? (q7 | 0) : 1000; }, 1000);
    const goldNow = safe(function () { return Number(o.gold) || 0; }, 0);
    const knbNow = safe(function () { return Number(o.knb) || 0; }, 0);
    const knbkNow = safe(function () { return Number(o.knbk) || 0; }, 0);
    const uiBlocking = Boolean(
      (document.body && document.body.classList.contains("u20win")) ||
      (document.getElementById("modal") && !document.getElementById("modal").classList.contains("hidden"))
    );
    const inWbNow = Boolean(typeof l !== "undefined" && l && l.dg && l.dg.kind === "wb");
    const inBattleNow = Boolean(typeof l !== "undefined" && l && l.battlefield);
    const tpCdNow = (typeof l !== "undefined" && l && typeof l.tpCd === "number") ? l.tpCd : 0;
    return {
      mode: o.mode || "farm",
      zone: curZone,
      alt: curAlt,
      town: Boolean(typeof l !== "undefined" && l && l.town),
      dead: deadNow,
      inDg: Boolean(typeof l !== "undefined" && l && l.dg),
      inBoat: inBoatNow,
      inWb: inWbNow,
      wbElapsed: inWbNow ? (Number(l.dg.t) || 0) : 0,
      wbLimit: inWbNow ? (Number(l.dg.limit) || 75) : 75,
      inTower: Boolean(typeof l !== "undefined" && l && l.tower),
      inSat: Boolean(typeof l !== "undefined" && l && l.sat),
      inBattlefield: inBattleNow,
      tpCd: tpCdNow,
      dtToday: dtToday,
      dtLimit: dtLimit,
      dtCon: Math.max(0, dtLimit - dtToday),
      dtAuto: dtAuto,
      autoLdt: autoLdt,
      dtClockReady: dtClockReady,
      dtClockDay: dtClockDay,
      dtDay: String((dtProg && dtProg.day) || ""),
      ldtCount: ldtCount,
      ldtUsed: ldtUsed,
      ldtCap: ldtCap,
      dthtCount: dthtCount,
      dtFinishUsed: dtFinishUsed,
      dtTaskSig: dtTaskSig,
      dtTaskType: dtTaskType,
      dtGoldCost: dtGoldCost,
      dtGoldReady: dtGoldReady,
      dtHardCap: dtHardCap,
      dtCanUseLdt: dtCanUseLdt,
      dtRemaining: dtRemaining,
      ldtMua: ldtMua,
      ldtMax: ldtMax,
      gold: goldNow,
      knb: knbNow,
      knbk: knbkNow,
      knbBoughtToday: knbBoughtToday,
      knbDailyLimit: knbDailyLimit,
      lvl: o.lvl | 0,
      reborn: reborn,
      lb: lb,
      lbOk: lbOk,
      satUsed: satUsed,
      tokens: dongSon.tokens,
      dongSonOpened: dongSon.opened,
      dongSonTotal: dongSon.total,
      dongSonNextCost: dongSon.nextCost,
      dongSonPrices: dongSon.prices,
      serverAuthority: serverAuthority,
      assassinBudgetKnown: assassinBudgetKnown,
      assassinRemaining: assassinRemaining,
      boatLeft: boatLeft,
      dgAvailable: dgAvailable,
      dgRunsLeft: dgRunsLeft,
      wb: wb,
      wbMax: wbMax,
      wbCanChallenge: wbCanChallenge,
      qua: qua,
      invCount: invCount,
      invMax: invMax,
      characterId: String(o.characterId || ""),
      towerBest: safe(function () {
        const p = typeof Q === "function" ? Q() : null;
        return Math.max(0, Math.floor(Number(p && p.stat && p.stat.towerBest) || 0));
      }, 0),
      towerCurFloor: safe(function () {
        return (typeof l !== "undefined" && l && l.tower && Number.isFinite(Number(l.tower.floor)))
          ? Math.max(0, Math.floor(Number(l.tower.floor)))
          : 0;
      }, 0),
      towerEnemyHpPct: safe(function () {
        if (typeof l === "undefined" || !l || !l.tower || !Array.isArray(l.enemies)) return -1;
        let hpSum = 0, maxSum = 0;
        for (const e of l.enemies) {
          if (!e || e.dead) continue;
          const mx = Number(e.max) || Number(e.hpMax) || 0;
          if (mx > 0) {
            maxSum += mx;
            hpSum += Math.max(0, Number(e.hp) || 0);
          }
        }
        return maxSum > 0 ? Math.max(0, Math.min(100, Math.round((hpSum / maxSum) * 100))) : -1;
      }, -1),
      pendingTx: pendingTx,
      rewardBusy: rewardBusy,
      storageFrozen: storageFrozen,
      storagePending: storagePending,
      jobsBusy: jobsBusyNow,
      mapAvailable: mapAvailableNow,
      aroundActive: aroundActive,
      kps: Number(o.kps) || 0,
      goldBoss: (function () {
        var out = { known: false, active: false, kills: 0, perDay: 5, done: false, hpPct: 0, leftSec: 0, nextSpawnSec: -1, wait: "" };
        try {
          var vnDay = new Date(Date.now() + 7 * 3600000).toISOString().slice(0, 10);
          var accUid = String((window.localGameAuth && window.localGameAuth.user && window.localGameAuth.user.id) || (typeof o !== "undefined" && o && (o.characterId || o.name)) || "default");
          var lsKey = "vlm_gb_done_v1:" + accUid;
          try {
            var savedRaw = localStorage.getItem(lsKey);
            if (savedRaw) {
              var savedObj = JSON.parse(savedRaw);
              if (savedObj && savedObj.day === vnDay && savedObj.done) {
                out.known = true;
                out.perDay = Math.max(1, (savedObj.perDay | 0) || 5);
                out.kills = Math.max(out.kills, (savedObj.kills | 0) || out.perDay);
                out.done = true;
              }
            }
          } catch (_) {}
          var liveEnt = (typeof l !== "undefined" && l && Array.isArray(l.enemies))
            ? l.enemies.find(function (e) { return e && e.goldBoss && e.n !== "Thủ Khố Sứ" && !e.dead && (Number(e.hp) || 0) > 0; })
            : null;
          var raw = window.__VLM_GOLD_BOSS_RAW__;
          var cid = String((typeof o !== "undefined" && o && (o.characterId || o.name)) || "");
          if (raw && raw.info && (!raw.day || raw.day === vnDay) && (!raw.charId || !cid || raw.charId === cid)) {
            var info = raw.info;
            var elapsedMs = Math.max(0, Date.now() - (Number(raw.at) || 0));
            out.known = true;
            out.kills = Math.max(out.kills, Math.max(0, info.kills | 0));
            out.perDay = Math.max(1, (info.perDay | 0) || 5);
            out.done = out.done || (out.kills >= out.perDay);
            out.wait = String(info.wait || "");
            if (!out.done && info.boss && info.alive !== false) {
              var bMax = Math.max(1, Number(info.boss.max) || 1);
              var bHp = Math.max(1, Number(info.boss.hp) - (Number(info.boss.dps) || 0) * Math.min(12, elapsedMs / 1000));
              var bLeft = Math.max(0, Math.ceil(((Number(info.boss.leftMs) || 0) - elapsedMs) / 1000));
              out.hpPct = Math.max(1, Math.min(100, Math.ceil((bHp / bMax) * 100)));
              out.leftSec = bLeft;
              if (bLeft > 0 || liveEnt) out.active = true;
            } else if (!out.done && !out.wait && Number(info.needMs) > 0) {
              var remMs = Math.max(0, (Number(info.needMs) || 0) - (Number(info.farmMs) || 0) - Math.min(60000, elapsedMs));
              out.nextSpawnSec = Math.ceil(remMs / 1000);
            }
          }
          var chipEl = document.getElementById("goldBossChip");
          if (chipEl) {
            var txt = String(chipEl.textContent || "");
            if (!chipEl.hidden) {
              var km = txt.match(/(\d+)\s*\/\s*(\d+)/);
              if (km) {
                out.known = true;
                out.kills = Math.max(out.kills, parseInt(km[1], 10) || 0);
                out.perDay = Math.max(1, parseInt(km[2], 10) || 5);
                out.done = out.done || (out.kills >= out.perDay);
              }
              var bm = txt.match(/(\d+)%\s*máu\s*·\s*còn\s*(\d+):(\d+)/i);
              if (bm && !out.done) {
                out.known = true;
                out.active = true;
                out.hpPct = parseInt(bm[1], 10) || out.hpPct || 100;
                out.leftSec = (parseInt(bm[2], 10) || 0) * 60 + (parseInt(bm[3], 10) || 0);
              } else if (/sắp xuất hiện/i.test(txt) && !out.done) {
                out.known = true;
                out.nextSpawnSec = 0;
              } else {
                var mm = txt.match(/còn\s*(\d+)\s*phút/i);
                if (mm && !out.active && !out.done) {
                  out.known = true;
                  if (out.nextSpawnSec < 0) out.nextSpawnSec = (parseInt(mm[1], 10) || 0) * 60;
                }
              }
              if (!out.wait) {
                if (/Bãi quá thấp/i.test(txt)) out.wait = "map";
                else if (/Chưa hạ được quái/i.test(txt)) out.wait = "weak";
                else if (/đủ 3 ngày tuổi/i.test(txt)) out.wait = "new";
              }
            } else {
              var dm = txt.match(/(\d+)\s*\/\s*(\d+)/);
              if (dm) {
                var dk = parseInt(dm[1], 10) || 0;
                var dp = Math.max(1, parseInt(dm[2], 10) || 5);
                if (dk >= dp) {
                  out.known = true;
                  out.kills = Math.max(out.kills, dk);
                  out.perDay = dp;
                  out.done = true;
                }
              }
            }
          }
          if (out.done) {
            out.active = false;
            out.nextSpawnSec = -1;
            try { localStorage.setItem(lsKey, JSON.stringify({ day: vnDay, done: true, kills: out.kills, perDay: out.perDay })); } catch (_) {}
          } else if (liveEnt) {
            out.known = true;
            out.active = true;
            if (!out.hpPct) {
              var mx = Math.max(1, Number(liveEnt.max) || 1);
              out.hpPct = Math.max(1, Math.min(100, Math.ceil(((Number(liveEnt.hp) || 0) / mx) * 100)));
            }
          }
        } catch (_) {}
        return out;
      })(),
      enemyCount: enemyCount,
      rawEnemyCount: rawEnemyCount,
      inTransition: inTransition,
      inVa: inVaNow,
      inWorldBossArena: inWorldBossArena,
      autoMap: safe(function () { return typeof o !== "undefined" && o ? o.autoMap !== false : true; }, true),
      towerDailyCapped: Boolean((() => {
        const __day = new Date(Date.now() + 7 * 3600000).toISOString().slice(0, 10);
        const __cid = String((typeof o !== "undefined" && o && (o.characterId || o.name)) || "default");
        let __tp = window.__VLM_TOWER_PAID__;
        if (!__tp || __tp.day !== __day || __tp.cid !== __cid) {
          try {
            const __tr = localStorage.getItem("vlm_tower_paid_v1_" + __cid);
            if (__tr) {
              const __p = JSON.parse(__tr);
              if (__p && __p.day === __day && __p.cid === __cid && Number.isSafeInteger(__p.paidToday) && __p.paidToday >= 0) {
                __tp = __p;
                window.__VLM_TOWER_PAID__ = __p;
              }
            }
          } catch {}
        }
        if (__tp && __tp.day === __day && __tp.cid === __cid && Number.isSafeInteger(__tp.paidLimit) && __tp.paidLimit > 0 && Number.isSafeInteger(__tp.paidToday) && __tp.paidToday >= 0) {
          return __tp.paidToday >= __tp.paidLimit;
        }
        if (window.__VLM_TOWER_DAILY_CAPPED__ && window.__VLM_TOWER_DAILY_CAPPED__.day === __day &&
            (!window.__VLM_TOWER_DAILY_CAPPED__.cid || window.__VLM_TOWER_DAILY_CAPPED__.cid === __cid)) return true;
        try {
          const __raw = localStorage.getItem("vlm_tower_srv_cap_v1_" + __cid);
          if (__raw) {
            const __p = JSON.parse(__raw);
            if (__p && __p.day === __day) { window.__VLM_TOWER_DAILY_CAPPED__ = __p; return true; }
          }
        } catch {}
        return false;
      })()),
      towerDailyCapCount: Number((() => {
        const __day = new Date(Date.now() + 7 * 3600000).toISOString().slice(0, 10);
        const __cid = String((typeof o !== "undefined" && o && (o.characterId || o.name)) || "default");
        if (window.__VLM_TOWER_DAILY_CAPPED__ && window.__VLM_TOWER_DAILY_CAPPED__.day === __day &&
            (!window.__VLM_TOWER_DAILY_CAPPED__.cid || window.__VLM_TOWER_DAILY_CAPPED__.cid === __cid)) {
          return Number(window.__VLM_TOWER_DAILY_CAPPED__.count) || 500;
        }
        try {
          const __raw = localStorage.getItem("vlm_tower_srv_cap_v1_" + __cid);
          if (__raw) {
            const __p = JSON.parse(__raw);
            if (__p && __p.day === __day) return Number(__p.count) || 500;
          }
        } catch {}
        const __tp = window.__VLM_TOWER_PAID__;
        if (__tp && __tp.day === __day && __tp.cid === __cid && Number.isSafeInteger(__tp.paidLimit) && __tp.paidLimit > 0 && Number.isSafeInteger(__tp.paidToday) && __tp.paidToday >= __tp.paidLimit) return __tp.paidLimit;
        return 0;
      })()),
      ...(() => {
        if (typeof window.__VLM_SYNC_TOWER_PAID__ === "function") window.__VLM_SYNC_TOWER_PAID__(false);
        const __day = new Date(Date.now() + 7 * 3600000).toISOString().slice(0, 10);
        const __cid = String((typeof o !== "undefined" && o && (o.characterId || o.name)) || "default");
        let __tp = window.__VLM_TOWER_PAID__;
        if (!__tp || __tp.day !== __day || __tp.cid !== __cid) {
          try {
            const __raw = localStorage.getItem("vlm_tower_paid_v1_" + __cid);
            if (__raw) {
              const __p = JSON.parse(__raw);
              if (__p && __p.day === __day && __p.cid === __cid && Number.isSafeInteger(__p.paidToday) && __p.paidToday >= 0) {
                __tp = __p;
                window.__VLM_TOWER_PAID__ = __p;
              }
            }
          } catch {}
        }
        const __ok = Boolean(__tp && __tp.day === __day && __tp.cid === __cid && Number.isSafeInteger(__tp.paidToday) && __tp.paidToday >= 0);
        return {
          towerPaidToday: __ok ? __tp.paidToday : -1,
          towerPaidLimit: (__ok && Number.isSafeInteger(__tp.paidLimit) && __tp.paidLimit > 0) ? __tp.paidLimit : 0,
          towerPaidBaseBest: (__ok && Number.isSafeInteger(__tp.baseBest) && __tp.baseBest >= 0) ? __tp.baseBest : 0,
          towerPaidCapBest: (__ok && Number.isSafeInteger(__tp.capBest) && __tp.capBest >= 0) ? __tp.capBest : 0
        };
      })(),
      posX: posX,
      posY: posY,
      totalKills: totalKills,
      uiBlocking: uiBlocking
    };
  }
};

window.__VLM_GAME_ACTIONS__ = {
  enterTower: function () {
    if (typeof o === "undefined" || !o || !o.fac || typeof l === "undefined" || !l) {
      return { ok: false, reason: "no_state" };
    }
    if ((typeof localRewardBusy !== "undefined" && localRewardBusy) ||
        (typeof localRewardPending === "function" && localRewardPending()) ||
        (window.localGameStorage && (window.localGameStorage.frozen || window.localGameStorage.pending > 0))) {
      return { ok: false, reason: "tx_busy" };
    }
    if (l.tower) return { ok: true, already: true, entered: true, mode: o.mode || "tower" };
    if (l.dg || l.sat || l.deadT > 0 || l.worldBoss || l.battlefield) {
      return { ok: false, reason: "busy" };
    }
    if (l.town && (l.tpCd || 0) > 0) {
      return { ok: false, reason: "tp_cd" };
    }
    try {
      if (l.town && typeof en === "function") en();
      if ((o.mode || "farm") !== "tower" && typeof rg === "function") {
        rg("tower");
      } else if (typeof A2 === "function") {
        o.mode = "tower";
        A2();
      } else {
        return { ok: false, reason: "no_fn" };
      }
      if (typeof V === "function") V();
      return { ok: true, entered: Boolean(l.tower), mode: o.mode || "tower" };
    } catch (err) {
      return { ok: false, reason: String((err && err.message) || err) };
    }
  },
  focusFieldGoldBoss: function () {
    if (typeof l === "undefined" || !l || !Array.isArray(l.enemies)) return false;
    const gb = l.enemies.find(function (e) { return e && e.goldBoss && e.n !== "Thủ Khố Sứ" && !e.dead && (Number(e.hp) || 0) > 0; });
    if (!gb) return false;
    if (l.manTgt !== gb) l.manTgt = gb;
    return true;
  },
  switchMode: function (targetMode) {
    if (String(targetMode || "") === "tower") return this.enterTower();
    if (typeof o === "undefined" || !o || !o.fac || typeof rg !== "function") {
      return { ok: false, reason: "no_fn" };
    }
    if ((typeof localRewardBusy !== "undefined" && localRewardBusy) ||
        (typeof localRewardPending === "function" && localRewardPending()) ||
        (window.localGameStorage && (window.localGameStorage.frozen || window.localGameStorage.pending > 0))) {
      return { ok: false, reason: "tx_busy" };
    }
    try {
      rg(String(targetMode || "farm"));
      if (typeof V === "function") V();
      return { ok: true, mode: o.mode || "farm" };
    } catch (err) {
      return { ok: false, reason: String(err && err.message ? err.message : err) };
    }
  },
  selectZone: function (zoneIdx, altIdx, allowFallbackDown) {
    if (typeof o === "undefined" || !o || !o.fac || typeof On !== "function") {
      return { ok: false, reason: "no_fn" };
    }
    if ((typeof localRewardBusy !== "undefined" && localRewardBusy) ||
        (typeof localRewardPending === "function" && localRewardPending()) ||
        (window.localGameStorage && window.localGameStorage.frozen)) {
      return { ok: false, reason: "tx_busy" };
    }
    if (typeof l !== "undefined" && l && (l.dg || l.tower)) {
      return { ok: false, reason: "in_instance" };
    }
    try {
      const zStart = Math.max(0, zoneIdx | 0);
      const aWant = Math.max(0, altIdx | 0);
      const isUnlocked = function (z) {
        return typeof Wo === "function" ? !!Wo(z) : true;
      };
      const serverAuth = typeof localEquipmentSourceActive === "function" && localEquipmentSourceActive();
      const enterZone = function (z, a, reasonMsg) {
        if (!isUnlocked(z)) return false;
        if (a > 0 && typeof Un !== "undefined" && Un[z] && Un[z][a - 1] &&
            typeof MapsEngine !== "undefined" && MapsEngine.isMapAvailable &&
            !MapsEngine.isMapAvailable(Un[z][a - 1].id)) {
          return false;
        }
        if (o.mode === "quest" || o.mode === "dg") o.mode = "farm";
        o.autoMap = false;
        if (!serverAuth) {
          (o.zalt || (o.zalt = {}))[z] = a;
        }
        const ok = !!On(z, reasonMsg, false, true, a);
        if (ok) {
          if (!serverAuth && typeof ${'$'} === "function") ${'$'}();
          if (typeof V === "function") V();
        }
        return ok;
      };
      if (allowFallbackDown) {
        for (let z = zStart; z >= 0; z--) {
          if (enterZone(z, 0, "Tự đổi map theo cấp")) {
            const zName = (typeof k0 !== "undefined" && k0[z]) ? k0[z].n : "";
            return { ok: true, zone: z, alt: 0, name: zName };
          }
        }
        return { ok: false, reason: "no_available_zone" };
      }
      if (enterZone(zStart, aWant, "Chọn bãi luyện công")) {
        return { ok: true, zone: zStart, alt: aWant };
      }
      return { ok: false, reason: "zone_locked_or_unavailable" };
    } catch (err) {
      return { ok: false, reason: String(err && err.message ? err.message : err) };
    }
  },
  setAutoMap: function (enabled) {
    if (typeof o === "undefined" || !o || !o.fac) return { ok: false, reason: "no_char" };
    if ((typeof localRewardBusy !== "undefined" && localRewardBusy) ||
        (typeof localRewardPending === "function" && localRewardPending()) ||
        (window.localGameStorage && (window.localGameStorage.frozen || window.localGameStorage.pending > 0))) {
      return { ok: false, reason: "tx_busy" };
    }
    try {
      const want = Boolean(enabled);
      if (o.autoMap !== want) {
        o.autoMap = want;
        if (want && !(typeof localEquipmentSourceActive === "function" && localEquipmentSourceActive()) && typeof Xe === "function") {
          Xe();
        }
        if (typeof ${'$'} === "function" && (!window.localGameStorage || !window.localGameStorage.frozen)) ${'$'}();
        if (typeof V === "function") V();
      }
      return { ok: true, autoMap: o.autoMap !== false };
    } catch (err) {
      return { ok: false, reason: String(err && err.message ? err.message : err) };
    }
  },
  setQuestHelpers: function (enableDt, enableLdt) {
    if (typeof o === "undefined" || !o || !o.fac) {
      return { ok: false, reason: "no_char" };
    }
    if ((typeof localRewardBusy !== "undefined" && localRewardBusy) ||
        (typeof localRewardPending === "function" && localRewardPending()) ||
        (window.localGameStorage && (window.localGameStorage.frozen || window.localGameStorage.pending > 0))) {
      return { ok: false, reason: "tx_busy" };
    }
    try {
      const bat = [];
      let changed = false;
      if (enableDt && typeof nA === "function") {
        const dt = nA();
        if (dt && !dt.auto) {
          dt.auto = true;
          bat.push("dt");
          changed = true;
        }
      }
      const wantLdt = Boolean(enableLdt);
      if (wantLdt && o.autoLdt === false) {
        o.autoLdt = true;
        bat.push("ldt");
        changed = true;
      } else if (!wantLdt && o.autoLdt !== false) {
        o.autoLdt = false;
        changed = true;
      }
      const serverAuth = typeof localEquipmentSourceActive === "function" && localEquipmentSourceActive();
      if (changed && !serverAuth && typeof ${'$'} === "function") ${'$'}();
      return { ok: true, bat: bat, autoLdt: o.autoLdt !== false };
    } catch (err) {
      return { ok: false, reason: String(err && err.message ? err.message : err) };
    }
  },
  setGoldSetProtectKeys: function (setIds) {
    const map = {
      kim_phong: "kimphong",
      thien_hoang: "thienhoang",
      dinh_quoc: "dinhquoc",
      dong_sat: "dongsat",
      an_bang: "anbang",
      hiep_cot: "hiepcot",
      nhu_tinh: "nhutinh"
    };
    const keys = [];
    if (Array.isArray(setIds)) {
      for (const id of setIds) {
        const k = map[String(id || "").trim()];
        if (k && !keys.includes(k)) keys.push(k);
      }
    }
    window.__VLM_PROTECT_GOLD_SET_KEYS__ = keys;
    return { ok: true, keys: keys.slice() };
  },
  sellSharedGoldByGroups: async function (grpList, keepSetIds) {
    if (typeof o === "undefined" || !o || !o.fac || !Array.isArray(o.inv)) {
      return { ok: false, reason: "no_char", sold: 0, gold: 0 };
    }
    if ((typeof localRewardBusy !== "undefined" && localRewardBusy) ||
        (typeof localRewardPending === "function" && localRewardPending()) ||
        (window.localGameStorage && window.localGameStorage.frozen) ||
        (typeof localEquipmentJobs !== "undefined" && localEquipmentJobs && localEquipmentJobs.size > 0)) {
      return { ok: false, reason: "tx_busy", sold: 0, gold: 0 };
    }
    const grpSet = new Set(
      (Array.isArray(grpList) ? grpList : [])
        .map(function (g) { return Number(g) | 0; })
        .filter(function (g) { return g > 0; })
    );
    if (!grpSet.size) return { ok: true, sold: 0, gold: 0 };
    const idToKey = {
      kim_phong: "kimphong",
      thien_hoang: "thienhoang",
      dinh_quoc: "dinhquoc",
      dong_sat: "dongsat",
      an_bang: "anbang",
      hiep_cot: "hiepcot",
      nhu_tinh: "nhutinh"
    };
    let keepKeys = [];
    if (Array.isArray(keepSetIds)) {
      for (const sid of keepSetIds) {
        const k = idToKey[String(sid || "").trim()] || String(sid || "").trim();
        if (k && !keepKeys.includes(k)) keepKeys.push(k);
      }
      window.__VLM_PROTECT_GOLD_SET_KEYS__ = keepKeys.filter(function (k) {
        return ["kimphong", "thienhoang", "dinhquoc", "dongsat", "anbang", "hiepcot", "nhutinh"].includes(k);
      });
    } else if (Array.isArray(window.__VLM_PROTECT_GOLD_SET_KEYS__)) {
      keepKeys = window.__VLM_PROTECT_GOLD_SET_KEYS__.slice();
    }
    const keepKeySet = new Set(keepKeys);
    const rej = window.__VLM_GOLD_SET_REJECTED__ instanceof Set ? window.__VLM_GOLD_SET_REJECTED__ : null;
    const keptUids = new Set();
    const seenPieceKeys = new Set();
    if (keepKeySet.size > 0 && typeof goldSetOf === "function") {
      for (const it of o.inv) {
        if (!it || it.lock || (Number(it.enh) || 0) > 0) continue;
        if (typeof goldSetRefusal === "function" && goldSetRefusal(it)) continue;
        const eid = String(it.equipmentId || it.uid || "");
        if (rej && eid && rej.has(eid)) continue;
        const gs = goldSetOf(it);
        if (!gs || !keepKeySet.has(gs.key)) continue;
        const pk = gs.key + "::" + String(it.n || "");
        if (!seenPieceKeys.has(pk)) {
          seenPieceKeys.add(pk);
          keptUids.add(it.uid);
        }
      }
    }
    const candidates = o.inv.filter(function (item) {
      if (!item || !item.set || item.set.kind !== "gold") return false;
      if (keptUids.has(item.uid)) return false;
      if (item.lock || (Number(item.enh) || 0) > 0) return false;
      if (typeof lootAlwaysProtected === "function" && lootAlwaysProtected(item)) return false;
      if (typeof autoLootEquipment === "function" && !autoLootEquipment(item)) return false;
      const isCommon = typeof autoLootCommonGold === "function"
        ? autoLootCommonGold(item)
        : !(Array.isArray(item.req) && item.req.some(function (r) { return r && r[0] === 39; }));
      if (!isCommon) return false;
      return grpSet.has(Number(item.set.grp));
    });
    if (!candidates.length) return { ok: true, sold: 0, gold: 0, kept: keptUids.size };
    if (typeof localTownOnlyEnabled === "function" && localTownOnlyEnabled() && typeof localTownReady === "function" && !localTownReady()) {
      return { ok: false, reason: "need_town", sold: 0, gold: 0, kept: keptUids.size };
    }
    if (typeof localEquipmentAuthority === "function" && localEquipmentAuthority() &&
        typeof localEquipmentRun === "function" && typeof localEquipmentSell === "function") {
      try {
        const res = await localEquipmentRun("sell-shared-gold", function () {
          return localEquipmentSell(candidates);
        });
        return { ok: true, sold: Number(res && res.n) || 0, gold: Number(res && res.gold) || 0, kept: keptUids.size };
      } catch (err) {
        return { ok: false, reason: String(err && err.message ? err.message : err), sold: 0, gold: 0 };
      }
    }
    return { ok: false, reason: "no_sell_api", sold: 0, gold: 0 };
  },
  isTownOnlyActive: function () {
    return Boolean(typeof localTownOnlyEnabled === "function" && localTownOnlyEnabled());
  },
  isTownReady: function () {
    return typeof localTownReady === "function" ? !!localTownReady() : true;
  },
  hasTownPending: function () {
    return Boolean(typeof localTownPending !== "undefined" && localTownPending);
  },
  goTown: function (opts) {
    if (typeof o === "undefined" || !o || !o.fac || typeof nc !== "function") return { ok: false, reason: "no_fn" };
    if (typeof l === "undefined" || !l) return { ok: false, reason: "no_state" };
    if (l.town) return { ok: true, already: true, ready: this.isTownReady() };
    if (l.deadT > 0 || l.trongThuong) return { ok: false, reason: "cooldown_or_dead" };
    const allowExit = !opts || opts.allowExitTower !== false;
    const inVaNow = Boolean((typeof vuotAi !== "undefined" && vuotAi && typeof vuotAi.room === "function" && (() => { const r = vuotAi.room(); return r && r.phase === "active" && r.solo !== true; })()) || (typeof worldBossNativeClient !== "undefined" && worldBossNativeClient && typeof worldBossNativeClient.battle === "function" && (() => { const b = worldBossNativeClient.battle(); return b && String((b.worldBoss && b.worldBoss.eventId) || "").startsWith("vuotai-"); })()) || (() => { const h = document.getElementById("vuotAiHud"); return h && !h.hidden && h.offsetParent !== null; })());
    if (l.battlefield || l.__vlmVaState || inVaNow || (l.dg && l.dg.kind === "wb")) return { ok: false, reason: "in_combat_instance" };
    if (l.tower) {
      if (!allowExit || typeof Cs !== "function") return { ok: false, reason: "in_combat_instance" };
      try { Cs(false); } catch (_) {}
    }
    if (l.dg && l.dg.kind !== "wb") {
      if (!allowExit || typeof Qt !== "function") return { ok: false, reason: "in_combat_instance" };
      try { Qt(); } catch (_) {}
    }
    if ((l.tpCd || 0) > 0) return { ok: false, reason: "cooldown_or_dead" };
    if (window.__VLM_SAVED_AUTO_MAP__ === undefined) window.__VLM_SAVED_AUTO_MAP__ = (o.autoMap !== false);
    const needForce = Boolean(l.dg || l.tower);
    try { const pr = nc(needForce); return { ok: true, going: true, promise: pr && typeof pr.then === "function" ? pr : null }; } catch (err) { return { ok: false, reason: String(err && err.message ? err.message : err) }; }
  },
  ensureInTownReady: async function (maxWaitMs, opts) {
    if (!this.isTownOnlyActive() || this.isTownReady()) return { ok: true, ready: true };
    const inVaNow = Boolean((typeof vuotAi !== "undefined" && vuotAi && typeof vuotAi.room === "function" && (() => { const r = vuotAi.room(); return r && r.phase === "active" && r.solo !== true; })()) || (typeof worldBossNativeClient !== "undefined" && worldBossNativeClient && typeof worldBossNativeClient.battle === "function" && (() => { const b = worldBossNativeClient.battle(); return b && String((b.worldBoss && b.worldBoss.eventId) || "").startsWith("vuotai-"); })()) || (() => { const h = document.getElementById("vuotAiHud"); return h && !h.hidden && h.offsetParent !== null; })());
    if (typeof l !== "undefined" && l && (l.battlefield || l.__vlmVaState || inVaNow || (l.dg && l.dg.kind === "wb") || l.deadT > 0 || l.trongThuong)) {
      return { ok: false, reason: "in_combat_instance" };
    }
    const allowExit = !opts || opts.allowExitTower !== false;
    if (typeof l !== "undefined" && l && (l.tower || (l.dg && l.dg.kind !== "wb"))) {
      if (!allowExit) return { ok: false, reason: "in_combat_instance" };
      try {
        if (l.tower && typeof Cs === "function") await Promise.race([Promise.resolve(Cs(false)), new Promise(function (r) { setTimeout(r, 5000); })]);
        else if (l.dg && l.dg.kind !== "wb" && typeof Qt === "function") await Promise.race([Promise.resolve(Qt()), new Promise(function (r) { setTimeout(r, 5000); })]);
      } catch (_) {}
      const exDeadline = Date.now() + 2500;
      while (typeof l !== "undefined" && l && (l.tower || l.dg) && Date.now() < exDeadline) {
        await new Promise(function (r) { setTimeout(r, 200); });
      }
    }
    const cdDeadline = Date.now() + 5500;
    while (typeof l !== "undefined" && l && !l.town && (l.tpCd || 0) > 0 && Date.now() < cdDeadline) {
      await new Promise(function (resolve) { setTimeout(resolve, 250); });
    }
    const g = this.goTown(opts);
    if (!g || !g.ok) return { ok: false, reason: (g && g.reason) || "go_town_failed" };
    if (g.promise) {
      try { await Promise.race([g.promise, new Promise(function (r) { setTimeout(r, 7000); })]); } catch (_) {}
    }
    const deadline = Date.now() + Math.max(1000, Number(maxWaitMs) || 12000);
    while (Date.now() < deadline) {
      if (this.isTownReady()) return { ok: true, ready: true };
      await new Promise(function (resolve) { setTimeout(resolve, 350); });
    }
    return this.isTownReady() ? { ok: true, ready: true } : { ok: false, reason: "need_town" };
  },
  leaveTown: function () {
    if (typeof o === "undefined" || !o || !o.fac || typeof en !== "function") return { ok: false, reason: "no_fn" };
    if (typeof l === "undefined" || !l || !l.town) return { ok: true, left: false, reason: "not_in_town" };
    if (l.deadT > 0 || l.trongThuong || (l.tpCd || 0) > 0) return { ok: false, reason: "cooldown_or_dead" };
    try {
      const pr = en();
      return { ok: true, left: true, promise: pr && typeof pr.then === "function" ? pr : null };
    } catch (err) {
      return { ok: false, reason: String(err && err.message ? err.message : err) };
    }
  },
  hasSellableSharedGold: function (grpList, keepSetIds) {
    try {
      if (typeof o === "undefined" || !o || !Array.isArray(o.inv) || !Array.isArray(grpList) || !grpList.length) return false;
      const grpSet = new Set(grpList.map(function (g) { return Number(g); }).filter(function (g) { return Number.isFinite(g) && g > 0; }));
      if (!grpSet.size) return false;
      const keptUids = new Set();
      const idToKey = { kim_phong: "kimphong", thien_hoang: "thienhoang", dinh_quoc: "dinhquoc", dong_sat: "dongsat", an_bang: "anbang", hiep_cot: "hiepcot", nhu_tinh: "nhutinh" };
      const keepKeys = (Array.isArray(keepSetIds) ? keepSetIds : []).map(function (sid) { return idToKey[String(sid || "").trim()] || String(sid || "").trim(); }).filter(Boolean);
      if (keepKeys.length && typeof GOLD_SET_EXCHANGE !== "undefined" && Array.isArray(GOLD_SET_EXCHANGE) && typeof goldSetOf === "function" && typeof goldSetPieces === "function") {
        const rej = window.__VLM_GOLD_SET_REJECTED__ instanceof Set ? window.__VLM_GOLD_SET_REJECTED__ : null;
        for (const set of GOLD_SET_EXCHANGE) {
          if (!keepKeys.includes(set.key)) continue;
          for (const piece of goldSetPieces(set)) {
            const first = o.inv.find(function (it) {
              if (!it || goldSetOf(it) !== set || it.n !== piece.n) return false;
              if (typeof goldSetRefusal === "function" && goldSetRefusal(it)) return false;
              const eid = String(it.equipmentId || it.uid || "");
              return !(rej && eid && rej.has(eid));
            });
            if (first && first.uid !== undefined) keptUids.add(first.uid);
          }
        }
      }
      return o.inv.some(function (item) {
        if (!item || !item.set || item.set.kind !== "gold") return false;
        if (keptUids.has(item.uid)) return false;
        if (item.lock || (Number(item.enh) || 0) > 0) return false;
        if (typeof lootAlwaysProtected === "function" && lootAlwaysProtected(item)) return false;
        if (typeof autoLootEquipment === "function" && !autoLootEquipment(item)) return false;
        const isCommon = typeof autoLootCommonGold === "function"
          ? autoLootCommonGold(item)
          : !(Array.isArray(item.req) && item.req.some(function (r) { return r && r[0] === 39; }));
        return isCommon && grpSet.has(Number(item.set.grp));
      });
    } catch (_) { return false; }
  },
  hasCompleteGoldSet: function (setIds) {
    try {
      if (typeof o === "undefined" || !o || !Array.isArray(o.inv) || typeof GOLD_SET_EXCHANGE === "undefined" || !Array.isArray(GOLD_SET_EXCHANGE) || typeof goldSetOf !== "function" || typeof goldSetPieces !== "function") return false;
      const quota = window.__VLM_GOLD_SET_QUOTA__;
      const dayNow = new Date(Date.now() + 7 * 3600000).toISOString().slice(0, 10);
      if (quota && quota.day === dayNow && Number.isSafeInteger(quota.used) && Number.isSafeInteger(quota.daily) && quota.daily > 0 && quota.used >= quota.daily) return false;
      const idToKey = { kim_phong: "kimphong", thien_hoang: "thienhoang", dinh_quoc: "dinhquoc", dong_sat: "dongsat", an_bang: "anbang", hiep_cot: "hiepcot", nhu_tinh: "nhutinh" };
      const enabledKeys = (Array.isArray(setIds) ? setIds : []).map(function (sid) { return idToKey[String(sid || "").trim()] || String(sid || "").trim(); }).filter(Boolean);
      if (!enabledKeys.length) return false;
      const rej = window.__VLM_GOLD_SET_REJECTED__ instanceof Set ? window.__VLM_GOLD_SET_REJECTED__ : null;
      const failCd = window.__VLM_GOLD_SET_FAIL_CD__ || null;
      const needEqId = typeof localEquipmentAuthority === "function" && localEquipmentAuthority();
      const nowCd = Date.now();
      for (const set of GOLD_SET_EXCHANGE) {
        if (!enabledKeys.includes(set.key)) continue;
        const pieces = goldSetPieces(set);
        if (!pieces.length) continue;
        const pickedIds = [];
        let complete = true;
        for (const piece of pieces) {
          const found = o.inv.find(function (it) {
            if (!it || goldSetOf(it) !== set || it.n !== piece.n) return false;
            if (typeof goldSetRefusal === "function" && goldSetRefusal(it)) return false;
            if (needEqId && !it.equipmentId) return false;
            const eid = String(it.equipmentId || it.uid || "");
            return !(rej && eid && rej.has(eid));
          });
          if (!found) { complete = false; break; }
          pickedIds.push(String(found.equipmentId || found.uid || ""));
        }
        if (complete) {
          const cdKey = set.key + ":" + pickedIds.join(",");
          if (failCd && (failCd[cdKey] || 0) > nowCd) continue;
          return true;
        }
      }
      return false;
    } catch (_) { return false; }
  },
  sellTownTrash: async function () {
    try {
      if (typeof o === "undefined" || !o || !Array.isArray(o.inv)) return { ok: false, reason: "no_char", sold: 0, gold: 0 };
      if (typeof localTownOnlyEnabled === "function" && localTownOnlyEnabled() && typeof localTownReady === "function" && !localTownReady()) return { ok: false, reason: "need_town", sold: 0, gold: 0 };
      if ((typeof localRewardBusy !== "undefined" && localRewardBusy) ||
          (typeof localRewardPending === "function" && localRewardPending()) ||
          (window.localGameStorage && window.localGameStorage.frozen)) {
        return { ok: false, reason: "tx_busy", sold: 0, gold: 0 };
      }
      if (typeof mA !== "function" || typeof Ja !== "function" || typeof localEquipmentCommand !== "function" || typeof Pv !== "function") {
        return { ok: false, reason: "no_sell_api", sold: 0, gold: 0 };
      }
      const list = o.inv.filter(function (a) {
        if (!a || mA(a) || Ja(a)) return false;
        if (typeof __vlmShouldKeepGoldSetPiece === "function" && __vlmShouldKeepGoldSetPiece(a)) return false;
        return true;
      });
      if (!list.length) return { ok: true, sold: 0, gold: 0 };
      const before = Number(o.gold) || 0;
      const ids = list.map(function (item) { return item.equipmentId; }).filter(Boolean);
      const res = await localEquipmentCommand("sell-many", [ids], function () { return Pv(); });
      if (!res) return { ok: false, reason: "refused", sold: 0, gold: 0 };
      return { ok: true, sold: list.length, gold: Math.max(0, (Number(o.gold) || 0) - before) };
    } catch (err) {
      return { ok: false, reason: String(err && err.message ? err.message : err), sold: 0, gold: 0 };
    }
  },
  getGoldSetStatus: async function (forceRefresh) {
    if (typeof o === "undefined" || !o || !o.fac || !Array.isArray(o.inv)) {
      return { ok: false, reason: "no_char" };
    }
    const dayNow = new Date(Date.now() + 7 * 3600000).toISOString().slice(0, 10);
    const slotNow = typeof m0 === "undefined" ? "" : String(m0);
    const dailyFallback = (typeof GOLD_SET_EXCHANGE_DAILY === "number" && GOLD_SET_EXCHANGE_DAILY > 0) ? GOLD_SET_EXCHANGE_DAILY : 10;
    let quota = window.__VLM_GOLD_SET_QUOTA__;
    if (!quota || quota.day !== dayNow || quota.slot !== slotNow) {
      quota = { used: 0, daily: dailyFallback, day: dayNow, slot: slotNow, at: 0 };
    }
    if ((forceRefresh || Date.now() - (quota.at || 0) >= 45000) &&
        window.localGameAuth && typeof localTradeApi === "function") {
      try {
        const res = await localTradeApi("/api/equipment/shard-exchange?slot=" + encodeURIComponent(slotNow));
        if (res && Number.isSafeInteger(res.goldSetUsed) && Number.isSafeInteger(res.goldSetDaily)) {
          quota = { used: res.goldSetUsed, daily: res.goldSetDaily, day: dayNow, slot: slotNow, at: Date.now() };
          window.__VLM_GOLD_SET_QUOTA__ = quota;
        }
      } catch {}
    }
    const keyToId = {
      kimphong: "kim_phong",
      thienhoang: "thien_hoang",
      dinhquoc: "dinh_quoc",
      dongsat: "dong_sat",
      anbang: "an_bang",
      hiepcot: "hiep_cot",
      nhutinh: "nhu_tinh"
    };
    const rej = window.__VLM_GOLD_SET_REJECTED__ instanceof Set ? window.__VLM_GOLD_SET_REJECTED__ : null;
    const list = [];
    if (typeof GOLD_SET_EXCHANGE !== "undefined" && Array.isArray(GOLD_SET_EXCHANGE) &&
        typeof goldSetOf === "function" && typeof goldSetPieces === "function") {
      for (const set of GOLD_SET_EXCHANGE) {
        const pieces = goldSetPieces(set);
        let have = 0;
        for (const piece of pieces) {
          const found = o.inv.find(function (it) {
            if (!it || goldSetOf(it) !== set || it.n !== piece.n) return false;
            if (typeof goldSetRefusal === "function" && goldSetRefusal(it)) return false;
            const eid = String(it.equipmentId || it.uid || "");
            if (rej && eid && rej.has(eid)) return false;
            return true;
          });
          if (found) have++;
        }
        list.push({
          id: keyToId[set.key] || set.key,
          key: set.key,
          name: set.n,
          kim: set.kim,
          have: have,
          total: pieces.length,
          complete: pieces.length > 0 && have >= pieces.length
        });
      }
    }
    return { ok: true, used: quota.used, daily: quota.daily, sets: list };
  },
  exchangeGoldSets: async function (setIds) {
    if (typeof o === "undefined" || !o || !o.fac || !Array.isArray(o.inv)) {
      return { ok: false, reason: "no_char", exchanged: 0, kim: 0 };
    }
    if (typeof localTownOnlyEnabled === "function" && localTownOnlyEnabled() && typeof localTownReady === "function" && !localTownReady()) {
      return { ok: false, reason: "need_town", exchanged: 0, kim: 0 };
    }
    if ((typeof localRewardBusy !== "undefined" && localRewardBusy) ||
        (typeof localRewardPending === "function" && localRewardPending()) ||
        (window.localGameStorage && window.localGameStorage.frozen) ||
        (typeof localEquipmentJobs !== "undefined" && localEquipmentJobs && localEquipmentJobs.size > 0)) {
      return { ok: false, reason: "tx_busy", exchanged: 0, kim: 0 };
    }
    if (typeof GOLD_SET_EXCHANGE === "undefined" || !Array.isArray(GOLD_SET_EXCHANGE) ||
        typeof goldSetOf !== "function" || typeof goldSetPieces !== "function" ||
        typeof goldSetCheck !== "function" || typeof localEquipmentCommand !== "function") {
      return { ok: false, reason: "no_gold_set_api", exchanged: 0, kim: 0 };
    }
    const idToKey = {
      kim_phong: "kimphong",
      thien_hoang: "thienhoang",
      dinh_quoc: "dinhquoc",
      dong_sat: "dongsat",
      an_bang: "anbang",
      hiep_cot: "hiepcot",
      nhu_tinh: "nhutinh"
    };
    const enabledKeys = [];
    if (Array.isArray(setIds)) {
      for (const sid of setIds) {
        const k = idToKey[String(sid || "").trim()] || String(sid || "").trim();
        if (k && !enabledKeys.includes(k)) enabledKeys.push(k);
      }
    }
    window.__VLM_PROTECT_GOLD_SET_KEYS__ = enabledKeys.slice();
    if (!enabledKeys.length) return { ok: true, exchanged: 0, kim: 0, sets: [] };
    if (!(window.__VLM_GOLD_SET_REJECTED__ instanceof Set)) {
      window.__VLM_GOLD_SET_REJECTED__ = new Set();
    }
    const rej = window.__VLM_GOLD_SET_REJECTED__;
    const st = await this.getGoldSetStatus(false);
    let used = st && Number.isSafeInteger(st.used) ? st.used : 0;
    const daily = st && Number.isSafeInteger(st.daily) && st.daily > 0 ? st.daily : 10;
    if (used >= daily) {
      return { ok: true, exchanged: 0, kim: 0, used: used, daily: daily, capped: true, sets: [] };
    }
    let exchanged = 0;
    let totalKim = 0;
    const doneSets = [];
    const errors = [];
    const dayNow = new Date(Date.now() + 7 * 3600000).toISOString().slice(0, 10);
    const slotNow = typeof m0 === "undefined" ? "" : String(m0);
    const failCd = (window.__VLM_GOLD_SET_FAIL_CD__ = window.__VLM_GOLD_SET_FAIL_CD__ || {});
    const needEqId = typeof localEquipmentAuthority === "function" && localEquipmentAuthority();
    for (const set of GOLD_SET_EXCHANGE) {
      if (exchanged >= 2 || used >= daily) break;
      if (!enabledKeys.includes(set.key)) continue;
      const pieces = goldSetPieces(set);
      if (!pieces.length) continue;
      const skipIds = new Set();
      while (exchanged < 2 && used < daily) {
        const picked = [];
        let complete = true;
        for (const piece of pieces) {
          const found = o.inv.find(function (it) {
            if (!it || goldSetOf(it) !== set || it.n !== piece.n) return false;
            if (it.lock || (Number(it.enh) || 0) > 0) return false;
            if (typeof goldSetRefusal === "function" && goldSetRefusal(it)) return false;
            if (needEqId && !it.equipmentId) return false;
            const eid = String(it.equipmentId || it.uid || "");
            if (eid && (rej.has(eid) || skipIds.has(eid))) return false;
            return true;
          });
          if (!found) { complete = false; break; }
          picked.push(found);
        }
        if (!complete) break;
        const chk = goldSetCheck(picked);
        if (!chk || chk.error) break;
        const ids = picked.map(function (it) { return it.equipmentId; });
        const cdKey = set.key + ":" + ids.join(",");
        if ((failCd[cdKey] || 0) > Date.now()) {
          for (const it of picked) {
            const eid = String(it.equipmentId || it.uid || "");
            if (eid) skipIds.add(eid);
          }
          continue;
        }
        try {
          if (typeof localRewardAction === "function") localRewardAction.lastError = "";
          const res = await localEquipmentCommand("gold-set-exchange", [ids], function () {
            const r = typeof goldSetExchange === "function" ? goldSetExchange(picked) : { ok: false, msg: "no_fn" };
            if (r && r.ok) o.knb = (o.knb || 0) + (Number(r.kim) || set.kim || 0);
            return r;
          });
          if (res && res.ok) {
            exchanged++;
            totalKim += Number(res.kim) || set.kim || 0;
            used++;
            doneSets.push(set.n);
            delete failCd[cdKey];
            window.__VLM_GOLD_SET_QUOTA__ = { used: used, daily: daily, day: dayNow, slot: slotNow, at: Date.now() };
            if (exchanged < 2 && used < daily) await new Promise(function (r) { setTimeout(r, 350); });
          } else {
            const msg = String((res && (res.msg || res.error)) || (typeof localRewardAction === "function" && localRewardAction.lastError) || "");
            errors.push(set.n + ": " + msg);
            if (/tối đa|giới hạn|10 bộ|hôm nay/i.test(msg)) {
              used = daily;
              window.__VLM_GOLD_SET_QUOTA__ = { used: daily, daily: daily, day: dayNow, slot: slotNow, at: Date.now() };
            } else if (/giftcode|gm|quà|không nhận|không hợp lệ/i.test(msg)) {
              failCd[cdKey] = Date.now() + 900000;
            }
            break;
          }
        } catch (err) {
          const msg = String((err && err.message) || err);
          errors.push(set.n + ": " + msg);
          if (/tối đa|giới hạn|10 bộ|hôm nay/i.test(msg)) {
            used = daily;
            window.__VLM_GOLD_SET_QUOTA__ = { used: daily, daily: daily, day: dayNow, slot: slotNow, at: Date.now() };
          } else if (/giftcode|gm|quà|không nhận|không hợp lệ/i.test(msg)) {
            failCd[cdKey] = Date.now() + 900000;
          }
          break;
        }
      }
    }
    return { ok: true, exchanged: exchanged, kim: totalKim, used: used, daily: daily, sets: doneSets, errors: errors };
  },
  exitTowerForWb: function () {
    if (typeof o === "undefined" || !o || !o.fac) {
      return { ok: false, reason: "no_char" };
    }
    try {
      if (o.mode === "tower" && typeof rg === "function") {
        rg("farm");
      }
      if (typeof l !== "undefined" && l && l.tower && typeof Cs === "function") {
        Cs(false);
      }
      if (typeof V === "function") V();
      return { ok: true, exited: !(typeof l !== "undefined" && l && l.tower) };
    } catch (err) {
      return { ok: false, reason: String(err && err.message ? err.message : err) };
    }
  },
  openDongSonBox: async function (turn) {
    if (typeof o === "undefined" || !o || !o.fac || typeof localRewardAction !== "function") {
      return { ok: false, reason: "no_api" };
    }
    if ((typeof localRewardBusy !== "undefined" && localRewardBusy) ||
        (typeof localRewardPending === "function" && localRewardPending()) ||
        (typeof localEquipmentJobs !== "undefined" && localEquipmentJobs && localEquipmentJobs.size > 0) ||
        (window.localGameStorage && window.localGameStorage.frozen)) {
      return { ok: false, reason: "tx_busy" };
    }
    if (typeof localTownOnlyEnabled === "function" && localTownOnlyEnabled() && typeof localTownReady === "function" && !localTownReady()) {
      return { ok: false, reason: "need_town" };
    }
    try {
      const p = typeof Q === "function" ? Q() : null;
      const used = (typeof localEventDailyItems === "function" && p) ? localEventDailyItems(p) : [];
      const arr = typeof mc !== "undefined" && Array.isArray(mc) ? mc : [];
      const t = (turn === undefined || turn === null) ? used.length : Number(turn);
      if (!Number.isSafeInteger(t) || t < 0 || t >= arr.length || used.length !== t) {
        return { ok: false, reason: "bad_turn" };
      }
      const cost = Number(arr[t][0]) || 0;
      const tokens = Math.max(0, Number(p && p.stat && p.stat.tokens) || 0);
      if (tokens < cost) return { ok: false, reason: "not_enough_tokens" };
      const slotNow = typeof m0 === "undefined" ? 0 : m0;
      localRewardAction.lastError = "";
      const res = await localRewardAction("/api/reward-wallet/event", { slot: slotNow, turn: t + 1 });
      const pAfter = typeof Q === "function" ? Q() : null;
      const usedAfter = (typeof localEventDailyItems === "function" && pAfter) ? localEventDailyItems(pAfter) : [];
      const okNow = Boolean(res) || usedAfter.length > t;
      return {
        ok: okNow,
        turn: t,
        cost: cost,
        result: res || null,
        reason: okNow ? "" : String((localRewardAction && localRewardAction.lastError) || "action_failed")
      };
    } catch (err) {
      return { ok: false, reason: String(err && err.message ? err.message : err) };
    }
  },
  claimWeeklyBoss: function () {
    if (typeof o === "undefined" || !o || !o.fac || typeof I1 !== "function" || typeof Pu !== "function") {
      return { ok: false, reason: "no_fn" };
    }
    if ((typeof localRewardBusy !== "undefined" && localRewardBusy) ||
        (typeof localRewardPending === "function" && localRewardPending()) ||
        (window.localGameStorage && (window.localGameStorage.frozen || window.localGameStorage.pending > 0))) {
      return { ok: false, reason: "tx_busy" };
    }
    try {
      const r = I1();
      if (r && r.wbRank && !r.wbClaimed) {
        Pu();
        return { ok: true, claimed: true, rank: r.wbRank };
      }
      return { ok: true, claimed: false };
    } catch (err) {
      return { ok: false, reason: String(err && err.message ? err.message : err) };
    }
  },
  challengeWeeklyBoss: function () {
    if (typeof o === "undefined" || !o || !o.fac || typeof d2 !== "function" || typeof wu !== "function" || typeof I1 !== "function") {
      return { ok: false, reason: "no_fn" };
    }
    try {
      const r = I1();
      const cap = typeof qe === "number" ? qe : 3;
      const lvlOk = o.lvl >= 20 || (typeof Q === "function" && Q().stat && Q().stat.reborn > 0);
      const tpBlocked = Boolean(typeof l !== "undefined" && l && l.town && (l.tpCd || 0) > 0);
      const inBf = Boolean(typeof l !== "undefined" && l && (l.battlefield || l.sat));
      const inVa = Boolean((typeof vuotAi !== "undefined" && vuotAi && typeof vuotAi.room === "function" && (() => { const rm = vuotAi.room(); return rm && rm.phase === "active" && rm.solo !== true; })()) || (typeof worldBossNativeClient !== "undefined" && worldBossNativeClient && typeof worldBossNativeClient.battle === "function" && (() => { const b = worldBossNativeClient.battle(); return b && String((b.worldBoss && b.worldBoss.eventId) || "").startsWith("vuotai-"); })()));
      const rwBusy = Boolean(typeof localRewardBusy !== "undefined" && localRewardBusy);
      if (!d2() && !tpBlocked && !inBf && !inVa && !rwBusy && lvlOk && r && (r.wbTries | 0) < cap) {
        wu();
        return { ok: true, challenged: true };
      }
      return { ok: true, challenged: false };
    } catch (err) {
      return { ok: false, reason: String(err && err.message ? err.message : err) };
    }
  },
  claimGifts: async function (wantLogin, wantLvms) {
    if (typeof o === "undefined" || !o || !o.fac || typeof yh !== "function") {
      return { ok: false, reason: "no_fn" };
    }
    if ((typeof localRewardBusy !== "undefined" && localRewardBusy) ||
        (typeof localRewardPending === "function" && localRewardPending()) ||
        (window.localGameStorage && (window.localGameStorage.frozen || window.localGameStorage.pending > 0))) {
      return { ok: false, reason: "tx_busy", claimed: [] };
    }
    try {
      const townBlockedG = typeof localTownOnlyEnabled === "function" && localTownOnlyEnabled() && typeof localTownReady === "function" && !localTownReady();
      if (townBlockedG && window.localGameAuth && window.localGameStorage) {
        return { ok: false, reason: "need_town", claimed: [] };
      }
      const y = yh();
      const claimed = [];
      if (wantLogin && (y.login | 0) > 0 && typeof Wv === "function") {
        await Wv();
        claimed.push("điểm danh");
      }
      if (wantLvms && (y.lvms | 0) > 0) {
        if (window.localGameAuth && window.localGameStorage && typeof localRewardAction === "function") {
          await localRewardAction("/api/reward-wallet/claim", { slot: m0, mode: "level", level: "all" });
          claimed.push("mốc cấp");
        } else if (typeof go === "function" && typeof gh === "function") {
          for (const [lv] of go()) gh(lv);
          if (typeof ${'$'} === "function") ${'$'}();
          claimed.push("mốc cấp");
        }
      }
      return { ok: true, claimed: claimed };
    } catch (err) {
      return { ok: false, reason: String(err && err.message ? err.message : err) };
    }
  },
  openChest: async function () {
    if (typeof o === "undefined" || !o || !o.fac || typeof yh !== "function" || typeof bh !== "function") {
      return { ok: false, reason: "no_fn", n: 0 };
    }
    if (typeof l === "undefined" || !l || !l.town) {
      return { ok: false, reason: "need_town", n: 0 };
    }
    if ((typeof localRewardBusy !== "undefined" && localRewardBusy) ||
        (typeof localRewardPending === "function" && localRewardPending()) ||
        (window.localGameStorage && (window.localGameStorage.frozen || window.localGameStorage.pending > 0))) {
      return { ok: false, reason: "tx_busy", n: 0 };
    }
    try {
      const y = yh();
      if ((y.chest | 0) > 0) {
        await bh();
        return { ok: true, opened: 1, n: 1 };
      }
      return { ok: true, opened: 0, n: 0 };
    } catch (err) {
      return { ok: false, reason: String(err && err.message ? err.message : err), n: 0 };
    }
  },
  useDaTauTicketIfReady: async function (maxUses) {
    if (typeof o === "undefined" || !o || !o.fac || typeof nA !== "function" || typeof Qe !== "function" || typeof N !== "function" || typeof f2 !== "function") {
      return { ok: false, reason: "no_fn" };
    }
    try {
      if ((typeof localRewardBusy !== "undefined" && localRewardBusy) ||
          (typeof localRewardPending === "function" && localRewardPending()) ||
          (window.localGameStorage && window.localGameStorage.frozen)) {
        return { ok: false, reason: "busy" };
      }
      const minLv = typeof kA === "number" ? kA : 20;
      if ((o.lvl | 0) < minLv) return { ok: false, reason: "low_lvl" };
      const serverCap = (typeof T4 === "number" && T4 > 0) ? (T4 | 0) : 100;
      const capUses = maxUses > 0 ? Math.min(serverCap, Math.floor(Number(maxUses) || serverCap)) : serverCap;
      const dt = nA();
      const ldtNow = N("misc", "ldt") | 0;
      const beforeLim = Qe();
      const beforeUsed = typeof localDaTauTokenUses === "function"
        ? (Number(localDaTauTokenUses(dt)) || 0)
        : Math.max((dt.ldtDay === dt.day ? (dt.ldtUsed | 0) : 0), Math.ceil((dt.extra || 0) / 20));
      if (beforeUsed >= capUses || beforeUsed >= serverCap || (dt.today | 0) >= 140 || (dt.today | 0) < beforeLim || ldtNow <= 0) {
        return { ok: true, used: false, today: dt.today | 0, limit: beforeLim, ldt: ldtNow, ldtUsed: beforeUsed };
      }
      const res = await Promise.resolve(f2(true));
      const dtAfter = nA();
      const afterLim = Qe();
      const afterLdt = N("misc", "ldt") | 0;
      const afterUsed = typeof localDaTauTokenUses === "function"
        ? (Number(localDaTauTokenUses(dtAfter)) || 0)
        : Math.max((dtAfter.ldtDay === dtAfter.day ? (dtAfter.ldtUsed | 0) : 0), Math.ceil((dtAfter.extra || 0) / 20));
      return {
        ok: true,
        used: Boolean(res !== false && (afterLim > beforeLim || afterLdt < ldtNow)),
        today: dtAfter.today | 0,
        limit: afterLim,
        ldt: afterLdt,
        ldtUsed: afterUsed
      };
    } catch (err) {
      return { ok: false, reason: String(err && err.message ? err.message : err) };
    }
  },
  useDaTauFinishToken: async function () {
    if (typeof o === "undefined" || !o || !o.fac || typeof useDaTauCompletionToken !== "function") {
      return { ok: false, reason: "no_fn" };
    }
    try {
      if ((typeof localRewardBusy !== "undefined" && localRewardBusy) ||
          (typeof localRewardPending === "function" && localRewardPending()) ||
          (window.localGameStorage && window.localGameStorage.frozen)) {
        return { ok: false, reason: "busy" };
      }
      const res = await Promise.resolve(useDaTauCompletionToken());
      return { ok: res !== false, res: res };
    } catch (err) {
      return { ok: false, reason: String(err && err.message ? err.message : err) };
    }
  },
  submitDaTauGoldIfReady: async function () {
    if (typeof o === "undefined" || !o || !o.fac || typeof nA !== "function" || typeof Gs !== "function") {
      return { ok: false, reason: "no_fn" };
    }
    if (o.mode !== "quest") return { ok: false, reason: "not_quest_mode" };
    try {
      if ((typeof localRewardBusy !== "undefined" && localRewardBusy) ||
          (typeof localRewardPending === "function" && localRewardPending()) ||
          (window.localGameStorage && window.localGameStorage.frozen)) {
        return { ok: false, reason: "busy" };
      }
      const dt = nA();
      const cur = dt && (dt.task || dt.cur);
      if (!cur || cur.t !== "gold") return { ok: true, submitted: false, reason: "not_gold_task" };
      const cost = Number(cur.cost) || 0;
      if (cost <= 0 || (Number(o.gold) || 0) < cost) {
        return { ok: true, submitted: false, reason: "not_enough_gold", cost: cost, gold: Number(o.gold) || 0 };
      }
      const serverAuth = typeof localEquipmentSourceActive === "function" && localEquipmentSourceActive();
      const res = await Promise.resolve(Gs(false));
      if (!serverAuth && typeof ${'$'} === "function") ${'$'}();
      if (typeof V === "function") V();
      return { ok: res !== false, submitted: res !== false, cost: cost };
    } catch (err) {
      return { ok: false, reason: String(err && err.message ? err.message : err) };
    }
  },
  buyKtcItem: async function (itemKey, reqQty) {
    if (typeof o === "undefined" || !o || !o.fac || typeof J0 === "undefined" || typeof Ba !== "function") {
      return { ok: false, reason: "no_fn" };
    }
    if (window.__vlmKtcBuyBusy) return { ok: false, reason: "busy" };
    if ((typeof localRewardBusy !== "undefined" && localRewardBusy) ||
        (typeof localRewardPending === "function" && localRewardPending()) ||
        (window.localGameStorage && window.localGameStorage.frozen)) {
      return { ok: false, reason: "reward_busy" };
    }
    const key = String(itemKey || "");
    const entry = J0.find(function (x) { return x && x.k === key; });
    if (!entry) return { ok: false, reason: "not_found" };
    const want = Math.max(1, Math.min(100, Math.floor(Number(reqQty) || 1)));
    let maxCan = want;
    if (entry.knb > 0) {
      maxCan = Math.min(maxCan, Math.floor((Number(o.knb) || 0) / entry.knb));
    } else if (entry.gold > 0) {
      maxCan = Math.min(maxCan, Math.floor((Number(o.gold) || 0) / entry.gold));
    }
    if (key === "ldt" && typeof T4 === "number" && typeof C4 === "function") {
      maxCan = Math.min(maxCan, Math.max(0, (T4 | 0) - (C4().n | 0)));
    }
    if (maxCan <= 0) return { ok: false, reason: "limit_or_currency", n: 0 };
    window.__vlmKtcBuyBusy = true;
    try {
      const prevLdt = typeof N === "function" && key === "ldt" ? (N("misc", "ldt") | 0) : 0;
      const res = await Ba(key, maxCan);
      if (res === false || res === 0) return { ok: false, reason: "rejected", n: 0 };
      const afterLdt = typeof N === "function" && key === "ldt" ? (N("misc", "ldt") | 0) : 0;
      const bought = typeof res === "number" ? res : (key === "ldt" && afterLdt > prevLdt ? (afterLdt - prevLdt) : maxCan);
      return {
        ok: bought > 0,
        n: bought,
        ldt: afterLdt,
        ldtMua: typeof C4 === "function" ? (C4().n | 0) : 0
      };
    } catch (err) {
      return { ok: false, reason: String(err && err.message ? err.message : err), n: 0 };
    } finally {
      window.__vlmKtcBuyBusy = false;
    }
  },
  getKnbStatus: async function () {
    if (typeof o === "undefined" || !o || !o.fac) {
      return { ok: false, reason: "no_char" };
    }
    const price = typeof ${'$'}4 === "number" ? ${'$'}4 : 100000;
    let gold = Number(o.gold) || 0;
    let knb = Number(o.knb) || 0;
    let used = typeof Ji === "function" ? (Ji().n | 0) : 0;
    let limit = typeof q7 === "number" ? (q7 | 0) : 1000;
    if (window.localGameAuth && typeof localTradeApi === "function" && typeof m0 === "number") {
      try {
        const res = await localTradeApi("/api/gold/exchange?slot=" + m0);
        if (res && typeof res === "object") {
          if (typeof res.gold === "number") gold = res.gold;
          if (typeof res.balance === "number") knb = res.balance;
          if (typeof res.used === "number") used = res.used | 0;
          if (typeof res.limit === "number") limit = res.limit | 0;
        }
      } catch (_) {}
    }
    return { ok: true, gold: gold, knb: knb, used: used, limit: limit, price: price };
  },
  buyKnbBatch: async function (amount) {
    if (typeof o === "undefined" || !o || !o.fac || typeof Ba !== "function") {
      return { ok: false, reason: "no_fn" };
    }
    if (typeof l === "undefined" || !l || !l.town) {
      return { ok: false, reason: "need_town" };
    }
    if (window.__vlmKnbBuyBusy) return { ok: false, reason: "busy" };
    if ((typeof localRewardBusy !== "undefined" && localRewardBusy) ||
        (typeof localRewardPending === "function" && localRewardPending()) ||
        (window.localGameStorage && (window.localGameStorage.frozen || window.localGameStorage.pending > 0))) {
      return { ok: false, reason: "reward_busy" };
    }
    const limit = typeof q7 === "number" ? (q7 | 0) : 1000;
    const amt = Math.max(1, Math.min(limit, Math.floor(Number(amount) || 0)));
    const price = typeof ${'$'}4 === "number" ? ${'$'}4 : 100000;
    if ((Number(o.gold) || 0) < amt * price) {
      return { ok: false, reason: "not_enough_gold", gold: Number(o.gold) || 0 };
    }
    window.__vlmKnbBuyBusy = true;
    try {
      const beforeUsed = typeof Ji === "function" ? (Ji().n | 0) : 0;
      const beforeKnb = Number(o.knb) || 0;
      const res = await Ba("knb", amt);
      if (!res || (typeof res === "number" && res <= 0)) {
        return { ok: false, reason: "failed", bought: 0 };
      }
      const used = (res && typeof res.used === "number") ? (res.used | 0) : (typeof Ji === "function" ? (Ji().n | 0) : (beforeUsed + amt));
      const srvLimit = (res && typeof res.limit === "number") ? (res.limit | 0) : limit;
      const gold = (res && typeof res.gold === "number") ? res.gold : (Number(o.gold) || 0);
      const knb = (res && typeof res.balance === "number") ? res.balance : (Number(o.knb) || 0);
      const bought = (res && typeof res.amount === "number") ? (res.amount | 0) : Math.max(0, Math.min(amt, used - beforeUsed || knb - beforeKnb || amt));
      return { ok: bought > 0, bought: bought, used: used, limit: srvLimit, gold: gold, knb: knb };
    } catch (err) {
      return { ok: false, reason: String(err && err.message ? err.message : err), bought: 0 };
    } finally {
      window.__vlmKnbBuyBusy = false;
    }
  }
};

window.__VLM_WORLD_BOSS__ = {
  getLocalState: function () {
    const hud = document.querySelector(".world-boss-native-hud");
    let hudEnded = false;
    if (hud) {
      const prog = hud.querySelector("progress[data-hp]");
      const msg = (hud.querySelector("[data-message]")?.textContent || "").trim();
      const maxVal = prog ? Number(prog.max) : 0;
      const curVal = prog ? Number(prog.value) : 0;
      if ((maxVal > 0 && curVal <= 0) || /kết thúc|tiêu diệt|hết giờ/i.test(msg)) {
        hudEnded = true;
      }
    }
    const isVaClient = Boolean(
      (typeof vuotAi !== "undefined" && vuotAi && typeof vuotAi.room === "function" && (() => { const r = vuotAi.room(); return r && r.phase === "active" && r.solo !== true; })()) ||
      (typeof worldBossNativeClient !== "undefined" && worldBossNativeClient && typeof worldBossNativeClient.battle === "function" && (() => { const b = worldBossNativeClient.battle(); return b && String((b.worldBoss && b.worldBoss.eventId) || "").startsWith("vuotai-"); })()) ||
      (() => { const h = document.getElementById("vuotAiHud"); return h && !h.hidden && h.offsetParent !== null; })()
    );
    const nativeActive = Boolean(
      !isVaClient &&
      typeof worldBossNativeClient !== "undefined" &&
      worldBossNativeClient &&
      typeof worldBossNativeClient.active === "function" &&
      worldBossNativeClient.active()
    );
    const inArena = Boolean(
      !isVaClient && (
        hud ||
        document.querySelector(".world-boss-world") ||
        nativeActive
      )
    );
    const inTown = Boolean(typeof l !== "undefined" && l && l.town);
    const backBtn = document.getElementById("bBack");
    const hasBackBtn = Boolean(backBtn && !backBtn.hidden && backBtn.offsetParent !== null);
    return { inArena, nativeActive, hudEnded, inTown, hasBackBtn };
  },
  getStatus: async function () {
    if (typeof o === "undefined" || !o || !o.fac || typeof localTradeApi !== "function" || typeof m0 !== "number") {
      return { ok: false, reason: "not_ready" };
    }
    try {
      const native = Boolean(window.localGameConfig && window.localGameConfig.worldBossNative === true);
      const data = await localTradeApi((native ? "/api/world-boss/native/status?" : "/api/world-boss/status?") +
        new URLSearchParams({ slot: m0, characterId: o.characterId }));
      const boss = data && data.boss;
      const sched = data && data.schedule;
      const serverNow = Number(data && data.serverNow) || Date.now();
      const hp = boss && Number.isFinite(Number(boss.hp)) ? Number(boss.hp) : 0;
      const maxHp = boss && Number.isFinite(Number(boss.maxHp)) ? Number(boss.maxHp) : 0;
      const reason = boss && boss.reason ? String(boss.reason) : "";
      const eventId = boss && boss.id ? String(boss.id) : "";
      const dead = Boolean(
        boss && (
          boss.phase === "ended" ||
          reason === "killed" ||
          (maxHp > 0 && hp <= 0) ||
          (Number(boss.endsAt) > 0 && serverNow >= Number(boss.endsAt))
        )
      );
      const live = Boolean(boss && boss.phase === "active" && !dead && serverNow < boss.endsAt);
      const refTimes = live ? boss : (sched || boss || {});
      const loc = this.getLocalState();
      return {
        ok: true,
        enabled: Boolean(data && data.enabled),
        native: native,
        live: live,
        dead: dead,
        eventId: eventId,
        hp: hp,
        maxHp: maxHp,
        reason: reason,
        continuous: Boolean(data && data.continuous),
        serverNow: serverNow,
        startsAt: Number(refTimes && refTimes.startsAt) || 0,
        endsAt: Number(refTimes && refTimes.endsAt) || 0,
        phase: boss ? boss.phase : "none",
        participating: Boolean(data && data.me && data.me.participating),
        inArena: loc.inArena,
        nativeActive: loc.nativeActive,
        hudEnded: loc.hudEnded,
        inTown: loc.inTown
      };
    } catch (err) {
      return { ok: false, reason: String(err && err.message ? err.message : err) };
    }
  },
  disarmTowerMode: function () {
    if ((typeof localRewardBusy !== "undefined" && localRewardBusy) ||
        (typeof localRewardPending === "function" && localRewardPending()) ||
        (window.localGameStorage && (window.localGameStorage.frozen || window.localGameStorage.pending > 0))) {
      return false;
    }
    if (typeof o !== "undefined" && o && o.mode === "tower") {
      o.mode = "farm";
      return true;
    }
    return false;
  },
  leaveInstanceIfNeeded: async function () {
    if (typeof l === "undefined" || !l) return false;
    if ((typeof localRewardBusy !== "undefined" && localRewardBusy) ||
        (typeof localRewardPending === "function" && localRewardPending()) ||
        (window.localGameStorage && (window.localGameStorage.frozen || window.localGameStorage.pending > 0))) {
      return false;
    }
    let exited = false;
    try {
      if (l.tower && typeof Cs === "function") { await Promise.race([Promise.resolve(Cs(false)), new Promise((r) => setTimeout(r, 4000))]); exited = true; }
      if (typeof o !== "undefined" && o && o.mode === "tower") { o.mode = "farm"; }
      if (l.dg && typeof Qt === "function") { await Promise.race([Promise.resolve(Qt()), new Promise((r) => setTimeout(r, 4000))]); exited = true; }
      if (l.sat) {
        if (typeof localEquipmentSourceActive === "function" && localEquipmentSourceActive() && typeof localEquipmentSourceCommand === "function") {
          await Promise.race([Promise.resolve(localEquipmentSourceCommand("activity-leave")), new Promise((r) => setTimeout(r, 4000))]);
        } else if (typeof Qt === "function") {
          await Promise.race([Promise.resolve(Qt()), new Promise((r) => setTimeout(r, 4000))]);
        }
        exited = true;
      }
      if (exited) {
        const dl = Date.now() + 3000;
        while ((l.tower || l.dg || l.sat) && Date.now() < dl) {
          await new Promise((r) => setTimeout(r, 200));
        }
      }
    } catch (_) {}
    return exited;
  },
  openAndJoin: async function () {
    if (typeof N1 !== "function") return { ok: false, reason: "no_fn" };
    await this.leaveInstanceIfNeeded();
    N1("world-boss");
    for (let i = 0; i < 12; i++) {
      await new Promise((r) => setTimeout(r, 250));
      const joinBtn = document.getElementById("worldBossJoin");
      if (joinBtn && !joinBtn.disabled) {
        joinBtn.click();
        return { ok: true, joined: true };
      }
      const enterArenaBtn = document.getElementById("worldBossArena");
      if (enterArenaBtn && !enterArenaBtn.disabled && enterArenaBtn.offsetParent !== null) {
        enterArenaBtn.click();
        return { ok: true, joined: true, enteredArena: true };
      }
      const locNow = this.getLocalState();
      if (locNow.inArena || document.querySelector(".world-boss-native-hud")) {
        return { ok: true, alreadyIn: true };
      }
    }
    return { ok: false, reason: "join_btn_unavailable" };
  },
  closeArenaIfEnded: function () {
    try {
      if (typeof worldBossPresence !== "undefined" && worldBossPresence && typeof worldBossPresence.stop === "function") {
        worldBossPresence.stop();
      }
      if (typeof worldBossBattle !== "undefined" && worldBossBattle && typeof worldBossBattle.close === "function") {
        worldBossBattle.close();
      }
      return { ok: true };
    } catch (err) {
      return { ok: false, reason: String(err && err.message ? err.message : err) };
    }
  },
  finishAndExitArena: async function () {
    const loc = this.getLocalState();
    let synced = false;
    if ((loc.nativeActive || loc.inArena) &&
        typeof localEquipmentSourceCommand === "function" &&
        typeof localEquipmentSourceActive === "function" &&
        localEquipmentSourceActive()) {
      for (let si = 0; si < 2; si++) {
        try {
          await localEquipmentSourceCommand("sync");
          synced = true;
        } catch (_) {}
        if (typeof l !== "undefined" && l && l.town) break;
        if (si === 0) await new Promise((r) => setTimeout(r, 1000));
      }
    }
    this.closeArenaIfEnded();
    try {
      if (document.getElementById("worldBossPanel") && typeof n0 === "function") n0();
    } catch (_) {}
    let exitedTown = false;
    if (typeof l !== "undefined" && l && l.town) {
      const backBtn = document.getElementById("bBack");
      if (backBtn) {
        try { backBtn.click(); exitedTown = true; } catch (_) {}
      }
    }
    return { ok: true, synced, exitedTown };
  }
};

window.__VLM_EXTRAS__ = {
  ready: function () {
    const auth = window.localGameAuth;
    const storage = window.localGameStorage;
    return Boolean(auth && storage && typeof o !== "undefined" && o && o.fac && typeof m0 === "number");
  },
  busy: function () {
    const modal = document.getElementById("modal");
    const storage = window.localGameStorage;
    try {
      return Boolean(
        (typeof localRewardBusy !== "undefined" && localRewardBusy) ||
        (typeof localRewardPending === "function" && localRewardPending()) ||
        (storage && storage.frozen) ||
        (modal && !modal.classList.contains("hidden"))
      );
    } catch (_) {
      return true;
    }
  },
  inCombatInstance: function () {
    try {
      const inVa = Boolean(typeof getVaMeta === "function" ? getVaMeta().inVa : (window.__VLM_GAME_STATE__?.getLive?.()?.inVa));
      const inWb = Boolean(document.querySelector(".world-boss-native-hud") || document.querySelector(".world-boss-world"));
      return Boolean((typeof l !== "undefined" && l && (l.tower || l.dg || l.sat || l.battlefield)) || inVa || inWb);
    } catch (_) {
      return false;
    }
  },
  getRewardInfo: async function () {
    if (!this.ready()) return { ok: false, reason: "not_ready" };
    try {
      if (typeof ka === "function" && typeof oe !== "undefined" && !oe.localLoading &&
          (!oe.wallet || Date.now() - (oe.t || 0) > 60000)) {
        await ka();
      }
    } catch (_) {}
    const w = typeof oe !== "undefined" ? oe.wallet : null;
    if (!w) return { ok: false, reason: "no_wallet" };
    const limHb = (w.dailyLimits && w.dailyLimits.hb) ?? (w.dailyLimit ?? 20);
    const limDhb = (w.dailyLimits && w.dailyLimits.dhb) ?? (w.dailyLimit ?? 20);
    const usedHb = w.dailyUsed ? (w.dailyUsed.hb | 0) : 0;
    const usedDhb = w.dailyUsed ? (w.dailyUsed.dhb | 0) : 0;
    let achReady = 0;
    try {
      if (typeof localClaimableAchievements === "function") achReady = localClaimableAchievements(Q()).length;
    } catch (_) {}
    return {
      ok: true,
      hb: w.hb | 0,
      dhb: w.dhb | 0,
      hbOpenable: (w.hb | 0) > 0 && usedHb < limHb,
      dhbOpenable: (w.dhb | 0) > 0 && usedDhb < limDhb,
      achReady: achReady
    };
  },
  openWallet: async function (kind) {
    if (!this.ready() || this.busy() || this.inCombatInstance()) return { ok: false, reason: "busy" };
    if (typeof l === "undefined" || !l || !l.town) return { ok: false, reason: "need_town" };
    try {
      const r = await localRewardAction("/api/reward-wallet/open", { slot: m0, kind: kind, all: true });
      return { ok: Boolean(r && r.ok !== false) };
    } catch (err) {
      return { ok: false, error: String(err && err.message ? err.message : err) };
    }
  },
  claimAchievements: async function () {
    if (!this.ready() || this.busy() || this.inCombatInstance()) return { ok: false, reason: "busy" };
    if (typeof localTownOnlyEnabled === "function" && localTownOnlyEnabled() && typeof localTownReady === "function" && !localTownReady()) return { ok: false, reason: "need_town" };
    try {
      const r = await localRewardAction("/api/reward-wallet/claim", { slot: m0, mode: "achievement" });
      return { ok: Boolean(r && r.ok !== false) };
    } catch (err) {
      return { ok: false, error: String(err && err.message ? err.message : err) };
    }
  }
};

window.__VLM_CHRISTMAS__ = {
  getContext: function () {
    const auth = window.localGameAuth;
    const storage = window.localGameStorage;
    if (!auth || !auth.user || auth.user.id == null || !storage || typeof o === "undefined" || !o || !o.fac || typeof m0 !== "number") {
      return { ok: false, reason: "not_ready" };
    }
    if (typeof localTradeApi !== "function") {
      return { ok: false, reason: "no_api" };
    }
    const key = "vltk_christmas_pending:" + auth.user.id + ":" + storage.generation;
    const rawPending = localStorage.getItem(key);
    let pendingSlot = null;
    if (rawPending) {
      try {
        const parsed = JSON.parse(rawPending);
        if (parsed && parsed.payload && Number.isInteger(parsed.payload.slot)) {
          pendingSlot = parsed.payload.slot;
        }
      } catch (_) {}
    }
    const modal = document.getElementById("modal");
    const panelOpen = Boolean(document.getElementById("christmasPanel") && modal && !modal.classList.contains("hidden"));
    const rewardBusy = Boolean(
      (typeof localRewardBusy !== "undefined" && localRewardBusy) ||
      (typeof localRewardPending === "function" && localRewardPending()) ||
      storage.frozen
    );
    return {
      ok: true,
      slot: m0,
      accountId: auth.user.id,
      generation: storage.generation,
      pendingKey: key,
      hasPending: Boolean(rawPending),
      pendingSlot: pendingSlot,
      panelOpen: panelOpen,
      rewardBusy: rewardBusy
    };
  },
  fetchState: async function () {
    const ctx = this.getContext();
    if (!ctx.ok) return ctx;
    try {
      const data = await localTradeApi("/api/events/christmas/state");
      if (!data || data.seasonId !== "christmas-2026") {
        return { ok: false, reason: "invalid_state" };
      }
      return { ok: true, state: data, slot: ctx.slot, receivedAt: performance.now() };
    } catch (err) {
      return { ok: false, error: String(err && err.message ? err.message : err) };
    }
  },
  runAction: async function (actionPayload, seasonId, retryPendingOnly) {
    const ctx = this.getContext();
    if (!ctx.ok) return ctx;
    if (ctx.panelOpen) return { ok: false, reason: "panel_open" };
    if (ctx.rewardBusy) return { ok: false, reason: "reward_busy" };
    if (window.__vlmChristmasActionBusy) return { ok: false, reason: "busy" };
    const key = ctx.pendingKey;
    const existingRaw = localStorage.getItem(key);
    let operation = null;
    if (existingRaw) {
      if (!retryPendingOnly) return { ok: false, reason: "pending_exists" };
      try {
        operation = JSON.parse(existingRaw);
      } catch (_) {
        try { localStorage.removeItem(key); } catch (__) {}
        return { ok: false, reason: "pending_corrupt_cleared" };
      }
      if (!operation || operation.url !== "/api/events/christmas/action" || !operation.payload ||
          operation.payload.accountId !== ctx.accountId || operation.payload.generation !== ctx.generation ||
          operation.payload.slot !== ctx.slot || typeof operation.payload.requestId !== "string") {
        try { localStorage.removeItem(key); } catch (__) {}
        return { ok: false, reason: "pending_mismatch_cleared" };
      }
    } else {
      if (retryPendingOnly) return { ok: false, reason: "no_pending" };
      if (!window.crypto || typeof window.crypto.randomUUID !== "function") {
        return { ok: false, reason: "no_uuid" };
      }
      operation = {
        url: "/api/events/christmas/action",
        payload: {
          ...actionPayload,
          slot: ctx.slot,
          accountId: ctx.accountId,
          generation: ctx.generation,
          seasonId: seasonId || "christmas-2026",
          requestId: window.crypto.randomUUID()
        }
      };
      localStorage.setItem(key, JSON.stringify(operation));
    }
    window.__vlmChristmasActionBusy = true;
    let acknowledged = false;
    try {
      const result = await localTradeApi(operation.url, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify(operation.payload)
      });
      if (!result || result.ok !== true || result.action !== operation.payload.action) {
        throw Object.assign(new Error("Máy chủ chưa xác nhận kết quả."), { uncertain: true });
      }
      acknowledged = true;
      if (localStorage.getItem(key) === JSON.stringify(operation)) {
        localStorage.removeItem(key);
      }
      return { ok: true, result: result };
    } catch (err) {
      const isClientReject = Boolean(err && typeof err.status === "number" && err.status >= 400 && err.status < 500);
      if (isClientReject && !acknowledged) {
        try {
          if (localStorage.getItem(key) === JSON.stringify(operation)) {
            localStorage.removeItem(key);
          }
        } catch (_) {}
      }
      return {
        ok: false,
        uncertain: Boolean(!isClientReject || err?.uncertain || acknowledged),
        error: String(err && err.message ? err.message : err)
      };
    } finally {
      window.__vlmChristmasActionBusy = false;
    }
  }
};

window.__VLM_GOLDEN_HARVEST__ = {
  getContext: function () {
    const auth = window.localGameAuth;
    const storage = window.localGameStorage;
    if (!auth || !auth.user || auth.user.id == null || !storage || typeof o === "undefined" || !o || !o.characterId || typeof m0 !== "number") {
      return { ok: false, reason: "not_ready" };
    }
    if (typeof localTradeApi !== "function" || typeof localTradePost !== "function") {
      return { ok: false, reason: "no_api" };
    }
    const modal = document.getElementById("modal");
    const panelOpen = Boolean(document.getElementById("goldenHarvestPanel") && modal && !modal.classList.contains("hidden"));
    const rewardBusy = Boolean(
      (typeof localRewardBusy !== "undefined" && localRewardBusy) ||
      (typeof localRewardPending === "function" && localRewardPending()) ||
      storage.frozen ||
      storage.pending > 0
    );
    return {
      ok: true,
      slot: m0,
      accountId: auth.user.id,
      generation: storage.generation,
      characterId: o.characterId,
      charName: String(o.name || ""),
      knb: Math.max(0, Math.trunc(Number(o.knb) || 0)),
      panelOpen: panelOpen,
      rewardBusy: rewardBusy
    };
  },
  fetchState: async function () {
    const ctx = this.getContext();
    if (!ctx.ok) return ctx;
    try {
      const data = await localTradeApi("/api/events/golden-harvest/state");
      if (!data || typeof data.phase !== "string" || !Number.isSafeInteger(data.serverNow)) {
        return { ok: false, reason: "invalid_state" };
      }
      return { ok: true, state: data, slot: ctx.slot, characterId: ctx.characterId, knb: ctx.knb, receivedAt: Date.now() };
    } catch (err) {
      return { ok: false, error: String(err && err.message ? err.message : err) };
    }
  },
  runAction: async function (action, fields, seasonId) {
    const ctx = this.getContext();
    if (!ctx.ok) return ctx;
    if (ctx.panelOpen) return { ok: false, reason: "panel_open" };
    if (window.__vlmGhActionBusy) return { ok: false, reason: "busy" };
    window.__vlmGhActionBusy = true;
    try {
      const done = await localTradePost("/api/events/golden-harvest/action", {
        seasonId: seasonId,
        accountId: ctx.accountId,
        generation: ctx.generation,
        slot: ctx.slot,
        characterId: ctx.characterId,
        action: action,
        ...(fields || {})
      });
      return { ok: true, state: done && done.state ? done.state : null, result: done && done.result ? done.result : null };
    } catch (err) {
      return { ok: false, error: String(err && err.message ? err.message : err) };
    } finally {
      window.__vlmGhActionBusy = false;
    }
  },
  runSynced: async function (subUrl, fields, seasonId) {
    const ctx = this.getContext();
    if (!ctx.ok) return ctx;
    if (ctx.panelOpen) return { ok: false, reason: "panel_open" };
    if (typeof l === "undefined" || !l || !l.town) return { ok: false, reason: "need_town" };
    if (ctx.rewardBusy || typeof localRewardAction !== "function") return { ok: false, reason: "reward_busy" };
    if (window.__vlmGhActionBusy) return { ok: false, reason: "busy" };
    window.__vlmGhActionBusy = true;
    try {
      localRewardAction.lastError = "";
      const done = await localRewardAction("/api/events/golden-harvest/" + subUrl, {
        seasonId: seasonId,
        slot: ctx.slot,
        characterId: ctx.characterId,
        action: subUrl,
        ...(fields || {})
      });
      if (!done) {
        return { ok: false, error: String(localRewardAction.lastError || "synced_failed") };
      }
      return { ok: true, state: done.state || null, result: done.result || null };
    } catch (err) {
      return { ok: false, error: String(err && err.message ? err.message : err) };
    } finally {
      window.__vlmGhActionBusy = false;
    }
  }
};

window.__VLM_TANG_KIM_COC__ = {
  isInside: function () {
    return Boolean(typeof tangKimCoc !== "undefined" && tangKimCoc && typeof tangKimCoc.inside === "function" && tangKimCoc.inside());
  },
  getContext: function () {
    const auth = window.localGameAuth;
    const storage = window.localGameStorage;
    if (!auth || !auth.user || auth.user.id == null || !storage || typeof o === "undefined" || !o || !o.characterId || typeof m0 !== "number") {
      return { ok: false, reason: "not_ready" };
    }
    if (typeof localTradeApi !== "function") return { ok: false, reason: "no_api" };
    const rewardBusy = Boolean(
      (typeof localRewardBusy !== "undefined" && localRewardBusy) ||
      (typeof localRewardPending === "function" && localRewardPending()) ||
      storage.frozen ||
      storage.pending > 0
    );
    return {
      ok: true,
      slot: m0,
      accountId: auth.user.id,
      generation: storage.generation,
      characterId: o.characterId,
      knb: Math.max(0, Math.trunc(Number(o.knb) || 0)),
      lvl: Math.max(1, Math.trunc(Number(o.lvl) || 1)),
      inside: this.isInside(),
      rewardBusy: rewardBusy
    };
  },
  getStatus: async function () {
    const ctx = this.getContext();
    if (!ctx.ok) return ctx;
    try {
      const res = await localTradeApi("/api/tang-kim-coc/status", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ accountId: ctx.accountId, generation: ctx.generation, slot: ctx.slot })
      });
      if (!res || res.ok !== true) return { ok: false, reason: "status_failed" };
      return { ok: true, status: res, knb: ctx.knb, lvl: ctx.lvl, inside: this.isInside() };
    } catch (err) {
      return { ok: false, error: String(err && err.message ? err.message : err) };
    }
  },
  buy: async function () {
    const ctx = this.getContext();
    if (!ctx.ok) return ctx;
    if (typeof l === "undefined" || !l || !l.town) return { ok: false, reason: "need_town" };
    if (ctx.rewardBusy) return { ok: false, reason: "tx_busy" };
    if (typeof localRewardAction !== "function") return { ok: false, reason: "no_fn" };
    try {
      const r = await localRewardAction("/api/tang-kim-coc/buy", { slot: ctx.slot });
      return { ok: Boolean(r), result: r || null };
    } catch (err) {
      return { ok: false, error: String(err && err.message ? err.message : err) };
    }
  },
  enter: async function () {
    const ctx = this.getContext();
    if (!ctx.ok) return ctx;
    if (ctx.rewardBusy) return { ok: false, reason: "tx_busy" };
    try {
      const reqId = (window.crypto && typeof window.crypto.randomUUID === "function") ? window.crypto.randomUUID() : ("tkc-" + Date.now());
      await localTradeApi("/api/tang-kim-coc/enter", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ accountId: ctx.accountId, generation: ctx.generation, slot: ctx.slot, requestId: reqId })
      });
      if (typeof o !== "undefined" && o) o.autoMap = true;
      const away = (typeof o !== "undefined" && o && (o.mode || "farm") !== "farm") || (typeof l !== "undefined" && l && l.town);
      if (away && typeof On === "function" && typeof Ue === "function") {
        o.mode = "farm";
        await On(Ue(), "Tàng Kim Cốc");
      } else if (typeof localEquipmentSourceCommand === "function") {
        await localEquipmentSourceCommand("sync");
      }
      return { ok: true, inside: this.isInside() };
    } catch (err) {
      return { ok: false, error: String(err && err.message ? err.message : err) };
    }
  },
  leave: async function () {
    const ctx = this.getContext();
    if (!ctx.ok) return ctx;
    try {
      const reqId = (window.crypto && typeof window.crypto.randomUUID === "function") ? window.crypto.randomUUID() : ("tkc-" + Date.now());
      await localTradeApi("/api/tang-kim-coc/leave", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ accountId: ctx.accountId, generation: ctx.generation, slot: ctx.slot, requestId: reqId })
      });
      if (typeof localEquipmentSourceCommand === "function") await localEquipmentSourceCommand("sync");
      return { ok: true, inside: this.isInside() };
    } catch (err) {
      return { ok: false, error: String(err && err.message ? err.message : err) };
    }
  }
};

var __vlmClearU3 = function () {
  if (typeof U3 !== "undefined" && U3 && U3.size) {
    for (const c of U3.values()) {
      if (c && typeof c.width === "number") {
        c.width = 0;
        c.height = 0;
      }
    }
    U3.clear();
  }
  if (typeof Xa !== "undefined" && Xa && typeof Xa.width === "number") { Xa.width = 0; Xa.height = 0; }
  if (typeof Q3 !== "undefined" && Q3 && typeof Q3.width === "number") { Q3.width = 0; Q3.height = 0; }
};

var __vlmPruneMapImages = function () {
  if (typeof of === "undefined" || !of) return 0;
  const keep = new Set();
  const addUrl = (u) => {
    if (!u || typeof u !== "string") return;
    keep.add(u);
    try {
      const parsed = new URL(u, location.href);
      keep.add(parsed.href);
      keep.add(parsed.pathname.replace(/^\/+/, ""));
    } catch (_) {}
  };
  const addAnimKey = (key) => {
    if (!key || typeof E0 === "undefined" || !E0 || !E0.anim) return;
    const anim = E0.anim[key];
    if (!anim) return;
    for (const sp of Object.values(anim)) {
      if (sp && sp.f) addUrl("img/a/" + sp.f);
    }
  };
  try {
    if (typeof l !== "undefined" && l && l.bgImg) {
      addUrl(l.bgImg.currentSrc);
      addUrl(l.bgImg.src);
    }
    if (typeof Jt === "function") {
      const hero = Jt();
      if (hero) {
        if (hero.img) addUrl(hero.img);
        if (hero.anim) addAnimKey(hero.anim);
      }
    }
    if (typeof _1 === "function") {
      const liveEnemies = _1();
      if (Array.isArray(liveEnemies)) {
        for (const e of liveEnemies) {
          if (e && e.anim) addAnimKey(e.anim);
        }
      }
    }
    if (typeof AA === "function" && typeof o !== "undefined" && o && typeof d0 !== "undefined" &&
        typeof l !== "undefined" && l && !l.town && !l.tower && !l.dg && typeof r0 !== "undefined" && r0) {
      const zone = AA(Math.min(o.stage || 1, d0));
      if (zone) {
        const ids = Array.isArray(zone.m) ? zone.m.slice() : [];
        if (zone.boss != null) ids.push(zone.boss);
        for (const id of ids) {
          const mon = r0[id];
          if (mon) {
            if (mon.img) addUrl(mon.img);
            if (mon.anim) addAnimKey(mon.anim);
          }
        }
      }
    }
    if (typeof MapsEngine !== "undefined" && MapsEngine && typeof MapsEngine.getMap === "function") {
      const mapId = (typeof l !== "undefined" && l && l.town && typeof E0 !== "undefined" && E0.town)
        ? E0.town.id
        : (typeof l !== "undefined" && l && l.tower && typeof Hn !== "undefined" && Hn)
          ? Hn.id
          : (typeof Z0 !== "undefined" && Z0 && Z0.key != null) ? Z0.key : null;
      const map = mapId != null ? MapsEngine.getMap(mapId) : null;
      if (map && Array.isArray(map.layers)) {
        for (const layer of map.layers) {
          if (layer && "image" in layer) addUrl(MapsEngine.resolveMapAsset(map.id, layer.image));
          if (layer && layer.type === "world" && Array.isArray(layer.objects)) {
            for (const obj of layer.objects) {
              if (obj && obj.image) addUrl(MapsEngine.resolveMapAsset(map.id, obj.image));
            }
          }
        }
      }
    }
  } catch (_) {}
  let freed = 0;
  for (const k of Object.keys(of)) {
    if (!/(?:^|\/)(?:maps|img\/bg|bg|img\/a)\//i.test(k)) continue;
    const img = of[k];
    if (!img) { delete of[k]; continue; }
    if (typeof l !== "undefined" && l && img === l.bgImg) continue;
    let inKeep = keep.has(k);
    if (!inKeep) {
      try {
        const s = img.currentSrc || img.src || "";
        if (s && (keep.has(s) || keep.has(new URL(s, location.href).pathname.replace(/^\/+/, "")))) {
          inKeep = true;
        }
      } catch (_) {}
    }
    if (inKeep) continue;
    try { img.src = ""; } catch (_) {}
    delete of[k];
    freed++;
  }
  return freed;
};

var __vlmTrimAudioCache = function () {
  if (!window.__VLM_AUDIO_MUTED__) return 0;
  let freed = 0;
  if (typeof c0 !== "undefined" && c0 && c0.buf) {
    for (const k of Object.keys(c0.buf)) { delete c0.buf[k]; freed++; }
    if (c0.loading) {
      for (const k of Object.keys(c0.loading)) delete c0.loading[k];
    }
  }
  return freed;
};

window.__VLM_MEM_TRIM__ = function (force) {
  try {
    const freedMaps = __vlmPruneMapImages();
    if (force || (typeof U3 !== "undefined" && U3 && U3.size > 120)) __vlmClearU3();
    const freedAudio = __vlmTrimAudioCache();
    return {
      freedMaps,
      freedAudio,
      ofKeys: typeof of !== "undefined" && of ? Object.keys(of).length : -1,
      u3Size: typeof U3 !== "undefined" && U3 ? U3.size : -1,
      audioKeys: typeof c0 !== "undefined" && c0 && c0.buf ? Object.keys(c0.buf).length : -1
    };
  } catch (_) {
    return null;
  }
};

var __vlmCaptureScrolls = function (selectors) {
  const saved = [];
  for (const sel of selectors) {
    const el = document.querySelector(sel);
    if (el && el.scrollTop > 0) saved.push([el, el.scrollTop]);
  }
  return saved;
};
var __vlmRestoreScrolls = function (saved) {
  for (const [el, top] of saved) {
    if (el && el.isConnected) el.scrollTop = top;
  }
};
""".trimIndent()

        val tdCombatAnchor = "  l.atkT = Math.max(0, (l.atkT || 0) - A);\n" +
            "  (${'$'}1() && Ah(A),"
        val tdCombatRepl = "  l.atkT = Math.max(0, (l.atkT || 0) - A);\n" +
            "  __vlmTowerKiteStep(A);\n" +
            "  (${'$'}1() && Ah(A),"
        val rDAnchor = "var rD = function () {"

        if (patched.contains(tdCombatAnchor) && patched.contains(rDAnchor)) {
            patched = patched.replace(rDAnchor, towerKiteHelper + "\n" + buffBridgeHelper + "\n" + rDAnchor)
            patched = patched.replace(tdCombatAnchor, tdCombatRepl)
        }
        val nPMountAnchor = "  !l.mounted && !n && (v.moving || l.town) && Ka(!0, !0);"
        val nPMountRepl = "  !l.mounted && !n && (v.moving || l.town) && !__vlmBlockTowerMount() && Ka(!0, !0);"
        if (patched.contains(nPMountAnchor)) {
            patched = patched.replace(nPMountAnchor, nPMountRepl)
        }
        val oDMountAnchor = "  if (a > e.rad + 300 && S3()) Ka(!0, !0);"
        val oDMountRepl = "  if (a > e.rad + 300 && S3() && !__vlmBlockTowerMount()) Ka(!0, !0);"
        if (patched.contains(oDMountAnchor)) {
            patched = patched.replace(oDMountAnchor, oDMountRepl)
        }
        val tdAuthAnchor =
            "  if (!prediction && typeof localEquipmentSourceAuthoritative === \"function\" && localEquipmentSourceAuthoritative()) {\n" +
            "    localEquipmentSourceFrame(A);\n" +
            "    return;\n" +
            "  }"
        val tdAuthRepl =
            "  if (!prediction && typeof localEquipmentSourceAuthoritative === \"function\" && localEquipmentSourceAuthoritative()) {\n" +
            "    if (typeof __vlmTowerKiteStep === \"function\") __vlmTowerKiteStep(A);\n" +
            "    localEquipmentSourceFrame(A);\n" +
            "    return;\n" +
            "  }"
        if (patched.contains(tdAuthAnchor)) {
            patched = patched.replace(tdAuthAnchor, tdAuthRepl)
        }

        val dprAnchor = "  const requested = Math.min(2, window.devicePixelRatio || 1) * ${'$'}8();"
        val dprRepl = "  const requested = Math.min(window.__VLM_DPR_CAP__ || 1.25, window.devicePixelRatio || 1) * ${'$'}8();"
        if (patched.contains(dprAnchor)) {
            patched = patched.replace(dprAnchor, dprRepl)
        }

        val drawFnAnchor = "var D_ = function (A) {"
        val drawFnRepl = "var D_ = function (A) {\n  if (window.__VLM_SKIP_DRAW__) return;"
        if (patched.contains(drawFnAnchor)) {
            patched = patched.replace(drawFnAnchor, drawFnRepl)
        }

        val u3ClearAnchor = "    U3.size > 600 && U3.clear(),"
        val u3ClearRepl = "    U3.size > 160 && __vlmClearU3(),"
        if (patched.contains(u3ClearAnchor)) {
            patched = patched.replace(u3ClearAnchor, u3ClearRepl)
        }

        val renderMapKeyAnchor = "    if (renderMapKey !== Z0.key) { renderImages.clear(); renderMapKey = Z0.key; }"
        val renderMapKeyRepl = "    if (renderMapKey !== Z0.key) { renderImages.clear(); if (typeof __vlmPruneMapImages === \"function\") __vlmPruneMapImages(); if (typeof __vlmClearU3 === \"function\") __vlmClearU3(); renderMapKey = Z0.key; }"
        if (patched.contains(renderMapKeyAnchor)) {
            patched = patched.replace(renderMapKeyAnchor, renderMapKeyRepl)
        }

        val z8HeadAnchor = "var z8 = function (A) {\n  c0.buf[A] ||"
        val z8HeadRepl = "var z8 = function (A) {\n  if (window.__VLM_AUDIO_MUTED__) return;\n  c0.buf[A] ||"
        if (patched.contains(z8HeadAnchor)) {
            patched = patched.replace(z8HeadAnchor, z8HeadRepl)
        }

        val sourceLootAnchor =
            "  if (result.equipmentIds.length) {\n" +
            "    localEquipmentRun(\"source-loot\", async () => {\n" +
            "      await localEquipmentAutoEquip();\n" +
            "      await localEquipmentLoot(true, false, true);\n" +
            "      await localEquipmentAutoFuse(true);\n" +
            "      await localEquipmentAutoStable();\n" +
            "      await localEquipmentAutoJunk();\n" +
            "    });\n" +
            "  }"
        val sourceLootRepl =
            "  if (result.equipmentIds.length) {\n" +
            "    localEquipmentRun(\"source-loot\", async () => {\n" +
            "      window.__vlmBgLootDepth = (window.__vlmBgLootDepth || 0) + 1;\n" +
            "      try {\n" +
            "        await localEquipmentAutoEquip();\n" +
            "        await localEquipmentLoot(true, false, true);\n" +
            "        await localEquipmentAutoFuse(true);\n" +
            "        await localEquipmentAutoStable();\n" +
            "        await localEquipmentAutoJunk();\n" +
            "      } finally {\n" +
            "        window.__vlmBgLootDepth = Math.max(0, (window.__vlmBgLootDepth || 1) - 1);\n" +
            "      }\n" +
            "    });\n" +
            "  }"
        if (patched.contains(sourceLootAnchor)) {
            patched = patched.replace(sourceLootAnchor, sourceLootRepl)
        }

        val anAnchor =
            "var An = function () {\n" +
            "  renderLootInventory();\n" +
            "};"
        val anRepl =
            "var An = function () {\n" +
            "  const __s = typeof __vlmCaptureScrolls === \"function\" ? __vlmCaptureScrolls([\"#panel\", \"#u2bagw\", \"#t-inv\"]) : [];\n" +
            "  renderLootInventory();\n" +
            "  if (typeof __vlmRestoreScrolls === \"function\") __vlmRestoreScrolls(__s);\n" +
            "};"
        if (patched.contains(anAnchor)) {
            patched = patched.replace(anAnchor, anRepl)
        }

        val vAnchor =
            "var V = function () {\n" +
            "  (typeof cg == \"function\" && cg(),\n" +
            "    o.fac &&\n" +
            "      (l.dirty && D0(),\n" +
            "      { log: yv, char: Bs, skill: Zn, inv: An, forge: ll, quest: m2, more: Ao }[PA](),\n" +
            "      PA !== \"inv\" && typeof dn == \"function\" && dn() && ((R = !1), An()),\n" +
            "      qA(),\n" +
            "      _s()));\n" +
            "};"
        val vRepl =
            "var V = function () {\n" +
            "  typeof cg == \"function\" && cg();\n" +
            "  if (!o.fac) return;\n" +
            "  l.dirty && D0();\n" +
            "  const __bgLoot = (window.__vlmBgLootDepth || 0) > 0;\n" +
            "  if (__bgLoot && PA !== \"inv\" && PA !== \"char\") {\n" +
            "    if (typeof dn == \"function\" && dn()) R = !0;\n" +
            "  } else {\n" +
            "    const __s = typeof __vlmCaptureScrolls === \"function\" ? __vlmCaptureScrolls([\"#panel\", \"#t-\" + PA, \"#u2bagw\"]) : [];\n" +
            "    ({ log: yv, char: Bs, skill: Zn, inv: An, forge: ll, quest: m2, more: Ao }[PA]());\n" +
            "    PA !== \"inv\" && typeof dn == \"function\" && dn() && ((R = !1), An());\n" +
            "    if (typeof __vlmRestoreScrolls === \"function\") __vlmRestoreScrolls(__s);\n" +
            "  }\n" +
            "  qA();\n" +
            "  _s();\n" +
            "};"
        if (patched.contains(vAnchor)) {
            patched = patched.replace(vAnchor, vRepl)
        }

        val pInvAnchor = "R && (PA === \"inv\" || (typeof dn == \"function\" && dn())) && An());"
        val pInvRepl = "R && (PA === \"inv\" || (typeof dn == \"function\" && dn())) && (performance.now() - (window.__vlmLastAnAt || 0) >= 350) && ((window.__vlmLastAnAt = performance.now()), An()));"
        if (patched.contains(pInvAnchor)) {
            patched = patched.replace(pInvAnchor, pInvRepl)
        }

        val tradeApiRegex = Regex(
            """var localTradeApi = async function \(url, options\) \{[\s\S]*?throw new Error\("Không thể kết nối máy chủ\."\);\n\};"""
        )
        val tradeApiRepl =
            "var localTradeApi = async function (url, options) {\n" +
            "  const isPost = Boolean(options && options.method === \"POST\");\n" +
            "  const retryablePost = isPost && (typeof url === \"string\") && (\n" +
            "    url.indexOf(\"/api/equipment/sources\") === 0 || url.indexOf(\"/api/storage\") === 0 ||\n" +
            "    (options && typeof options.body === \"string\" && options.body.indexOf(\"\\\"requestId\\\"\") >= 0)\n" +
            "  );\n" +
            "  const attempts = isPost ? (retryablePost ? 4 : 1) : 4;\n" +
            "  for (let attempt = 0; attempt < attempts; attempt++) {\n" +
            "    let response;\n" +
            "    try {\n" +
            "      response = await fetch(url, {\n" +
            "        cache: \"no-store\",\n" +
            "        credentials: \"same-origin\",\n" +
            "        signal: AbortSignal.timeout(isPost ? 15000 : 12000),\n" +
            "        ...options,\n" +
            "      });\n" +
            "    } catch (error) {\n" +
            "      if (attempt + 1 < attempts) {\n" +
            "        await new Promise((r) => setTimeout(r, 900 * (attempt + 1)));\n" +
            "        continue;\n" +
            "      }\n" +
            "      const message = error && error.name === \"TimeoutError\" ? \"Máy chủ phản hồi quá chậm\" : String(error && error.message || error);\n" +
            "      throw Object.assign(new Error(message), { uncertain: isPost });\n" +
            "    }\n" +
            "    if ([502, 503, 504].includes(response.status) && attempt + 1 < attempts && (!isPost || retryablePost)) {\n" +
            "      await new Promise((r) => setTimeout(r, 900 * (attempt + 1)));\n" +
            "      continue;\n" +
            "    }\n" +
            "    let result;\n" +
            "    try {\n" +
            "      result = await response.json();\n" +
            "    } catch {\n" +
            "      if (attempt + 1 < attempts && (!isPost || retryablePost)) {\n" +
            "        await new Promise((r) => setTimeout(r, 900 * (attempt + 1)));\n" +
            "        continue;\n" +
            "      }\n" +
            "      throw Object.assign(new Error(\"Phản hồi máy chủ không hợp lệ.\"), { uncertain: isPost });\n" +
            "    }\n" +
            "    if (!response.ok)\n" +
            "      throw Object.assign(new Error(result.error || `HTTP ${'$'}{response.status}`),\n" +
            "        { uncertain: response.status >= 500, status: response.status });\n" +
            "    return result;\n" +
            "  }\n" +
            "  throw new Error(\"Không thể kết nối máy chủ.\");\n" +
            "};"
        val tradeApiMatch = tradeApiRegex.find(patched)
        if (tradeApiMatch != null) {
            patched = patched.replaceRange(tradeApiMatch.range, tradeApiRepl)
        }

        val flushBeforeSaveAnchor = "    if (!retry && !creating && (!sourceSync || localStorage.getItem(y8()) !== bn(character))) ${'$'}();"
        val flushFallbackAnchor = "    if (!retry && !sourceBatchId) await storage.flush();"
        val flushJobsWait =
            "    if (!combatIndependent && typeof localEquipmentJobs !== \"undefined\" && localEquipmentJobs && localEquipmentJobs.size > 0) {\n" +
            "      try { await Promise.allSettled(Array.from(localEquipmentJobs.values())); } catch (_) {}\n" +
            "    }\n"
        if (patched.contains(flushBeforeSaveAnchor)) {
            patched = patched.replace(flushBeforeSaveAnchor, flushJobsWait + flushBeforeSaveAnchor)
        } else if (patched.contains(flushFallbackAnchor)) {
            patched = patched.replace(flushFallbackAnchor, flushJobsWait + flushFallbackAnchor)
        }

        val sharedGoldSellAnchor =
            "var lootSharedGoldSellable = item =>\n" +
            "  WA().autoSellSharedGold === true && autoLootEquipment(item) && !lootAlwaysProtected(item) &&\n" +
            "  autoLootCommonGold(item) && [32,33,35,36,37,38].includes(item.set.grp);"
        val sharedGoldSellRepl =
            "var __vlmShouldKeepGoldSetPiece = function (item) {\n" +
            "  try {\n" +
            "    const keys = window.__VLM_PROTECT_GOLD_SET_KEYS__;\n" +
            "    if (!Array.isArray(keys) || !keys.length) return false;\n" +
            "    if (typeof goldSetOf !== \"function\" || typeof goldSetRefusal !== \"function\") return false;\n" +
            "    const set = goldSetOf(item);\n" +
            "    if (!set || !keys.includes(set.key)) return false;\n" +
            "    if (item.lock || (Number(item.enh) || 0) > 0) return false;\n" +
            "    const rej = window.__VLM_GOLD_SET_REJECTED__;\n" +
            "    const eid = String(item.equipmentId || item.uid || \"\");\n" +
            "    if (rej && eid && rej.has(eid)) return false;\n" +
            "    const inv = Array.isArray(o && o.inv) ? o.inv : [];\n" +
            "    const validCopies = inv.filter(x => x && goldSetOf(x) === set && x.n === item.n && !goldSetRefusal(x) && !(rej && rej.has(String(x.equipmentId || x.uid || \"\"))));\n" +
            "    if (!inv.includes(item)) return validCopies.length === 0;\n" +
            "    return validCopies.length > 0 && validCopies[0] === item;\n" +
            "  } catch { return false; }\n" +
            "};\n" +
            "var lootSharedGoldSellable = item =>\n" +
            "  WA().autoSellSharedGold === true && autoLootEquipment(item) && !lootAlwaysProtected(item) &&\n" +
            "  autoLootCommonGold(item) && [32,33,35,36,37,38].includes(item.set.grp) && !__vlmShouldKeepGoldSetPiece(item);"
        if (patched.contains(sharedGoldSellAnchor)) {
            patched = patched.replace(sharedGoldSellAnchor, sharedGoldSellRepl)
        }

        val towerCapAnchor = "var towerDailyCapNotice = function (outcome) {"
        val towerCapRepl =
            "var towerDailyCapNotice = function (outcome) {\n" +
            "  try {\n" +
            "    const __msgs = outcome && Array.isArray(outcome.messages) ? outcome.messages : [];\n" +
            "    const __capMsg = __msgs.find(function (msg) { return String(msg || \"\").indexOf(\"đã nhận thưởng lần đầu đủ\") >= 0; });\n" +
            "    const __easeDoneMsg = __msgs.find(function (msg) { return String(msg || \"\").indexOf(\"🎫 Đã leo hết\") >= 0; });\n" +
            "    const __day = new Date(Date.now() + 7 * 3600000).toISOString().slice(0, 10);\n" +
            "    const __cid = String((typeof o !== \"undefined\" && o && (o.characterId || o.name)) || \"default\");\n" +
            "    if (__capMsg) {\n" +
            "      const __m = String(__capMsg).match(/đã nhận thưởng lần đầu đủ\\s*([\\d.,]+)/i);\n" +
            "      const __parsedCap = __m ? Number(__m[1].replace(/[.,]/g, \"\")) : 0;\n" +
            "      const __rec = { cid: __cid, count: (__parsedCap > 0 ? __parsedCap : 500), day: __day, at: Date.now() };\n" +
            "      window.__VLM_TOWER_DAILY_CAPPED__ = __rec;\n" +
            "      localStorage.setItem(\"vlm_tower_srv_cap_v1_\" + __cid, JSON.stringify(__rec));\n" +
            "    }\n" +
            "    if (__easeDoneMsg) {\n" +
            "      window.__VLM_TOWER_EASE_DONE__ = { cid: __cid, day: __day, at: Date.now() };\n" +
            "    }\n" +
            "    for (const __rawMsg of __msgs) {\n" +
            "      const __plain = String(__rawMsg || \"\").replace(/<[^>]+>/g, \" \").replace(/\\s+/g, \" \").trim();\n" +
            "      if (__plain.indexOf(\"Mảnh \") < 0 || /không nhận mảnh/i.test(__plain)) continue;\n" +
            "      const __sm = __plain.match(/(Mảnh\\s+[^(\\n,•·]+?)(?:\\s*\\(\\d+\\/\\d+\\)|\\s*${'$'})/i);\n" +
            "      if (__sm && __sm[1]) {\n" +
            "        const __sName = __sm[1].trim();\n" +
            "        const __sKey = \"vlm_daily_shards_v1_\" + __cid;\n" +
            "        let __list = [];\n" +
            "        try {\n" +
            "          const __old = JSON.parse(localStorage.getItem(__sKey) || \"null\");\n" +
            "          if (__old && __old.day === __day && Array.isArray(__old.items)) __list = __old.items;\n" +
            "        } catch {}\n" +
            "        const __seq = Number(outcome && outcome.sequence) || 0;\n" +
            "        const __dup = __list.some(function (it) {\n" +
            "          return (__seq > 0 && it.seq === __seq && it.name === __sName) || (it.name === __sName && Math.abs(Date.now() - (it.at || 0)) < 3000);\n" +
            "        });\n" +
            "        if (!__dup) {\n" +
            "          __list.push({ name: __sName, count: 1, note: \"Rơi Tháp\", seq: __seq, at: Date.now() });\n" +
            "          localStorage.setItem(__sKey, JSON.stringify({ day: __day, items: __list.slice(-200) }));\n" +
            "        }\n" +
            "      }\n" +
            "    }\n" +
            "  } catch {}"
        if (patched.contains(towerCapAnchor)) {
            patched = patched.replace(towerCapAnchor, towerCapRepl)
        }

        val wbTowerGuard =
            "if ((typeof worldBossNativeClient !== \"undefined\" && worldBossNativeClient && typeof worldBossNativeClient.active === \"function\" && worldBossNativeClient.active()) ||\n" +
            "    document.querySelector(\".world-boss-native-hud\") || document.querySelector(\".world-boss-world\") ||\n" +
            "    (typeof vuotAi !== \"undefined\" && vuotAi && typeof vuotAi.room === \"function\" && (function(){ var r = vuotAi.room(); return r && r.phase === \"active\"; })())) return;\n"
        val phAnchor = "var ph = function (A) {\n  if (\n    !(o.mode !== \"tower\" || !o.fac || l.tower || l.dg || l.deadT > 0 || l.sat) &&"
        if (patched.contains(phAnchor)) {
            patched = patched.replace(phAnchor, "var ph = function (A) {\n  " + wbTowerGuard + "  if (\n    !(o.mode !== \"tower\" || !o.fac || l.tower || l.dg || l.deadT > 0 || l.sat) &&")
        }
        val a2Anchor = "A2 = function () {\n  if (l.dg) {"
        if (patched.contains(a2Anchor)) {
            patched = patched.replace(a2Anchor, "A2 = function () {\n  " + wbTowerGuard + "  if (l.dg) {")
        }

        val vaAssistJs = """
(function(){
  if (window.__VLM_VA_ASSIST_INSTALLED__) return;
  window.__VLM_VA_ASSIST_INSTALLED__ = true;
  var VA_ORIG_KEY = "__vlm_va_orig_v1";
  var SK_1X = new Set([10,29,34,45,63,65,80,85,99,102,119,122,135,145,153,155,169]);
  var SK_3X = new Set([31,35,37,47,50,54,64,68,82,105,113,138,139,140,158,164,172,272,317,385]);
  var SK_150 = new Set([1055,1056,1057,1058,1059,1060,1061,1062,1063,1065,1066,1067,1069,1070,1071,1073,1074,1075,1076,1078,1079,1080,1081]);
  window.__VLM_DAILY_REPORT__ = {
    _cache: null,
    _cacheAt: 0,
    _cacheKey: "",
    _busy: null,
    _fetchHistoryToday: async function (slot, kind, vnStartMs, vnEndMs) {
      const fn = typeof localTradeApi === "function" ? localTradeApi : null;
      if (!fn) return [];
      const out = [];
      let before = null;
      for (let page = 0; page < 8; page++) {
        const qs = new URLSearchParams({ slot: String(slot), kind: String(kind) });
        if (before !== null && before !== undefined && String(before) !== "") qs.set("before", String(before));
        let data = null;
        try { data = await fn("/api/trading/history?" + qs.toString()); } catch { break; }
        const entries = data && Array.isArray(data.entries) ? data.entries : [];
        if (!entries.length) break;
        let hitOld = false;
        for (const e of entries) {
          const ts = Number(e && e.createdAt) || 0;
          if (ts >= vnStartMs && ts < vnEndMs) out.push(e);
          else if (ts > 0 && ts < vnStartMs) hitOld = true;
        }
        if (hitOld || data.nextBefore === null || data.nextBefore === undefined || data.nextBefore === before) break;
        before = data.nextBefore;
      }
      return out;
    },
    _wbSlotFromMs: function (tsMs) {
      const h = new Date(Number(tsMs) + 7 * 3600000).getUTCHours();
      if (h >= 11 && h <= 15) return "12h";
      if (h === 19 || h === 20) return "20h";
      if (h >= 21 || h <= 1) return "22h";
      return h + "h";
    },
    fetch: async function (force) {
      const hasAuth = Boolean(window.localGameAuth && window.localGameStorage && typeof o !== "undefined" && o && o.characterId);
      const slot = typeof m0 === "number" ? m0 : (window.localGameSlot | 0);
      const cid = String((typeof o !== "undefined" && o && (o.characterId || o.name)) || "default");
      const vnDate = new Date(Date.now() + 7 * 3600000).toISOString().slice(0, 10);
      const vnStartMs = Date.parse(vnDate + "T00:00:00+07:00");
      const vnEndMs = vnStartMs + 86400000;
      const key = cid + ":" + vnDate;
      if (!force && this._cache && this._cacheKey === key && (Date.now() - this._cacheAt) < 60000) return this._cache;
      if (this._busy && this._cacheKey === key && !force) return this._busy;
      this._cacheKey = key;
      const self = this;
      const work = (async () => {
        const spentMap = Object.create(null), earnedMap = Object.create(null), shardMap = Object.create(null), wbMap = Object.create(null);
        let spentTotal = 0, earnedTotal = 0;
        const addShard = (name, count, note) => {
          const cleanName = String(name || "").trim(); if (!cleanName) return;
          const cleanNote = String(note || "Khác").trim();
          const cnt = Math.max(1, Math.floor(Number(count) || 1));
          const sk = cleanName + "||" + cleanNote;
          if (!shardMap[sk]) shardMap[sk] = { name: cleanName, count: 0, note: cleanNote };
          shardMap[sk].count += cnt;
        };
        const putWb = (slotLbl, rank, damage, source, at) => {
          if (!slotLbl) return;
          const prev = wbMap[slotLbl];
          const rNum = Math.max(0, Math.floor(Number(rank) || 0)), dNum = Math.max(0, Math.floor(Number(damage) || 0));
          if (!prev || (rNum > 0 && (!prev.rank || prev.rank <= 0)) || (rNum > 0 && rNum === prev.rank && dNum > prev.damage)) {
            wbMap[slotLbl] = { rank: rNum, damage: dNum, source: String(source || ""), at: Number(at) || Date.now() };
          }
        };
        try {
          const rawS = localStorage.getItem("vlm_daily_shards_v1_" + cid);
          if (rawS) { const p = JSON.parse(rawS); if (p && p.day === vnDate && Array.isArray(p.items)) for (const it of p.items) if (it && it.name) addShard(it.name, it.count || 1, it.note || "Rơi Tháp"); }
        } catch {}
        try {
          const rawW = localStorage.getItem("vlm_daily_wb_v1_" + cid);
          if (rawW) { const p = JSON.parse(rawW); if (p && p.day === vnDate && p.slots && typeof p.slots === "object") for (const k of Object.keys(p.slots)) { const v = p.slots[k]; if (v && Number(v.rank) > 0) putWb(k, v.rank, v.damage, v.source || "live", v.at); } }
        } catch {}
        let kimEntries = [], mailEntries = [], teStatus = null, wbStatus = null, vaState = null;
        if (hasAuth) {
          const res = await Promise.allSettled([
            self._fetchHistoryToday(slot, "kim", vnStartMs, vnEndMs),
            self._fetchHistoryToday(slot, "mail", vnStartMs, vnEndMs),
            (typeof towerEase !== "undefined" && towerEase && typeof towerEase.load === "function") ? towerEase.load(Boolean(force)) : Promise.resolve(null),
            (typeof localTradeApi === "function") ? localTradeApi("/api/world-boss/native/status?" + new URLSearchParams({ slot: String(slot), characterId: String(o.characterId) })) : Promise.resolve(null),
            (typeof localTradeApi === "function") ? localTradeApi("/api/vuot-ai/state?" + new URLSearchParams({ slot: String(slot) })) : Promise.resolve(null)
          ]);
          if (res[0].status === "fulfilled" && Array.isArray(res[0].value)) kimEntries = res[0].value;
          if (res[1].status === "fulfilled" && Array.isArray(res[1].value)) mailEntries = res[1].value;
          if (res[2].status === "fulfilled") teStatus = res[2].value;
          if (res[3].status === "fulfilled") wbStatus = res[3].value;
          if (res[4].status === "fulfilled") vaState = res[4].value;
        }
        for (const e of kimEntries) {
          const delta = Number(e && e.delta) || 0; if (!delta) continue;
          const src = String((e && e.source) || "Khác").trim() || "Khác";
          if (delta < 0) { const a = Math.abs(delta); spentTotal += a; spentMap[src] = (spentMap[src] || 0) + a; }
          else { earnedTotal += delta; earnedMap[src] = (earnedMap[src] || 0) + delta; }
        }
        for (const m of mailEntries) {
          if (!m || (m.direction && m.direction !== "received")) continue;
          const fromName = String(m.fromName || "").trim(), note = String(m.note || "").trim(), metaTxt = fromName + " " + note;
          let shardNote = "Thư từ " + (fromName || "Người chơi");
          if (/boss\s*(thế giới|hoàng kim|tg|hk)/i.test(metaTxt)) shardNote = "Thư Boss HK";
          else if (/tháp|thông thiên/i.test(metaTxt)) shardNote = "Thư Tháp";
          else if (/hệ thống|sự kiện|event|vượt ải|hái quả|giáng sinh|gm|chợ|thưởng/i.test(metaTxt)) shardNote = "Thư " + (fromName || "Hệ thống");
          for (const it of (Array.isArray(m.items) ? m.items : [])) {
            if (!it) continue; const iName = String(it.name || "").trim();
            if ((it.kind === "shard" || /^Mảnh\s+/i.test(iName)) && iName) addShard(iName, Math.max(1, Math.floor(Number(it.count || it.qty || it.amount || 1) || 1)), shardNote);
          }
          if (/boss\s*(thế giới|hoàng kim|tg|hk)|săn boss/i.test(metaTxt)) {
            const rm = metaTxt.match(/(?:hạng|top)\s*#?\s*(\d+)/i);
            putWb(self._wbSlotFromMs(Number(m.createdAt) || Date.now()), rm ? Math.max(0, Number(rm[1]) || 0) : 0, 0, "mail", m.createdAt);
          }
        }
        if (wbStatus && wbStatus.me && Number.isSafeInteger(wbStatus.me.rank) && wbStatus.me.rank > 0) {
          const bStart = Number((wbStatus.boss && wbStatus.boss.startsAt) || (wbStatus.schedule && wbStatus.schedule.startsAt)) || 0;
          if (bStart >= vnStartMs && bStart < vnEndMs) {
            putWb(self._wbSlotFromMs(bStart), wbStatus.me.rank, wbStatus.me.damage || 0, "live", bStart);
            try { localStorage.setItem("vlm_daily_wb_v1_" + cid, JSON.stringify({ day: vnDate, slots: wbMap })); } catch {}
          }
        }
        const best = Math.max(0, Number((typeof o !== "undefined" && o && o.stat && o.stat.towerBest) || (typeof Q === "function" && Q()?.stat?.towerBest) || 0) || 0);
        let towerToday = 0, towerLimit = 500;
        if (teStatus && Number.isSafeInteger(teStatus.paidToday) && Number.isSafeInteger(teStatus.paidLimit)) {
          if (typeof window.__VLM_SAVE_TOWER_PAID__ === "function") window.__VLM_SAVE_TOWER_PAID__(teStatus.paidToday, teStatus.paidLimit, best);
          towerToday = Math.max(0, teStatus.paidToday); towerLimit = teStatus.paidLimit > 0 ? teStatus.paidLimit : 500;
        } else if (window.__VLM_TOWER_PAID__ && window.__VLM_TOWER_PAID__.day === vnDate && window.__VLM_TOWER_PAID__.cid === cid) {
          const tp = window.__VLM_TOWER_PAID__; const anchor = tp.capBest > 0 ? tp.capBest : (tp.baseBest > 0 ? tp.baseBest : best);
          towerToday = Math.max(0, (Number(tp.paidToday) || 0) + Math.max(0, best - anchor)); towerLimit = Number(tp.paidLimit) > 0 ? Number(tp.paidLimit) : 500;
        }
        const spentItems = Object.keys(spentMap).map((k) => ({ source: k, amount: spentMap[k] })).sort((a, b) => b.amount - a.amount);
        const earnedItems = Object.keys(earnedMap).map((k) => ({ source: k, amount: earnedMap[k] })).sort((a, b) => b.amount - a.amount);
        const shardItems = Object.keys(shardMap).map((k) => shardMap[k]).sort((a, b) => b.count - a.count || a.name.localeCompare(b.name));
        const shardTotal = shardItems.reduce((s, it) => s + (Number(it.count) || 0), 0);
        const vaRunsObj = (vaState && vaState.runs)
          ? {
              free: Math.max(0, Number(vaState.runs.free) || 0),
              freeLimit: Math.max(0, Number(vaState.runs.freeLimit ?? 2) || 2),
              paid: Math.max(0, Number(vaState.runs.paid) || 0),
              paidLimit: Math.max(0, Number(vaState.runs.paidLimit ?? 2) || 2),
              paidKim: Math.max(0, Number(vaState.runs.paidKim ?? 100) || 100),
              vnDate
            }
          : (window.__VLM_VA_RUNS__ && window.__VLM_VA_RUNS__.vnDate === vnDate ? window.__VLM_VA_RUNS__ : null);
        if (vaRunsObj) window.__VLM_VA_RUNS__ = vaRunsObj;
        const out = { ok: true, vnDate, charName: String((typeof o !== "undefined" && o && o.name) || ""), knbNow: Math.max(0, Number((typeof o !== "undefined" && o && o.knb) || 0) || 0), knbSpent: { total: spentTotal, items: spentItems }, knbEarned: { total: earnedTotal, items: earnedItems }, tower: { today: towerToday, limit: towerLimit, best }, shards: { total: shardTotal, items: shardItems }, worldBoss: wbMap, vaRuns: vaRunsObj, fetchedAt: Date.now() };
        self._cache = out; self._cacheAt = Date.now(); return out;
      })();
      this._busy = work;
      try { return await work; } finally { if (self._busy === work) self._busy = null; }
    }
  };
  window.__VLM_SAVE_TOWER_PAID__ = function (paidToday, paidLimit, bestNow) {
    try {
      if (!Number.isSafeInteger(paidToday) || paidToday < 0) return null;
      const __lim = (Number.isSafeInteger(paidLimit) && paidLimit > 0) ? paidLimit : 0;
      const __day = new Date(Date.now() + 7 * 3600000).toISOString().slice(0, 10);
      const __cid = String((typeof o !== "undefined" && o && (o.characterId || o.name)) || "default");
      const __best = Math.max(0, Number(bestNow) || 0);
      const __prev = window.__VLM_TOWER_PAID__;
      const __same = Boolean(__prev && __prev.day === __day && __prev.cid === __cid);
      const __spent = Boolean(__lim > 0 && paidToday >= __lim);
      const __capBest = __spent ? ((__same && __prev.capBest > 0) ? Math.min(__prev.capBest, __best) : __best) : 0;
      const __rec = { cid: __cid, day: __day, paidToday: paidToday, paidLimit: __lim, baseBest: __best, capBest: __capBest, at: Date.now() };
      window.__VLM_TOWER_PAID__ = __rec;
      localStorage.setItem("vlm_tower_paid_v1_" + __cid, JSON.stringify(__rec));
      if (__spent) {
        const __capRec = { cid: __cid, count: __lim, day: __day, at: Date.now() };
        window.__VLM_TOWER_DAILY_CAPPED__ = __capRec;
        localStorage.setItem("vlm_tower_srv_cap_v1_" + __cid, JSON.stringify(__capRec));
      } else if (__lim > 0 && paidToday >= 0 && paidToday < __lim) {
        if (window.__VLM_TOWER_DAILY_CAPPED__ && (!window.__VLM_TOWER_DAILY_CAPPED__.cid || window.__VLM_TOWER_DAILY_CAPPED__.cid === __cid)) {
          window.__VLM_TOWER_DAILY_CAPPED__ = null;
        }
        try { localStorage.removeItem("vlm_tower_srv_cap_v1_" + __cid); } catch {}
      }
      return __rec;
    } catch { return null; }
  };
  window.__VLM_SYNC_TOWER_PAID__ = function (force) {
    try {
      if (window.__VLM_TOWER_PAID_BUSY__) return;
      if (!(window.localGameAuth && window.localGameStorage && typeof o !== "undefined" && o && o.characterId &&
            typeof towerEase !== "undefined" && towerEase && typeof towerEase.load === "function")) return;
      const __now = Date.now();
      const __day = new Date(__now + 7 * 3600000).toISOString().slice(0, 10);
      const __cid = String((typeof o !== "undefined" && o && (o.characterId || o.name)) || "default");
      const __inTower = Boolean(typeof l !== "undefined" && l && l.tower);
      const __best = Math.max(0, Number((o.stat && o.stat.towerBest) || (typeof Q === "function" && Q()?.stat?.towerBest) || 0) || 0);
      const __cur = window.__VLM_TOWER_PAID__;
      const __freshSame = Boolean(__cur && __cur.day === __day && __cur.cid === __cid);
      if (!force) {
        if (__now - (window.__VLM_TOWER_PAID_TRY_AT__ || 0) < 32000) return;
        if (__freshSame) {
          const __maxAge = __inTower ? 60000 : 180000;
          const __stepDelta = Math.abs(__best - (Number(__cur.baseBest) || 0));
          if ((__now - (Number(__cur.at) || 0) < __maxAge) && (!__inTower || __stepDelta < 5)) return;
        }
      }
      window.__VLM_TOWER_PAID_BUSY__ = true;
      window.__VLM_TOWER_PAID_TRY_AT__ = __now;
      Promise.resolve(towerEase.load(Boolean(force))).then(function (s) {
        if (s && Number.isSafeInteger(s.paidToday) && Number.isSafeInteger(s.paidLimit)) {
          const __bestAfter = Math.max(0, Number((typeof o !== "undefined" && o && o.stat && o.stat.towerBest) || (typeof Q === "function" && Q()?.stat?.towerBest) || 0) || 0);
          window.__VLM_SAVE_TOWER_PAID__(s.paidToday, s.paidLimit, __bestAfter);
        }
      }).catch(function () {}).finally(function () {
        window.__VLM_TOWER_PAID_BUSY__ = false;
      });
    } catch {}
  };
  window.__VLM_TOWER_EASE__ = {
    ready: function () {
      return Boolean(
        window.localGameAuth && window.localGameStorage &&
        typeof o !== "undefined" && o && o.characterId &&
        typeof towerEase !== "undefined" && towerEase && typeof towerEase.load === "function"
      );
    },
    _busy: function () {
      return Boolean(
        (typeof localRewardBusy !== "undefined" && localRewardBusy) ||
        (typeof localRewardPending === "function" && localRewardPending()) ||
        (window.localGameStorage && window.localGameStorage.frozen)
      );
    },
    getStatus: async function (force) {
      if (!this.ready()) return { ok: false, reason: "not_ready" };
      try {
        const s = await towerEase.load(Boolean(force));
        if (!s) return { ok: false, reason: "no_status" };
        const best = Math.max(0, Number((typeof o !== "undefined" && o && o.stat && o.stat.towerBest) || (typeof Q === "function" && Q()?.stat?.towerBest) || 0) || 0);
        const paidToday = Number.isSafeInteger(s.paidToday) ? s.paidToday : null;
        const paidLimit = Number.isSafeInteger(s.paidLimit) ? s.paidLimit : null;
        const paidSpent = Boolean(paidLimit !== null && paidLimit > 0 && paidToday !== null && paidToday >= paidLimit);
        if (paidToday !== null && paidLimit !== null && typeof window.__VLM_SAVE_TOWER_PAID__ === "function") {
          window.__VLM_SAVE_TOWER_PAID__(paidToday, paidLimit, best);
        } else if (paidSpent) {
          try {
            const __day = new Date(Date.now() + 7 * 3600000).toISOString().slice(0, 10);
            const __cid = String((typeof o !== "undefined" && o && (o.characterId || o.name)) || "default");
            const __rec = { cid: __cid, count: paidLimit, day: __day, at: Date.now() };
            window.__VLM_TOWER_DAILY_CAPPED__ = __rec;
            localStorage.setItem("vlm_tower_srv_cap_v1_" + __cid, JSON.stringify(__rec));
          } catch {}
        }
        return {
          ok: true,
          tokens: Math.max(0, Number(s.tokens) || 0),
          boughtToday: Boolean(s.boughtToday),
          usedToday: Boolean(s.usedToday),
          kim: Number(s.kim) || 50,
          floors: Number(s.floors) || 500,
          paidToday: paidToday,
          paidLimit: paidLimit,
          paidSpent: paidSpent,
          ease: s.ease || null,
          next: s.next || null,
          inTower: Boolean(typeof l !== "undefined" && l && l.tower),
          knb: Math.max(0, Number(o && o.knb) || 0),
          towerBest: best
        };
      } catch (e) {
        return { ok: false, reason: String((e && e.message) || e) };
      }
    },
    buy: async function (opts) {
      if (!this.ready()) return { ok: false, reason: "not_ready" };
      if (this._busy()) return { ok: false, reason: "busy" };
      const ignorePaidCap = Boolean(opts && opts.ignorePaidCap);
      const st = await this.getStatus(true);
      if (!st.ok) return st;
      if (!ignorePaidCap && st.paidSpent) return { ok: false, reason: "paid_cap_reached", status: st };
      if (st.boughtToday) return { ok: false, reason: "already_bought", status: st };
      if (st.knb < st.kim) return { ok: false, reason: "insufficient_knb", status: st };
      const rwFn = typeof localRewardAction === "function" ? localRewardAction : null;
      if (!rwFn) return { ok: false, reason: "no_fn" };
      const slot = typeof m0 === "number" ? m0 : (window.localGameSlot | 0);
      try {
        await rwFn("/api/tower-ease/buy", { slot: slot });
        await new Promise(function (r) { setTimeout(r, 500); });
        const after = await this.getStatus(true);
        const bought = Boolean(after.ok && (after.boughtToday || after.tokens > st.tokens));
        return { ok: bought, reason: bought ? "" : "buy_failed", status: after };
      } catch (e) {
        return { ok: false, reason: String((e && e.message) || e) };
      }
    },
    use: async function (opts) {
      if (!this.ready()) return { ok: false, reason: "not_ready" };
      if (this._busy()) return { ok: false, reason: "busy" };
      if (typeof l !== "undefined" && l && l.tower) return { ok: false, reason: "in_tower" };
      const ignorePaidCap = Boolean(opts && opts.ignorePaidCap);
      const st = await this.getStatus(true);
      if (!st.ok) return st;
      if (!ignorePaidCap && st.paidSpent) return { ok: false, reason: "paid_cap_reached", status: st };
      if (st.usedToday) return { ok: false, reason: "already_used", status: st };
      if (st.tokens <= 0) return { ok: false, reason: "no_tokens", status: st };
      if (st.ease && Number(st.ease.to) > 0 && st.towerBest < Number(st.ease.to)) {
        return { ok: false, reason: "ease_active", status: st };
      }
      const trFn = typeof localTradeApi === "function" ? localTradeApi : null;
      if (!trFn) return { ok: false, reason: "no_fn" };
      const slot = typeof m0 === "number" ? m0 : (window.localGameSlot | 0);
      const reqId = (window.crypto && typeof window.crypto.randomUUID === "function")
        ? window.crypto.randomUUID()
        : ("te-" + Date.now() + "-" + Math.random().toString(16).slice(2));
      try {
        const res = await trFn("/api/tower-ease/use", {
          method: "POST",
          headers: { "Content-Type": "application/json" },
          body: JSON.stringify({
            accountId: window.localGameAuth.user.id,
            generation: window.localGameStorage.generation,
            slot: slot,
            requestId: reqId
          })
        });
        if (!res || res.ok !== true || !Number.isSafeInteger(res.from) || !Number.isSafeInteger(res.to)) {
          return { ok: false, reason: String((res && (res.error || res.message)) || "use_failed") };
        }
        try { if (typeof towerEase !== "undefined" && towerEase && typeof towerEase.load === "function") await towerEase.load(true); } catch {}
        const after = await this.getStatus(false);
        return { ok: true, from: res.from, to: res.to, floors: Number(res.floors) || 500, status: after };
      } catch (e) {
        return { ok: false, reason: String((e && e.message) || e) };
      }
    }
  };
  function readVaOrig(){try{var r=sessionStorage.getItem(VA_ORIG_KEY);return r?JSON.parse(r):null;}catch{return null;}}
  function writeVaOrig(st){try{sessionStorage.setItem(VA_ORIG_KEY,JSON.stringify({origMain:st.origMain,origMainLock:st.origMainLock,origRot:st.origRot,savedAuraOff:st.savedAuraOff||null,reflectSwitched:!!st.reflectSwitched,savedAt:Date.now()}));}catch{}}
  function clearVaOrig(){try{sessionStorage.removeItem(VA_ORIG_KEY);}catch{}}
  function commitUi(){try{if(typeof l!=="undefined"&&l)l.dirty=true;if(typeof D0==="function")D0();if(typeof V==="function")V();if(typeof ${'$'}==="function")${'$'}();}catch{}}
  function findBestHigh(){
    try{
      var P=typeof l!=="undefined"&&l&&l.P?l.P:null;
      var actives=(P&&Array.isArray(P.actives))?P.actives:[];
      var best=0,bestScore=-1;
      for(var i=0;i<actives.length;i++){
        var sk=actives[i];if(!sk||sk.id==null||sk.id==="basic")continue;
        var sid=Number(sk.id);var meta=typeof T!=="undefined"&&T?T[sk.id]:null;
        var req=Number((meta&&meta.req)||sk.req||0)||0;
        var lv=(typeof o!=="undefined"&&o&&o.sk)?(o.sk[sid]|0):0;
        if(req>=80&&lv>=1){var score=(Number(sk.dps)||0)+lv*10;if(score>bestScore){bestScore=score;best=sid;}}
      }
      return best;
    }catch{return 0;}
  }
  function countNear(rad){
    try{
      if(typeof v==="undefined"||!v||typeof l==="undefined"||!l||!Array.isArray(l.enemies))return 0;
      var c=0;for(var i=0;i<l.enemies.length;i++){var e=l.enemies[i];if(e&&!e.dead&&Math.hypot(e.x-v.x,e.y-v.y)<=(rad||96))c++;}return c;
    }catch{return 0;}
  }
  function pickPlan(){
    var fb={id:"basic",tier:"basic",estTargets:1,hasLeech:false,leechRatio:0,spotRadius:0,dps:0,isSafe1x:true};
    try{
      var P=typeof l!=="undefined"&&l&&l.P?l.P:null;
      var mounted=Boolean(typeof l!=="undefined"&&l&&l.mounted);
      var leechVal=(P?Number(P.leech):0)||0;
      var maxHp=Math.max(1,Number((P&&(P.life||P.lifeMax))||1000));
      var lifeRecPct=Math.max(0,Number(P&&P.lifeRecoveryPct)||0);
      var actives=(P&&Array.isArray(P.actives))?P.actives:[];
      var c1x=[],c3x=[],c150=[],cLeech=[],cSpot=[];
      for(var i=0;i<actives.length;i++){
        var sk=actives[i];if(!sk||sk.id==null||sk.id==="basic")continue;
        var sid=Number(sk.id);var meta=typeof T!=="undefined"&&T?T[sk.id]:null;
        var canAutoDismount=(typeof S3==="function")?Boolean(S3()):(o.autoRide!==false);
        if(!canAutoDismount&&meta&&typeof E3==="function"&&!E3(meta,mounted))continue;
        if(meta&&typeof te==="function"&&te(meta))continue;
        var req=Number((meta&&meta.req)||sk.req||0)||0;
        var form=(meta&&meta.form!=null)?Number(meta.form):-1;
        var is1x=SK_1X.has(sid)||(req>0&&req<=15);
        var is3x=!is1x&&(SK_3X.has(sid)||(req>=20&&req<=35));
        var is150=SK_150.has(sid)||req>=140;
        var geo=sk.geo||(meta&&meta.geo)||null;
        var isSelf=Boolean(sk.around||form===7||(geo&&(geo.k==="self"||geo.k==="wall")));
        var isSpot=Boolean(form===6||(geo&&geo.k==="spot"));
        var spotR=Number((geo&&(geo.r||geo.area))||(isSpot?96:0))||0;
        var isPoison=Number((sk.parts&&sk.parts.poison)||(meta&&meta.parts&&meta.parts.poison)||0)>0;
        var isWpn=Boolean(sk.wpn||sk.ext||sk.basic||(meta&&(meta.wpn||meta.phys)));
        var hasLeech=Boolean(isWpn&&leechVal>=3);
        var dps=Number(sk.dps)||0;var rate=Math.max(0.5,Number(sk.rate)||1.2);
        var hitDmg=Number(sk.tot)||(dps>0?dps/rate:0);
        var heal=(isWpn&&leechVal>0&&hitDmg>0)?(hitDmg*(leechVal/100)*(1+lifeRecPct/100)):0;
        var lr=heal/(maxHp*0.10);
        var cand={id:Number.isFinite(sid)?sid:sk.id,tier:is150?"150x":(is1x?"1x":(is3x?"3x":"other")),estTargets:(is1x&&!isSelf)?1:3,hasLeech:hasLeech,leechRatio:lr,spotRadius:spotR,dps:dps,isSafe1x:is1x&&!isSelf,isPoison:isPoison};
        if(is1x&&!isSelf&&!isPoison)c1x.push(cand);
        if(is3x&&!isSelf&&!isPoison)c3x.push(cand);
        if(is150)c150.push(cand);
        if(is3x&&isWpn&&!sk.ev&&!isSelf&&!isPoison&&leechVal>=5&&lr>=0.70)cLeech.push(cand);
        if(is3x&&isSpot&&!isWpn&&!isSelf&&!sk.ev&&!isPoison&&spotR<=130)cSpot.push(cand);
      }
      c1x.sort(function(a,b){return b.dps-a.dps;});
      c3x.sort(function(a,b){return (b.leechRatio-a.leechRatio)||(b.dps-a.dps);});
      c150.sort(function(a,b){return b.dps-a.dps;});
      cLeech.sort(function(a,b){return (b.leechRatio-a.leechRatio)||(b.dps-a.dps);});
      cSpot.sort(function(a,b){return b.dps-a.dps;});
      var safe=c1x[0]||c3x[0]||Object.assign({},fb,{hasLeech:leechVal>=3});
      return {safe:safe,best1x:c1x[0]||null,best3x:c3x[0]||null,best150:c150[0]||null,burstLeech:cLeech[0]||null,burstCappedAoe:cSpot[0]||null};
    }catch{return {safe:fb,best1x:null,best3x:null,best150:null,burstLeech:null,burstCappedAoe:null};}
  }
  function getVaMeta(){
    try{
      var room=(typeof vuotAi!=="undefined"&&vuotAi&&typeof vuotAi.room==="function")?vuotAi.room():null;
      var b=(typeof worldBossNativeClient!=="undefined"&&worldBossNativeClient&&typeof worldBossNativeClient.battle==="function")?worldBossNativeClient.battle():null;
      var hud=document.getElementById("vuotAiHud");
      var hudOn=Boolean(hud&&!hud.hidden&&hud.offsetParent!==null);
      var inVa=Boolean((room&&room.phase==="active"&&room.solo!==true)||(b&&String((b.worldBoss&&b.worldBoss.eventId)||"").startsWith("vuotai-"))||hudOn);
      var stage=Number((room&&(room.stage||room.wave))||(b&&(b.stage||b.wave))||0)||0;
      var mode=String((room&&room.mode)||(room&&room.stageMode)||(b&&b.stageMode)||"");
      var hp=Number(room&&room.stageHp)||0;var maxHp=Number(room&&room.stageMaxHp)||0;
      return {inVa:inVa,stage:stage,mode:mode,hp:hp,maxHp:maxHp};
    }catch{return {inVa:false,stage:0,mode:"",hp:0,maxHp:0};}
  }
  function isLowVaSkill(id){
    if(id==="basic")return true;
    var n=Number(id);if(!isFinite(n)||n<=0)return false;
    if(n===153||n===155||n===158||n===164||n===63)return true;
    var m=(typeof T!=="undefined"&&T)?T[n]:null;
    var rq=Number((m&&m.req)||0)||0;
    return rq>0&&rq<=35;
  }
  function restoreVa(unlockFb){
    window.__VLM_VA_BLOCK_COMPANION__=false;
    if(typeof o==="undefined"||!o)return false;
    if((typeof localRewardBusy!=="undefined"&&localRewardBusy)||(typeof localRewardPending==="function"&&localRewardPending())||(window.localGameStorage&&(window.localGameStorage.frozen||window.localGameStorage.pending>0)))return false;
    var jr=window.__VLM_VA_JUST_RESTORED__;
    var st=(typeof l!=="undefined"&&l&&l.__vlmVaState)?l.__vlmVaState:readVaOrig();
    if(st){
      var changed=false;
      if(o.auraOff&&st.savedAuraOff){for(var k in st.savedAuraOff)o.auraOff[k]=st.savedAuraOff[k];changed=true;}
      if(st.reflectSwitched){
        var rMain=st.origMain,rLock=st.origMainLock;
        if(isLowVaSkill(rMain)){var bh=findBestHigh();if(bh>0){rMain=bh;rLock=false;}}
        o.main=rMain;o.mainLock=rLock;o.rot=st.origRot;
        window.__VLM_VA_JUST_RESTORED__={until:Date.now()+15000,main:rMain,mainLock:rLock,rot:st.origRot};
        changed=true;
      }
      if(typeof l!=="undefined"&&l)l.__vlmVaState=null;
      clearVaOrig();
      if(changed)commitUi();
      return changed;
    }
    if(jr&&Date.now()<jr.until&&jr.main!=null&&o.main!==jr.main&&isLowVaSkill(o.main)){
      o.main=jr.main;o.mainLock=jr.mainLock;o.rot=jr.rot;
      commitUi();
      return true;
    }
    if(jr&&Date.now()>=jr.until)window.__VLM_VA_JUST_RESTORED__=null;
    if(unlockFb){
      var healed=false;
      var curId=o.main==="basic"?"basic":Number(o.main);
      if(curId==="basic"||(o.mainLock===true&&isLowVaSkill(curId))){
        var best=findBestHigh();if(best>0&&curId!==best){o.main=best;o.mainLock=false;healed=true;}
      }
      if((o.fac==="wudu"||o.fac===3)&&o.sk&&(o.sk[69]|0)>0&&o.auraOff&&o.auraOff[69]===true){o.auraOff[69]=false;healed=true;}
      if(healed)commitUi();
      return healed;
    }
    return false;
  }
  window.__VLM_TOWN_RUNNER__=window.__VLM_TOWN_RUNNER__||{
    depth:0,
    snapshotPrev:function(){
      var inTown=Boolean(typeof l!=="undefined"&&l&&l.town);
      var prevMode=(typeof l!=="undefined"&&l&&l.tower)?"tower":((typeof o!=="undefined"&&o&&o.mode==="quest")?"quest":"farm");
      return {wasInTown:inTown,prevMode:prevMode};
    },
    confirmReturn:async function(prevMode,maxAttempts){
      var attempts=Math.max(6,Number(maxAttempts)||6);
      var targetMode=prevMode||"farm";
      var ga=window.__VLM_GAME_ACTIONS__;
      var todayKey=new Date(Date.now()+7*3600000).toISOString().slice(0,10);
      var keepAfterLimit=Boolean(window.__VLM_TOWER_KEEP_AFTER_LIMIT__);
      var cidKey=String((typeof o!=="undefined"&&o&&(o.characterId||o.name))||"default");
      var capped=Boolean(window.__VLM_TOWER_DAILY_CAPPED__&&window.__VLM_TOWER_DAILY_CAPPED__.day===todayKey&&(!window.__VLM_TOWER_DAILY_CAPPED__.cid||window.__VLM_TOWER_DAILY_CAPPED__.cid===cidKey));
      if(!capped){
        try{
          var rawCap=localStorage.getItem("vlm_tower_srv_cap_v1_"+cidKey);
          if(rawCap){
            var parsedCap=JSON.parse(rawCap);
            if(parsedCap&&parsedCap.day===todayKey){window.__VLM_TOWER_DAILY_CAPPED__=parsedCap;capped=true;}
          }
        }catch(e){}
      }
      var restoreAfterLeave=function(){
        if(window.__VLM_SAVED_AUTO_MAP__!==undefined&&typeof o!=="undefined"&&o){
          o.autoMap=Boolean(window.__VLM_SAVED_AUTO_MAP__);
          delete window.__VLM_SAVED_AUTO_MAP__;
        }
        if(targetMode==="tower"&&(keepAfterLimit||!capped)&&typeof l!=="undefined"&&l&&!l.tower){
          if(typeof o!=="undefined"&&o&&o.mode!=="tower"&&typeof rg==="function")try{rg("tower");}catch(e){}
          else if(typeof A2==="function")try{A2();}catch(e){}
        }else if(targetMode==="tower"&&capped&&!keepAfterLimit&&typeof o!=="undefined"&&o&&o.mode==="tower"&&typeof rg==="function"){
          try{rg("farm");}catch(e){}
        }else if(targetMode==="quest"&&typeof o!=="undefined"&&o&&o.mode!=="quest"&&typeof rg==="function"){
          try{rg("quest");}catch(e){}
        }
      };
      for(var i=0;i<attempts;i++){
        var m=getVaMeta();
        if(m&&m.inVa)return {ok:true,returned:false,reason:"va_active",mode:targetMode};
        if(typeof l==="undefined"||!l)return {ok:false,returned:false,reason:"no_state",mode:targetMode};
        if(!l.town){
          restoreAfterLeave();
          return {ok:true,returned:true,mode:l.tower?"tower":((typeof o!=="undefined"&&o&&o.mode)||targetMode)};
        }
        var waitEnd=Date.now()+4000;
        while(Date.now()<waitEnd&&l.town){
          var bWait=Boolean((typeof localRewardBusy!=="undefined"&&localRewardBusy)||(typeof localRewardPending==="function"&&localRewardPending())||(window.localGameStorage&&(window.localGameStorage.frozen||window.localGameStorage.pending>0))||(typeof localEquipmentJobs!=="undefined"&&localEquipmentJobs&&localEquipmentJobs.size>0));
          if(!bWait&&(l.tpCd||0)<=0)break;
          await new Promise(function(r){setTimeout(r,250);});
        }
        if(!l.town){
          restoreAfterLeave();
          return {ok:true,returned:true,mode:l.tower?"tower":((typeof o!=="undefined"&&o&&o.mode)||targetMode)};
        }
        var pr=null;
        if(ga&&typeof ga.leaveTown==="function"){
          try{var lr=ga.leaveTown();if(lr&&lr.promise)pr=lr.promise;}catch(e){}
        }else if(typeof en==="function"){
          try{pr=en();}catch(e){}
        }
        if(pr&&typeof pr.then==="function"){
          try{await Promise.race([pr,new Promise(function(r){setTimeout(r,8000);})]);}catch(e){}
        }
        if(!l.town){
          restoreAfterLeave();
          return {ok:true,returned:true,mode:l.tower?"tower":((typeof o!=="undefined"&&o&&o.mode)||targetMode)};
        }
        if(i>=1){
          try{var bk=document.getElementById("bBack");if(bk&&!bk.disabled)bk.click();}catch(e){}
        }
        await new Promise(function(r){setTimeout(r,600);});
      }
      var leftNow=Boolean(typeof l!=="undefined"&&l&&!l.town);
      if(leftNow)restoreAfterLeave();
      return {ok:leftNow,returned:leftNow,reason:leftNow?"":"still_in_town",mode:targetMode};
    },
    run:async function(fn,opts){
      var keepInTown=Boolean(opts&&opts.keepInTown);
      var requireTown=Boolean(opts&&opts.requireTown);
      var maxWaitMs=Number(opts&&opts.maxWaitMs)||12000;
      var isOuter=this.depth===0;
      var prev=isOuter?this.snapshotPrev():null;
      this.depth++;
      try{
        var ga=window.__VLM_GAME_ACTIONS__;
        if((requireTown||(ga&&typeof ga.isTownOnlyActive==="function"&&ga.isTownOnlyActive()))&&ga&&!ga.isTownReady()){
          var tw=await ga.ensureInTownReady(maxWaitMs,opts);
          if(!tw||!tw.ok)return {ok:false,reason:(tw&&tw.reason)||"need_town"};
        }
        return await fn();
      }finally{
        this.depth=Math.max(0,this.depth-1);
        if(isOuter&&!keepInTown&&prev&&!prev.wasInTown){
          try{await this.confirmReturn(prev.prevMode,5);}catch(e){}
        }
      }
    }
  };
  window.__VLM_VA_ASSIST__={restore:restoreVa,pickPlan:pickPlan};
  setInterval(function(){
    try{
      if(typeof o==="undefined"||!o||!o.fac||typeof l==="undefined"||!l)return;
      if((typeof localRewardBusy!=="undefined"&&localRewardBusy)||(typeof localRewardPending==="function"&&localRewardPending())||(window.localGameStorage&&(window.localGameStorage.frozen||window.localGameStorage.pending>0)))return;
      var cfg=window.__VLM_VA_CFG__||{};
      var antiReflect=cfg.antiReflect!==false;
      var switchSkill=cfg.switchSkill!==false;
      var skillMode=String(cfg.skillMode||"auto");
      var autoRestore=cfg.autoRestore!==false;
      var meta=getVaMeta();
      if(!meta.inVa){
        if(autoRestore)restoreVa(false);
        else{if(l.__vlmVaState)l.__vlmVaState=null;clearVaOrig();window.__VLM_VA_BLOCK_COMPANION__=false;}
        return;
      }
      var isReflect=meta.mode==="reflect"||meta.stage===27;
      var isPreReflect=meta.stage===26&&meta.maxHp>0&&(meta.hp/meta.maxHp)<=0.35;
      if(meta.stage>=28){
        if(autoRestore)restoreVa(false);
        else{if(l.__vlmVaState)l.__vlmVaState=null;clearVaOrig();window.__VLM_VA_BLOCK_COMPANION__=false;}
        return;
      }
      if(!isReflect&&!isPreReflect){
        window.__VLM_VA_BLOCK_COMPANION__=false;
        return;
      }
      if(!antiReflect&&!switchSkill){window.__VLM_VA_BLOCK_COMPANION__=false;return;}
      var st=l.__vlmVaState;
      if(!st){
        var curMainRaw=o.main==="basic"?"basic":Number(o.main);
        var isFb=isLowVaSkill(curMainRaw);
        var bestHigh=isFb?findBestHigh():0;
        st={origMain:bestHigh>0?bestHigh:o.main,origMainLock:bestHigh>0?false:o.mainLock,origRot:o.rot,savedAuraOff:null,reflectSwitched:false,plan:null,lastHitT:0,vaHold:false,vaHoldSince:0};
        l.__vlmVaState=st;
      }
      if(antiReflect){
        window.__VLM_VA_BLOCK_COMPANION__=true;
        if(l.petPos&&(Number(l.petPos.t)||0)<0.8)l.petPos.t=0.8;
        if((o.fac==="wudu"||o.fac===3)&&(!o.auraOff||o.auraOff[69]!==true)){
          if(!o.auraOff)o.auraOff={};
          if(!st.savedAuraOff)st.savedAuraOff={};
          if(st.savedAuraOff[69]===undefined)st.savedAuraOff[69]=Boolean(o.auraOff[69]);
          o.auraOff[69]=true;
          writeVaOrig(st);
          commitUi();
        }
      }
      var maxHp=Math.max(1,Number((l.P&&(l.P.life||l.P.lifeMax))||l.maxLife||1000));
      var hpRatio=(Number(l.life)||0)/maxHp;
      if(switchSkill){
        if(!st.plan)st.plan=pickPlan();
        var plan=st.plan;
        var chosen=plan.safe;
        if(skillMode==="1x")chosen=plan.best1x||plan.safe;
        else if(skillMode==="3x")chosen=plan.best3x||plan.safe;
        else if(skillMode==="150x")chosen=plan.best150||plan.safe;
        else{
          if(plan.burstLeech&&(!isReflect||hpRatio>=0.45))chosen=plan.burstLeech;
          else if(isReflect&&plan.burstCappedAoe){
            var nearCnt=countNear(plan.burstCappedAoe.spotRadius||96);
            var potBusy=Boolean(l.potCd&&l.potCd.life>0.05);
            if(nearCnt<=6&&!potBusy&&hpRatio>=0.88)chosen=plan.burstCappedAoe;
          }
        }
        if(chosen&&o.main!==chosen.id){
          st.reflectSwitched=true;
          if(chosen.id!=="basic"&&l.mounted&&typeof T!=="undefined"&&T&&T[chosen.id]&&typeof E3==="function"&&!E3(T[chosen.id],true)&&typeof Ka==="function"){
            if((l.rideCd||0)>0)l.rideCd=0;
            Ka(false,true);
          }
          o.main=chosen.id;o.mainLock=true;o.rot=false;
          writeVaOrig(st);
          commitUi();
        }
      }
      if(antiReflect&&isReflect){
        var hitT=Number(l.tgtHitT)||0;
        if(hitT>(st.lastHitT||0)){
          st.lastHitT=hitT;
          var curLr=(st.plan&&st.plan.burstLeech&&o.main===st.plan.burstLeech.id)?st.plan.burstLeech.leechRatio:0;
          if(curLr<0.85&&!l.moveTo){
            var isSpot=Boolean(st.plan&&st.plan.burstCappedAoe&&o.main===st.plan.burstCappedAoe.id);
            var gap=isSpot?0.36:(hpRatio>=0.60?0:0.20);
            if(gap>0)l.atkT=Math.max(Number(l.atkT)||0,gap);
          }
        }
        if(hpRatio<0.28&&Date.now()-(st.vaHoldSince||0)>2500){st.vaHold=true;st.vaHoldSince=Date.now();}
        if(st.vaHold&&(hpRatio>=0.42||Date.now()-(st.vaHoldSince||0)>=1500))st.vaHold=false;
        if(st.vaHold)l.atkT=Math.max(Number(l.atkT)||0,0.20);
      }
    }catch{}
  },120);
})();
""".trimIndent()
        val goldBossHookJs = """
(function(){
  if (typeof localEquipmentSourceCommand === "function" && !window.__VLM_GOLD_BOSS_HOOKED__) {
    window.__VLM_GOLD_BOSS_HOOKED__ = true;
    var __origGbCmd = localEquipmentSourceCommand;
    localEquipmentSourceCommand = function () {
      return Promise.resolve(__origGbCmd.apply(this, arguments)).then(function (outcome) {
        try {
          if (outcome && outcome.goldBoss) {
            var gbDay = new Date(Date.now() + 7 * 3600000).toISOString().slice(0, 10);
            window.__VLM_GOLD_BOSS_RAW__ = {
              info: outcome.goldBoss,
              at: Date.now(),
              day: gbDay,
              charId: String((typeof o !== "undefined" && o && (o.characterId || o.name)) || "")
            };
            var gbK = Math.max(0, outcome.goldBoss.kills | 0);
            var gbP = Math.max(1, (outcome.goldBoss.perDay | 0) || 5);
            if (gbK >= gbP) {
              var accUid = String((window.localGameAuth && window.localGameAuth.user && window.localGameAuth.user.id) || (typeof o !== "undefined" && o && (o.characterId || o.name)) || "default");
              try { localStorage.setItem("vlm_gb_done_v1:" + accUid, JSON.stringify({ day: gbDay, done: true, kills: gbK, perDay: gbP })); } catch (_) {}
            }
          }
        } catch (_) {}
        return outcome;
      });
    };
  }
})();
""".trimIndent()
        val iifeCloseIdx = patched.lastIndexOf("})();")
        patched = if (iifeCloseIdx >= 0) {
            patched.substring(0, iifeCloseIdx) + "\n" + vaAssistJs + "\n" + goldBossHookJs + "\n" + patched.substring(iifeCloseIdx)
        } else {
            patched + "\n" + vaAssistJs + "\n" + goldBossHookJs
        }

        return patched
    }

    fun buildAutoLoginStepScript(
        tabIndex: Int,
        username: String,
        password: String,
        characterSlot: Int = 0
    ): String {
        val safeUserJson = quote(username.trim())
        val safePassJson = quote(password)
        val safeSlot = characterSlot.coerceIn(0, 2)
        val bootstrapNoticeJs = buildBootstrapNoticeHandlerJs(fromWatchdog = false)
        return """
        (function() {
            try {
                const tabIdx = $tabIndex;
                const targetUser = $safeUserJson;
                const targetPass = $safePassJson;
                const targetSlot = $safeSlot;
                const now = Date.now();

                if (window.__isUserTouching) return "USER_TOUCHING";

                // 0a. Xu ly man hinh phien da ket thuc (#sessionEndedNotice) hoac lech trang bi (#equipmentRecoveryNotice)
                $bootstrapNoticeJs

                // 0. Progress-aware #appLoading watchdog (chỉ retry/bypass khi thực sự đứng yên)
                const loading = document.getElementById('appLoading');
                if (loading && !loading.hidden && loading.style.display !== 'none') {
                    const cnt = (loading.querySelector('[data-loading-count]')?.textContent || '').trim();
                    const lbl = (loading.querySelector('[data-loading-label]')?.textContent || '').trim();
                    const loadSig = lbl + '|' + cnt;
                    if (loadSig !== window.__vlLoadSig) {
                        window.__vlLoadSig = loadSig;
                        window.__vlLoadStuckSince = now;
                        return "LOADING_PROGRESS";
                    }
                    const stuckMs = window.__vlLoadStuckSince ? (now - window.__vlLoadStuckSince) : 0;
                    const retryBtn = loading.querySelector('button:not([hidden])');
                    if (retryBtn && /tải lại trang/i.test(retryBtn.textContent || '')) {
                        if (now - (window.__vlLastRetryClickMs || 0) > 12000) {
                            window.__vlLastRetryClickMs = now;
                            retryBtn.click();
                            return "CLICKED_LOADING_PAGE_RELOAD";
                        }
                        return "LOADING_RELOAD_WAIT";
                    }
                    if (retryBtn && stuckMs >= 8000 && (window.__vlLoadingRetryCount || 0) < 2 && now - (window.__vlLastRetryClickMs || 0) > 5000) {
                        window.__vlLastRetryClickMs = now;
                        window.__vlLoadingRetryCount = (window.__vlLoadingRetryCount || 0) + 1;
                        retryBtn.click();
                        return "CLICKED_LOADING_RETRY_" + window.__vlLoadingRetryCount;
                    }
                    const mCnt = cnt.match(/(\d+)\s*\/\s*(\d+)/);
                    const loadedNum = mCnt ? Number(mCnt[1]) : 0;
                    if (loadedNum > 0 && (stuckMs >= 18000 || ((window.__vlLoadingRetryCount || 0) >= 2 && stuckMs >= 8000))) {
                        if (window.localGameLoading && typeof window.localGameLoading.finish === 'function') {
                            window.localGameLoading.finish();
                        }
                        loading.hidden = true;
                        loading.style.display = 'none';
                        if (window.AndroidBridge && window.AndroidBridge.onGameLog) {
                            window.AndroidBridge.onGameLog(tabIdx, "⚠️ Bỏ qua tài nguyên lỗi (" + cnt + ") để vào game");
                        }
                        return "BYPASSED_STUCK_LOADING";
                    }
                    if (loadedNum === 0 && stuckMs >= 30000) {
                        var lastLoadRel = 0;
                        try { lastLoadRel = parseInt(sessionStorage.getItem('__vlm_loading_reload_at') || '0', 10) || 0; } catch (eLdRel) {}
                        if (!lastLoadRel || now - lastLoadRel >= 45000) {
                            try { sessionStorage.setItem('__vlm_loading_reload_at', String(now)); } catch (eLdW) {}
                            __vlmBumpRecoveryCount();
                            try { location.reload(); } catch (eLdR) {}
                            return "LOADING_STUCK_RELOAD";
                        }
                    }
                    return "LOADING";
                }

                // 1. Xử lý khóa trùng tab (#tabLockBox: "Chơi ở tab này" / "Chơi ở đây" / "Tải bản mới")
                const tabLock = document.getElementById('tabLockBox');
                if (tabLock) {
                    const tabGo = document.getElementById('tabGo');
                    if (tabGo && now - (window.__vlLastTabGoMs || 0) > 4000) {
                        window.__vlLastTabGoMs = now;
                        tabGo.click();
                        return "CLICKED_TAB_GO";
                    }
                    return "TAB_LOCK_WAIT";
                }

                // 2. Xử lý màn hình đăng nhập mới (#accountGate -> #accountForm)
                const gate = document.getElementById('accountGate');
                if (gate && gate.style.display !== 'none') {
                    if (!targetUser || !targetPass) return "NEED_CREDENTIALS";
                    const form = document.getElementById('accountForm') || gate.querySelector('form');
                    const userInput = document.getElementById('accountUsername') || gate.querySelector('input[name="username"]');
                    const passInput = document.getElementById('accountPassword') || gate.querySelector('input[name="password"]');
                    const submitBtn = gate.querySelector('button.primary[type="submit"]') || gate.querySelector('button[type="submit"]');
                    const msgEl = gate.querySelector('.account-message');
                    const msgText = (msgEl && msgEl.textContent || '').trim();

                    // Dừng hẳn chỉ khi sai tài khoản/mật khẩu; nếu 429/mạng chậm thì tự backoff rồi thử lại
                    if (/không đúng|không tồn tại|bị khóa vĩnh viễn|sai mật khẩu/i.test(msgText)) {
                        if (window.AndroidBridge && window.AndroidBridge.onGameLog) {
                            window.AndroidBridge.onGameLog(tabIdx, "⚠️ " + msgText);
                        }
                        return "LOGIN_ERROR_STOP";
                    }
                    if (msgText && msgText !== (window.__vlLastLoginErrMsg || '') &&
                        /quá nhiều|429|quá chậm|502|503|504|kết nối|timeout|không phản hồi|hết thời gian/i.test(msgText)) {
                        window.__vlLastLoginErrMsg = msgText;
                        const tries = (window.__vlLoginBackoffCnt || 0) + 1;
                        window.__vlLoginBackoffCnt = tries;
                        const waitSec = Math.min(45, 15 * tries);
                        window.__vlLoginRetryAfter = now + waitSec * 1000;
                        if (window.AndroidBridge && window.AndroidBridge.onGameLog) {
                            window.AndroidBridge.onGameLog(tabIdx, "⏳ Máy chủ bận (" + waitSec + "s tự thử lại): " + msgText.slice(0, 60));
                        }
                        return "LOGIN_BACKOFF";
                    }

                    if (submitBtn && submitBtn.disabled) return "LOGIN_SUBMITTING";
                    if (now < (window.__vlLoginRetryAfter || 0)) return "LOGIN_BACKOFF_WAIT";
                    if (now - (window.__vlLastLoginSubmitMs || 0) < 11000) return "LOGIN_COOLDOWN";

                    if (userInput && passInput && submitBtn) {
                        const setNativeVal = function(el, val) {
                            const setter = Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype, 'value')?.set;
                            if (setter) setter.call(el, val);
                            else el.value = val;
                            el.dispatchEvent(new Event('input', { bubbles: true }));
                            el.dispatchEvent(new Event('change', { bubbles: true }));
                        };
                        setNativeVal(userInput, targetUser);
                        setNativeVal(passInput, targetPass);
                        window.__vlLastLoginSubmitMs = now;
                        window.__vlLastLoginErrMsg = '';
                        if (window.AndroidBridge && window.AndroidBridge.onGameLog) {
                            window.AndroidBridge.onGameLog(tabIdx, "🔐 Đang đăng nhập " + targetUser + "...");
                        }
                        submitBtn.click();
                        return "LOGIN_SUBMITTED";
                    }
                    return "GATE_WAIT";
                }

                // 3. Xử lý màn hình chọn nhân vật (#csel -> .cs-slot[data-i] -> #csGo)
                const csel = document.getElementById('csel');
                if (csel && csel.style.display !== 'none') {
                    const slots = Array.from(csel.querySelectorAll('.cs-slot'));
                    let chosen = csel.querySelector('.cs-slot[data-i="' + targetSlot + '"]:not(.empty)');
                    if (!chosen) {
                        chosen = slots.find(s => !s.classList.contains('empty'));
                    }
                    if (!chosen) {
                        if (window.AndroidBridge && window.AndroidBridge.onGameLog) {
                            window.AndroidBridge.onGameLog(tabIdx, "⚠️ Chưa có nhân vật — hãy tạo nhân vật trên tab này");
                        }
                        return "NO_CHARACTER";
                    }
                    if (!chosen.classList.contains('on')) {
                        chosen.click();
                        return "SELECTED_SLOT";
                    }
                    const goBtn = document.getElementById('csGo');
                    if (goBtn && now - (window.__vlLastCsGoMs || 0) > 3500) {
                        window.__vlLastCsGoMs = now;
                        if (window.AndroidBridge && window.AndroidBridge.onGameLog) {
                            window.AndroidBridge.onGameLog(tabIdx, "🎮 Đang vào nhân vật ô " + ((+chosen.dataset.i || 0) + 1) + "...");
                        }
                        goBtn.click();
                        return "CLICKED_CS_GO";
                    }
                    return "CSEL_WAIT";
                }

                // 4. Chỉ báo đã vào game khi hết #appLoading (#localGameLoading.active === false) và nhân vật thực sự đã load
                if (__vlmIsReallyInGame()) {
                    try {
                        sessionStorage.removeItem('__vlm_session_reload_cnt');
                        sessionStorage.removeItem('__vlm_session_reload_win_start');
                        sessionStorage.removeItem('__vlm_equip_recover_cnt');
                        sessionStorage.removeItem('__vlm_equip_recover_win_start');
                        sessionStorage.removeItem('__vlm_equip_err_logged');
                    } catch (eClr) {}
                    if (window.AndroidBridge && window.AndroidBridge.onInGameDetected) {
                        window.AndroidBridge.onInGameDetected(tabIdx);
                    }
                    return "IN_GAME";
                }
                return "WAITING";
            } catch (e) {
                return "ERR:" + e.message;
            }
        })();
        """.trimIndent()
    }

    fun buildDesyncWatchdogScript(tabIndex: Int): String {
        return """
        (function() {
            try {
                var tabIdx = $tabIndex;
                var noAcc = function(str) {
                    return String(str || '').toLowerCase().normalize('NFD')
                        .replace(/[\u0300-\u036f]/g, '').replace(/đ/g, 'd')
                        .replace(/\s+/g, ' ').trim();
                };
                var isSyncWarningText = function(raw) {
                    if (!raw || raw.length > 500) return false;
                    var t = noAcc(raw);
                    if (!t || t.length < 6) return false;
                    if (t.indexOf('da dong bo') >= 0 || t.indexOf('dong bo thanh cong') >= 0 ||
                        t.indexOf('dong bo xong') >= 0 || t.indexOf('dong bo auto') >= 0 ||
                        t.indexOf('dong bo 00:05') >= 0 || t.indexOf('quet dong bo') >= 0 ||
                        t.indexOf('dang dong bo & thoat') >= 0) {
                        return false;
                    }
                    if (t.indexOf('chua dong bo') >= 0 || t.indexOf('khong dong bo') >= 0 ||
                        t.indexOf('mat dong bo') >= 0 || t.indexOf('loi dong bo') >= 0 ||
                        t.indexOf('chua the dong bo') >= 0 || t.indexOf('khong the dong bo') >= 0 ||
                        (t.indexOf('du lieu chua') >= 0 && t.indexOf('dong bo') >= 0) ||
                        (t.indexOf('dong bo du lieu') >= 0 && (t.indexOf('chua') >= 0 || t.indexOf('loi') >= 0 || t.indexOf('khong') >= 0 || t.indexOf('that bai') >= 0 || t.indexOf('cho') >= 0 || t.indexOf('thu lai') >= 0 || t.indexOf('tai lai') >= 0)) ||
                        t.indexOf('dong bo that bai') >= 0 || t.indexOf('that bai dong bo') >= 0 ||
                        t.indexOf('lech du lieu') >= 0 || t.indexOf('lech phien') >= 0 ||
                        t.indexOf('unsynced') >= 0 || t.indexOf('not synced') >= 0 ||
                        t.indexOf('desync') >= 0 || t.indexOf('sync fail') >= 0 ||
                        t.indexOf('sync error') >= 0 || t.indexOf('out of sync') >= 0) {
                        return true;
                    }
                    return false;
                };

                var st = window.__vlmDesyncState;
                if (!st) {
                    st = window.__vlmDesyncState = {
                        warnAt: 0,
                        warnText: '',
                        lastPosSig: '',
                        lastMoveAt: Date.now(),
                        stillSince: 0,
                        lastRecoverAt: 0
                    };
                }

                var recordNotice = function(rawText) {
                    if (!isSyncWarningText(rawText)) return false;
                    st.warnAt = Date.now();
                    st.warnText = String(rawText).replace(/\s+/g, ' ').trim().slice(0, 120);
                    return true;
                };

                if (!window.__vlmDesyncObserverInstalled && typeof MutationObserver === 'function' && document.body) {
                    window.__vlmDesyncObserverInstalled = true;
                    var noticeSel = '#toast, .toast, .msg, [role="alert"], .alert, .notice, .popup, #modal, #mBody, #cfModal, #cModal, #u20log, #logBox, #u20lines';
                    var obs = new MutationObserver(function(muts) {
                        try {
                            for (var i = 0; i < muts.length; i++) {
                                var m = muts[i];
                                if (m.type === 'childList' && m.addedNodes) {
                                    for (var j = 0; j < m.addedNodes.length; j++) {
                                        var nd = m.addedNodes[j];
                                        if (!nd) continue;
                                        var el = nd.nodeType === 1 ? nd : nd.parentElement;
                                        if (el && el.closest && el.closest(noticeSel)) {
                                            recordNotice(nd.textContent || '');
                                        }
                                    }
                                } else if (m.type === 'characterData' && m.target && m.target.parentElement) {
                                    var p = m.target.parentElement;
                                    if (p.closest && p.closest(noticeSel)) {
                                        recordNotice(m.target.textContent || p.textContent || '');
                                    }
                                }
                            }
                        } catch (eM) {}
                    });
                    obs.observe(document.body, { childList: true, subtree: true, characterData: true });
                }

                $REAL_IN_GAME_HELPER_JS
                var inGame = __vlmIsReallyInGame();
                if (!inGame || window.__vlmExitingGame) return 'NOT_IN_GAME';

                // Quet bo sung thong bao dang hien (toast / alert / modal / 4 dong log cuoi)
                var scanSelectors = ['#toast', '.toast', '.msg', '[role="alert"]', '.alert', '.notice', '#cfModal', '#cModal'];
                for (var si = 0; si < scanSelectors.length; si++) {
                    var foundNodes = document.querySelectorAll(scanSelectors[si]);
                    for (var ni = 0; ni < foundNodes.length; ni++) {
                        recordNotice(foundNodes[ni].textContent || '');
                    }
                }
                var md = document.getElementById('modal');
                var isStealth = !!(document.documentElement && document.documentElement.classList && document.documentElement.classList.contains('__vlm-stealth'));
                if (!isStealth && md && !md.classList.contains('hidden')) {
                    recordNotice((document.getElementById('mBody') || md).textContent || '');
                }
                var logIds = ['u20log', 'logBox', 'u20lines'];
                for (var li = 0; li < logIds.length; li++) {
                    var lb = document.getElementById(logIds[li]);
                    if (lb && lb.children) {
                        var startIdx = Math.max(0, lb.children.length - 4);
                        for (var ci = startIdx; ci < lb.children.length; ci++) {
                            recordNotice(lb.children[ci].textContent || '');
                        }
                    }
                }

                var now = Date.now();
                var townBar = document.getElementById('townBar');
                var live = (window.__VLM_GAME_STATE__ && typeof window.__VLM_GAME_STATE__.getLive === 'function')
                    ? window.__VLM_GAME_STATE__.getLive()
                    : null;

                if ((townBar && townBar.offsetParent !== null) || (live && (live.town || live.mode === 'town' || live.dead))) {
                    st.stillSince = 0;
                    window.__vlmEmptyMapSince = 0;
                    return 'TOWN_OR_DEAD';
                }
                if (live && (live.inTransition || live.inWorldBossArena || live.inVa || live.inVuotAi || live.vaPreparing || live.rewardBusy || live.pendingTx || live.storageFrozen || live.jobsBusy || live.mapAvailable === false)) {
                    window.__vlmEmptyMapSince = 0;
                } else if (live && live.enemyCount === 0 && live.rawEnemyCount === 0 &&
                           !(document.body && document.body.classList && document.body.classList.contains('u20win'))) {
                    if (!window.__vlmEmptyMapSince) window.__vlmEmptyMapSince = now;
                    var lastEmpRel = 0;
                    try { lastEmpRel = parseInt(sessionStorage.getItem('__vlm_empty_map_reload_at') || '0', 10) || 0; } catch (eEmpSs) {}
                    if (now - window.__vlmEmptyMapSince >= 10000 && (!lastEmpRel || now - lastEmpRel >= 45000) && !window.__vlmEmptyMapHealthPending) {
                        window.__vlmEmptyMapHealthPending = true;
                        fetch('/api/health', { cache: 'no-store' }).then(function(r) {
                            window.__vlmEmptyMapHealthPending = false;
                            if (r && r.ok) {
                                window.__vlmEmptyMapSince = 0;
                                try { sessionStorage.setItem('__vlm_empty_map_reload_at', String(Date.now())); } catch (eEmpW) {}
                                __vlmBumpRecoveryCount();
                                if (window.AndroidBridge && window.AndroidBridge.onGameLog) {
                                    window.AndroidBridge.onGameLog(tabIdx, "🔄 Toàn map không có quái (10s) — tự tải lại tab...");
                                }
                                try {
                                    if (typeof $ === 'function' &&
                                        !(typeof localEquipmentSourceActive === 'function' && localEquipmentSourceActive()) &&
                                        !(typeof localRewardBusy !== 'undefined' && localRewardBusy) &&
                                        !(typeof localRewardPending === 'function' && localRewardPending()) &&
                                        (!window.localGameStorage || !window.localGameStorage.frozen)) {
                                        $();
                                    }
                                } catch (eEmpS) {}
                                try { location.reload(); } catch (eEmpR) {}
                            }
                        }).catch(function() { window.__vlmEmptyMapHealthPending = false; });
                        return 'EMPTY_MAP_CHECKING';
                    }
                } else {
                    window.__vlmEmptyMapSince = 0;
                }
                if (live && (live.inWb || live.inDg || live.inWorldBossArena || live.inVa || live.inVuotAi || live.vaPreparing)) {
                    st.stillSince = 0;
                    return 'IN_WEEKLY_BOSS';
                }

                // 1. Kiem tra ban do khong hien quai
                var noMonsters = false;
                if (live && typeof live.enemyCount === 'number' && live.enemyCount >= 0) {
                    noMonsters = (live.enemyCount === 0);
                } else if (!window.__vlmHideMap) {
                    var cvs = document.querySelectorAll('canvas');
                    for (var k = 0; k < cvs.length; k++) {
                        var cv = cvs[k];
                        var r = cv.getBoundingClientRect ? cv.getBoundingClientRect() : null;
                        if (!r || r.width < 36 || r.width > 260 || r.height < 32 || r.height > 240) continue;
                        if (r.right <= (window.innerWidth || 800) * 0.5 || r.top >= (window.innerHeight || 480) * 0.48) continue;
                        try {
                            var ctx = cv.getContext('2d');
                            if (ctx && cv.width > 0 && cv.height > 0) {
                                var px = ctx.getImageData(0, 0, cv.width, cv.height).data;
                                var redDots = 0;
                                for (var pi = 0; pi < px.length; pi += 16) {
                                    if (px[pi + 3] >= 140 && px[pi] >= 120 && (px[pi] - px[pi + 1]) >= 48 && (px[pi] - px[pi + 2]) >= 48) {
                                        redDots++;
                                        break;
                                    }
                                }
                                noMonsters = (redDots === 0);
                                break;
                            }
                        } catch (eMini) {}
                    }
                }

                // 2. Kiem tra nhan vat dung im
                var xpTxt = (document.getElementById('xpTxt')?.textContent || '').trim();
                var stgTxt = (document.getElementById('stageLbl')?.textContent || '').trim();
                var posSig = live
                    ? ((live.posX !== null ? live.posX : '') + ',' + (live.posY !== null ? live.posY : '') + '|' + (live.totalKills | 0) + '|' + xpTxt + '|' + stgTxt)
                    : (xpTxt + '|' + stgTxt);

                if (!st.lastPosSig || posSig !== st.lastPosSig) {
                    st.lastPosSig = posSig;
                    st.lastMoveAt = now;
                    st.stillSince = 0;
                    return 'MOVING';
                }

                if (noMonsters) {
                    if (!st.stillSince) st.stillSince = now;
                } else {
                    st.stillSince = 0;
                }

                var hasRecentWarn = st.warnAt > 0 && (now - st.warnAt <= 120000);
                var stillMs = st.stillSince ? (now - st.stillSince) : 0;
                if (hasRecentWarn && noMonsters && stillMs >= 15000 && (now - (st.lastRecoverAt || 0) >= 60000)) {
                    st.lastRecoverAt = now;
                    st.warnAt = 0;
                    st.stillSince = 0;
                    var reason = st.warnText || 'Chưa đồng bộ dữ liệu, bản đồ không có quái & nhân vật đứng im';
                    if (window.AndroidBridge && window.AndroidBridge.onSyncDesyncRecoveryNeeded) {
                        window.AndroidBridge.onSyncDesyncRecoveryNeeded(tabIdx, reason);
                    } else {
                        try { location.reload(); } catch (eRel) {}
                    }
                    return 'RECOVERY_TRIGGERED';
                }
                return 'OK';
            } catch (eDw) {
                return 'ERR';
            }
        })();
        """.trimIndent()
    }

    fun buildPeriodicWatchdogAndScanScript(tabIndex: Int): String {
        val guardJs = buildAutoCombatGuardScript()
        val desyncJs = buildDesyncWatchdogScript(tabIndex)
        val bootstrapNoticeJs = buildBootstrapNoticeHandlerJs(fromWatchdog = true)
        return """
        (function() {
            try {
                try { $guardJs } catch(eG) {}
                try { $desyncJs } catch(eDw) {}
                const tabIdx = $tabIndex;
                $bootstrapNoticeJs
                if (document.getElementById('accountGate') || document.getElementById('csel')) {
                    if (window.AndroidBridge && window.AndroidBridge.onGameKickedDetected) {
                        window.AndroidBridge.onGameKickedDetected(tabIdx);
                    }
                    return "AUTH_OR_CSEL_DETECTED";
                }
                const activeEl = document.activeElement;
                if (activeEl) {
                    const tag = (activeEl.tagName || '').toUpperCase();
                    if (tag === 'SELECT' || tag === 'INPUT' || tag === 'TEXTAREA') {
                        return "USER_IS_INTERACTING";
                    }
                }
                
                if (window.__isUserTouching) {
                    return "USER_IS_TOUCHING_FROM_KOTLIN";
                }

                function norm(str) {
                    return (str || '').toString().toLowerCase().normalize('NFC').replace(/\s+/g, ' ').trim();
                }

                function noAccent(str) {
                    return norm(str)
                        .normalize('NFD')
                        .replace(/[\u0300-\u036f]/g, '')
                        .replace(/đ/g, 'd');
                }

                function isVisible(el) {
                    if (!el || !el.isConnected) return false;
                    if ((el.type || '').toLowerCase() === 'hidden') return false;
                    const tag = (el.tagName || '').toUpperCase();
                    try {
                        if (el.getClientRects().length === 0 && tag !== 'BODY') {
                            return false;
                        }
                    } catch(e) {}
                    let cur = el;
                    while (cur && cur !== document.body && cur !== document.documentElement) {
                        if (cur.hidden === true) return false;
                        try {
                            const style = window.getComputedStyle(cur);
                            if (style && (style.display === 'none' || style.visibility === 'hidden' || style.visibility === 'collapse' || parseFloat(style.opacity) === 0)) {
                                return false;
                            }
                        } catch(e) {}
                        cur = cur.parentElement;
                    }
                    const isFormOrBtn = (tag === 'INPUT' || tag === 'BUTTON' || tag === 'SELECT' || tag === 'TEXTAREA' || el.getAttribute('role') === 'button');
                    try {
                        const rect = el.getBoundingClientRect();
                        if (isFormOrBtn) {
                            if (rect.height > 0 || rect.width > 0 || el.offsetParent !== null) return true;
                            if (el.parentElement) {
                                const pRect = el.parentElement.getBoundingClientRect();
                                return pRect.height > 0 || pRect.width > 0;
                            }
                        }
                        return rect.width > 1 && rect.height > 1;
                    } catch(e) {
                        return el.offsetParent !== null;
                    }
                }

                function realClick(el) {
                    if (!el) return;
                    const target = el.closest('button, [role="button"], a, input[type="button"], input[type="submit"]') || el;
                    try {
                        const rect = target.getBoundingClientRect();
                        const cx = rect.left + Math.max(2, rect.width / 2);
                        const cy = rect.top + Math.max(2, rect.height / 2);
                        ['pointerdown', 'mousedown', 'pointerup', 'mouseup'].forEach(type => {
                            try {
                                target.dispatchEvent(new MouseEvent(type, {
                                    view: window, bubbles: true, cancelable: true, clientX: cx, clientY: cy, buttons: 1
                                }));
                            } catch(e) {}
                        });
                    } catch(e) {}
                    if (typeof target.click === 'function') {
                        try { target.click(); } catch(e) {}
                    }
                }

                function cleanText(txt) {
                    if (!txt) return "";
                    return txt.replace(/\n+/g, ' ').replace(/\s+/g, ' ').trim();
                }

                if (!window.__vlScanSt) {
                    window.__vlScanSt = { t: 0, st: null };
                    window.addEventListener('message', function (msgEvt) {
                        try {
                            if (msgEvt.source !== window) return;
                            const d = msgEvt.data;
                            if (!d || d.vlm !== 'st' || !d.st || typeof d.st !== 'object') return;
                            window.__vlScanSt.st = d.st;
                            window.__vlScanSt.t = Date.now();
                        } catch (errSt) {}
                    });
                }
                const stAge = window.__vlScanSt ? (Date.now() - (window.__vlScanSt.t || 0)) : 1e9;
                const stp = (window.__vlScanSt && stAge < 15000) ? window.__vlScanSt.st : null;
                const stInGame = !!(stp && stp.o === 'game');
                const stOutGame = !!(stp && stAge < 5000 && (stp.o === 'dangnhap' || stp.o === 'menu'));
                const modalEl = document.getElementById('modal');
                const isStealth = !!(document.documentElement && document.documentElement.classList && document.documentElement.classList.contains('__vlm-stealth'));
                const modalOpen = !isStealth && !!(modalEl && !modalEl.classList.contains('hidden'));

                // Tránh đọc document.body.innerText (gây layout reflow nặng) khi stp đã xác nhận in-game
                // và không có modal bật; chỉ đọc nội dung #modal hoặc khi chưa vào game.
                let bodyText = '';
                if (!stInGame) {
                    bodyText = document.body ? (document.body.innerText || '') : '';
                    for (const chatId of ['chatLines', 'u20lines', 'u20log', 'chatBox', 'logBox']) {
                        const cel = document.getElementById(chatId);
                        if (cel && cel.innerText) bodyText = bodyText.split(cel.innerText).join(' ');
                    }
                } else if (modalOpen) {
                    bodyText = modalEl.innerText || modalEl.textContent || '';
                }
                const bodyNA = bodyText ? noAccent(bodyText) : '';
                const allElements = Array.from(
                    document.querySelectorAll(
                        (!stInGame || modalOpen)
                            ? 'button, [role="button"], a, div, span, p, label'
                            : 'button, [role="button"], a'
                    )
                );

                for (const el of allElements) {
                    const txt = (el.textContent || el.innerText || '').replace(/\s+/g, ' ').trim();
                    if (!txt || txt.length > 35) continue;
                    const isRetryBtn = (txt === 'Thử lại' || txt === 'Kết nối lại' || txt === 'Tải lại');
                    if (txt === 'Chơi ở đây' || txt === 'Chơi ở tab này' ||
                        txt === 'Đăng nhập lại' ||
                        txt.includes('Chơi ở đây') || txt.includes('Chơi ở tab này') ||
                        txt.includes('Tiếp tục ở đây') || txt.includes('Kết nối lại') ||
                        isRetryBtn) {
                        if (!isVisible(el)) continue;
                        if (isRetryBtn) {
                            const nowRt = Date.now();
                            let lastRt = 0;
                            try { lastRt = parseInt(sessionStorage.getItem('__vl_retry_at') || '0', 10) || 0; } catch(eRt) {}
                            if (nowRt - lastRt < 25000) continue;
                            try { sessionStorage.setItem('__vl_retry_at', String(nowRt)); } catch(eRt2) {}
                        }
                        realClick(el);
                        if (window.AndroidBridge && window.AndroidBridge.onGameLog) {
                            window.AndroidBridge.onGameLog(tabIdx, "⚡ Đã tự bấm [" + txt + "] tiếp tục phiên chơi");
                        }
                        return "CLICKED_PLAY_HERE";
                    }
                }

                if (bodyText && (bodyText.includes('Tài khoản đang mở ở nơi khác') || bodyText.includes('đang mở ở máy / tab khác') || bodyNA.includes('mat ket noi') || bodyNA.includes('ket noi bi ngat') || bodyNA.includes('phien het han') || bodyNA.includes('phien da het han') || bodyNA.includes('phien choi da ket thuc') || bodyNA.includes('da dang nhap o noi khac'))) {
                    for (const el of allElements) {
                        const txt = (el.textContent || el.innerText || '').replace(/\s+/g, ' ').trim();
                        if (!txt || txt.length > 35) continue;
                        if (txt.includes('Chơi ở đây') || txt.includes('Chơi ở tab') || txt.includes('Tiếp tục') || txt.includes('Kết nối lại') || txt === 'Đăng nhập lại' || txt === 'Thử lại' || txt === 'Đồng ý') {
                            if (!isVisible(el)) continue;
                            realClick(el);
                            if (window.AndroidBridge && window.AndroidBridge.onGameLog) {
                                window.AndroidBridge.onGameLog(tabIdx, "⚡ Khôi phục phiên: Đã chọn [" + txt + "]");
                            }
                            return "CLICKED_PLAY_HERE";
                        }
                    }
                }

                function visById(id) {
                    const e = document.getElementById(id);
                    return !!(e && isVisible(e));
                }
                const gateMarkup = !!(document.getElementById('ngStart') || document.getElementById('ngU') ||
                                      document.getElementById('ngP') || document.getElementById('csel'));
                const gateOnScreen = visById('ngStart') || visById('ngU') || visById('ngP') || visById('csel');

                if (gateMarkup) {
                    if (gateOnScreen || stOutGame) {
                        if (window.AndroidBridge && window.AndroidBridge.onGameKickedDetected) {
                            window.AndroidBridge.onGameKickedDetected(tabIdx);
                        }
                        return "KICKED_DETECTED";
                    }
                } else if (!stInGame) {
                    let isStartOrLoginVisible = bodyNA.includes('bat dau tro choi') ||
                                                bodyNA.includes('dang ky tai khoan') ||
                                                bodyNA.includes('chua co tai khoan') ||
                                                bodyNA.includes('moi tai khoan 1 nhan vat') ||
                                                bodyNA.includes('nho tai khoan') ||
                                                bodyNA.includes('hien mat ma') ||
                                                bodyNA.includes('tao nhan vat');

                    if (!isStartOrLoginVisible) {
                        for (const el of allElements) {
                            const rawTxt = (el.textContent || el.innerText || '').replace(/\s+/g, ' ').trim();
                            if (!rawTxt || rawTxt.length > 35) continue;
                            const tNA = noAccent(rawTxt);
                            if (tNA === 'bat dau tro choi' || tNA === 'dang ky tai khoan' || tNA === 'xac dinh' || tNA === 'tao nhan vat') {
                                if (isVisible(el)) {
                                    isStartOrLoginVisible = true;
                                    break;
                                }
                            }
                        }
                    }

                    if (!isStartOrLoginVisible) {
                        const visibleAuthInputs = Array.from(document.querySelectorAll('input')).filter(inp => {
                            if (inp.readOnly || inp.disabled) return false;
                            const nid = (inp.id || '').toLowerCase();
                            if (nid === 'nau' || nid === 'nap') return false;
                            const t = (inp.type || '').toLowerCase();
                            if (['hidden', 'checkbox', 'radio', 'button', 'submit'].includes(t)) return false;
                            if (!isVisible(inp)) return false;
                            if (t === 'password') return true;
                            const pTxt = inp.parentElement ? (inp.parentElement.textContent || inp.parentElement.innerText || '') : '';
                            const meta = noAccent((inp.placeholder || '') + ' ' + (inp.name || '') + ' ' + (inp.id || '') + ' ' + pTxt);
                            return meta.includes('mat ma') || meta.includes('mat khau') || meta.includes('password') || meta.includes('tai khoan');
                        });
                        if (visibleAuthInputs.length > 0) {
                            isStartOrLoginVisible = true;
                        }
                    }

                    if (isStartOrLoginVisible) {
                        if (window.AndroidBridge && window.AndroidBridge.onGameKickedDetected) {
                            window.AndroidBridge.onGameKickedDetected(tabIdx);
                        }
                        return "KICKED_DETECTED";
                    }
                }

                let charName = '';
                let sect = '';
                let level = '';
                let expPercent = '';
                let daiHongBao = '';
                let hongBao = '';
                let thapRecord = '';
                let bossHoangKim = '';
                let daTauQuest = '';
                let currentModeText = "Idle";

                if (stp) {
                    if (stp.ten) charName = cleanText(String(stp.ten)).slice(0, 25);
                    if (stp.phaiTen) sect = cleanText(String(stp.phaiTen));
                    else if (typeof stp.phai === 'string') sect = cleanText(stp.phai);
                    if (stp.cap !== undefined && stp.cap !== null && stp.cap !== '') level = String(stp.cap | 0);
                    if (typeof stp.xpp === 'number' && isFinite(stp.xpp)) expPercent = String(stp.xpp) + '%';
                    if (stp.dt && stp.dt.length === 2) {
                        daTauQuest = 'Hôm nay ' + (stp.dt[0] | 0) + '/' + (stp.dt[1] | 0);
                    }
                    if (stp.o === 'uythac') {
                        currentModeText = "💤 Đang uỷ thác";
                    }
                }

                if (!level) {
                    const lvEl = document.getElementById('lvS') || document.getElementById('lv');
                    const lvTxt = lvEl ? cleanText(lvEl.textContent || '') : '';
                    if (/^\d+$/.test(lvTxt)) level = lvTxt;
                }
                if (!expPercent) {
                    const xpEl = document.getElementById('xpTxt');
                    const xpTxt = xpEl ? cleanText(xpEl.textContent || '') : '';
                    if (/^\d+(?:[.,]\d+)?%$/.test(xpTxt)) expPercent = xpTxt.replace(',', '.');
                }

                if (!stp) {
                    const NAME_SCAN_LIMIT = 400;
                    function isNameLikeText(txt, txtNA) {
                        if (txt.length < 2 || txt.length > 25) return false;
                        if (/^\d+$/.test(txt)) return false;
                        if (txtNA.includes('luc tay') || txtNA.includes('chien luc') || txtNA.includes('che do') ||
                            txtNA.includes('may chu') || txtNA.includes('vo lam') || txtNA.includes('tai khoan') ||
                            txtNA.includes('mat ma') || txtNA.includes('bat dau') || txtNA.includes('dang ky')) return false;
                        if (txt.includes('Cấp') || txt.includes('HP') || txt.includes('MP') || txt.includes('EXP')) return false;
                        return true;
                    }
                    function scanCharNameIn(nodes) {
                        for (const el of nodes) {
                            if (el.children && el.children.length > 2) continue;
                            const txt = cleanText(el.textContent || '');
                            if (!txt) continue;
                            const txtNA = noAccent(txt);
                            if (!isNameLikeText(txt, txtNA)) continue;
                            const parentText = el.parentElement ? (el.parentElement.textContent || '') : '';
                            const parentNA = noAccent(parentText);
                            if ((parentText.includes('Cấp') || parentText.includes('Lv') || parentText.includes('%')) && !parentNA.includes('luc tay 0')) {
                                if (isVisible(el)) return txt;
                            }
                        }
                        return '';
                    }
                    charName = scanCharNameIn(
                        Array.from(document.querySelectorAll('.player-name, .character-name, .font-bold, .text-yellow-400, .text-amber-400')).slice(0, NAME_SCAN_LIMIT)
                    );
                    if (!charName) {
                        charName = scanCharNameIn(Array.from(document.querySelectorAll('span, div')).slice(0, NAME_SCAN_LIMIT));
                    }

                    const levelMatch = bodyText.match(/(?:Cấp|Lv\.?|Level)\s*:?\s*(\d+)/i) || bodyText.match(/(\d{1,3})\s*(?:cấp|level)/i);
                    if (levelMatch) level = levelMatch[1];
                    const expMatch = bodyText.match(/(\d+(?:\.\d+)?)\s*%/);
                    if (expMatch) expPercent = expMatch[1] + '%';

                    const daiHbMatch = bodyText.match(/Đại\s*hồng\s*bao\s*:?\s*(\d+)/i) || bodyText.match(/🧧\s*Đại\s*:?\s*(\d+)/i);
                    if (daiHbMatch) daiHongBao = daiHbMatch[1];

                    const hbMatch = bodyText.match(/(?:Hồng\s*bao|Bao\s*lì\s*xì)\s*:?\s*(\d+)/i) || bodyText.match(/🧧\s*:?\s*(\d+)/i);
                    if (hbMatch) hongBao = hbMatch[1];

                    const thapMatch = bodyText.match(/(?:Kỷ\s*lục\s*tầng\s*tháp|Thiên\s*Bảo\s*Khố|Tầng\s*tháp|Tháp)\s*:?\s*([^\n,]{1,20})/i);
                    if (thapMatch) thapRecord = cleanText(thapMatch[1]);

                    const bossMatch = bodyText.match(/(?:Boss\s*Hoàng\s*Kim|Boss\s*HK)\s*:?\s*(\d+)/i);
                    if (bossMatch) bossHoangKim = bossMatch[1];

                    const daTauMatch = bodyText.match(/(?:Dã\s*Tẩu|Nhiệm\s*vụ\s*Dã\s*Tẩu)\s*:?\s*([^\n,]{1,25})/i);
                    if (daTauMatch) daTauQuest = cleanText(daTauMatch[1]);
                }

                if (!sect) {
                    const sects = ['Thiếu Lâm', 'Thiên Vương Bang', 'Thiên Vương', 'Đường Môn', 'Ngũ Độc', 'Nga Mi', 'Thuý Yên', 'Thúy Yên', 'Cái Bang', 'Thiên Nhẫn', 'Võ Đang', 'Côn Lôn', 'Đoàn Thị'];
                    for (const s of sects) {
                        if (bodyText.includes(s)) {
                            sect = s;
                            break;
                        }
                    }
                }

                if (currentModeText === "Idle" && (!stp || stp.o === 'game')) {
                    var modeBtn = document.getElementById('mswBtn');
                    if (modeBtn) {
                        var modeTxt = cleanText(modeBtn.textContent || '');
                        modeTxt = modeTxt.replace(/^Chế\s*Độ\s*:\s*/i, '').replace(/[▴▾]/g, '').trim();
                        if (modeTxt) currentModeText = modeTxt;
                    }
                    var stageEl = document.getElementById('stageLbl');
                    var stageTxt = stageEl ? cleanText(stageEl.textContent || '') : '';
                    if (stageTxt.indexOf('⛵') >= 0 || stageTxt.indexOf('Phong Lăng') >= 0) {
                        currentModeText = "⛵ Đang đi thuyền";
                    }
                }

                var statusMsg = '🟢 Đang chạy ổn định';
                var stO = stp ? String(stp.o || '') : '';
                if (stO === 'dangnhap') statusMsg = '🔑 Đang đăng nhập (chưa vào game)';
                else if (stO === 'menu') statusMsg = '📋 Đang ở menu chọn nhân vật';
                else if (stO === 'uythac') statusMsg = '💤 Đang uỷ thác';
                else if (currentModeText !== "Idle") statusMsg = '🟢 ' + currentModeText;
                
                let tasksStr = '';
                try {
                    const vnDay = function () {
                        var v = new Date(Date.now() + 7 * 3600e3 - 1000);
                        return v.getUTCFullYear() + '-' + (v.getUTCMonth() + 1) + '-' + v.getUTCDate();
                    };
                    const vnTradeDay = function () {
                        var v = new Date(Date.now() + 7 * 3600e3);
                        return v.getUTCFullYear() + '-' + (v.getUTCMonth() + 1) + '-' + v.getUTCDate();
                    };
                    const getStat = function(k) {
                        try {
                            var who = stp && stp.ten ? String(stp.ten) : '';
                            var key = 'vlm_auto_' + (who ? who + '_' : '') + k;
                            var o = JSON.parse(localStorage.getItem(key) || 'null');
                            var dayRef = (k === 'theGd') ? vnTradeDay() : vnDay();
                            return o && o.d === dayRef ? (o.n | 0) : 0;
                        } catch(e) { return 0; }
                    };
                    let tasks = [];
                    let notDone = [];
                    let theGd = getStat('theGd'); if (theGd > 0) tasks.push('Thẻ GD');
                    let pbx = getStat('pbx'); if (pbx > 0) tasks.push('Phó bản'); else notDone.push('Phó bản');
                    let k2k = getStat('k2k'); if (k2k > 0) tasks.push('KNB khóa');
                    let lb = getStat('lb'); if (lb > 0) tasks.push('Lệnh Bài');
                    let knb = getStat('knb'); if (knb > 0) tasks.push('KNB');
                    let qht = getStat('qht'); if (qht > 0) tasks.push('Quế Hoa Tửu(' + qht + ')');
                    
                    if (tasks.length === 0) tasks.push('Chưa có');
                    tasksStr = tasks.join(', ');
                    if (notDone.length > 0) tasksStr += ' | Chưa xong: ' + notDone.join(', ');
                } catch(e) {}

                if (window.AndroidBridge && window.AndroidBridge.onGameStateScanned) {
                    var expPerHourPct = 0;
                    try {
                        var curLvN = parseInt(level, 10) || 0;
                        var curXpN = parseFloat(expPercent) || 0;
                        if (curLvN > 0) {
                            var totPct = curLvN * 100 + curXpN;
                            var nowExpTs = Date.now();
                            if (!window.__vlmExpBaseline || totPct < window.__vlmExpBaseline.total) {
                                window.__vlmExpBaseline = { total: totPct, at: nowExpTs };
                            } else {
                                var elapExpSec = (nowExpTs - window.__vlmExpBaseline.at) / 1000;
                                if (elapExpSec >= 45) {
                                    expPerHourPct = Math.max(0, Math.round(((totPct - window.__vlmExpBaseline.total) / elapExpSec) * 3600));
                                }
                            }
                        }
                    } catch (eExp) {}
                    window.AndroidBridge.onGameStateScanned(tabIdx, JSON.stringify({
                        isOnline: true,
                        characterName: charName,
                        sect: sect,
                        level: level,
                        expPercent: expPercent,
                        daiHongBao: daiHongBao,
                        hongBao: hongBao,
                        thapRecord: thapRecord,
                        bossHoangKim: bossHoangKim,
                        daTauQuest: daTauQuest,
                        tasksCompleted: tasksStr,
                        lastStatus: statusMsg,
                        expPerHourPct: expPerHourPct,
                        recoveryCount: (function() { try { var d = new Date(Date.now() + 7 * 3600000); return parseInt(sessionStorage.getItem('__vlm_rec_cnt_' + d.getUTCFullYear() + '-' + (d.getUTCMonth() + 1) + '-' + d.getUTCDate()) || '0', 10) || 0; } catch (eRc) { return window.__vlmRecoveryCount || 0; } })()
                    }));
                }
                return "SCANNED_SUCCESS";
            } catch(e) {
                return "ERROR: " + e.message;
            }
        })();
        """.trimIndent()
    }

    fun buildDomGarbageCollectionScript(): String {
        return """
        (function() {
            try {
                const ae = document.activeElement;
                if (ae) {
                    const t = (ae.tagName || '').toUpperCase();
                    if (t === 'INPUT' || t === 'TEXTAREA' || t === 'SELECT' || ae.isContentEditable) return;
                }
                const chatSelectors = ['#chatLines', '#u20lines', '#logBox', '#u20log'];
                for (const selector of chatSelectors) {
                    const containers = document.querySelectorAll(selector);
                    containers.forEach(container => {
                        const items = Array.from(container.children);
                        if (items.length > 12) {
                            const toRemove = items.length - 12;
                            for (let i = 0; i < toRemove; i++) {
                                if (items[i] && items[i].remove) {
                                    items[i].remove();
                                }
                            }
                        }
                    });
                }
                const maxFloating = 4;
                const floatingSelectors = ['.floating-text', '.damage-text', '.damage-number', '.hit-fx', '.particle'];
                for (const sel of floatingSelectors) {
                    const nodes = document.querySelectorAll(sel);
                    if (nodes.length > maxFloating) {
                        for (let i = 0; i < nodes.length - maxFloating; i++) {
                            try { nodes[i].remove(); } catch(e) {}
                        }
                    }
                }
            } catch(e) {}
        })();
        """.trimIndent()
    }

    fun buildRenderOptimizationScript(hideMap: Boolean): String {
        val hMap = if (hideMap) "true" else "false"
        return """
        (function(hideMap) {
            try {
                window.__vlmHideMap = !!hideMap;
                window.__vlmThermalEco = true;

                try {
                    const root = document.documentElement;
                    if (root && root.classList) {
                        root.classList.toggle('__vlm-hide-map', !!hideMap);
                    }
                } catch(eCls) {}

                const styleId = '__vlm_render_opt_css';
                if (!document.getElementById(styleId) && (document.head || document.documentElement)) {
                    const st = document.createElement('style');
                    st.id = styleId;
                    st.textContent = `
                        html.__vlm-hide-map #mapCanvas,
                        html.__vlm-hide-map #bgCanvas,
                        html.__vlm-hide-map #terrainCanvas,
                        html.__vlm-hide-map #worldMap,
                        html.__vlm-hide-map #minimap,
                        html.__vlm-hide-map .minimap,
                        html.__vlm-hide-map .map-bg,
                        html.__vlm-hide-map .map-layer,
                        html.__vlm-hide-map .tile-layer,
                        html.__vlm-hide-map [data-layer="map"],
                        html.__vlm-hide-map img[src*="/map" i],
                        html.__vlm-hide-map img[src*="bando" i],
                        html.__vlm-hide-map img[src*="terrain" i],
                        html.__vlm-hide-map img[src*="tile" i] {
                            display: none !important;
                            visibility: hidden !important;
                            opacity: 0 !important;
                        }
                        html.__vlm-hide-map body,
                        html.__vlm-hide-map #game,
                        html.__vlm-hide-map #stage,
                        html.__vlm-hide-map #arena,
                        html.__vlm-hide-map .game-stage,
                        html.__vlm-hide-map canvas {
                            background-color: #000 !important;
                            background-image: none !important;
                        }
                    `;
                    (document.head || document.documentElement).appendChild(st);
                }

                if (window.__vlmCanvasOptInstalled) return;
                window.__vlmCanvasOptInstalled = true;

                const classCache = (typeof WeakMap === 'function') ? new WeakMap() : null;
                const mapPatterns = (typeof WeakSet === 'function') ? new WeakSet() : null;
                const mapRe = /\/map|bando|terrain|ground|tile|backdrop|scenebg|\/bg\/|_bg|background|worldmap|minimap/i;

                function isMapSource(img) {
                    if (!img) return false;
                    if (classCache && classCache.has(img)) return classCache.get(img);
                    let isMap = false;
                    try {
                        const ds = img.dataset || {};
                        const rawSrc = typeof img.currentSrc === 'string' && img.currentSrc
                            ? img.currentSrc
                            : (typeof img.src === 'string' ? img.src : '');
                        const shortSrc = rawSrc.indexOf('data:') === 0 ? '' : rawSrc.slice(0, 180);
                        const meta = (
                            shortSrc + ' ' +
                            (img.id || '') + ' ' +
                            (typeof img.className === 'string' ? img.className : '') + ' ' +
                            (img.alt || '') + ' ' +
                            (ds.type || '') + ' ' + (ds.kind || '') + ' ' + (ds.layer || '') + ' ' + (ds.role || '')
                        );
                        if (meta.trim()) {
                            isMap = mapRe.test(meta);
                        }
                    } catch(e) {}
                    if (classCache && typeof img === 'object') {
                        try { classCache.set(img, isMap); } catch(e2) {}
                    }
                    return isMap;
                }

                function shouldSkipAllRender() {
                    return !!(window.__isSleepMode || window.__isAppInBackground);
                }

                function ensureClearedForFrame(ctx, origClear) {
                    const cv = ctx.canvas;
                    if (!cv) return;
                    const seq = window.__vlmFrameSeq || 0;
                    if (seq && cv.__vlmClearedSeq !== seq) {
                        cv.__vlmClearedSeq = seq;
                        try { origClear.call(ctx, 0, 0, cv.width, cv.height); } catch(e) {}
                    }
                }

                if (typeof CanvasRenderingContext2D !== 'undefined' && CanvasRenderingContext2D.prototype) {
                    const proto = CanvasRenderingContext2D.prototype;
                    const origClearRect = proto.clearRect;
                    const origDrawImage = proto.drawImage;
                    const origFillRect = proto.fillRect;
                    const origStrokeRect = proto.strokeRect;
                    const origFillText = proto.fillText;
                    const origStrokeText = proto.strokeText;
                    const origFill = proto.fill;
                    const origStroke = proto.stroke;
                    const origCreatePattern = proto.createPattern;

                    proto.clearRect = function(x, y, w, h) {
                        if (shouldSkipAllRender()) return;
                        try {
                            const cv = this.canvas;
                            if (cv && w >= cv.width * 0.5 && h >= cv.height * 0.5) {
                                cv.__vlmClearedSeq = window.__vlmFrameSeq || 0;
                            }
                        } catch(e) {}
                        return origClearRect.apply(this, arguments);
                    };

                    if (origCreatePattern) {
                        proto.createPattern = function(image, repetition) {
                            const pat = origCreatePattern.apply(this, arguments);
                            try {
                                if (pat && mapPatterns && isMapSource(image)) {
                                    mapPatterns.add(pat);
                                }
                            } catch(e) {}
                            return pat;
                        };
                    }

                    proto.drawImage = function(img) {
                        if (shouldSkipAllRender()) return;
                        if (this.shadowBlur > 0) this.shadowBlur = 0;
                        if (window.__vlmHideMap) {
                            ensureClearedForFrame(this, origClearRect);
                            if (isMapSource(img)) return;
                            try {
                                const cv = this.canvas;
                                let dw = 0, dh = 0;
                                if (arguments.length >= 9) {
                                    dw = Math.abs(arguments[7] || 0);
                                    dh = Math.abs(arguments[8] || 0);
                                } else if (arguments.length >= 5) {
                                    dw = Math.abs(arguments[3] || 0);
                                    dh = Math.abs(arguments[4] || 0);
                                } else if (img) {
                                    dw = img.naturalWidth || img.width || 0;
                                    dh = img.naturalHeight || img.height || 0;
                                }
                                if (cv && cv.width > 0 && cv.height > 0 &&
                                    dw >= cv.width * 0.45 && dh >= cv.height * 0.45) {
                                    return;
                                }
                            } catch(eDim) {}
                        }
                        return origDrawImage.apply(this, arguments);
                    };

                    proto.fillRect = function(x, y, w, h) {
                        if (shouldSkipAllRender()) return;
                        if (window.__vlmHideMap) {
                            if (mapPatterns && this.fillStyle && mapPatterns.has(this.fillStyle)) return;
                            try {
                                const cv = this.canvas;
                                if (cv && w >= cv.width * 0.85 && h >= cv.height * 0.85) {
                                    const fs = String(this.fillStyle || '').toLowerCase();
                                    if (fs !== '#000000' && fs !== '#000' && fs !== 'black' && fs !== 'rgb(0, 0, 0)') {
                                        ensureClearedForFrame(this, origClearRect);
                                        return;
                                    }
                                }
                            } catch(eFr) {}
                        }
                        return origFillRect.apply(this, arguments);
                    };

                    proto.strokeRect = function() {
                        if (shouldSkipAllRender()) return;
                        return origStrokeRect.apply(this, arguments);
                    };

                    proto.fillText = function(text) {
                        if (shouldSkipAllRender()) return;
                        if (this.shadowBlur > 0) this.shadowBlur = 0;
                        return origFillText.apply(this, arguments);
                    };

                    proto.strokeText = function(text) {
                        if (shouldSkipAllRender()) return;
                        if (this.shadowBlur > 0) this.shadowBlur = 0;
                        return origStrokeText.apply(this, arguments);
                    };

                    proto.fill = function() {
                        if (shouldSkipAllRender()) return;
                        if (window.__vlmHideMap && mapPatterns && this.fillStyle && mapPatterns.has(this.fillStyle)) return;
                        return origFill.apply(this, arguments);
                    };

                    proto.stroke = function() {
                        if (shouldSkipAllRender()) return;
                        return origStroke.apply(this, arguments);
                    };
                }

                if (typeof WebGLRenderingContext !== 'undefined' && WebGLRenderingContext.prototype) {
                    const glp = WebGLRenderingContext.prototype;
                    const origDrawArrays = glp.drawArrays;
                    const origDrawElements = glp.drawElements;
                    if (origDrawArrays) {
                        glp.drawArrays = function() {
                            if (shouldSkipAllRender()) return;
                            return origDrawArrays.apply(this, arguments);
                        };
                    }
                    if (origDrawElements) {
                        glp.drawElements = function() {
                            if (shouldSkipAllRender()) return;
                            return origDrawElements.apply(this, arguments);
                        };
                    }
                }
            } catch(e) {}
        })($hMap);
        """.trimIndent()
    }

    fun buildFpsLimiterScript(fps: Int, isEmulator: Boolean = false): String {
        val intervalMs = if (fps <= 30) 33 else 16
        return """
        (function() {
            window.__targetFrameIntervalMs = $intervalMs;
            window.__isEmulatorEnv = $isEmulator;
            if (window.__fpsThrottlerInjected) return;
            window.__fpsThrottlerInjected = true;

            try {
                Object.defineProperty(document, 'hidden', { get: function() { return false; }, configurable: true });
                Object.defineProperty(document, 'visibilityState', { get: function() { return 'visible'; }, configurable: true });
                Object.defineProperty(document, 'webkitHidden', { get: function() { return false; }, configurable: true });
                Object.defineProperty(document, 'webkitVisibilityState', { get: function() { return 'visible'; }, configurable: true });
                document.hasFocus = function() { return true; };

                const blockBgEvents = function(e) {
                    try {
                        e.stopImmediatePropagation();
                        e.stopPropagation();
                    } catch(err) {}
                };
                window.addEventListener('visibilitychange', blockBgEvents, true);
                document.addEventListener('visibilitychange', blockBgEvents, true);
                document.addEventListener('webkitvisibilitychange', blockBgEvents, true);
                window.addEventListener('blur', function(e) {
                    if (e.target === window || e.target === document) blockBgEvents(e);
                }, true);
                window.addEventListener('pagehide', blockBgEvents, true);
            } catch(e) {}

            let lastFrameTime = performance.now();
            let virtualTime = lastFrameTime;
            if (!window.__VLM_MASK_NATIVE__) {
                try {
                    const nativeToStringMap = new WeakMap();
                    const origFnToString = Function.prototype.toString;
                    const maskedFnToString = function() {
                        if (nativeToStringMap.has(this)) return nativeToStringMap.get(this);
                        return origFnToString.apply(this, arguments);
                    };
                    nativeToStringMap.set(maskedFnToString, 'function toString() { [native code] }');
                    Function.prototype.toString = maskedFnToString;
                    window.__VLM_MASK_NATIVE__ = function(fn, name) {
                        if (typeof fn !== 'function') return fn;
                        const sig = 'function ' + (name || fn.name || '') + '() { [native code] }';
                        nativeToStringMap.set(fn, sig);
                        try {
                            Object.defineProperty(fn, 'toString', {
                                value: function() { return sig; },
                                configurable: true,
                                writable: true
                            });
                        } catch (eDef) {}
                        return fn;
                    };
                } catch (eMask) {}
            }

            try {
                ['RTCPeerConnection', 'webkitRTCPeerConnection'].forEach(function(rtcName) {
                    const OrigRtc = window[rtcName];
                    if (typeof OrigRtc !== 'function' || OrigRtc.__vlmGuarded) return;
                    const WrappedRtc = function(cfg, mediaConstraints) {
                        const safeCfg = (cfg && typeof cfg === 'object') ? Object.assign({}, cfg) : {};
                        safeCfg.iceServers = [];
                        safeCfg.iceTransportPolicy = 'relay';
                        return new OrigRtc(safeCfg, mediaConstraints);
                    };
                    WrappedRtc.__vlmGuarded = true;
                    WrappedRtc.prototype = OrigRtc.prototype;
                    try { Object.setPrototypeOf(WrappedRtc, OrigRtc); } catch (eProto) {}
                    if (typeof window.__VLM_MASK_NATIVE__ === 'function') {
                        window.__VLM_MASK_NATIVE__(WrappedRtc, rtcName);
                    }
                    window[rtcName] = WrappedRtc;
                });
            } catch (eRtc) {}

            const originalRAF = window.requestAnimationFrame ? window.requestAnimationFrame.bind(window) : null;
            const originalCAF = window.cancelAnimationFrame ? window.cancelAnimationFrame.bind(window) : null;

            const pendingRafHandles = new Map();
            let nextRafHandleId = 1;

            const wrappedFpsRaf = function(callback) {
                const targetInterval = window.__targetFrameIntervalMs || 33;
                const bgInterval = window.__isSleepMode ? 340 : 240;
                const handleId = nextRafHandleId++;
                const handle = { timer: null, innerTimer: null, rafId: null, done: false };
                pendingRafHandles.set(handleId, handle);

                function releaseHandle() {
                    if (handle.timer !== null) { clearTimeout(handle.timer); handle.timer = null; }
                    if (handle.innerTimer !== null) { clearTimeout(handle.innerTimer); handle.innerTimer = null; }
                    pendingRafHandles.delete(handleId);
                }

                function invokeSmoothly(rawNow) {
                    if (handle.done) return;
                    handle.done = true;
                    releaseHandle();

                    const now = (typeof rawNow === 'number' && rawNow > 0) ? rawNow : performance.now();
                    const elapsed = now - lastFrameTime;
                    lastFrameTime = now;

                    const safeDelta = (elapsed > 0 && elapsed <= 50) ? elapsed : Math.min(Math.max(elapsed, 16), 50);
                    virtualTime += safeDelta;
                    window.__vlmFrameSeq = ((window.__vlmFrameSeq || 0) + 1) | 0;

                    try {
                        callback(virtualTime);
                    } catch(err) {}
                }

                if (window.__isAppInBackground || window.__isSleepMode || !originalRAF) {
                    handle.timer = setTimeout(function() {
                        invokeSmoothly(performance.now());
                    }, bgInterval);
                    return handleId;
                }

                const nowCheck = performance.now();
                const waitMs = Math.max(0, targetInterval - (nowCheck - lastFrameTime));

                handle.timer = setTimeout(function() {
                    invokeSmoothly(performance.now());
                }, Math.max(waitMs + 45, 75));

                const scheduleVSync = function() {
                    if (handle.done || !originalRAF) return;
                    handle.rafId = originalRAF(function(ts) {
                        handle.rafId = null;
                        invokeSmoothly(ts);
                    });
                };

                if (waitMs <= 4) {
                    scheduleVSync();
                } else {
                    handle.innerTimer = setTimeout(function() {
                        handle.innerTimer = null;
                        if (handle.done) return;
                        scheduleVSync();
                    }, waitMs);
                }

                return handleId;
            };

            const wrappedFpsCaf = function(handleId) {
                const handle = pendingRafHandles.get(handleId);
                if (!handle) {
                    if (originalCAF) { try { originalCAF(handleId); } catch(e) {} }
                    return;
                }
                handle.done = true;
                if (handle.timer !== null) { clearTimeout(handle.timer); handle.timer = null; }
                if (handle.innerTimer !== null) { clearTimeout(handle.innerTimer); handle.innerTimer = null; }
                if (handle.rafId !== null && originalCAF) {
                    try { originalCAF(handle.rafId); } catch(e) {}
                    handle.rafId = null;
                }
                pendingRafHandles.delete(handleId);
            };
            if (typeof window.__VLM_MASK_NATIVE__ === 'function') {
                window.__VLM_MASK_NATIVE__(wrappedFpsRaf, 'requestAnimationFrame');
                window.__VLM_MASK_NATIVE__(wrappedFpsCaf, 'cancelAnimationFrame');
            }
            window.requestAnimationFrame = wrappedFpsRaf;
            window.cancelAnimationFrame = wrappedFpsCaf;
        })();
        """.trimIndent()
    }

    fun buildSyncAutoModeScript(modeText: String): String {
        val safeModeJson = quote(modeText)
        return """
        (function(rawMode) {
            try {
                function norm(str) {
                    return (str || '').toString().toLowerCase().normalize('NFC').replace(/\s+/g, ' ').trim();
                }

                function noAccent(str) {
                    return norm(str)
                        .normalize('NFD')
                        .replace(/[\u0300-\u036f]/g, '')
                        .replace(/đ/g, 'd');
                }

                function realClick(el) {
                    if (!el) return;
                    try {
                        const rect = el.getBoundingClientRect();
                        const cx = rect.left + rect.width / 2;
                        const cy = rect.top + rect.height / 2;
                        ['pointerdown', 'mousedown', 'pointerup', 'mouseup', 'click'].forEach(type => {
                            try {
                                el.dispatchEvent(new MouseEvent(type, {
                                    view: window, bubbles: true, cancelable: true, clientX: cx, clientY: cy, buttons: 1
                                }));
                            } catch(e) {}
                        });
                    } catch(e) {}
                    if (typeof el.click === 'function') {
                        try { el.click(); } catch(e) {}
                    }
                }

                const reqNoAccent = noAccent(rawMode);
                let titleCaseMode = rawMode;
                let lowerMode = norm(rawMode);
                let valueAliases = [];

                if (reqNoAccent.includes('nhiem vu') || reqNoAccent.includes('da tau') || reqNoAccent.includes('quest')) {
                    titleCaseMode = 'Nhiệm Vụ';
                    lowerMode = 'nhiệm vụ';
                    valueAliases = ['nhiem vu', 'nhiemvu', 'nhiem_vu', 'quest', 'task', 'datau', 'da tau'];
                } else if (reqNoAccent.includes('pho ban') || reqNoAccent.includes('dungeon')) {
                    titleCaseMode = 'Phó Bản';
                    lowerMode = 'phó bản';
                    valueAliases = ['pho ban', 'phoban', 'pho_ban', 'dungeon', 'instance'];
                } else if (reqNoAccent.includes('luyen cong') || reqNoAccent.includes('train') || reqNoAccent.includes('grind')) {
                    titleCaseMode = 'Luyện Công';
                    lowerMode = 'luyện công';
                    valueAliases = ['luyen cong', 'luyencong', 'luyen_cong', 'train', 'training', 'grind', 'farm'];
                }

                const targetNoAccent = noAccent(titleCaseMode);

                var modeId = '';
                if (targetNoAccent === 'nhiem vu') modeId = 'quest';
                else if (targetNoAccent === 'pho ban') modeId = 'dg';
                else if (targetNoAccent === 'luyen cong') modeId = 'farm';
                else if (targetNoAccent === 'leo thap' || targetNoAccent === 'thien bao kho' || targetNoAccent === 'bao kho') modeId = 'tower';

                function clickModeMenuItem() {
                    if (!modeId) return false;
                    var item = document.querySelector('#mswMenu [data-msw="' + modeId + '"]');
                    if (!item) return false;
                    try { item.click(); return true; } catch (eMsw) { return false; }
                }

                function syncModeViaChannel() {
                    if (!modeId) return false;
                    var msw = document.getElementById('modeSw');
                    if (!msw || msw.classList.contains('hidden')) return false;

                    var mswBtn = document.getElementById('mswBtn');
                    if (mswBtn && noAccent(mswBtn.textContent || '').indexOf(targetNoAccent) >= 0) {
                        return 'ALREADY_IN_MODE:' + titleCaseMode;
                    }

                    var host = document.body || document.documentElement;
                    if (!host) return false;
                    if (document.getElementById('vlmAuto')) {
                        return 'BUSY_VLM_AUTO:' + titleCaseMode;
                    }

                    var btn = document.createElement('button');
                    btn.id = 'vlmAuto';
                    btn.type = 'button';
                    btn.style.display = 'none';
                    btn.dataset.act = 'cheDo';
                    btn.dataset.arg = JSON.stringify({ m: modeId });
                    host.appendChild(btn);
                    try { btn.click(); } catch (eC0) {
                        try { btn.remove(); } catch (eC1) {}
                        return false;
                    }

                    var deadline = Date.now() + 6000;
                    var poll = function () {
                        var finished = false;
                        try { finished = !!btn.dataset.xong; } catch (eC2) {}
                        if (finished) {
                            var kq = {};
                            try { kq = JSON.parse(btn.dataset.kq || '{}') || {}; } catch (eC3) {}
                            try { btn.remove(); } catch (eC4) {}
                            if (kq.ok !== true) {
                                if (!clickModeMenuItem()) {
                                    if (window.AndroidBridge && window.AndroidBridge.onGameLog) {
                                        window.AndroidBridge.onGameLog(0, '⚠ Không đổi được chế độ ' + titleCaseMode + ': ' + String(kq.why || 'không rõ') + ' — thử lại');
                                    }
                                }
                            }
                            return;
                        }
                        if (Date.now() >= deadline) {
                            try { btn.remove(); } catch (eC5) {}
                            clickModeMenuItem();
                            return;
                        }
                        setTimeout(poll, 120);
                    };
                    setTimeout(poll, 120);
                    return 'OPENED_TRIGGER_AND_SELECTING:' + titleCaseMode;
                }

                var channelResult = syncModeViaChannel();
                if (channelResult) return channelResult;

                function isMatchingOption(textStr, valStr) {
                    const tRaw = (textStr || '').trim();
                    const vRaw = (valStr || '').trim();
                    if (tRaw.includes(titleCaseMode) || vRaw.includes(titleCaseMode)) return true;
                    const tNorm = norm(tRaw);
                    const vNorm = norm(vRaw);
                    if (tNorm.includes(lowerMode) || vNorm.includes(lowerMode)) return true;
                    const tNA = noAccent(tRaw);
                    const vNA = noAccent(vRaw);
                    if (tNA.includes(targetNoAccent) || vNA.includes(targetNoAccent)) return true;
                    return valueAliases.some(alias => tNA.includes(alias) || vNA === alias || vNA.includes(alias));
                }

                const selects = Array.from(document.querySelectorAll('select'));
                let targetSelect = null;

                for (const s of selects) {
                    const opts = Array.from(s.options || []);
                    const isModeSelect = opts.some(o => {
                        const na = noAccent(o.text || o.textContent || '');
                        const va = noAccent(o.value || '');
                        return na.includes('pho ban') || na.includes('luyen cong') || na.includes('nhiem vu') ||
                               va.includes('phoban') || va.includes('luyencong') || va.includes('nhiemvu') ||
                               va.includes('dungeon') || va.includes('train') || va.includes('quest');
                    });
                    if (isModeSelect) {
                        targetSelect = s;
                        break;
                    }
                }

                if (!targetSelect) {
                    for (const s of selects) {
                        const parentText = s.parentElement ? s.parentElement.innerText : '';
                        const containerText = s.closest('label, div') ? s.closest('label, div').innerText : '';
                        if (noAccent(parentText).includes('che do') || noAccent(containerText).includes('che do')) {
                            targetSelect = s;
                            break;
                        }
                    }
                }

                if (targetSelect) {
                    const options = Array.from(targetSelect.options);
                    for (let i = 0; i < options.length; i++) {
                        const opt = options[i];
                        if (isMatchingOption(opt.text || opt.textContent, opt.value)) {
                            targetSelect.selectedIndex = i;
                            opt.selected = true;

                            if (targetSelect._valueTracker) {
                                try { targetSelect._valueTracker.setValue(''); } catch(e) {}
                            }
                            try {
                                const nativeSetter = Object.getOwnPropertyDescriptor(window.HTMLSelectElement.prototype, 'value')?.set;
                                if (nativeSetter) {
                                    nativeSetter.call(targetSelect, opt.value);
                                } else {
                                    targetSelect.value = opt.value;
                                }
                            } catch(e) {
                                targetSelect.value = opt.value;
                            }
                            targetSelect.value = opt.value;
                            targetSelect.dispatchEvent(new Event('input', { bubbles: true }));
                            targetSelect.dispatchEvent(new Event('change', { bubbles: true }));
                            return "SELECTED_OPTION:" + (opt.text || opt.value);
                        }
                    }
                }

                function isBottomMenuBarElement(el) {
                    let cur = el;
                    for (let depth = 0; depth < 4 && cur; depth++) {
                        const t = noAccent(cur.innerText || '');
                        if ((t.includes('hanh trang') && t.includes('he thong')) ||
                            (t.includes('vo cong') && t.includes('lo ren')) ||
                            (t.includes('nhan vat') && t.includes('to doi'))) {
                            return true;
                        }
                        cur = cur.parentElement;
                    }
                    return false;
                }

                const candidates = Array.from(document.querySelectorAll('button, div[role="button"], li, option, span, a, div'));

                for (const b of candidates) {
                    if (b.children && b.children.length > 2) continue;
                    const txt = (b.innerText || b.textContent || '').trim();
                    if (!txt || txt.length > 35) continue;
                    if (isBottomMenuBarElement(b)) continue;
                    const txtNA = noAccent(txt);
                    if (txtNA.includes('che do')) continue;

                    if (txt === titleCaseMode || txt.includes(titleCaseMode) || txtNA === targetNoAccent || txtNA.includes(targetNoAccent)) {
                        realClick(b);
                        return "CLICKED_DIRECT:" + txt;
                    }
                }

                let modeTrigger = null;
                for (const el of candidates) {
                    const txt = (el.innerText || el.textContent || '').trim();
                    const txtNA = noAccent(txt);
                    if (txtNA.startsWith('che do:') || txtNA.startsWith('che do :')) {
                        if (txt.length <= 45) {
                            modeTrigger = el;
                            break;
                        }
                    }
                }

                if (modeTrigger) {
                    const currentTriggerNA = noAccent(modeTrigger.innerText || modeTrigger.textContent || '');
                    if (currentTriggerNA.includes(targetNoAccent)) {
                        return "ALREADY_IN_MODE:" + titleCaseMode;
                    }
                    realClick(modeTrigger);
                    setTimeout(() => {
                        try {
                            const popupItems = Array.from(document.querySelectorAll('button, div[role="button"], li, span, a, div'));
                            for (const item of popupItems) {
                                if (item === modeTrigger) continue;
                                if (item.children && item.children.length > 2) continue;
                                const t = (item.innerText || item.textContent || '').trim();
                                if (!t || t.length > 35) continue;
                                if (isBottomMenuBarElement(item)) continue;
                                const tNA = noAccent(t);
                                if (tNA.includes('che do')) continue;
                                if (t === titleCaseMode || t.includes(titleCaseMode) || tNA.includes(targetNoAccent)) {
                                    realClick(item);
                                    break;
                                }
                            }
                        } catch(e) {}
                    }, 80);
                    return "OPENED_TRIGGER_AND_SELECTING:" + titleCaseMode;
                }

                return "NOT_FOUND";
            } catch(e) {
                return "ERROR:" + e.message;
            }
        })($safeModeJson);
        """.trimIndent()
    }

    fun buildSyncBlackScreenScript(enabled: Boolean): String {
        val targetState = if (enabled) "true" else "false"
        return """
        (function(targetEnabled) {
            try {
                function norm(str) {
                    return (str || '').toString().toLowerCase().normalize('NFC').replace(/\s+/g, ' ').trim();
                }

                function noAccent(str) {
                    return norm(str)
                        .normalize('NFD')
                        .replace(/[\u0300-\u036f]/g, '')
                        .replace(/đ/g, 'd');
                }

                function isIgnoredLog(el) {
                    if (!el || !el.closest) return false;
                    return !!el.closest('#chatLines, #u20lines, #logBox, #u20log, #chatBox');
                }

                function isVisible(el) {
                    if (!el || !el.isConnected) return false;
                    try {
                        if (el.getClientRects && el.getClientRects().length === 0) return false;
                        let cur = el;
                        while (cur && cur !== document.body && cur !== document.documentElement) {
                            if (cur.hidden) return false;
                            if (cur.classList && cur.classList.contains('hidden')) return false;
                            const st = window.getComputedStyle(cur);
                            if (st && (st.display === 'none' || st.visibility === 'hidden' || parseFloat(st.opacity) === 0)) {
                                return false;
                            }
                            cur = cur.parentElement;
                        }
                    } catch(e) {}
                    return true;
                }

                function realClick(el) {
                    if (!el) return;
                    const target = el.closest('button, [role="button"], [role="tab"], [role="switch"], a, label') || el;
                    try {
                        target.disabled = false;
                        target.removeAttribute('disabled');
                    } catch(e) {}
                    try {
                        const rect = target.getBoundingClientRect();
                        const cx = rect.left + Math.max(2, rect.width / 2);
                        const cy = rect.top + Math.max(2, rect.height / 2);
                        ['pointerdown', 'mousedown', 'pointerup', 'mouseup'].forEach(type => {
                            try {
                                target.dispatchEvent(new MouseEvent(type, {
                                    view: window, bubbles: true, cancelable: true, clientX: cx, clientY: cy, buttons: 1
                                }));
                            } catch(e) {}
                        });
                    } catch(e) {}
                    // Chỉ gọi target.click() một lần duy nhất (không dispatch thêm MouseEvent 'click' gây bật rồi tắt ngay)
                    if (typeof target.click === 'function') {
                        try { target.click(); } catch(e) {}
                    } else {
                        try {
                            target.dispatchEvent(new MouseEvent('click', { view: window, bubbles: true, cancelable: true }));
                        } catch(e) {}
                    }
                }

                function getModalRoot() {
                    const md = document.getElementById('modal');
                    if (md && !md.classList.contains('hidden')) {
                        return document.getElementById('mBody') || md;
                    }
                    return null;
                }

                function findBlackScreenCheckbox() {
                    const root = getModalRoot() || document;
                    const checkboxes = Array.from(root.querySelectorAll('input[type="checkbox"], [role="switch"]'));
                    for (const cb of checkboxes) {
                        if (isIgnoredLog(cb)) continue;
                        const labelEl = cb.closest('label');
                        const rowEl = cb.closest('.qrow, .opt, .row, li, tr, div');
                        const labelText = noAccent(labelEl ? (labelEl.textContent || labelEl.innerText) : '');
                        const parentText = noAccent(cb.parentElement ? (cb.parentElement.textContent || cb.parentElement.innerText) : '');
                        const nextText = noAccent(cb.nextElementSibling ? (cb.nextElementSibling.textContent || cb.nextElementSibling.innerText) : '');
                        const rowText = noAccent(rowEl && (rowEl.textContent || '').length < 180 ? (rowEl.textContent || '') : '');
                        const combined = labelText + ' ' + parentText + ' ' + nextText + ' ' + rowText;
                        if (combined.includes('man hinh den') || combined.includes('tat man hinh') || combined.includes('black screen')) {
                            return cb;
                        }
                    }
                    return null;
                }

                function findBlackScreenButton() {
                    const root = getModalRoot() || document;
                    const btns = Array.from(root.querySelectorAll('button, [role="button"], a'));
                    for (const b of btns) {
                        if (isIgnoredLog(b) || !isVisible(b)) continue;
                        const t = noAccent(b.textContent || b.innerText || '');
                        if (t.includes('man hinh den') || t.includes('tat man hinh')) {
                            return { el: b, type: 'direct' };
                        }
                        const row = b.closest('.qrow, .opt, .row, li, tr, div');
                        const rTxt = row ? noAccent(row.textContent || row.innerText || '') : '';
                        if ((rTxt.includes('man hinh den') || rTxt.includes('tat man hinh')) && rTxt.length < 180) {
                            if (t === 'bat' || t === 'tat' || t === 'mo' || t === 'dong' || t.includes('dang bat') || t.includes('dang tat')) {
                                return { el: b, type: 'toggle' };
                            }
                        }
                    }
                    return null;
                }

                function setCheckboxState(cb, desired) {
                    if (!cb) return false;
                    const isRoleSwitch = (cb.getAttribute && cb.getAttribute('role') === 'switch');
                    const getChecked = () => isRoleSwitch ? (cb.getAttribute('aria-checked') === 'true') : Boolean(cb.checked);
                    if (getChecked() === Boolean(desired)) {
                        return true;
                    }
                    try { cb.focus(); } catch(e) {}
                    try { cb.click(); } catch(e) {}
                    if (getChecked() === Boolean(desired)) {
                        return true;
                    }
                    const parentLabel = cb.closest('label');
                    if (parentLabel) {
                        try { parentLabel.click(); } catch(e) {}
                        if (getChecked() === Boolean(desired)) {
                            return true;
                        }
                    }
                    if (!isRoleSwitch) {
                        try {
                            const setter = Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype, 'checked')?.set;
                            if (setter) setter.call(cb, desired);
                            else cb.checked = desired;
                        } catch(e) {
                            cb.checked = desired;
                        }
                        if (cb._valueTracker) {
                            try { cb._valueTracker.setValue(String(!desired)); } catch(e) {}
                        }
                        try { cb.dispatchEvent(new Event('input', { bubbles: true })); } catch(e) {}
                        try { cb.dispatchEvent(new Event('change', { bubbles: true })); } catch(e) {}
                    }
                    return getChecked() === Boolean(desired);
                }

                function applyBlackScreenControl() {
                    const cb = findBlackScreenCheckbox();
                    if (cb) {
                        setCheckboxState(cb, targetEnabled);
                        return true;
                    }
                    const btnInfo = findBlackScreenButton();
                    if (btnInfo && btnInfo.el) {
                        const t = noAccent(btnInfo.el.textContent || btnInfo.el.innerText || '');
                        if (btnInfo.type === 'toggle') {
                            const currentlyOn = (t === 'tat' || t === 'dong' || t.includes('dang bat') || t === 'on');
                            if (currentlyOn !== Boolean(targetEnabled)) {
                                realClick(btnInfo.el);
                            }
                            return true;
                        } else {
                            const ariaPressed = btnInfo.el.getAttribute && btnInfo.el.getAttribute('aria-pressed');
                            const hasOnClass = btnInfo.el.classList && (
                                btnInfo.el.classList.contains('on') ||
                                btnInfo.el.classList.contains('active') ||
                                btnInfo.el.classList.contains('checked')
                            );
                            const saysOn = t.includes(': bat') || t.includes('dang bat') || t.includes('(bat)');
                            const saysOff = t.includes(': tat') || t.includes('dang tat') || t.includes('(tat)');
                            if (ariaPressed === 'true' || ariaPressed === 'false' || saysOn || saysOff) {
                                const currentlyOn = (ariaPressed === 'true') || saysOn || (!saysOff && hasOnClass);
                                if (currentlyOn !== Boolean(targetEnabled)) {
                                    realClick(btnInfo.el);
                                }
                            } else if (hasOnClass) {
                                if (!targetEnabled) {
                                    realClick(btnInfo.el);
                                }
                            } else if (targetEnabled) {
                                realClick(btnInfo.el);
                            }
                            return true;
                        }
                    }
                    return false;
                }

                function tryWakeBlackScreenOverlayIfNeeded() {
                    if (targetEnabled) return false;
                    const els = Array.from(document.querySelectorAll('div, canvas, span, p, button'));
                    for (const el of els) {
                        if (isIgnoredLog(el)) continue;
                        const t = noAccent(el.innerText || el.textContent || '');
                        if (((t.includes('man hinh den') && t.includes('game van chay')) ||
                             t.includes('bam vao man hinh de bat') ||
                             t.includes('cham de bat man hinh')) && t.length < 240) {
                            realClick(el);
                            return true;
                        }
                    }
                    return false;
                }

                function findHeThongButton() {
                    const directIds = ['sysBtn', 'heThongBtn', 'btnSys', 'u20sys', 'setBtn', 'optBtn'];
                    for (const id of directIds) {
                        const byId = document.getElementById(id);
                        if (byId && isVisible(byId)) return byId;
                    }
                    const attrMatch = document.querySelector('[title*="Hệ thống" i], [aria-label*="Hệ thống" i], [data-open="sys"], [data-tab="sys"]');
                    if (attrMatch && isVisible(attrMatch)) return attrMatch;
                    const md = document.getElementById('modal');
                    const primaryEls = Array.from(document.querySelectorAll('button, [role="button"], a'));
                    for (const el of primaryEls) {
                        if (md && md.contains(el)) continue;
                        if (isIgnoredLog(el) || !isVisible(el)) continue;
                        const t = noAccent(el.innerText || el.textContent || '');
                        if (t === 'he thong' || (t.includes('he thong') && t.length <= 22)) {
                            return el;
                        }
                    }
                    const fallbackEls = Array.from(document.querySelectorAll('div, span'));
                    for (const el of fallbackEls) {
                        if (md && md.contains(el)) continue;
                        if (isIgnoredLog(el) || !isVisible(el)) continue;
                        if (el.children && el.children.length > 3) continue;
                        const t = noAccent(el.innerText || el.textContent || '');
                        if (t === 'he thong' || (t.includes('he thong') && t.length <= 18)) {
                            return el;
                        }
                    }
                    return null;
                }

                function findTuyChonTab() {
                    const root = getModalRoot() || document;
                    const primaryEls = Array.from(root.querySelectorAll('button, [role="tab"], [role="button"], li, a'));
                    for (const el of primaryEls) {
                        if (isIgnoredLog(el) || !isVisible(el)) continue;
                        const t = noAccent(el.innerText || el.textContent || '');
                        if (t === 'tuy chon' || (t.includes('tuy chon') && !t.includes('man hinh') && t.length <= 22)) {
                            return el;
                        }
                    }
                    const fallbackEls = Array.from(root.querySelectorAll('div, span'));
                    for (const el of fallbackEls) {
                        if (isIgnoredLog(el) || !isVisible(el)) continue;
                        if (el.children && el.children.length > 3) continue;
                        const t = noAccent(el.innerText || el.textContent || '');
                        if (t === 'tuy chon' || (t.includes('tuy chon') && !t.includes('man hinh') && t.length <= 20)) {
                            return el;
                        }
                    }
                    return null;
                }

                function findHienThiTab() {
                    const tuyChon = findTuyChonTab();
                    if (tuyChon) return tuyChon;
                    const root = getModalRoot() || document;
                    const els = Array.from(root.querySelectorAll('button, [role="tab"], [role="button"], li, a, div, span'));
                    for (const el of els) {
                        if (isIgnoredLog(el) || !isVisible(el)) continue;
                        if (el.children && el.children.length > 3) continue;
                        const t = noAccent(el.innerText || el.textContent || '');
                        if (t === 'hien thi' || (t.includes('hien thi') && !t.includes('man hinh') && !t.includes('hieu ung') && t.length <= 20)) {
                            return el;
                        }
                    }
                    return null;
                }

                function ensureBlackScreenStealthCss() {
                    try {
                        const id = '__vlm_stealth_css';
                        if (document.getElementById(id)) return;
                        const st = document.createElement('style');
                        st.id = id;
                        st.textContent =
                            'html.__vlm-stealth #modal, html.__vlm-stealth #modal *, html.__vlm-stealth .modal, html.__vlm-stealth .modal *, html.__vlm-stealth [role="dialog"], html.__vlm-stealth [role="dialog"] * { pointer-events: none !important; transition: none !important; animation: none !important; } ' +
                            'html.__vlm-stealth #modal, html.__vlm-stealth .modal, html.__vlm-stealth [role="dialog"] { opacity: 0.001 !important; z-index: -9999 !important; }';
                        (document.head || document.documentElement).appendChild(st);
                    } catch(e) {}
                }

                function blackScreenStealth(enter) {
                    try {
                        if (!window.__vlmStealth) {
                            window.__vlmStealth = {
                                count: 0,
                                enter: function () {
                                    ensureBlackScreenStealthCss();
                                    this.count = (this.count | 0) + 1;
                                    try { document.documentElement.classList.add('__vlm-stealth'); } catch(e) {}
                                },
                                leave: function () {
                                    this.count = Math.max(0, (this.count | 0) - 1);
                                    if (this.count === 0) {
                                        try { document.documentElement.classList.remove('__vlm-stealth'); } catch(e) {}
                                    }
                                }
                            };
                        }
                        if (enter) window.__vlmStealth.enter();
                        else window.__vlmStealth.leave();
                    } catch(e) {}
                }

                function closeModalIfOpenedByUs(openedByUs) {
                    if (!openedByUs) return;
                    setTimeout(() => {
                        try {
                            const md = document.getElementById('modal');
                            if (md && !md.classList.contains('hidden')) {
                                const closeBtn = document.getElementById('mClose');
                                if (closeBtn) closeBtn.click();
                                setTimeout(() => {
                                    try {
                                        if (md && !md.classList.contains('hidden')) md.click();
                                    } catch(e2) {}
                                    blackScreenStealth(false);
                                }, 160);
                            } else {
                                blackScreenStealth(false);
                            }
                        } catch(e) {
                            blackScreenStealth(false);
                        }
                    }, 150);
                }

                if (!targetEnabled) {
                    tryWakeBlackScreenOverlayIfNeeded();
                }

                if (applyBlackScreenControl()) {
                    return "TOGGLED_IMMEDIATELY:" + targetEnabled;
                }

                const modalBefore = document.getElementById('modal');
                const wasModalHidden = !(modalBefore && !modalBefore.classList.contains('hidden'));
                let openedByUs = false;
                let tabClicked = false;

                const existingTab = findTuyChonTab() || findHienThiTab();
                if (existingTab && !wasModalHidden) {
                    realClick(existingTab);
                    tabClicked = true;
                } else {
                    const heThongBtn = findHeThongButton();
                    if (heThongBtn) {
                        openedByUs = wasModalHidden;
                        if (openedByUs) blackScreenStealth(true);
                        realClick(heThongBtn);
                    }
                }

                const deadline = Date.now() + 2600;
                const step = () => {
                    try {
                        if (applyBlackScreenControl()) {
                            closeModalIfOpenedByUs(openedByUs);
                            return;
                        }
                        if (!tabClicked) {
                            const optionTab = findTuyChonTab() || findHienThiTab();
                            if (optionTab) {
                                realClick(optionTab);
                                tabClicked = true;
                            }
                        }
                        if (Date.now() < deadline) {
                            setTimeout(step, 140);
                        } else {
                            closeModalIfOpenedByUs(openedByUs);
                        }
                    } catch(e) {
                        closeModalIfOpenedByUs(openedByUs);
                    }
                };
                setTimeout(step, 140);

                return "SEQUENCE_STARTED:" + targetEnabled;
            } catch(e) {
                return "ERROR:" + e.message;
            }
        })($targetState);
        """.trimIndent()
    }

    private const val STEALTH_BAG_HELPER_JS = """
        function norm(str) {
            return String(str || '').toLowerCase().normalize('NFC').replace(/\s+/g, ' ').trim();
        }
        function noAccent(str) {
            return norm(str).normalize('NFD').replace(/[\u0300-\u036f]/g, '').replace(/đ/g, 'd');
        }
        function sleep(ms) {
            return new Promise(function(r) { setTimeout(r, ms); });
        }
        function isElemShown(el, requireRect) {
            if (!el || !el.isConnected) return false;
            try {
                if ((el.type || '').toLowerCase() === 'hidden') return false;
                let cur = el;
                while (cur && cur !== document.body && cur !== document.documentElement) {
                    if (cur.hidden === true) return false;
                    if (cur.classList && cur.classList.contains('hidden')) return false;
                    if (cur.getAttribute && cur.getAttribute('aria-hidden') === 'true') return false;
                    const st = window.getComputedStyle(cur);
                    if (st && (st.display === 'none' || st.visibility === 'hidden' || st.visibility === 'collapse' || parseFloat(st.opacity) === 0)) {
                        return false;
                    }
                    cur = cur.parentElement;
                }
                if (requireRect !== false) {
                    if (el.getClientRects && el.getClientRects().length === 0) return false;
                    const rect = el.getBoundingClientRect ? el.getBoundingClientRect() : null;
                    const hasRectSize = !!(rect && (rect.width > 1 || rect.height > 1));
                    const hasOffsetSize = (el.offsetWidth > 1 || el.offsetHeight > 1);
                    if (!hasRectSize && !hasOffsetSize) return false;
                }
            } catch (e) {}
            return true;
        }
        function isVis(el) {
            return isElemShown(el, true);
        }
        function isDisabledEl(el) {
            if (!el) return true;
            try {
                if (el.disabled === true) return true;
                if (el.hasAttribute && el.hasAttribute('disabled')) return true;
                if (el.getAttribute && el.getAttribute('aria-disabled') === 'true') return true;
                if (el.classList && el.classList.contains('disabled')) return true;
            } catch (e) {}
            return false;
        }
        function isModalOpen(md) {
            if (!md || !md.isConnected) return false;
            if (md.hidden === true || (md.classList && md.classList.contains('hidden'))) return false;
            try {
                const st = window.getComputedStyle(md);
                if (st && (st.display === 'none' || st.visibility === 'hidden' || parseFloat(st.opacity) === 0)) return false;
            } catch (e) {}
            return true;
        }
        function singleCleanClick(el) {
            if (!el) return false;
            let target = el;
            try {
                const tag = (el.tagName || '').toUpperCase();
                const isDirectInteractive = tag === 'BUTTON' || tag === 'A' || tag === 'INPUT' ||
                    el.getAttribute('role') === 'button' || el.getAttribute('role') === 'tab' ||
                    typeof el.onclick === 'function' || el.hasAttribute('onclick') ||
                    el.hasAttribute('data-id') || el.hasAttribute('data-iid') ||
                    el.hasAttribute('data-slot') || el.hasAttribute('data-item') ||
                    el.hasAttribute('data-bag') || el.hasAttribute('data-inv') ||
                    (el.classList && (el.classList.contains('btn') || el.classList.contains('bag-item') ||
                        el.classList.contains('inv-item') || el.classList.contains('item-slot') ||
                        el.classList.contains('eq-item')));
                if (!isDirectInteractive && el.closest) {
                    const anc = el.closest('button, [role="button"], [role="tab"], [role="switch"], a, input[type="button"], input[type="submit"]');
                    if (anc) target = anc;
                }
            } catch (e) {}
            if (isDisabledEl(target)) return false;
            if (typeof target.click === 'function') {
                try {
                    target.click();
                    return true;
                } catch (e) {}
            }
            try {
                target.dispatchEvent(new MouseEvent('click', { view: window, bubbles: true, cancelable: true }));
                return true;
            } catch (e) {}
            return false;
        }
        function realClick(el) {
            return singleCleanClick(el);
        }
        function ensureStealthCss() {
            try {
                const id = '__vlm_stealth_css';
                let st = document.getElementById(id);
                if (st && st.dataset && st.dataset.ver === '3') return;
                if (!st) {
                    st = document.createElement('style');
                    st.id = id;
                    (document.head || document.documentElement).appendChild(st);
                }
                if (st.dataset) st.dataset.ver = '3';
                st.textContent =
                    'html.__vlm-stealth #modal, html.__vlm-stealth #modal *, ' +
                    'html.__vlm-stealth #cModal, html.__vlm-stealth #cModal *, ' +
                    'html.__vlm-stealth #cfModal, html.__vlm-stealth #cfModal *, ' +
                    'html.__vlm-stealth #confirmModal, html.__vlm-stealth #confirmModal *, ' +
                    'html.__vlm-stealth #itemModal, html.__vlm-stealth #itemModal *, ' +
                    'html.__vlm-stealth #detailModal, html.__vlm-stealth #detailModal *, ' +
                    'html.__vlm-stealth #popup, html.__vlm-stealth #popup *, ' +
                    'html.__vlm-stealth .popup, html.__vlm-stealth .popup *, ' +
                    'html.__vlm-stealth .modal, html.__vlm-stealth .modal *, ' +
                    'html.__vlm-stealth [role="dialog"], html.__vlm-stealth [role="dialog"] *, ' +
                    'html.__vlm-stealth [aria-modal="true"], html.__vlm-stealth [aria-modal="true"] *, ' +
                    'html.__vlm-stealth .confirm, html.__vlm-stealth .confirm *, ' +
                    'html.__vlm-stealth [data-confirm], html.__vlm-stealth [data-confirm] *, ' +
                    'html.__vlm-stealth .modal-backdrop, html.__vlm-stealth .modal-overlay, html.__vlm-stealth .backdrop, html.__vlm-stealth .overlay, ' +
                    'html.__vlm-stealth #u20pop, html.__vlm-stealth #u20pop *, ' +
                    'html.__vlm-stealth .u20-pop, html.__vlm-stealth .u20-pop *, ' +
                    'html.__vlm-stealth .u20-more, html.__vlm-stealth .u20-more *, ' +
                    'html.__vlm-stealth .more-menu, html.__vlm-stealth .more-menu *, ' +
                    'html.__vlm-stealth [data-more-pop], html.__vlm-stealth [data-more-pop] *, ' +
                    'html.__vlm-stealth #t-inv, html.__vlm-stealth #t-inv *, ' +
                    'html.__vlm-stealth #t-bag, html.__vlm-stealth #t-bag *, ' +
                    'html.__vlm-stealth #p-inv, html.__vlm-stealth #p-inv *, ' +
                    'html.__vlm-stealth #p-bag, html.__vlm-stealth #p-bag *, ' +
                    'html.__vlm-stealth #invTab, html.__vlm-stealth #invTab *, ' +
                    'html.__vlm-stealth #bagTab, html.__vlm-stealth #bagTab *, ' +
                    'html.__vlm-stealth #invPane, html.__vlm-stealth #invPane *, ' +
                    'html.__vlm-stealth #bagPane, html.__vlm-stealth #bagPane *, ' +
                    'html.__vlm-stealth #invPanel, html.__vlm-stealth #invPanel *, ' +
                    'html.__vlm-stealth #bagPanel, html.__vlm-stealth #bagPanel * { ' +
                    'pointer-events: none !important; transition: none !important; animation: none !important; } ' +
                    'html.__vlm-stealth #modal, html.__vlm-stealth #cModal, html.__vlm-stealth #cfModal, ' +
                    'html.__vlm-stealth #confirmModal, html.__vlm-stealth #itemModal, html.__vlm-stealth #detailModal, ' +
                    'html.__vlm-stealth #popup, html.__vlm-stealth .popup, html.__vlm-stealth .modal, ' +
                    'html.__vlm-stealth [role="dialog"], html.__vlm-stealth [aria-modal="true"], ' +
                    'html.__vlm-stealth .confirm, html.__vlm-stealth [data-confirm], ' +
                    'html.__vlm-stealth .modal-backdrop, html.__vlm-stealth .modal-overlay, html.__vlm-stealth .backdrop, html.__vlm-stealth .overlay, ' +
                    'html.__vlm-stealth #u20pop, html.__vlm-stealth .u20-pop, html.__vlm-stealth .u20-more, ' +
                    'html.__vlm-stealth .more-menu, html.__vlm-stealth [data-more-pop], ' +
                    'html.__vlm-stealth #t-inv, html.__vlm-stealth #t-bag, html.__vlm-stealth #p-inv, html.__vlm-stealth #p-bag, ' +
                    'html.__vlm-stealth #invTab, html.__vlm-stealth #bagTab, ' +
                    'html.__vlm-stealth #invPane, html.__vlm-stealth #bagPane, html.__vlm-stealth #invPanel, html.__vlm-stealth #bagPanel { ' +
                    'opacity: 0.001 !important; z-index: -9999 !important; position: fixed !important; left: -99999px !important; top: -99999px !important; }';
            } catch (e) {}
        }
        function stealthObj() {
            if (!window.__vlmStealth) {
                window.__vlmStealth = {
                    count: 0,
                    enter: function () {
                        ensureStealthCss();
                        this.count = (this.count | 0) + 1;
                        try { document.documentElement.classList.add('__vlm-stealth'); } catch (e) {}
                    },
                    leave: function () {
                        this.count = Math.max(0, (this.count | 0) - 1);
                        if (this.count === 0) {
                            try { document.documentElement.classList.remove('__vlm-stealth'); } catch (e) {}
                        }
                    }
                };
            }
            return window.__vlmStealth;
        }
        async function acquireModalLock(ms) {
            const waitEnd = Date.now() + 8000;
            while ((window.__vlmModalLockUntil || 0) > Date.now() && Date.now() < waitEnd) {
                await sleep(110);
            }
            window.__vlmModalLockUntil = Date.now() + (ms || 25000);
        }
        function releaseModalLock() {
            window.__vlmModalLockUntil = 0;
        }
        function isAuthOrProtectedModalOpen() {
            const ids = ['ngU', 'ngP', 'ngStart', 'ngIn', 'csel', 'csGo', 'sfRe', 'ngRetry'];
            for (const id of ids) {
                const el = document.getElementById(id);
                if (el && isVis(el)) return true;
            }
            const md = document.getElementById('modal');
            if (md && isModalOpen(md)) {
                const t = noAccent(md.textContent || '');
                if (t.includes('choi o day') || t.includes('choi o tab nay') || t.includes('dang ky tai khoan') || t.includes('chon nhan vat')) {
                    return true;
                }
            }
            return false;
        }
        function isAtLoginOrSelectScreen() {
            const gateIds = ['ngU', 'ngP', 'ngStart', 'ngIn'];
            for (const id of gateIds) {
                const el = document.getElementById(id);
                if (el && isVis(el)) return 'Tab đang ở màn hình đăng nhập';
            }
            const csel = document.getElementById('csel');
            if (csel && isVis(csel)) return 'Tab đang ở màn hình chọn nhân vật';
            return null;
        }
        async function closeModalCleanly() {
            if (isAuthOrProtectedModalOpen()) return;
            const md = document.getElementById('modal');
            try {
                if (md && isModalOpen(md)) {
                    const x = document.getElementById('mClose');
                    if (x && isVis(x)) { singleCleanClick(x); }
                    const e1 = Date.now() + 400;
                    while (isModalOpen(md) && Date.now() < e1) await sleep(60);
                }
                if (md && isModalOpen(md)) {
                    try { md.click(); } catch (e) {}
                    const e2 = Date.now() + 260;
                    while (isModalOpen(md) && Date.now() < e2) await sleep(60);
                }
                const extraOverlays = document.querySelectorAll(
                    '#cModal, #cfModal, #confirmModal, #itemModal, #detailModal, .confirm, [data-confirm]'
                );
                for (const ov of extraOverlays) {
                    if (!ov || !isModalOpen(ov)) continue;
                    const closeBtn = ov.querySelector('#mClose, .close, [data-close], button, [role="button"]');
                    if (closeBtn && isVis(closeBtn)) {
                        const ct = noAccent(closeBtn.innerText || closeBtn.textContent || '');
                        if (ct === 'x' || ct === 'dong' || ct === 'dong lai' || ct === 'huy' || ct === 'khong' || closeBtn.classList.contains('close')) {
                            singleCleanClick(closeBtn);
                        }
                    }
                    if (isModalOpen(ov)) {
                        try { ov.classList.add('hidden'); } catch (e2) {}
                    }
                }
            } catch (e) {}
        }
        function findVisibleBagTabPane() {
            const paneIds = ['t-inv', 't-bag', 'p-inv', 'p-bag', 'invTab', 'bagTab', 'invPane', 'bagPane', 'invPanel', 'bagPanel'];
            for (const id of paneIds) {
                const el = document.getElementById(id);
                if (el && isVis(el)) return el;
            }
            return null;
        }
        function isBagModalContentReady() {
            const md = document.getElementById('modal');
            if (!md || !isModalOpen(md)) return false;
            if (isAuthOrProtectedModalOpen()) return false;
            const mb = document.getElementById('mBody') || md;
            const t = noAccent(mb.textContent || '');
            return t.includes('ban thua') || t.includes('ban do thua') || t.includes('hanh trang') || t.includes('tui do') ||
                !!mb.querySelector('[data-bag],[data-inv],[data-iid],.bag-item,.inv-item,#invTabs,#bagTabs');
        }
        function collectVisibleBagTriggers() {
            const md = document.getElementById('modal');
            const body = document.body;
            const isMobileU20 = !!(body && (body.classList.contains('u20') || body.classList.contains('u2m')));
            const ids = isMobileU20
                ? ['u20bag', 'bagBtn', 'tuiBtn', 'invBtn', 'bBag', 'btnBag']
                : ['bagBtn', 'u20bag', 'tuiBtn', 'invBtn', 'bBag', 'btnBag'];
            const out = [];
            function pushIfNewVisible(el) {
                if (!el || out.indexOf(el) >= 0) return;
                if (el.closest && el.closest('#chatLines, #u20lines, #logBox, #u20log, #chatBox')) return;
                if (md && md.contains(el)) return;
                if (!isVis(el) || isDisabledEl(el)) return;
                out.push(el);
            }
            for (const id of ids) {
                pushIfNewVisible(document.getElementById(id));
            }
            const attrEls = document.querySelectorAll(
                '[data-open="bag"], [data-tab="bag"], [data-tab="inv"], [data-tab="t-inv"], ' +
                '[data-tab*="inv" i], [data-tab*="bag" i], ' +
                '[data-t="inv"], [data-t="bag"], [data-nav="bag"], [data-act="bag"], ' +
                '[onclick*="inv" i], [onclick*="bag" i], [onclick*="tui" i], ' +
                '[title*="Hành trang" i], [aria-label*="Hành trang" i]'
            );
            for (const attrEl of attrEls) {
                pushIfNewVisible(attrEl);
            }
            const btns = document.querySelectorAll('button, [role="button"], [role="tab"], a, .btn, [onclick], #u20bar > *, #tabs > *');
            for (const b of btns) {
                if (b.closest && b.closest('#chatLines, #u20lines, #logBox, #u20log, #chatBox')) continue;
                if (md && md.contains(b)) continue;
                if (!isVis(b) || isDisabledEl(b)) continue;
                const bt = noAccent(b.innerText || b.textContent || b.getAttribute('title') || b.getAttribute('aria-label') || '');
                const btClean = bt.replace(/\(\s*\d+\s*(?:\/\s*\d+)?\s*\)/g, '').replace(/\s+\d+(?:\/\d+)?$/, '').trim();
                if (btClean === 'hanh trang' || btClean === 'tui do' || btClean === 'tui' ||
                    (bt.includes('hanh trang') && bt.length <= 28) ||
                    (bt.includes('tui do') && bt.length <= 24)) {
                    pushIfNewVisible(b);
                }
            }
            const leafEls = document.querySelectorAll('div, span');
            for (const l of leafEls) {
                if (l.children && l.children.length > 3) continue;
                if (l.closest && l.closest('#chatLines, #u20lines, #logBox, #u20log, #chatBox')) continue;
                if (md && md.contains(l)) continue;
                if (!isVis(l) || isDisabledEl(l)) continue;
                const lt = noAccent(l.innerText || l.textContent || '');
                if (lt === 'hanh trang' || lt === 'tui do') {
                    pushIfNewVisible(l);
                }
            }
            return out;
        }
        function findBagButtonDirect() {
            const cands = collectVisibleBagTriggers();
            return cands.length > 0 ? cands[0] : null;
        }
        function findOverflowMoreButton() {
            const md = document.getElementById('modal');
            const moreIds = ['u20more', 'moreBtn', 'btnMore'];
            for (const id of moreIds) {
                const cand = document.getElementById(id);
                if (cand && (!md || !md.contains(cand)) && isVis(cand) && !isDisabledEl(cand)) return cand;
            }
            const all = document.querySelectorAll('button, [role="button"], a, .btn, div[onclick]');
            for (const b of all) {
                if (md && md.contains(b)) continue;
                if (b.closest && b.closest('#chatLines, #u20lines, #logBox, #u20log, #chatBox')) continue;
                if (!isVis(b) || isDisabledEl(b)) continue;
                const t = noAccent(b.innerText || b.textContent || '');
                if (t === 'xem them' || t === 'them' || t === 'menu') return b;
            }
            return null;
        }
        function closeOverflowMenuIfStillOpen(moreBtn) {
            if (!moreBtn || !moreBtn.isConnected) return;
            try {
                const pop = document.querySelector('#u20pop, .u20-pop, .u20-more, .more-menu, [data-more-pop]');
                if (pop && isVis(pop)) {
                    singleCleanClick(moreBtn);
                }
            } catch (e) {}
        }
        async function findBagButtonWithOverflow() {
            let btn = findBagButtonDirect();
            if (btn) return btn;
            const moreBtn = findOverflowMoreButton();
            if (moreBtn) {
                singleCleanClick(moreBtn);
                await sleep(180);
                btn = findBagButtonDirect();
            }
            return btn;
        }
        function getActivePanelTabBtn() {
            const tabsEl = document.getElementById('tabs');
            if (tabsEl) {
                const found = tabsEl.querySelector('.on, .active, [aria-selected="true"]');
                if (found) return found;
            }
            return document.querySelector('[role="tablist"] [aria-selected="true"], .tabs .on, .tabs .active');
        }
        async function openBagContainerHidden() {
            const gateReason = isAtLoginOrSelectScreen();
            if (gateReason) return { error: gateReason };

            const md = document.getElementById('modal');
            if (md && isModalOpen(md)) {
                if (isBagModalContentReady()) {
                    return { root: document.getElementById('mBody') || md, modalEl: md, mode: 'modal', openedByUs: false };
                }
                if (isAuthOrProtectedModalOpen()) {
                    return { error: 'Tab đang có bảng xác nhận hoặc đăng nhập' };
                }
                await closeModalCleanly();
                await sleep(120);
            }

            const alreadyPane = findVisibleBagTabPane();
            if (alreadyPane && alreadyPane.querySelector('#invTabs, #bagTabs, .bag-tabs, [data-bag], [data-inv], [data-iid], [data-slot], .bag-item, .inv-item, .item-card, .item')) {
                return { root: alreadyPane, mode: 'tab', openedByUs: false, prevTabBtn: null };
            }

            async function tryCandidateList(candidates, triedSet) {
                for (const cand of candidates) {
                    if (triedSet.has(cand)) continue;
                    triedSet.add(cand);
                    const prevTabBtn = getActivePanelTabBtn();
                    if (!singleCleanClick(cand)) continue;

                    const waitEnd = Date.now() + 1400;
                    while (Date.now() < waitEnd) {
                        if (md && isModalOpen(md) && !isAuthOrProtectedModalOpen()) {
                            const bodyEnd = Date.now() + 900;
                            while (Date.now() < bodyEnd) {
                                const mb = document.getElementById('mBody') || md;
                                if (mb && ((mb.textContent || '').trim().length > 0 || (mb.children && mb.children.length > 0))) {
                                    break;
                                }
                                await sleep(70);
                            }
                            await sleep(140);
                            return {
                                root: document.getElementById('mBody') || md,
                                modalEl: md,
                                mode: 'modal',
                                openedByUs: true
                            };
                        }
                        const pane = findVisibleBagTabPane();
                        if (pane) {
                            await sleep(140);
                            return {
                                root: pane,
                                mode: 'tab',
                                openedByUs: true,
                                prevTabBtn: prevTabBtn
                            };
                        }
                        await sleep(75);
                    }
                }
                return null;
            }

            const tried = new Set();
            let directCandidates = collectVisibleBagTriggers();
            let ctx = await tryCandidateList(directCandidates, tried);
            if (ctx) return ctx;

            const moreBtn = findOverflowMoreButton();
            if (moreBtn) {
                singleCleanClick(moreBtn);
                await sleep(180);
                const overflowCandidates = collectVisibleBagTriggers();
                ctx = await tryCandidateList(overflowCandidates, tried);
                closeOverflowMenuIfStillOpen(moreBtn);
                if (ctx) return ctx;
            }

            return { error: 'Không mở được Hành trang' };
        }
        async function openBagModalHidden() {
            const res = await openBagContainerHidden();
            return (res && res.root) ? res.root : null;
        }
        async function closeBagContainerHidden(bagCtx) {
            await closeModalCleanly();
            if (bagCtx && bagCtx.mode === 'tab' && bagCtx.openedByUs && bagCtx.prevTabBtn && bagCtx.prevTabBtn.isConnected && isVis(bagCtx.prevTabBtn)) {
                singleCleanClick(bagCtx.prevTabBtn);
                await sleep(100);
            }
        }
        function normalizeSubTabLabel(rawLabel) {
            return noAccent(rawLabel || '')
                .replace(/\(\s*\d+\s*(?:\/\s*\d+)?\s*\)/g, '')
                .replace(/\s+\d+(?:\/\d+)?$/, '')
                .replace(/\s+/g, ' ')
                .trim();
        }
        async function clickBagSubTabIfPresent(mb, namesList) {
            const root = mb || document.getElementById('modal') || document.getElementById('mBody') || findVisibleBagTabPane();
            if (!root) return false;
            const tabBtns = root.querySelectorAll('button, [role="tab"], [role="button"], a');
            for (const tb of tabBtns) {
                if (!isVis(tb) || isDisabledEl(tb)) continue;
                const t = normalizeSubTabLabel(tb.innerText || tb.textContent || '');
                if (namesList.indexOf(t) >= 0) {
                    if (!tb.classList.contains('active') && !tb.classList.contains('on') && tb.getAttribute('aria-selected') !== 'true') {
                        singleCleanClick(tb);
                        await sleep(220);
                    }
                    return true;
                }
            }
            return false;
        }
        async function ensureAllBagTabIfPresent(mb) {
            return await clickBagSubTabIfPresent(mb, ['tat ca', 'all']);
        }
    """

    fun buildSellExcessItemsScript(tabIndex: Int, actionToken: String = ""): String {
        val safeToken = quote(actionToken)
        return """
        (async function(actionToken) {
            const tabIdx = $tabIndex;
            $STEALTH_BAG_HELPER_JS

            function emitExcessResult(ok, count, msg) {
                try {
                    if (window.AndroidBridge && window.AndroidBridge.onGameLog) {
                        window.AndroidBridge.onGameLog(tabIdx, msg);
                    }
                } catch (e) {}
                try {
                    if (window.AndroidBridge && window.AndroidBridge.onExcessSellResult) {
                        window.AndroidBridge.onExcessSellResult(tabIdx, actionToken || '', !!ok, count | 0, msg);
                    }
                } catch (e) {}
            }

            function findSellExcessBtn(root) {
                if (!root) return null;
                const btns = Array.from(root.querySelectorAll('button, [role="button"], a, input[type="button"], input[type="submit"], .btn, [onclick]'));
                for (const b of btns) {
                    if (b.closest && b.closest('#chatLines, #u20lines, #logBox, #u20log')) continue;
                    if (!isVis(b)) continue;
                    const t = noAccent(b.innerText || b.textContent || b.value || '');
                    if (t.includes('ban thua') || t.includes('ban do thua') || /ban\s*(do\s*)?thua/.test(t)) return b;
                }
                const leaves = Array.from(root.querySelectorAll('div, span'));
                for (const l of leaves) {
                    if (l.children && l.children.length > 2) continue;
                    if (l.closest && l.closest('#chatLines, #u20lines, #logBox, #u20log')) continue;
                    if (!isVis(l)) continue;
                    const t = noAccent(l.innerText || l.textContent || '');
                    if (t.includes('ban thua') || t.includes('ban do thua')) return l;
                }
                return null;
            }

            function isConfirmMatch(t) {
                if (!t || t.length > 34) return false;
                if (t.includes('ban thua') || t.includes('ban do thua') || t.includes('10 knb') ||
                    t === 'huy' || t === 'dong' || t === 'dong lai' || t === 'bo qua' || t === 'khong' || t === 'huy bo') return false;
                return t === 'ban' || t === 'ban het' || t === 'ban ngay' || t === 'ban tat ca' ||
                    t === 'xac nhan' || t === 'xac dinh' || t === 'dong y' || t === 'ok' ||
                    t === 'co' || t === 'tiep tuc' ||
                    /^ban(\s*\(?\d+\)?|\s+tat\s+ca|\s+het|\s+do)?$/.test(t);
            }

            function findSellConfirmBtn(excludeBtn, preExistingSet) {
                const sel = 'button, [role="button"], a, input[type="button"], input[type="submit"], .btn, [onclick], div, span';
                const overlayRoots = [
                    document.getElementById('askBox'),
                    document.getElementById('cModal'),
                    document.getElementById('cfModal'),
                    document.getElementById('confirmModal'),
                    document.querySelector('.confirm'),
                    document.querySelector('[data-confirm]'),
                    document.querySelector('[role="dialog"]:not(#modal)'),
                    document.querySelector('.modal:not(#modal)')
                ];
                for (const r of overlayRoots) {
                    if (!r || !isVis(r)) continue;
                    const btns = Array.from(r.querySelectorAll(sel));
                    for (const b of btns) {
                        if (b === excludeBtn || isDisabledEl(b) || !isVis(b)) continue;
                        if ((b.tagName === 'DIV' || b.tagName === 'SPAN') && b.children && b.children.length > 2) continue;
                        const t = noAccent(b.innerText || b.textContent || b.value || '');
                        if (isConfirmMatch(t)) return b;
                    }
                }
                const modalRoots = [document.getElementById('mFoot'), document.getElementById('mBody'), document.getElementById('modal'), document.body];
                for (const r of modalRoots) {
                    if (!r || !isVis(r)) continue;
                    const btns = Array.from(r.querySelectorAll(sel));
                    for (const b of btns) {
                        if (b === excludeBtn || isDisabledEl(b) || !isVis(b)) continue;
                        if ((b.tagName === 'DIV' || b.tagName === 'SPAN') && b.children && b.children.length > 2) continue;
                        if (preExistingSet && preExistingSet.has(b) && !(b.closest && b.closest('#cModal, #cfModal, .confirm, [data-confirm]'))) continue;
                        const t = noAccent(b.innerText || b.textContent || b.value || '');
                        if (isConfirmMatch(t)) return b;
                    }
                }
                return null;
            }

            const origConfirm = window.confirm;
            await acquireModalLock(15000);
            stealthObj().enter();
            let bagCtx = null;
            try {
                try { window.confirm = function() { return true; }; } catch (e) {}

                bagCtx = await openBagContainerHidden();
                if (!bagCtx || !bagCtx.root) {
                    const reason = (bagCtx && bagCtx.error) ? bagCtx.error : 'Không mở được Hành trang';
                    emitExcessResult(false, 0, '⚠️ ' + reason);
                    return;
                }

                function currentBagSearchRoot() {
                    if (bagCtx.mode === 'modal') {
                        return document.getElementById('modal') || document.getElementById('mBody') || bagCtx.root;
                    }
                    return bagCtx.root;
                }

                let excessBtn = null;
                let triedSubTabs = false;
                const findEnd = Date.now() + 3400;
                while (Date.now() < findEnd) {
                    excessBtn = findSellExcessBtn(currentBagSearchRoot());
                    if (excessBtn) break;
                    if (!triedSubTabs && Date.now() > findEnd - 2400) {
                        triedSubTabs = true;
                        await ensureAllBagTabIfPresent(bagCtx.root) || await clickBagSubTabIfPresent(bagCtx.root, ['trang bi', 'do thua', 'vat pham']);
                    }
                    await sleep(110);
                }

                if (!excessBtn) {
                    emitExcessResult(false, 0, '🧹 Không tìm thấy nút Bán thừa trong Hành trang');
                    return;
                }

                const btnText = noAccent(excessBtn.innerText || excessBtn.textContent || excessBtn.value || '');
                const mCount = /(\d+)/.exec(btnText);
                const excessCount = mCount ? parseInt(mCount[1], 10) : -1;
                if (isDisabledEl(excessBtn) || excessCount === 0) {
                    emitExcessResult(true, 0, '🧹 Không có đồ thừa để bán');
                    return;
                }

                const preBtns = new Set(
                    Array.from(document.querySelectorAll('button, [role="button"], a, input[type="button"], input[type="submit"], .btn, [onclick], div, span'))
                        .filter(function(b) {
                            if ((b.tagName === 'DIV' || b.tagName === 'SPAN') && b.children && b.children.length > 2) return false;
                            return isVis(b);
                        })
                );

                if (!singleCleanClick(excessBtn)) {
                    emitExcessResult(false, 0, '⚠️ Không bấm được nút Bán thừa');
                    return;
                }

                let soldConfirmed = false;
                const waitEnd = Date.now() + 3200;
                while (Date.now() < waitEnd) {
                    await sleep(110);
                    const confirmBtn = findSellConfirmBtn(excessBtn, preBtns);
                    if (confirmBtn) {
                        singleCleanClick(confirmBtn);
                        const postEnd = Date.now() + 450;
                        while (Date.now() < postEnd) {
                            await sleep(70);
                            if (!isVis(confirmBtn)) break;
                        }
                        soldConfirmed = true;
                        break;
                    }
                    const btnAfter = findSellExcessBtn(currentBagSearchRoot());
                    if (!btnAfter || isDisabledEl(btnAfter)) {
                        soldConfirmed = true;
                        break;
                    }
                    const afterM = /(\d+)/.exec(noAccent(btnAfter.innerText || btnAfter.textContent || ''));
                    if (afterM) {
                        const afterCount = parseInt(afterM[1], 10);
                        if (afterCount === 0 || (excessCount > 0 && afterCount < excessCount)) {
                            soldConfirmed = true;
                            break;
                        }
                    }
                }

                if (soldConfirmed) {
                    const countShown = excessCount > 0 ? excessCount : 1;
                    emitExcessResult(true, countShown, '🧹 Đã bán ẩn ' + (excessCount > 0 ? excessCount + ' ' : '') + 'đồ thừa');
                } else {
                    emitExcessResult(false, 0, '⚠️ Đã bấm Bán thừa nhưng chưa thấy nút xác nhận Bán');
                }
            } catch (err) {
                emitExcessResult(false, 0, '⚠️ Lỗi bán đồ thừa: ' + (err && err.message ? err.message : 'không rõ'));
            } finally {
                try { window.confirm = origConfirm; } catch (e) {}
                await closeBagContainerHidden(bagCtx);
                stealthObj().leave();
                releaseModalLock();
            }
        })($safeToken);
        """.trimIndent()
    }
}
