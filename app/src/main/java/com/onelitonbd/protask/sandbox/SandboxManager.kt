package com.onelitonbd.protask.sandbox

import android.content.Context
import android.os.Build
import android.os.StatFs
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.onelitonbd.protask.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.TimeUnit

/** Linux environment lifecycle kept separate from user-owned SAF workspaces. */
interface SandboxManager {
    val isSupported: Boolean
    fun installUbuntu()
    fun cancelInstall()
    suspend fun runSmokeTest(): String
    suspend fun resetUbuntu()
    fun isUbuntuInstalled(): Boolean
    suspend fun ubuntuBytes(): Long
    suspend fun availableBytes(): Long
}

class PRootSandboxManager(context: Context) : SandboxManager {
    private val appContext = context.applicationContext
    private val workManager = WorkManager.getInstance(appContext)

    override val isSupported: Boolean
        get() = Build.SUPPORTED_ABIS.any { it == "arm64-v8a" } && BuildConfig.PROOT_BUNDLED

    override fun installUbuntu() {
        workManager.enqueueUniqueWork(
            UbuntuInstallWorker.UNIQUE_WORK_NAME,
            ExistingWorkPolicy.KEEP,
            OneTimeWorkRequestBuilder<UbuntuInstallWorker>()
                .setBackoffCriteria(androidx.work.BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)
                .build(),
        )
    }

    override fun cancelInstall() {
        workManager.cancelUniqueWork(UbuntuInstallWorker.UNIQUE_WORK_NAME)
    }

    override suspend fun runSmokeTest(): String = withContext(Dispatchers.IO) {
        require(isSupported) { "PRoot is available only in the arm64-v8a build." }
        val root = SandboxPaths.ubuntuRoot(appContext)
        require(File(root, UbuntuInstallWorker.INSTALLED_MARKER).isFile) { "Install Ubuntu before running the test." }
        val nativeDir = File(appContext.applicationInfo.nativeLibraryDir)
        val proot = File(nativeDir, "libproot_exec.so")
        val bundledLoader = File(nativeDir, "libproot_loader.so")
        require(proot.canExecute() && bundledLoader.isFile) { "The PRoot runtime is incomplete in this app build." }

        val loaderDir = SandboxPaths.runtimeDir(appContext).apply { mkdirs() }
        val loader = File(loaderDir, "proot-loader")
        bundledLoader.copyTo(loader, overwrite = true)
        loader.setReadable(true, true)
        loader.setExecutable(true, true)

        val prootTemp = File(appContext.cacheDir, "proot-tmp").apply { mkdirs() }
        val process = ProcessBuilder(
            proot.absolutePath,
            "-0",
            "-r", root,
            "-w", "/root",
            "/bin/sh", "-c", "printf 'PROTASK_UBUNTU_OK\\n'; /usr/bin/id -u",
        ).redirectErrorStream(true).apply {
            environment().clear()
            environment()["PROOT_LOADER"] = loader.absolutePath
            environment()["PROOT_TMP_DIR"] = prootTemp.absolutePath
            environment()["PROOT_NO_SECCOMP"] = "1"
            environment()["HOME"] = "/root"
            environment()["PATH"] = "/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin"
            environment()["TERM"] = "dumb"
        }.start()

        if (!process.waitFor(20, TimeUnit.SECONDS)) {
            process.destroyForcibly()
            throw IllegalStateException("Ubuntu smoke test exceeded 20 seconds.")
        }
        val outputBytes = process.inputStream.use { input ->
            val bytes = java.io.ByteArrayOutputStream()
            val buffer = ByteArray(1024)
            while (bytes.size() < 8 * 1024) {
                val count = input.read(buffer, 0, minOf(buffer.size, 8 * 1024 - bytes.size()))
                if (count < 0) break
                bytes.write(buffer, 0, count)
            }
            bytes.toByteArray()
        }
        val output = String(outputBytes, Charsets.UTF_8).trim()
        check(process.exitValue() == 0 && output.contains("PROTASK_UBUNTU_OK") && output.lineSequence().lastOrNull() == "0") {
            "Ubuntu did not start successfully (exit ${process.exitValue()}): ${output.take(500)}"
        }
        "Ubuntu PRoot smoke test passed.\n$output"
    }

    override suspend fun resetUbuntu() = withContext(Dispatchers.IO) {
        workManager.cancelUniqueWork(UbuntuInstallWorker.UNIQUE_WORK_NAME).result.get(10, TimeUnit.SECONDS)
        val cancelDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10)
        while (workManager.getWorkInfosForUniqueWork(UbuntuInstallWorker.UNIQUE_WORK_NAME).get().any {
                it.state == androidx.work.WorkInfo.State.RUNNING || it.state == androidx.work.WorkInfo.State.ENQUEUED
            }
        ) {
            check(System.nanoTime() < cancelDeadline) { "Ubuntu installer did not stop in time; no files were reset." }
            Thread.sleep(100)
        }
        val ubuntuDir = SandboxPaths.ubuntuDir(appContext)
        check(ubuntuDir.canonicalFile.parentFile == SandboxPaths.baseDir(appContext).canonicalFile) {
            "Refusing to reset an unexpected sandbox path."
        }
        ubuntuDir.deleteRecursively()
        check(!ubuntuDir.exists()) { "Ubuntu files could not be removed." }
        Unit
    }

    override fun isUbuntuInstalled(): Boolean =
        File(SandboxPaths.ubuntuRoot(appContext), UbuntuInstallWorker.INSTALLED_MARKER).isFile

    override suspend fun ubuntuBytes(): Long = withContext(Dispatchers.IO) {
        SandboxPaths.ubuntuDir(appContext).walkTopDown().filter(File::isFile).sumOf { it.length() }
    }

    override suspend fun availableBytes(): Long = withContext(Dispatchers.IO) {
        StatFs(appContext.filesDir.absolutePath).availableBytes
    }
}

internal object SandboxPaths {
    fun baseDir(context: Context) = File(context.filesDir, "protask-sandbox")
    fun ubuntuDir(context: Context) = File(baseDir(context), "ubuntu")
    fun ubuntuRoot(context: Context) = File(ubuntuDir(context), "rootfs").absolutePath
    fun stagingRoot(context: Context) = File(ubuntuDir(context), "rootfs.staging")
    fun archive(context: Context) = File(ubuntuDir(context), "ubuntu-base.tar.gz.part")
    fun runtimeDir(context: Context) = File(baseDir(context), "runtime")
}
