package top.sacz.timtool.hook.common;

import android.content.Context;
import android.content.ContextWrapper;
import android.content.pm.ApplicationInfo;
import android.util.Log;

import java.lang.reflect.Method;

import top.sacz.compatible.loader.xpcompat.XposedBridge;

/**
 * 常用方法
 */
public class CommonMethod {

    /**
     * 查找context create的方法 通用方法 可以过掉大多数加固
     */
    public static Method getContextCreateMethod(ClassLoader classLoader, ApplicationInfo appInfo) {
        try {
            if (appInfo != null && appInfo.name != null) {
                Class<?> clz = classLoader.loadClass(appInfo.name);
                try {
                    return clz.getDeclaredMethod("attachBaseContext", Context.class);
                } catch (Throwable i) {
                    try {
                        return clz.getDeclaredMethod("onCreate");
                    } catch (Throwable e) {
                        Class<?> superclass = clz.getSuperclass();
                        if (superclass == null) {
                            return null;
                        }
                        try {
                            return superclass.getDeclaredMethod("attachBaseContext", Context.class);
                        } catch (Throwable m) {
                            return superclass.getDeclaredMethod("onCreate");
                        }
                    }
                }

            }
        } catch (Throwable o) {
            XposedBridge.log("[error]" + Log.getStackTraceString(o));
        }
        try {
            return ContextWrapper.class.getDeclaredMethod("attachBaseContext", Context.class);
        } catch (Throwable u) {
            XposedBridge.log("[error]" + Log.getStackTraceString(u));
            return null;
        }
    }
}
