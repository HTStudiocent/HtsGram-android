package org.telegram.messenger;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.text.TextUtils;

import org.json.JSONObject;
import org.telegram.ui.LaunchActivity;
import org.telegram.ui.web.HttpGetFileTask;
import org.telegram.ui.web.HttpGetTask;

import java.io.File;
import java.io.FileInputStream;

public class BetaUpdaterController {

    // 版本信息 JSON 地址
    public static final String VERSION_URL = "https://htsgram.haotis.top/api/version.json";

    private static BetaUpdaterController instance;
    public static BetaUpdaterController getInstance() {
        if (instance == null) {
            instance = new BetaUpdaterController();
        }
        return instance;
    }

    private String version;
    private int versionCode;
    private String changelog;
    private String path;
    private long lastCheck;

    private String fileUrl;

    public BetaUpdaterController() {
        load();
    }

    private SharedPreferences getSharedPreferences() {
        return ApplicationLoader.applicationContext.getSharedPreferences("beta", Activity.MODE_PRIVATE);
    }

    private void load() {
        final SharedPreferences prefs = getSharedPreferences();

        version = prefs.getString("version", null);
        versionCode = prefs.getInt("versionCode", 0);
        changelog = prefs.getString("changelog", null);
        path = prefs.getString("path", null);
        lastCheck = prefs.getLong("lastCheck", 0L);

        if (getCurrentVersionCode() >= versionCode || !TextUtils.isEmpty(path) && !new File(path).exists()) {
            if (!TextUtils.isEmpty(path)) {
                try {
                    new File(path).delete();
                } catch (Exception e) {
                    FileLog.e(e);
                }
            }
            version = null;
            versionCode = 0;
            path = null;
            changelog = null;
            lastCheck = 0;
            save();
        }
    }

    private void save() {
        final SharedPreferences.Editor e = getSharedPreferences().edit();
        if (TextUtils.isEmpty(version)) {
            e.remove("version");
        } else {
            e.putString("version", version);
        }
        if (TextUtils.isEmpty(changelog)) {
            e.remove("changelog");
        } else {
            e.putString("changelog", changelog);
        }
        if (versionCode == 0) {
            e.remove("versionCode");
        } else {
            e.putInt("versionCode", versionCode);
        }
        if (TextUtils.isEmpty(path)) {
            e.remove("path");
        } else {
            e.putString("path", path);
        }
        if (lastCheck == 0) {
            e.remove("lastCheck");
        } else {
            e.putLong("lastCheck", lastCheck);
        }
        e.apply();
    }

    private final static long CHECK_INTERVAL_PAUSED = 1000 * 60 * 60 * 24; // 1 day
    private final static long CHECK_INTERVAL = 1000 * 60 * 20; // 20 minutes
    private final static long CHECK_INTERVAL_PRIVATE = 1000 * 60 * 4; // 4 minutes

    private boolean firstCheck = true;
    private boolean checkingForUpdate;
    private final Runnable scheduledUpdateCheck = () -> checkForUpdate(false, null);

    private long getCheckInterval() {
        if (ApplicationLoader.mainInterfacePaused) {
            return CHECK_INTERVAL_PAUSED;
        }
        return BuildVars.DEBUG_PRIVATE_VERSION ? CHECK_INTERVAL_PRIVATE : CHECK_INTERVAL;
    }

    private void scheduleNextCheck() {
        AndroidUtilities.cancelRunOnUIThread(scheduledUpdateCheck);
        AndroidUtilities.runOnUIThread(scheduledUpdateCheck, getCheckInterval());
    }

