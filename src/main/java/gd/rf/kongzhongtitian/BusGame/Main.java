package gd.rf.kongzhongtitian.BusGame;

import gd.rf.kongzhongtitian.BusGame.util.LogConfig;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * 程序入口。
 * <p>
 * 修复启动时反复打印 '文件名、目录名或卷标语法不正确' 的 ERROR：
 * Log4j2 在第一次调用 LogManager.getLogger 时读取 log4j2.xml 并创建 Appender，
 * 此时 ${sys:busgame.log.dir} 必须已经存在。原代码在 main() 里才调用
 * LogConfig.configure()，晚于静态字段 LOG 的初始化，导致 RollingFile appender
 * 拿到字面量 ${sys:busgame.log.dir} 作为路径，Windows 上非法，报错。
 * 现在把属性设置放到静态初始化块中，并放在 LOG 字段声明之前，
 * 保证日志目录属性先于 Log4j2 初始化完成。
 */
public final class Main {

    static {
        System.setProperty("org.lwjgl.util.Debug", "true");
        System.setProperty("org.lwjgl.util.DebugAllocator", "true");
        LogConfig.configure();
    }

    private static final Logger LOG = LogManager.getLogger(Main.class);

    public static void main(String[] args) {
        LOG.info("BusGame 启动，日志目录: {}", System.getProperty(LogConfig.LOG_DIR_PROPERTY));
        try {
            new Game().run();
        } catch (Throwable t) {
            LOG.error("游戏运行异常", t);
            throw t;
        } finally {
            LOG.info("BusGame 进程结束");
        }
    }

    private Main() {
    }
}
