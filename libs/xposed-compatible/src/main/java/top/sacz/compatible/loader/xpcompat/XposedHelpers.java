package top.sacz.compatible.loader.xpcompat;

import java.lang.reflect.Array;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * de.robv 兼容的 XposedHelpers。反射部分为纯 Java 反射，hook 部分委托给 {@link XposedBridge}。
 * 使用 Java 实现以保持 platform type 返回（等价于 de.robv 的 Object）。
 *
 * <p>方法解析尽量贴近 legacy XposedHelpers 的行为：先精确匹配，再按可赋值性选最匹配的重载，
 * 并支持 varargs。调用点沿用原 de.robv 代码，因此这里不能用“只看方法名+参数个数”的简化实现。</p>
 */
public class XposedHelpers {

    private XposedHelpers() {
    }

    // ---- Hooking ----

    public static XC_MethodHook.Unhook findAndHookMethod(Class<?> clazz, String methodName, Object... parameterTypesAndCallback) {
        if (parameterTypesAndCallback.length == 0
                || !(parameterTypesAndCallback[parameterTypesAndCallback.length - 1] instanceof XC_MethodHook)) {
            throw new IllegalArgumentException("no callback defined");
        }
        XC_MethodHook callback = (XC_MethodHook) parameterTypesAndCallback[parameterTypesAndCallback.length - 1];
        Class<?>[] parameterTypes = new Class<?>[parameterTypesAndCallback.length - 1];
        for (int i = 0; i < parameterTypes.length; i++) {
            parameterTypes[i] = (Class<?>) parameterTypesAndCallback[i];
        }
        Method method = findMethodExact(clazz, methodName, parameterTypes);
        return XposedBridge.hookMethod(method, callback);
    }

    public static XC_MethodHook.Unhook findAndHookMethod(String className, ClassLoader classLoader, String methodName, Object... parameterTypesAndCallback) {
        try {
            Class<?> clazz = classLoader.loadClass(className);
            return findAndHookMethod(clazz, methodName, parameterTypesAndCallback);
        } catch (ClassNotFoundException e) {
            throw new NoClassDefFoundError(e.getMessage());
        }
    }

    public static XC_MethodHook.Unhook findAndHookConstructor(Class<?> clazz, Object... parameterTypesAndCallback) {
        if (parameterTypesAndCallback.length == 0
                || !(parameterTypesAndCallback[parameterTypesAndCallback.length - 1] instanceof XC_MethodHook)) {
            throw new IllegalArgumentException("no callback defined");
        }
        XC_MethodHook callback = (XC_MethodHook) parameterTypesAndCallback[parameterTypesAndCallback.length - 1];
        Class<?>[] parameterTypes = new Class<?>[parameterTypesAndCallback.length - 1];
        for (int i = 0; i < parameterTypes.length; i++) {
            parameterTypes[i] = (Class<?>) parameterTypesAndCallback[i];
        }
        return XposedBridge.hookMethod(findConstructorExact(clazz, parameterTypes), callback);
    }

    public static XC_MethodHook.Unhook findAndHookConstructor(String className, ClassLoader classLoader, Object... parameterTypesAndCallback) {
        try {
            Class<?> clazz = classLoader.loadClass(className);
            return findAndHookConstructor(clazz, parameterTypesAndCallback);
        } catch (ClassNotFoundException e) {
            throw new NoClassDefFoundError(e.getMessage());
        }
    }

    private static Constructor<?> findConstructorExact(Class<?> clazz, Class<?>... parameterTypes) {
        try {
            Constructor<?> constructor = clazz.getDeclaredConstructor(parameterTypes);
            constructor.setAccessible(true);
            return constructor;
        } catch (NoSuchMethodException e) {
            throw new NoSuchMethodError(clazz.getName() + ".<init>" + describeTypes(parameterTypes));
        }
    }

    // ---- Class ----

    public static Class<?> findClassIfExists(String className, ClassLoader classLoader) {
        try {
            return classLoader.loadClass(className);
        } catch (ClassNotFoundException e) {
            return null;
        }
    }

    public static Class<?> findClass(String className, ClassLoader classLoader) {
        try {
            return classLoader.loadClass(className);
        } catch (ClassNotFoundException e) {
            throw new NoClassDefFoundError(e.getMessage());
        }
    }

    // ---- Method ----

