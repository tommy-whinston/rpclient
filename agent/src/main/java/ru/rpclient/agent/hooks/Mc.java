package ru.rpclient.agent.hooks;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Мини-хелпер для доступа к классам Minecraft из агента через рефлексию.
 *
 * <p>Классы агента загружаются системным загрузчиком, который не видит классы игры
 * (они живут в KnotClassLoader Fabric). Поэтому хуки не ссылаются на классы Minecraft
 * напрямую, а работают через имена intermediary-классов и кэшированную рефлексию.</p>
 */
public final class Mc {
    private static final Map<String, Class<?>> CLASSES = new ConcurrentHashMap<>();
    private static final Map<String, Method> METHODS = new ConcurrentHashMap<>();
    private static final Map<String, Field> FIELDS = new ConcurrentHashMap<>();
    private static volatile ClassLoader gameLoader;

    private Mc() {
    }

    static synchronized Class<?> cls(String name, Object anchor) {
        Class<?> cached = CLASSES.get(name);
        if (cached != null) {
            return cached;
        }
        try {
            ClassLoader loader = gameLoader;
            if (loader == null) {
                if (anchor != null) {
                    loader = anchor.getClass().getClassLoader();
                }
                if (loader == null) {
                    loader = Thread.currentThread().getContextClassLoader();
                }
                if (loader == null) {
                    loader = ClassLoader.getSystemClassLoader();
                }
                gameLoader = loader;
            }
            Class<?> result = Class.forName(name, false, loader);
            CLASSES.put(name, result);
            return result;
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException("RPClient: класс не найден: " + name, e);
        }
    }

    static Object call(Object target, String methodName, String descriptor, Object... args) {
        if (target == null) {
            throw new NullPointerException("RPClient: target == null для " + methodName);
        }
        Class<?> clazz = target.getClass();
        String key = clazz.getName() + "#" + methodName + descriptor;
        Method method = METHODS.get(key);
        if (method == null) {
            try {
                method = findMethod(clazz, methodName, descriptor);
            } catch (NoSuchMethodException e) {
                throw new IllegalStateException(
                        "RPClient: метод не найден " + clazz.getName() + "." + methodName + descriptor, e
                );
            }
            method.setAccessible(true);
            METHODS.put(key, method);
        }
        try {
            return method.invoke(target, args);
        } catch (InvocationTargetException e) {
            Throwable cause = e.getCause();
            if (cause instanceof RuntimeException runtime) {
                throw runtime;
            }
            if (cause instanceof Error error) {
                throw error;
            }
            throw new IllegalStateException("RPClient: ошибка в " + methodName, cause);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException("RPClient: нет доступа к " + methodName, e);
        }
    }

    static Object callStatic(
            String className,
            String methodName,
            String descriptor,
            Object anchor,
            Object... args
    ) {
        Class<?> clazz = cls(className, anchor);
        String key = "static#" + className + "#" + methodName + descriptor;
        Method method = METHODS.get(key);
        if (method == null) {
            try {
                method = findMethod(clazz, methodName, descriptor);
            } catch (NoSuchMethodException e) {
                throw new IllegalStateException(
                        "RPClient: статический метод не найден " + className + "." + methodName + descriptor, e
                );
            }
            method.setAccessible(true);
            METHODS.put(key, method);
        }
        try {
            return method.invoke(null, args);
        } catch (InvocationTargetException e) {
            Throwable cause = e.getCause();
            if (cause instanceof RuntimeException runtime) {
                throw runtime;
            }
            if (cause instanceof Error error) {
                throw error;
            }
            throw new IllegalStateException("RPClient: ошибка в " + methodName, cause);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException("RPClient: нет доступа к " + methodName, e);
        }
    }

    private static Method findMethod(Class<?> clazz, String name, String descriptor)
            throws NoSuchMethodException {
        for (Class<?> current = clazz; current != null; current = current.getSuperclass()) {
            for (Method method : current.getDeclaredMethods()) {
                if (method.getName().equals(name) && descriptor(method).equals(descriptor)) {
                    return method;
                }
            }
        }
        // Интерфейсы (например, Drawable.method_25394).
        for (Class<?> iface : allInterfaces(clazz)) {
            for (Method method : iface.getMethods()) {
                if (method.getName().equals(name) && descriptor(method).equals(descriptor)) {
                    return method;
                }
            }
        }
        throw new NoSuchMethodException(clazz.getName() + "." + name + descriptor);
    }

    private static java.util.List<Class<?>> allInterfaces(Class<?> clazz) {
        java.util.List<Class<?>> result = new java.util.ArrayList<>();
        for (Class<?> current = clazz; current != null; current = current.getSuperclass()) {
            collectInterfaces(current, result);
        }
        return result;
    }

    private static void collectInterfaces(Class<?> type, java.util.List<Class<?>> out) {
        for (Class<?> iface : type.getInterfaces()) {
            if (!out.contains(iface)) {
                out.add(iface);
                collectInterfaces(iface, out);
            }
        }
    }

    private static String descriptor(Method method) {
        StringBuilder sb = new StringBuilder("(");
        for (Class<?> parameter : method.getParameterTypes()) {
            sb.append(typeDescriptor(parameter));
        }
        sb.append(')').append(typeDescriptor(method.getReturnType()));
        return sb.toString();
    }

    private static String typeDescriptor(Class<?> type) {
        if (type == void.class) return "V";
        if (type == int.class) return "I";
        if (type == float.class) return "F";
        if (type == double.class) return "D";
        if (type == boolean.class) return "Z";
        if (type == long.class) return "J";
        if (type == byte.class) return "B";
        if (type == short.class) return "S";
        if (type == char.class) return "C";
        if (type.isArray()) return "[" + typeDescriptor(type.getComponentType());
        return "L" + type.getName().replace('.', '/') + ";";
    }

    private static Field findField(Class<?> clazz, String name) throws NoSuchFieldException {
        for (Class<?> current = clazz; current != null; current = current.getSuperclass()) {
            try {
                Field field = current.getDeclaredField(name);
                field.setAccessible(true);
                return field;
            } catch (NoSuchFieldException ignored) {
                // ищем в суперклассе
            }
        }
        throw new NoSuchFieldException(clazz.getName() + "." + name);
    }

    private static Field field(Class<?> clazz, String name) {
        String key = clazz.getName() + "#" + name;
        Field cached = FIELDS.get(key);
        if (cached != null) {
            return cached;
        }
        try {
            Field found = findField(clazz, name);
            FIELDS.put(key, found);
            return found;
        } catch (NoSuchFieldException e) {
            throw new IllegalStateException("RPClient: поле не найдено " + clazz.getName() + "." + name, e);
        }
    }

    static Object getField(Object target, String name) {
        try {
            return field(target.getClass(), name).get(target);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException("RPClient: нет доступа к полю " + name, e);
        }
    }

    static void setField(Object target, String name, Object value) {
        try {
            field(target.getClass(), name).set(target, value);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException("RPClient: нет доступа к полю " + name, e);
        }
    }

    static int getInt(Object target, String name) {
        return ((Number) getField(target, name)).intValue();
    }

    static void setInt(Object target, String name, int value) {
        setField(target, name, value);
    }

    static float getFloat(Object target, String name) {
        return ((Number) getField(target, name)).floatValue();
    }

    static double getDouble(Object target, String name) {
        return ((Number) getField(target, name)).doubleValue();
    }

    static boolean getBool(Object target, String name) {
        return (Boolean) getField(target, name);
    }

    static void setBool(Object target, String name, boolean value) {
        setField(target, name, value);
    }
}
