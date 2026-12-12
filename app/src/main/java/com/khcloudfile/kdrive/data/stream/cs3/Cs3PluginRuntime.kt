@file:OptIn(com.lagradost.cloudstream3.InternalAPI::class)

package com.khcloudfile.kdrive.data.stream.cs3

import android.content.Context
import android.os.Looper
import com.khcloudfile.kdrive.KDriveApplication
import com.lagradost.cloudstream3.APIHolder
import com.lagradost.cloudstream3.CloudStreamApp
import com.lagradost.cloudstream3.CommonActivity
import com.lagradost.cloudstream3.MainAPI
import com.lagradost.cloudstream3.plugins.BasePlugin
import com.lagradost.cloudstream3.plugins.Plugin
import com.lagradost.cloudstream3.utils.AppUtils
import com.lagradost.cloudstream3.utils.extractorApis
import java.io.File
import java.io.InputStreamReader
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Real CloudStream extension runtime.
 *
 * A `.cs3` file is a DEX archive whose `manifest.json` names a `BasePlugin`
 * subclass. Loading it is exactly what CloudStream does: mark the archive
 * read-only (Android 14+ refuses writable dex), open a `PathClassLoader` whose
 * parent is the app loader (so the jar's `MainAPI` / `ExtractorApi` resolve),
 * instantiate the plugin, call `load(context)` and then collect the providers
 * it registered in [APIHolder].
 *
 * This is the piece the old declarative Cs3PluginManager faked: no bytecode was
 * ever executed, so every "CloudStream extension" was really an Archive.org /
 * RSS / HTML scraper with a CS3-looking descriptor. The UI and the repositories
 * now talk to the providers this runtime returns.
 */
class Cs3PluginRuntime(private val context: Context) {

    private val cache = ConcurrentHashMap<String, List<MainAPI>>()
    private val pluginInstances = ConcurrentHashMap<String, BasePlugin>()
    private val loading = ConcurrentHashMap.newKeySet<String>()
    private val lastFailAt = ConcurrentHashMap<String, Long>()
    private val locks = ConcurrentHashMap<String, Any>()

    private val loadExecutor = Executors.newCachedThreadPool { runnable ->
        Thread(runnable, "kdrive-cs3-load").apply { isDaemon = true }
    }

    @Volatile
    var lastError: String? = null
        private set

    init {
        runCatching { CloudStreamApp.setContext(context) }
    }

    private val pluginDir: File
        get() = File(context.filesDir, "cs3_plugins").apply { mkdirs() }

    fun fileFor(providerId: String): File = File(pluginDir, safeName(providerId) + ".cs3")

    fun hasPluginFile(providerId: String): Boolean = fileFor(providerId).isFile

    /** Persists the downloaded `.cs3` archive and forgets any cached load. */
    fun install(providerId: String, bytes: ByteArray): File {
        require(bytes.isNotEmpty()) { "Empty .cs3 archive" }
        val target = fileFor(providerId)
        val tmp = File(target.parentFile, target.name + ".tmp")
        tmp.writeBytes(bytes)
        if (target.exists()) target.delete()
        check(tmp.renameTo(target)) { "Could not store ${target.name}" }
        runCatching { target.setReadOnly() }
        forget(providerId)
        return target
    }

    fun delete(providerId: String) {
        forget(providerId)
        runCatching { fileFor(providerId).delete() }
    }

    private fun forget(providerId: String) {
        val path = fileFor(providerId).absolutePath
        cache.remove(path)
        lastFailAt.remove(path)
        pluginInstances.remove(path)
        runCatching { APIHolder.allProviders.removeAll { it.sourcePlugin == path } }
        runCatching { extractorApis.removeAll { it.sourcePlugin == path } }
    }

    /** Loaded providers for a plugin, loading it on first use. */
    fun apisFor(providerId: String): List<MainAPI> {
        val file = fileFor(providerId)
        if (!file.isFile) {
            lastError = "Extension file missing: ${file.name}"
            return emptyList()
        }
        val path = file.absolutePath
        cache[path]?.let { return it }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            lastError = "Extension cannot be loaded on the main thread"
            return emptyList()
        }
        val failedAt = lastFailAt[path]
        if (failedAt != null && System.currentTimeMillis() - failedAt < FAIL_RETRY_MS) {
            return emptyList()
        }
        val lock = locks.getOrPut(path) { Any() }
        synchronized(lock) {
            cache[path]?.let { return it }
            if (!loading.add(path)) return emptyList()
            return try {
                val apis = runCatching { loadFile(path, file) }
                    .onFailure { lastError = describe("load failed", it) }
                    .getOrDefault(emptyList())
                if (apis.isNotEmpty()) {
                    cache[path] = apis
                    lastFailAt.remove(path)
                    lastError = null
                } else {
                    lastFailAt[path] = System.currentTimeMillis()
                }
                apis
            } finally {
                loading.remove(path)
            }
        }
    }

    fun apiFor(providerId: String): MainAPI? {
        val apis = apisFor(providerId)
        return apis.firstOrNull()
    }

    /** Reloads after an install/update, bypassing the failure TTL. */
    fun reload(providerId: String): List<MainAPI> {
        forget(providerId)
        return apisFor(providerId)
    }

    fun hasSettings(providerId: String): Boolean {
        val plugin = pluginInstances[fileFor(providerId).absolutePath] ?: return false
        return plugin is Plugin && plugin.openSettings != null
    }

    fun openSettings(providerId: String, activity: android.app.Activity?): Boolean {
        val plugin = pluginInstances[fileFor(providerId).absolutePath] as? Plugin
            ?: return false
        val callback = plugin.openSettings ?: return false
        val host = activity ?: KDriveApplication.mainActivity ?: CommonActivity.activity
            ?: return false
        return runCatching {
            callback.invoke(host)
            true
        }.getOrElse {
            lastError = describe("settings failed", it)
            false
        }
    }

    private fun loadFile(path: String, file: File): List<MainAPI> {
        lastError = null
        runCatching { file.setReadOnly() }
        CloudStreamApp.setContext(context)

        val classLoader = dalvik.system.PathClassLoader(path, context.classLoader)

        val manifestText = classLoader.getResourceAsStream("manifest.json")?.use {
            InputStreamReader(it).readText()
        } ?: run {
            lastError = "manifest.json missing in ${file.name}"
            return emptyList()
        }
        val manifest = runCatching {
            AppUtils.parseJson(manifestText, BasePlugin.Manifest::class)
        }.getOrElse {
            lastError = "manifest.json is not a CloudStream plugin manifest: ${it.message}"
            return emptyList()
        }
        val className = manifest.pluginClassName.orEmpty()
        if (className.isBlank()) {
            lastError = "manifest.json has no pluginClassName"
            return emptyList()
        }

        val instance = runCatching {
            @Suppress("UNCHECKED_CAST")
            val pluginClass = classLoader.loadClass(className) as Class<out BasePlugin>
            pluginClass.getDeclaredConstructor().newInstance()
        }.getOrElse {
            lastError = describe("Instantiating $className failed", it)
            return emptyList()
        }

        val before = runCatching { APIHolder.allProviders.toSet() }.getOrDefault(emptySet())
        runCatching { APIHolder.allProviders.removeAll { it.sourcePlugin == path } }
        runCatching { extractorApis.removeAll { it.sourcePlugin == path } }

        val host = resolveHostContext()
        instance.filename = path

        if (manifest.requiresResources) {
            runCatching { attachResources(instance, path) }
                .onFailure { android.util.Log.w(TAG, "Plugin resources could not be attached", it) }
        }

        val future = loadExecutor.submit {
            if (instance is Plugin) instance.load(host) else instance.load()
        }
        try {
            future.get(LOAD_TIMEOUT_S, TimeUnit.SECONDS)
        } catch (e: java.util.concurrent.TimeoutException) {
            future.cancel(true)
            lastError = "load() timed out after ${LOAD_TIMEOUT_S}s (${file.name})"
            return emptyList()
        } catch (e: Throwable) {
            future.cancel(true)
            lastError = describe("load() threw", e)
            android.util.Log.e(TAG, lastError, e)
            return emptyList()
        }

        pluginInstances[path] = instance

        val apis = runCatching {
            val exact = APIHolder.allProviders.filter { it.sourcePlugin == path }
            if (exact.isNotEmpty()) exact
            else {
                val fresh = APIHolder.allProviders.filter { it !in before }
                if (fresh.isNotEmpty()) {
                    fresh.forEach { api -> runCatching { api.sourcePlugin = path } }
                    fresh
                } else scanInstance(instance, path)
            }
        }.getOrElse {
            lastError = describe("Collecting providers failed", it)
            return emptyList()
        }

        // Several plugins keep their own `app` field (MainActivity in
        // CloudStream). Point it at the host activity so their settings and
        // intent calls work.
        val activity = host as? android.app.Activity
        if (activity != null) {
            apis.forEach { api -> runCatching { setAppField(api, activity) } }
        }

        if (apis.isEmpty()) {
            val needsSetup = (instance as? Plugin)?.openSettings != null
            lastError = if (needsSetup) null
            else "Plugin loaded but registered no providers (manifest=$className)"
        }
        return apis
    }

    private fun attachResources(instance: BasePlugin, path: String) {
        val assetsClass = Class.forName("android.content.res.AssetManager")
        val assets = assetsClass.getDeclaredConstructor().newInstance()
        assetsClass.getMethod("addAssetPath", String::class.java).invoke(assets, path)
        @Suppress("DEPRECATION")
        (instance as? Plugin)?.resources = android.content.res.Resources(
            assets as android.content.res.AssetManager,
            context.resources.displayMetrics,
            context.resources.configuration
        )
    }

    private fun scanInstance(instance: BasePlugin, path: String): List<MainAPI> {
        val found = ArrayList<MainAPI>()
        var clazz: Class<*>? = instance.javaClass
        while (clazz != null && clazz != Any::class.java) {
            for (field in clazz.declaredFields) {
                runCatching {
                    field.isAccessible = true
                    when (val value = field.get(instance)) {
                        is MainAPI -> found.add(value)
                        is Collection<*> -> value.filterIsInstance<MainAPI>().forEach { found.add(it) }
                        is Array<*> -> value.filterIsInstance<MainAPI>().forEach { found.add(it) }
                    }
                }
            }
            clazz = clazz.superclass
        }
        return found.distinctBy { it.javaClass.name + "#" + it.name }.onEach { api ->
            runCatching { api.sourcePlugin = path }
            runCatching { APIHolder.allProviders.add(api) }
        }
    }

    private fun setAppField(api: MainAPI, activity: android.app.Activity) {
        var clazz: Class<*>? = api.javaClass
        while (clazz != null) {
            runCatching {
                clazz.getField("app").set(api, activity)
                return
            }
            runCatching {
                clazz.getDeclaredField("app").apply { isAccessible = true }.set(api, activity)
                return
            }
            clazz = clazz.superclass
        }
    }

    private fun resolveHostContext(): Context {
        val common = runCatching { CommonActivity.activity }.getOrNull()
        if (common != null && !common.isFinishing) return common
        val main = KDriveApplication.mainActivity
        if (main != null && !main.isFinishing) return main
        return context
    }

    private fun describe(what: String, error: Throwable): String {
        var root = error
        var guard = 0
        while (guard++ < 6) {
            val cause = root.cause ?: break
            if (cause === root) break
            root = cause
        }
        val extra = if (root !== error) " — caused by ${root.javaClass.name}: ${root.message}" else ""
        return "$what: ${error.javaClass.simpleName}: ${error.message}$extra"
    }

    private fun safeName(providerId: String): String {
        val cleaned = providerId
            .map { if (it.isLetterOrDigit() || it == '_' || it == '-') it else '_' }
            .joinToString("")
            .trim('_')
            .take(48)
            .ifBlank { "plugin" }
        val hash = Integer.toHexString(providerId.hashCode())
        return "${cleaned}_$hash"
    }

    companion object {
        private const val TAG = "Cs3PluginRuntime"
        private const val LOAD_TIMEOUT_S = 45L
        private const val FAIL_RETRY_MS = 60_000L
    }
}