    public static Object callMethod(Object obj, String methodName, Object... args) {
        try {
            Method method = findMethodBestMatch(obj.getClass(), methodName, args);
            return method.invoke(obj, adaptArgs(method, args));
        } catch (IllegalAccessException e) {
            throw new IllegalAccessError(e.getMessage());
        } catch (InvocationTargetException e) {
            throw rethrow(e);
        }
    }

    /**
     * 兼容 legacy 的显式参数类型重载：
     * callMethod(obj, name, new Class[]{...}, args...)
     */
    public static Object callMethod(Object obj, String methodName,
                                    Class<?>[] parameterTypes, Object... args) {
        try {
            Object[] actualArgs = args == null ? new Object[0] : args;
            Method method = findMethodBestMatch(obj.getClass(), methodName, parameterTypes, actualArgs);
            return method.invoke(obj, adaptArgs(method, actualArgs));
        } catch (IllegalAccessException e) {
            throw new IllegalAccessError(e.getMessage());
        } catch (InvocationTargetException e) {
            throw rethrow(e);
        }
    }

    public static Object callStaticMethod(Class<?> clazz, String methodName, Object... args) {
        try {
            Method method = findMethodBestMatch(clazz, methodName, args);
            return method.invoke(null, adaptArgs(method, args));
        } catch (IllegalAccessException e) {
            throw new IllegalAccessError(e.getMessage());
        } catch (InvocationTargetException e) {
            throw rethrow(e);
        }
    }

    /**
     * 兼容 legacy 的显式参数类型重载：
     * callStaticMethod(clazz, name, new Class[]{...}, args...)
     */
    public static Object callStaticMethod(Class<?> clazz, String methodName,
                                          Class<?>[] parameterTypes, Object... args) {
        try {
            Object[] actualArgs = args == null ? new Object[0] : args;
            Method method = findMethodBestMatch(clazz, methodName, parameterTypes, actualArgs);
            return method.invoke(null, adaptArgs(method, actualArgs));
        } catch (IllegalAccessException e) {
            throw new IllegalAccessError(e.getMessage());
        } catch (InvocationTargetException e) {
            throw rethrow(e);
        }
    }

    /**
     * 按参数类型查找最匹配的方法（不传实参，主要用于显式指定参数类型）。
     */
    public static Method findMethodBestMatch(Class<?> clazz, String methodName, Class<?>... parameterTypes) {
        Method method = findMethodBestMatchOrNull(clazz, methodName, parameterTypes, null);
        if (method == null) {
            throw new NoSuchMethodError(clazz.getName() + "." + methodName + describeTypes(parameterTypes));
        }
        method.setAccessible(true);
        return method;
    }

    /**
     * 按实参查找最匹配的方法，支持 null 实参与 varargs。
     */
    public static Method findMethodBestMatch(Class<?> clazz, String methodName, Object... args) {
        Class<?>[] argTypes = getParameterTypes(args);
        Method method = findMethodBestMatchOrNull(clazz, methodName, argTypes, args);
        if (method == null) {
            throw new NoSuchMethodError(clazz.getName() + "." + methodName + describeTypes(argTypes));
        }
        method.setAccessible(true);
        return method;
    }

    /**
     * 兼容 legacy 的显式参数类型重载。
     */
    public static Method findMethodBestMatch(Class<?> clazz, String methodName,
                                             Class<?>[] parameterTypes, Object[] args) {
        Method method = findMethodBestMatchOrNull(clazz, methodName, parameterTypes, args);
        if (method == null) {
            throw new NoSuchMethodError(clazz.getName() + "." + methodName + describeTypes(parameterTypes));
        }
        method.setAccessible(true);
        return method;
    }

    public static Method findMethodExact(Class<?> clazz, String methodName, Class<?>... parameterTypes) {
        Method method = findMethodExactOrNull(clazz, methodName, parameterTypes);
        if (method == null) {
            throw new NoSuchMethodError(clazz.getName() + "." + methodName + describeTypes(parameterTypes));
        }
        method.setAccessible(true);
        return method;
    }

    public static Method findMethodExactIfExists(Class<?> clazz, String methodName, Class<?>... parameterTypes) {
        Method method = findMethodExactOrNull(clazz, methodName, parameterTypes);
        if (method != null) {
            method.setAccessible(true);
        }
        return method;
    }

    public static Method findMethodExact(String className, ClassLoader classLoader,
                                         String methodName, Object... parameterTypes) {
        Class<?> clazz = findClass(className, classLoader);
        return findMethodExact(clazz, methodName, toClassArray(parameterTypes, classLoader));
    }