    public void checkForUpdate(boolean force, Runnable whenDone) {
        if (checkingForUpdate) return;

        if (firstCheck) {
            force = true;
        }
        if (!force && System.currentTimeMillis() - lastCheck < getCheckInterval()) {
            if (whenDone != null) {
                whenDone.run();
            }
            return;
        }

        checkingForUpdate = true;
        firstCheck = false;
        final HttpGetTask task = new HttpGetTask(str -> AndroidUtilities.runOnUIThread(() -> {
            checkingForUpdate = false;
            try {
                if (TextUtils.isEmpty(str)) {
                    throw new RuntimeException("empty response");
                }
                final JSONObject json = new JSONObject(str);
                final String newVersion = json.getString("version");
                final int newVersionCode = json.getInt("version_code");
                final String fileUrl = resolveFileUrl(json);
                final String changelog = json.optString("changelog", null);

                final int oldVersionCode = this.versionCode;

                if (
                    (version == null || SharedConfig.versionBiggerOrEqual(newVersion, version) && newVersionCode > versionCode) &&
                    SharedConfig.versionBiggerOrEqual(newVersion, getCurrentVersion()) && newVersionCode > getCurrentVersionCode()
                ) { // received newer version
                    if (!TextUtils.isEmpty(path)) {
                        final File file = new File(path);
                        try {
                            file.delete();
                        } catch (Exception e) {
                            FileLog.e(e);
                        }
                    }
                    path = null;
                    version = newVersion;
                    versionCode = newVersionCode;
                    if (fileUrl != null) {
                        this.fileUrl = fileUrl;
                    }
                    this.changelog = changelog;
                } else if (
                    version != null && versionCode != 0 && SharedConfig.versionBiggerOrEqual(version, newVersion) && versionCode == newVersionCode
                ) { // received the same version
                    if (fileUrl != null) {
                        this.fileUrl = fileUrl;
                    }
                    this.changelog = changelog;
                } else { // received lower version: remove update
                    if (!TextUtils.isEmpty(path)) {
                        final File file = new File(path);
                        try {
                            file.delete();
                        } catch (Exception e) {
                            FileLog.e(e);
                        }
                    }
                    path = null;
                    if (SharedConfig.versionBiggerOrEqual(getCurrentVersion(), newVersion) && getCurrentVersionCode() < newVersionCode) {
                        // remote version is still newer than current installed, even though local downloaded was higher
                        version = newVersion;
                        versionCode = newVersionCode;
                        if (fileUrl != null) {
                            this.fileUrl = fileUrl;
                        }
                        this.changelog = changelog;
                    } else {
                        // remove version is the same or less than current installed
                        version = null;
                        versionCode = 0;
                        this.fileUrl = null;
                        this.changelog = null;
                    }
                }

                this.lastCheck = System.currentTimeMillis();
                save();

                if (this.versionCode != oldVersionCode) {
                    NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.appUpdateAvailable);
                }

                scheduleNextCheck();
                if (whenDone != null) {
                    whenDone.run();
                } else if (this.versionCode != oldVersionCode && !ApplicationLoader.mainInterfacePaused) {
                    final Context context = LaunchActivity.instance != null ? LaunchActivity.instance : ApplicationLoader.applicationContext;
                    final BetaUpdate pendingUpdate = getUpdate();
                    if (context != null && pendingUpdate != null) {
                        ApplicationLoader.applicationLoaderInstance.showCustomUpdateAppPopup(context, pendingUpdate, UserConfig.selectedAccount);
                    }
                }
            } catch (Exception e) {
                FileLog.e("Failed to check for update at " + VERSION_URL + " received: " + str, e);
                this.lastCheck = System.currentTimeMillis();
                save();
                scheduleNextCheck();
                if (whenDone != null) {
                    whenDone.run();
                }
            }
        }));
        task.setHeader("User-Agent", "HtsGram-Android");
        task.setTimeout(15000, 15000);
        task.execute(VERSION_URL);
    }

    public BetaUpdate getUpdate() {
        if (version == null || versionCode == 0) {
            return null;
        }
        return new BetaUpdate(version, versionCode, changelog);
    }

    private boolean downloading;
    private float downloadingProgress;
    private HttpGetFileTask downloadingTask;

    public void downloadUpdate() {
        downloadUpdate(false);
    }

    private void downloadUpdate(boolean triedGettingFileUrl) {
        if (downloading || !TextUtils.isEmpty(path)) return;

        downloading = true;
        downloadingProgress = 0.0f;
        NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.appUpdateLoading);

        if (TextUtils.isEmpty(fileUrl)) {
            if (!triedGettingFileUrl) {
                checkForUpdate(true, () -> downloadUpdate(true));
            } else {
                downloading = false;
            }
            return;
        }

        final File destFile = new File(ApplicationLoader.getFilesDirFixed(), "cache/htsgram_update.apk");
        final File destDir = destFile.getParentFile();
        if (destDir != null && !destDir.exists()) {
            destDir.mkdirs();
        }
        if (destFile.exists()) {
            try {
                destFile.delete();
            } catch (Exception e) {
                FileLog.e(e);
            }
        }

        downloadingTask = new HttpGetFileTask(
            downloadedFile -> AndroidUtilities.runOnUIThread(() -> {
                if (isValidApk(downloadedFile)) {
                    if (!TextUtils.isEmpty(path)) {
                        final File file = new File(path);
                        try {
                            file.delete();
                        } catch (Exception e) {
                            FileLog.e(e);
                        }
                    }
                    path = downloadedFile.getAbsolutePath();
                    save();
                    downloadingProgress = 1.0f;
                    downloading = false;
                    NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.appUpdateAvailable);
                } else {
                    // 下载失败或返回的不是有效 APK（例如错误的 HTTP 状态页），删除残包
                    if (downloadedFile != null && downloadedFile.exists()) {
                        try {
                            downloadedFile.delete();
                        } catch (Exception e) {
                            FileLog.e(e);
                        }
                    }
                    downloading = false;
                    NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.appUpdateAvailable);
                }
            }),
            progress -> {
                downloadingProgress = progress;
                NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.appUpdateLoading);
            }
        ).setOverrideExtension("apk").setDestFile(destFile).setTimeout(20000, 60000);
        downloadingTask.execute(fileUrl);
    }

    // APK 本质是 ZIP，校验文件头与体积，避免把错误页当成安装包
    private boolean isValidApk(File file) {
        if (file == null || !file.exists() || file.length() < 1024 * 1024) {
            return false;
        }
        try (FileInputStream in = new FileInputStream(file)) {
            byte[] header = new byte[4];
            if (in.read(header) != 4) {
                return false;
            }
            return header[0] == 0x50 && header[1] == 0x4B && header[2] == 0x03 && header[3] == 0x04;
        } catch (Exception e) {
            FileLog.e(e);
            return false;
        }
    }

    public void cancelDownloadingUpdate() {
        if (!downloading) return;
        if (downloadingTask != null) {
            downloadingTask.cancel(false);
        }
        downloading = false;
        NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.appUpdateAvailable);
    }

    public boolean isDownloading() {
        return downloading;
    }

    public float getDownloadingProgress() {
        return downloadingProgress;
    }

    public File getDownloadedFile() {
        if (path == null)
            return null;
        final File file = new File(path);
        if (!isValidApk(file)) {
            try {
                file.delete();
            } catch (Exception e) {
                FileLog.e(e);
            }
            path = null;
            save();
            return null;
        }
        return file;
    }

    private String getCurrentVersion() {
        try {
            return ApplicationLoader.applicationContext.getPackageManager().getPackageInfo(ApplicationLoader.applicationContext.getPackageName(), 0).versionName;
        } catch (Exception e) {
            FileLog.e(e);
            return "";
        }
    }

    private int getCurrentVersionCode() {
        try {
            return ApplicationLoader.applicationContext.getPackageManager().getPackageInfo(ApplicationLoader.applicationContext.getPackageName(), 0).versionCode;
        } catch (Exception e) {
            FileLog.e(e);
            return 0;
        }
    }

    // 可识别的4个架构 + universal fallback
    private static final String[] SUPPORTED_ARCHS = {
            "arm64-v8a", "armeabi-v7a", "x86_64", "x86"
    };
    private static final String ARCH_FALLBACK = "universal";

    // 获取设备当前最优架构
    private String getCurrentArch() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP && Build.SUPPORTED_ABIS != null) {
                for (String abi : Build.SUPPORTED_ABIS) {
                    for (String supported : SUPPORTED_ARCHS) {
                        if (supported.equalsIgnoreCase(abi)) {
                            return supported;
                        }
                    }
                }
            }
            // fallback: Build.CPU_ABI
            String abi = Build.CPU_ABI;
            for (String supported : SUPPORTED_ARCHS) {
                if (supported.equalsIgnoreCase(abi)) {
                    return supported;
                }
            }
        } catch (Exception e) {
            FileLog.e(e);
        }
        return null;
    }

    // 解析下载 URL：优先按架构匹配 files 对象，找不到用 universal，再找不到 fallback 旧格式 file_url
    // 返回 null 表示没有任何可用 URL（不要与空字符串混用，空字符串是非法 URL，null 是"没有"）
    private String resolveFileUrl(JSONObject json) {
        // 新格式：files 对象
        if (json.has("files")) {
            try {
                JSONObject files = json.getJSONObject("files");
                String arch = getCurrentArch();
                // 1. 尝试匹配设备架构
                if (arch != null && files.has(arch)) {
                    String url = files.optString(arch, null);
                    if (!TextUtils.isEmpty(url)) {
                        return url;
                    }
                }
                // 2. fallback universal
                if (files.has(ARCH_FALLBACK)) {
                    String url = files.optString(ARCH_FALLBACK, null);
                    if (!TextUtils.isEmpty(url)) {
                        return url;
                    }
                }
                // 3. 最后兜底：遍历 SUPPORTED_ARCHS 找任何可用的
                for (String supported : SUPPORTED_ARCHS) {
                    if (files.has(supported)) {
                        String url = files.optString(supported, null);
                        if (!TextUtils.isEmpty(url)) {
                            return url;
                        }
                    }
                }
                FileLog.e("version.json files object has no usable url for arch=" + arch);
            } catch (Exception e) {
                FileLog.e("Failed to parse files object", e);
            }
        }
        // 旧格式兼容：单一 file_url
        try {
            if (json.has("file_url")) {
                String url = json.optString("file_url", null);
                if (!TextUtils.isEmpty(url)) {
                    return url;
                }
            }
        } catch (Exception e) {
            FileLog.e(e);
        }
        FileLog.e("version.json contains no usable download url (neither files nor file_url)");
        return null;
    }

}
