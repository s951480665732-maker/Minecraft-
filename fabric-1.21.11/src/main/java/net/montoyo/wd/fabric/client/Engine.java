package net.montoyo.wd.fabric.client;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Talks to the installed browser engine (MCEF or its renamed fork Rinku) by reflection,
 * because their method signatures differ between releases.
 * Every method that cannot be found is reported once in the log.
 */
public final class Engine {
    private static final String[] ENTRY_CLASSES = {"com.cinemamod.mcef.MCEF", "de.keksuccino.rinku.Rinku"};
    private static final Set<String> REPORTED = new HashSet<>();

    private Engine() {
    }

    private static Class<?> entry() {
        for (String name : ENTRY_CLASSES) {
            try {
                return Class.forName(name);
            } catch (ClassNotFoundException ignored) {
                // try the next one
            }
        }
        return null;
    }

    public static boolean installed() {
        return entry() != null;
    }

    public static boolean ready() {
        Class<?> entry = entry();
        if (entry == null)
            return false;
        for (Method m : entry.getMethods()) {
            if (m.getName().equals("isInitialized") && m.getParameterCount() == 0 && Modifier.isStatic(m.getModifiers())) {
                try {
                    return Boolean.TRUE.equals(m.invoke(null));
                } catch (ReflectiveOperationException e) {
                    report("isInitialized", e.toString());
                    return false;
                }
            }
        }
        return true;
    }

    public static Object create(String url, int width, int height) {
        Class<?> entry = entry();
        if (entry == null)
            return null;
        Object browser = invoke(entry, null, "createBrowser", url, false, width, height);
        if (browser == null)
            browser = invoke(entry, null, "createBrowser", url, false);
        if (browser == null)
            report("createBrowser", "no usable method in " + entry.getName());
        else
            call(browser, "resize", width, height);
        return browser;
    }

    /** Calls an instance method if it exists; returns its result, or null. */
    public static Object call(Object target, String name, Object... args) {
        if (target == null)
            return null;
        Method method = find(target.getClass(), false, name, args);
        if (method == null) {
            report(name + "/" + args.length, "method not found on " + target.getClass().getName());
            return null;
        }
        return run(method, target, args);
    }

    private static Object invoke(Class<?> owner, Object target, String name, Object... args) {
        Method method = find(owner, target == null, name, args);
        return method == null ? null : run(method, target, args);
    }

    private static Method find(Class<?> owner, boolean isStatic, String name, Object[] args) {
        for (Method m : owner.getMethods()) {
            if (m.getName().equals(name) && m.getParameterCount() == args.length
                    && Modifier.isStatic(m.getModifiers()) == isStatic && convert(m.getParameterTypes(), args) != null)
                return m;
        }
        return null;
    }

    private static Object run(Method method, Object target, Object[] args) {
        try {
            method.trySetAccessible();
            return method.invoke(target, convert(method.getParameterTypes(), args));
        } catch (ReflectiveOperationException | RuntimeException e) {
            Throwable cause = e.getCause() != null ? e.getCause() : e;
            report(method.getName(), cause.toString());
            return null;
        }
    }

    /** Adapts numbers and characters to the parameter types; null if they cannot fit. */
    private static Object[] convert(Class<?>[] types, Object[] args) {
        Object[] out = new Object[args.length];
        for (int i = 0; i < args.length; i++) {
            Class<?> type = types[i];
            Object a = args[i];
            Number number = a instanceof Number n ? n : a instanceof Character c ? (Number) (int) c.charValue() : null;
            if (type == int.class && number != null)
                out[i] = number.intValue();
            else if (type == long.class && number != null)
                out[i] = number.longValue();
            else if (type == double.class && number != null)
                out[i] = number.doubleValue();
            else if (type == float.class && number != null)
                out[i] = number.floatValue();
            else if (type == char.class && number != null)
                out[i] = (char) number.intValue();
            else if (type == boolean.class && a instanceof Boolean)
                out[i] = a;
            else if (!type.isPrimitive() && type.isInstance(a))
                out[i] = a;
            else
                return null;
        }
        return out;
    }

    /** Finds the texture id of a browser by its type, on the browser itself or on its renderer. */
    public static <T> T texture(Object browser, Class<T> idType) {
        T id = lookup(browser, idType);
        if (id == null)
            id = lookup(call(browser, "getRenderer"), idType);
        return id;
    }

    private static <T> T lookup(Object target, Class<T> idType) {
        if (target == null)
            return null;
        List<Method> getters = new ArrayList<>();
        for (Method m : target.getClass().getMethods()) {
            if (m.getParameterCount() == 0 && m.getReturnType() == idType && !Modifier.isStatic(m.getModifiers()))
                getters.add(m);
        }
        getters.sort((a, b) -> Boolean.compare(!a.getName().toLowerCase().contains("texture"), !b.getName().toLowerCase().contains("texture")));
        for (Method m : getters) {
            Object value = run(m, target, new Object[0]);
            if (value != null)
                return idType.cast(value);
        }
        for (Class<?> c = target.getClass(); c != null; c = c.getSuperclass()) {
            for (Field f : c.getDeclaredFields()) {
                if (f.getType() == idType && !Modifier.isStatic(f.getModifiers()) && f.trySetAccessible()) {
                    try {
                        Object value = f.get(target);
                        if (value != null)
                            return idType.cast(value);
                    } catch (IllegalAccessException e) {
                        report(f.getName(), e.toString());
                    }
                }
            }
        }
        return null;
    }

    /** Lists the methods of the browser and renderer in the log, to help fix an incompatibility. */
    public static void describe(Object browser) {
        for (Object target : new Object[]{browser, call(browser, "getRenderer")}) {
            if (target != null && REPORTED.add("describe " + target.getClass().getName())) {
                System.out.println("[wddevices] Methods of " + target.getClass().getName() + ":");
                Arrays.stream(target.getClass().getMethods()).map(Method::toString).sorted()
                        .forEach(m -> System.out.println("[wddevices]   " + m));
            }
        }
    }

    private static void report(String what, String why) {
        if (REPORTED.add(what))
            System.err.println("[wddevices] Browser engine problem with " + what + ": " + why);
    }
}
