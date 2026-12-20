package gd.rf.kongzhongtitian.BusGame.util;

import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * 计算日志目录并写入系统属性 busgame.log.dir，
 * 供 log4j2.xml 通过 ${sys:busgame.log.dir} 引用。
 *
 * Windows: %LOCALAPPDATA%/BusGame/logs
 *          即 C:\Users\<用户>\AppData\Local\BusGame\logs
 * 其他平台: ~/.BusGame/logs
 *
 * 说明：旧实现使用 APPDATA 环境变量（指向 AppData\Roaming）再拼一个 LOCAL 子目录，
 * 实际路径是 AppData\Roaming\LOCAL\BusGame\logs，位置不对且多余。
 * 现在改为使用 LOCALAPPDATA 环境变量（直接指向 AppData\Local），
 * 得到标准的本地应用数据目录 AppData\Local\BusGame\logs。
 * 若 LOCALAPPDATA 缺失，回退到用户主目录下的 .BusGame/logs。
 */
public final class LogConfig {

    public static final String LOG_DIR_PROPERTY = "busgame.log.dir";

    private LogConfig() {
    }

    public static void configure() {
        String os = System.getProperty("os.name", "").toLowerCase();
        Path dir;
        if (os.contains("win")) {
            String localAppData = System.getenv("LOCALAPPDATA");
            if (localAppData != null && !localAppData.isEmpty()) {
                dir = Paths.get(localAppData, "BusGame", "logs");
            } else {
                dir = Paths.get(System.getProperty("user.home"), ".BusGame", "logs");
            }
        } else {
            dir = Paths.get(System.getProperty("user.home"), ".BusGame", "logs");
        }
        System.setProperty(LOG_DIR_PROPERTY, dir.toString());
    }
}