    public static Method findMethodExactIfExists(String className, ClassLoader classLoader,
                                                 String methodName, Object... parameterTypes) {
        Class<?> clazz = findClassIfExists(className, classLoader);
        if (clazz == null) {
            return null;
        }
        return findMethodExactIfExists(clazz, methodName, toClassArray(parameterTypes, classLoader));
    }

    // ---- Field ----

    public static Object getObjectField(Object obj, String fieldName) {
        try {
            return findField(obj.getClass(), fieldName).get(obj);
        } catch (IllegalAccessException e) {
            throw new IllegalAccessError(e.getMessage());
        }
    }

    public static void setObjectField(Object obj, String fieldName, Object value) {
        try {
            findField(obj.getClass(), fieldName).set(obj, value);
        } catch (IllegalAccessException e) {
            throw new IllegalAccessError(e.getMessage());
        }
    }

    public static int getIntField(Object obj, String fieldName) {
        try {
            return findField(obj.getClass(), fieldName).getInt(obj);
        } catch (IllegalAccessException e) {
            throw new IllegalAccessError(e.getMessage());
        }
    }

    public static void setIntField(Object obj, String fieldName, int value) {
        try {
            findField(obj.getClass(), fieldName).setInt(obj, value);
        } catch (IllegalAccessException e) {
            throw new IllegalAccessError(e.getMessage());
        }
    }

    public static long getLongField(Object obj, String fieldName) {
        try {
            return findField(obj.getClass(), fieldName).getLong(obj);
        } catch (IllegalAccessException e) {
            throw new IllegalAccessError(e.getMessage());
        }
    }

    public static void setLongField(Object obj, String fieldName, long value) {
        try {
            findField(obj.getClass(), fieldName).setLong(obj, value);
        } catch (IllegalAccessException e) {
            throw new IllegalAccessError(e.getMessage());
        }
    }

    public static boolean getBooleanField(Object obj, String fieldName) {
        try {
            return findField(obj.getClass(), fieldName).getBoolean(obj);
        } catch (IllegalAccessException e) {
            throw new IllegalAccessError(e.getMessage());
        }
    }

    public static void setBooleanField(Object obj, String fieldName, boolean value) {
        try {
            findField(obj.getClass(), fieldName).setBoolean(obj, value);
        } catch (IllegalAccessException e) {
            throw new IllegalAccessError(e.getMessage());
        }
    }

    public static Object getStaticObjectField(Class<?> clazz, String fieldName) {
        try {
            return findField(clazz, fieldName).get(null);
        } catch (IllegalAccessException e) {
            throw new IllegalAccessError(e.getMessage());
        }
    }

    public static void setStaticObjectField(Class<?> clazz, String fieldName, Object value) {
        try {
            findField(clazz, fieldName).set(null, value);
        } catch (IllegalAccessException e) {
            throw new IllegalAccessError(e.getMessage());
        }
    }

    /**
     * 查找指定类型的第一个字段（含父类）。等价于 legacy 的 findFirstFieldByExactType。
     */
    public static Field findFirstFieldByExactType(Class<?> clazz, Class<?> type) {
        Field field = findFieldByExactTypeOrNull(clazz, type, new LinkedHashSet<>());
        if (field == null) {
            throw new NoSuchFieldError(clazz.getName() + " has no field of type " + type.getName());
        }
        field.setAccessible(true);
        return field;
    }

    /**
     * 查找字段（含父类与接口）。
     */
    public static Field findField(Class<?> clazz, String fieldName) {
        Field field = findFieldOrNull(clazz, fieldName, new LinkedHashSet<>());
        if (field == null) {
            throw new NoSuchFieldError(clazz.getName() + "." + fieldName);
        }
        field.setAccessible(true);
        return field;
    }

    // ---- internals ----

    private static Method findMethodExactOrNull(Class<?> clazz, String methodName, Class<?>[] parameterTypes) {
        for (Class<?> current = clazz; current != null; current = current.getSuperclass()) {
            for (Method method : current.getDeclaredMethods()) {
                if (method.getName().equals(methodName)
                        && method.getParameterTypes().length == parameterTypes.length
                        && exactTypesMatch(method.getParameterTypes(), parameterTypes)) {
                    return method;
                }
            }
        }
        return null;
    }

