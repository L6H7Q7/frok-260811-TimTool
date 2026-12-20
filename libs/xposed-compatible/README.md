# xposed-compatible

让模块代码继续使用 `XC_MethodHook`、`XposedBridge`、`XposedHelpers`，
同时兼容 legacy Xposed 与 libxposed API 100/101。

- API 89：走 `assets/xposed_init` 的 legacy 入口。
- API 100：框架用 `(XposedInterface, ModuleLoadedParam)` 构造，hook 回退到 legacy。
- API 101：走 `META-INF/xposed/java_init.list` 的 modern 入口，hook 转成 libxposed Chain。

## 接入

1. `settings.gradle.kts` 中加入 `include(":libs:xposed-compatible")`。
2. app 中加入 `implementation(project(":libs:xposed-compatible"))`。
3. 实现 `top.sacz.compatible.hook.HookModule`，并在
   `src/main/resources/META-INF/services/top.sacz.compatible.hook.HookModule` 注册实现类。
4. 提供 `src/main/resources/META-INF/xposed/scope.list`，并保留 AndroidManifest 中的
   legacy Xposed meta-data。

业务代码统一导入 `top.sacz.compatible.loader.xpcompat.*` 下的兼容类。
