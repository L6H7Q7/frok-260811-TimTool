package top.sacz.compatible.loader.xpcompat;

import java.lang.reflect.Member;
import java.util.HashMap;
import java.util.Map;

import top.sacz.compatible.loader.hookapi.IHookParam;

/**
 * de.robv 兼容的 hook 回调基类，实际逻辑委托给 {@link IHookParam}。
 * 使用 Java 实现以保持与 de.robv 一致的嵌套类作用域、platform type 与 protected 可见性。
 */
public abstract class XC_MethodHook {

    public static final int PRIORITY_DEFAULT = 50;

    private final int priority;

    public XC_MethodHook() {
        this(PRIORITY_DEFAULT);
    }

    public XC_MethodHook(int priority) {
        this.priority = priority;
    }

    public int getPriority() {
        return priority;
    }

    protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
    }

    protected void afterHookedMethod(MethodHookParam param) throws Throwable {
    }

    public static class MethodHookParam {
        private final IHookParam bridgeParam;
        public Member method;
        public Object thisObject;
        public Object[] args;
        private Map<String, Object> extras;

        public MethodHookParam() {
            bridgeParam = null;
        }

        MethodHookParam(IHookParam param) {
            bridgeParam = param;
            method = param.getMember();
            thisObject = param.getThisObject();
            args = param.getArgs();
        }

        public Object getObjectExtra(String key) {
            if (bridgeParam != null) {
                return bridgeParam.getObjectExtra(key);
            }
            return extras == null ? null : extras.get(key);
        }

        public void setObjectExtra(String key, Object value) {
            if (bridgeParam != null) {
                bridgeParam.setObjectExtra(key, value);
                return;
            }
            if (extras == null) {
                extras = new HashMap<>();
            }
            extras.put(key, value);
        }

        public Object getExtra() {
            return extras;
        }

        public void setExtra(Object extra) {
            if (extra instanceof Map) {
                @SuppressWarnings("unchecked")
                Map<String, Object> map = (Map<String, Object>) extra;
                extras = map;
            } else {
                extras = null;
            }
        }

        public Object getResult() {
            return bridgeParam != null ? bridgeParam.getResult() : null;
        }

        public void setResult(Object result) {
            if (bridgeParam != null) {
                bridgeParam.setResult(result);
            }
        }

        public Throwable getThrowable() {
            return bridgeParam != null ? bridgeParam.getThrowable() : null;
        }

        public void setThrowable(Throwable throwable) {
            if (bridgeParam != null) {
                bridgeParam.setThrowable(throwable);
            }
        }

        public boolean hasThrowable() {
            return bridgeParam != null && bridgeParam.hasThrowable();
        }

        public Object getResultOrThrowable() throws Throwable {
            Throwable t = getThrowable();
            if (t != null) {
                throw t;
            }
            return getResult();
        }
    }

    public static class Unhook {
        private final Runnable unhookAction;
        private final XC_MethodHook callback;

        public Unhook(Runnable unhookAction, XC_MethodHook callback) {
            this.unhookAction = unhookAction;
            this.callback = callback;
        }

        public void unhook() {
            unhookAction.run();
        }

        public XC_MethodHook getCallback() {
            return callback;
        }
    }
}
