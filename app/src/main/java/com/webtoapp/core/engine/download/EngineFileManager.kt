package com.webtoapp.core.engine.download

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import com.webtoapp.core.engine.EngineType
import java.io.File

class EngineFileManager(private val context: Context) {

    companion object {
        private const val PREFS_NAME = "engine_manager"
        private const val KEY_VERSION_PREFIX = "engine_version_"
        private const val KEY_DOWNLOAD_TIME_PREFIX = "engine_download_time_"

        private const val LEGACY_GECKO_ENGINE_DIR = "gecko_engine"
        private const val GECKO_ENGINE_DIR = "gecko_engine_" + GeckoEngineDownloader.DEFAULT_VERSION
        private const val KEY_GECKO_CLEAN_MIGRATION = "gecko_clean_migration_" + GeckoEngineDownloader.DEFAULT_VERSION
        private val geckoMigrationLock = Any()

        const val GECKO_OMNI_JA = "omni.ja"
    }

    private val prefs: SharedPreferences by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    fun getEngineDir(type: EngineType): File {
        val dirName = when (type) {
            EngineType.GECKOVIEW -> GECKO_ENGINE_DIR
            else -> return File(context.filesDir, "engines")
        }
        return File(context.filesDir, dirName).apply { mkdirs() }
    }

    /**
     * One-time cleanup of legacy downloaded runtime and reproducible build caches.
     * Never touches browser profiles, project data, signing keys, or exported APKs.
     * Do this before downloading the new runtime; a failed cleanup is retried.
     */
    fun purgeLegacyGeckoRuntime(): Boolean = synchronized(geckoMigrationLock) {
        if (prefs.getBoolean(KEY_GECKO_CLEAN_MIGRATION, false)) return@synchronized true
        val stalePaths = listOf(
            File(context.filesDir, LEGACY_GECKO_ENGINE_DIR),
            File(context.filesDir, GECKO_ENGINE_DIR),
            File(context.cacheDir, "geckoview_temp.aar"),
            File(context.cacheDir, "shell_templates"),
            File(context.filesDir, "apk_build_cache")
        )
        if (stalePaths.any { it.exists() && (!it.deleteRecursively() || it.exists()) }) {
            return@synchronized false
        }
        prefs.edit()
            .remove("${KEY_VERSION_PREFIX}GECKOVIEW")
            .remove("${KEY_DOWNLOAD_TIME_PREFIX}GECKOVIEW")
            .putBoolean(KEY_GECKO_CLEAN_MIGRATION, true)
            .commit()
    }

    fun getAbiDir(type: EngineType, abi: String): File {
        return File(getEngineDir(type), "lib/$abi").apply { mkdirs() }
    }

    fun isEngineDownloaded(type: EngineType, requiredVersion: String? = null): Boolean {
        if (!type.requiresDownload) return true
        val engineDir = getEngineDir(type)
        val libDir = File(engineDir, "lib")
        if (!libDir.exists()) return false

        if (type == EngineType.GECKOVIEW && !getOmniJaFile(type).exists()) return false

        if (requiredVersion != null && getDownloadedVersion(type) != requiredVersion) return false

        return libDir.listFiles()?.any { abiDir ->
            abiDir.isDirectory && abiDir.listFiles()?.any { it.extension == "so" } == true
        } == true
    }

    fun isAbiDownloaded(type: EngineType, abi: String): Boolean {
        val abiDir = getAbiDir(type, abi)
        val hasSo = abiDir.exists() && abiDir.listFiles()?.any { it.extension == "so" } == true

        if (type == EngineType.GECKOVIEW) {
            return hasSo && getOmniJaFile(type).exists()
        }
        return hasSo
    }

    fun getOmniJaFile(type: EngineType): File {
        return File(getEngineDir(type), GECKO_OMNI_JA)
    }

    fun isOmniJaDownloaded(type: EngineType): Boolean {
        return getOmniJaFile(type).exists() && getOmniJaFile(type).length() > 0
    }

    fun getDevicePrimaryAbi(): String {
        return Build.SUPPORTED_ABIS.firstOrNull() ?: "arm64-v8a"
    }

    fun getDownloadedVersion(type: EngineType): String? {
        return prefs.getString("${KEY_VERSION_PREFIX}${type.name}", null)
    }

    fun setDownloadedVersion(type: EngineType, version: String) {
        prefs.edit()
            .putString("${KEY_VERSION_PREFIX}${type.name}", version)
            .putLong("${KEY_DOWNLOAD_TIME_PREFIX}${type.name}", System.currentTimeMillis())
            .apply()
    }

    fun getEngineSize(type: EngineType): Long {
        val dir = getEngineDir(type)
        if (!dir.exists()) return 0
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    fun deleteEngineFiles(type: EngineType): Boolean {
        val dir = getEngineDir(type)
        val deleted = dir.deleteRecursively()
        if (deleted) {
            prefs.edit()
                .remove("${KEY_VERSION_PREFIX}${type.name}")
                .remove("${KEY_DOWNLOAD_TIME_PREFIX}${type.name}")
                .apply()
        }
        return deleted
    }

    fun listEngineNativeLibs(type: EngineType): Map<String, List<File>> {
        val result = mutableMapOf<String, List<File>>()
        val libDir = File(getEngineDir(type), "lib")
        if (!libDir.exists()) return result

        libDir.listFiles()?.filter { it.isDirectory }?.forEach { abiDir ->
            val soFiles = abiDir.listFiles()?.filter { it.extension == "so" } ?: emptyList()
            if (soFiles.isNotEmpty()) {
                result[abiDir.name] = soFiles
            }
        }
        return result
    }
}