    private static Method findMethodBestMatchOrNull(Class<?> clazz, String methodName,
                                                    Class<?>[] argTypes, Object[] args) {
        // 1. 先找参数个数和类型完全一致的
        for (Class<?> current = clazz; current != null; current = current.getSuperclass()) {
            for (Method method : current.getDeclaredMethods()) {
                if (method.getName().equals(methodName)
                        && method.getParameterTypes().length == argTypes.length
                        && exactTypesMatch(method.getParameterTypes(), argTypes)) {
                    return method;
                }
            }
        }

        // 2. 再按可赋值性选最匹配的重载（同分时优先子类声明）
        Method best = null;
        int bestScore = -1;
        for (Class<?> current = clazz; current != null; current = current.getSuperclass()) {
            for (Method method : current.getDeclaredMethods()) {
                if (!method.getName().equals(methodName)) {
                    continue;
                }
                int score = matchScore(method.getParameterTypes(), argTypes, args, false);
                if (score > bestScore) {
                    best = method;
                    bestScore = score;
                }
            }
        }
        if (best != null) {
            return best;
        }

        // 3. 最后尝试 varargs
        best = null;
        bestScore = -1;
        for (Class<?> current = clazz; current != null; current = current.getSuperclass()) {
            for (Method method : current.getDeclaredMethods()) {
                if (!method.getName().equals(methodName) || !method.isVarArgs()) {
                    continue;
                }
                int score = matchScore(method.getParameterTypes(), argTypes, args, true);
                if (score > bestScore) {
                    best = method;
                    bestScore = score;
                }
            }
        }
        return best;
    }

    private static boolean exactTypesMatch(Class<?>[] methodTypes, Class<?>[] paramTypes) {
        if (methodTypes.length != paramTypes.length) {
            return false;
        }
        for (int i = 0; i < methodTypes.length; i++) {
            if (paramTypes[i] == null) {
                if (methodTypes[i].isPrimitive()) {
                    return false;
                }
                continue;
            }
            if (!methodTypes[i].equals(paramTypes[i])) {
                return false;
            }
        }
        return true;
    }

    /**
     * 返回匹配分数；-1 表示不匹配。
     * varargs 模式下 methodTypes 的最后一个参数是数组。
     */
    private static int matchScore(Class<?>[] methodTypes, Class<?>[] argTypes,
                                  Object[] args, boolean varargs) {
        if (!varargs) {
            if (methodTypes.length != argTypes.length) {
                return -1;
            }
            int score = 0;
            for (int i = 0; i < methodTypes.length; i++) {
                int s = typeScore(methodTypes[i], argTypes[i], args == null ? null : args[i]);
                if (s < 0) {
                    return -1;
                }
                score += s;
            }
            return score;
        }

        int fixed = methodTypes.length - 1;
        if (fixed < 0 || argTypes.length < fixed) {
            return -1;
        }
        Class<?> componentType = methodTypes[fixed].getComponentType();
        if (componentType == null) {
            return -1;
        }
        int score = 0;
        for (int i = 0; i < fixed; i++) {
            int s = typeScore(methodTypes[i], argTypes[i], args == null ? null : args[i]);
            if (s < 0) {
                return -1;
            }
            score += s;
        }
        // 如果最后一个实参已经是目标数组，按普通参数处理
        if (argTypes.length == methodTypes.length
                && argTypes[fixed] != null
                && methodTypes[fixed].isAssignableFrom(argTypes[fixed])) {
            return score + 3;
        }
        for (int i = fixed; i < argTypes.length; i++) {
            int s = typeScore(componentType, argTypes[i], args == null ? null : args[i]);
            if (s < 0) {
                return -1;
            }
            score += s;
        }
        return score;
    }

    private static int typeScore(Class<?> methodType, Class<?> argType, Object arg) {
        if (argType == null) {
            return methodType.isPrimitive() ? -1 : 1;
        }
        if (methodType.equals(argType)) {
            return 3;
        }
        if (methodType.isAssignableFrom(argType)) {
            return 2;
        }
        if (isPrimitiveAssignable(methodType, argType)) {
            return 1;
        }
        // 实参是 null 但类型未知时，交给调用方 setAccessible/反射报错
        if (arg == null && !methodType.isPrimitive()) {
            return 1;
        }
        return -1;
    }

    private static boolean isPrimitiveAssignable(Class<?> methodType, Class<?> argType) {
        if (!methodType.isPrimitive()) {
            return false;
        }
        Class<?> wrapper = box(methodType);
        if (wrapper == null || !wrapper.isAssignableFrom(argType)) {
            return false;
        }
        if (methodType == boolean.class || methodType == char.class) {
            return wrapper.equals(argType);
        }
        // 数值类型允许 Java 的 widening（Integer -> long 等）
        if (!Number.class.isAssignableFrom(argType)) {
            return false;
        }
        return true;
    }

