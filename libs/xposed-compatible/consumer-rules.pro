# 框架按入口文件中的类名加载，API 100 的回退实现通过反射加载。
-keep class top.sacz.compatible.hook.LegacyHookEntry { *; }
-keep class top.sacz.compatible.hook.ModernHookEntry { *; }
-keep class top.sacz.compatible.loader.legacy.** { *; }
-keep class top.sacz.compatible.loader.modern.** { *; }
-keep class top.sacz.compatible.loader.hookapi.** { *; }
-keep class top.sacz.compatible.loader.xpcompat.** { *; }

# ServiceLoader 使用接口名查找配置并通过无参构造器创建实现。
-keep interface top.sacz.compatible.hook.HookModule { *; }
-keep class * implements top.sacz.compatible.hook.HookModule { public <init>(); }

# 两套 API 由运行时框架提供。
-dontwarn de.robv.android.xposed.**
-dontwarn io.github.libxposed.api.**
