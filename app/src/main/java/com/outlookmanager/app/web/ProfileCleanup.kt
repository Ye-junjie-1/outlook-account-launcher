package com.outlookmanager.app.web

import android.content.Context

/**
 * 待删除 Profile 的补删队列。
 *
 * 背景：WebView 多 Profile 在“仍被加载进内存”时可能拒绝 deleteProfile（返回 false）。
 * 做法：删除账号时先删数据库记录；若 Profile 当次删不掉，就把 profileName 记到 SharedPreferences，
 * 在应用下一次冷启动、任何 Profile 被访问之前重试删除。
 */
object ProfileCleanup {

    private const val PREFS = "profile_cleanup"
    private const val KEY_PENDING = "pending_profile_deletions"

    fun pendingNames(context: Context): Set<String> =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getStringSet(KEY_PENDING, emptySet())
            ?.toSet()
            ?: emptySet()

    fun markPending(context: Context, profileName: String) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val next = pendingNames(context) + profileName
        prefs.edit().putStringSet(KEY_PENDING, next).commit()
    }

    fun clearPending(context: Context, profileName: String) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val next = pendingNames(context) - profileName
        prefs.edit().putStringSet(KEY_PENDING, next).commit()
    }

    /** 冷启动时调用（必须早于任何其他 Profile 访问）。 */
    fun retryPending(context: Context) {
        if (!ProfileManager.isMultiProfileSupported()) {
            // 不具备多 Profile 能力时不可能存在真实 Profile，直接清空队列
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().remove(KEY_PENDING).commit()
            return
        }
        val pending = pendingNames(context)
        if (pending.isEmpty()) return
        val remaining = mutableSetOf<String>()
        pending.forEach { name ->
            if (!ProfileManager.deleteProfile(name)) remaining.add(name)
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putStringSet(KEY_PENDING, remaining).commit()
    }

    /**
     * 删除账号后的清理：尝试立刻删除 Profile；删不掉则入补删队列。
     * @return true 表示 Profile 已删除或无需删除
     */
    fun cleanupProfile(context: Context, profileName: String): Boolean {
        if (!ProfileManager.isMultiProfileSupported()) return true
        val deleted = ProfileManager.deleteProfile(profileName)
        if (deleted) {
            clearPending(context, profileName)
        } else {
            markPending(context, profileName)
        }
        return deleted
    }
}