    private static Class<?> box(Class<?> type) {
        if (type == boolean.class) return Boolean.class;
        if (type == byte.class) return Byte.class;
        if (type == char.class) return Character.class;
        if (type == short.class) return Short.class;
        if (type == int.class) return Integer.class;
        if (type == long.class) return Long.class;
        if (type == float.class) return Float.class;
        if (type == double.class) return Double.class;
        if (type == void.class) return Void.class;
        return type;
    }

    private static Object[] adaptArgs(Method method, Object[] args) {
        if (!method.isVarArgs()) {
            return args;
        }
        Class<?>[] types = method.getParameterTypes();
        int fixed = types.length - 1;
        Class<?> componentType = types[fixed].getComponentType();
        if (componentType == null) {
            return args;
        }
        if (args.length == types.length && args[fixed] != null
                && types[fixed].isAssignableFrom(args[fixed].getClass())) {
            return args;
        }
        Object[] result = new Object[types.length];
        System.arraycopy(args, 0, result, 0, Math.min(fixed, args.length));
        int varargCount = Math.max(0, args.length - fixed);
        Object varargs = Array.newInstance(componentType, varargCount);
        for (int i = 0; i < varargCount; i++) {
            Array.set(varargs, i, args[fixed + i]);
        }
        result[fixed] = varargs;
        return result;
    }

    private static Class<?>[] getParameterTypes(Object[] args) {
        Class<?>[] types = new Class<?>[args.length];
        for (int i = 0; i < args.length; i++) {
            types[i] = args[i] != null ? args[i].getClass() : null;
        }
        return types;
    }

    private static Class<?>[] toClassArray(Object[] parameterTypes, ClassLoader classLoader) {
        Class<?>[] types = new Class<?>[parameterTypes.length];
        for (int i = 0; i < parameterTypes.length; i++) {
            Object value = parameterTypes[i];
            if (value == null) {
                types[i] = null;
            } else if (value instanceof Class) {
                types[i] = (Class<?>) value;
            } else if (value instanceof String) {
                types[i] = findClassIfExists((String) value, classLoader);
                if (types[i] == null) {
                    throw new NoClassDefFoundError((String) value);
                }
            } else {
                throw new IllegalArgumentException("Unsupported parameter type: " + value);
            }
        }
        return types;
    }

    private static Field findFieldOrNull(Class<?> clazz, String fieldName, Set<Class<?>> visited) {
        if (clazz == null) {
            return null;
        }
        for (Class<?> current = clazz; current != null; current = current.getSuperclass()) {
            if (!visited.add(current)) {
                continue;
            }
            try {
                Field field = current.getDeclaredField(fieldName);
                field.setAccessible(true);
                return field;
            } catch (NoSuchFieldException ignored) {
            }
            for (Class<?> iface : current.getInterfaces()) {
                Field field = findFieldOrNull(iface, fieldName, visited);
                if (field != null) {
                    return field;
                }
            }
        }
        return null;
    }

    private static Field findFieldByExactTypeOrNull(Class<?> clazz, Class<?> type, Set<Class<?>> visited) {
        if (clazz == null) {
            return null;
        }
        for (Class<?> current = clazz; current != null; current = current.getSuperclass()) {
            if (!visited.add(current)) {
                continue;
            }
            for (Field field : current.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers())) {
                    continue;
                }
                if (field.getType().equals(type)) {
                    field.setAccessible(true);
                    return field;
                }
            }
        }
        for (Class<?> iface : clazz.getInterfaces()) {
            Field field = findFieldByExactTypeOrNull(iface, type, visited);
            if (field != null) {
                return field;
            }
        }
        return null;
    }

    private static RuntimeException rethrow(InvocationTargetException e) {
        Throwable cause = e.getCause();
        if (cause instanceof RuntimeException) {
            return (RuntimeException) cause;
        }
        if (cause instanceof Error) {
            throw (Error) cause;
        }
        return new RuntimeException(cause);
    }

    private static String describeTypes(Class<?>[] types) {
        if (types == null) {
            return "()";
        }
        List<String> names = new ArrayList<>();
        for (Class<?> type : types) {
            names.add(type == null ? "null" : type.getSimpleName());
        }
        return "(" + String.join(", ", names) + ")";
    }
}
