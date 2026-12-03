package com.vixo.tv

import android.content.Context

object PrivateFolderManager {
    private const val PREFS = "vixo_private"
    private const val KEY_PIN = "pin"
    private const val KEY_FOLDERS = "hidden_folders"

    fun hasPin(context: Context): Boolean {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .contains(KEY_PIN)
    }

    fun setPin(context: Context, pin: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_PIN, pin).apply()
    }

    fun verifyPin(context: Context, pin: String): Boolean {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_PIN, "") == pin
    }

    fun getHiddenFolders(context: Context): Set<String> {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getStringSet(KEY_FOLDERS, emptySet()) ?: emptySet()
    }

    fun hideFolder(context: Context, folder: String) {
        val set = getHiddenFolders(context).toMutableSet()
        set.add(folder)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putStringSet(KEY_FOLDERS, set).apply()
    }

    fun unhideFolder(context: Context, folder: String) {
        val set = getHiddenFolders(context).toMutableSet()
        set.remove(folder)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putStringSet(KEY_FOLDERS, set).apply()
    }

    fun isFolderHidden(context: Context, folder: String): Boolean {
        return getHiddenFolders(context).contains(folder)
    }
}