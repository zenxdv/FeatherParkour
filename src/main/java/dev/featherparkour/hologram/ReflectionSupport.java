package dev.featherparkour.hologram;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.Objects;
import java.util.Optional;

/** Small reflection adapter that keeps optional plugin classes outside core class linkage. */
final class ReflectionSupport {
    private ReflectionSupport() {
    }

    static Class<?> load(final ClassLoader loader, final String name) {
        try {
            return Class.forName(name, true, Objects.requireNonNull(loader, "loader"));
        } catch (ClassNotFoundException exception) {
            throw new IllegalStateException("Missing optional integration class: " + name, exception);
        }
    }

    static boolean hasCompatibleConstructor(final Class<?> type, final Object... arguments) {
        return Arrays.stream(type.getConstructors())
                .anyMatch(candidate -> compatible(candidate.getParameterTypes(), arguments));
    }

    static Object construct(final Class<?> type, final Object... arguments) {
        final Constructor<?> constructor = Arrays.stream(type.getConstructors())
                .filter(candidate -> compatible(candidate.getParameterTypes(), arguments))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "No compatible constructor found on " + type.getName()));
        try {
            return constructor.newInstance(arguments);
        } catch (ReflectiveOperationException exception) {
            throw integrationFailure("construct " + type.getName(), exception);
        }
    }

    static boolean hasMethod(final Object target, final String name, final Object... arguments) {
        Objects.requireNonNull(target, "target");
        return findOptionalMethod(target.getClass(), name, false, arguments).isPresent();
    }

    static boolean hasStaticMethod(
            final Class<?> type,
            final String name,
            final Object... arguments) {
        return findOptionalMethod(type, name, true, arguments).isPresent();
    }

    static Object invoke(final Object target, final String name, final Object... arguments) {
        Objects.requireNonNull(target, "target");
        final Method method = findMethod(target.getClass(), name, false, arguments);
        return invokeMethod(method, target, arguments);
    }

    static Object invokeStatic(final Class<?> type, final String name, final Object... arguments) {
        final Method method = findMethod(type, name, true, arguments);
        return invokeMethod(method, null, arguments);
    }

    static boolean invokeIfPresent(
            final Object target,
            final String name,
            final Object... arguments) {
        Objects.requireNonNull(target, "target");
        final Optional<Method> method = findOptionalMethod(
                target.getClass(), name, false, arguments);
        if (method.isEmpty()) {
            return false;
        }
        invokeMethod(method.orElseThrow(), target, arguments);
        return true;
    }

    static boolean invokeStaticIfPresent(
            final Class<?> type,
            final String name,
            final Object... arguments) {
        final Optional<Method> method = findOptionalMethod(type, name, true, arguments);
        if (method.isEmpty()) {
            return false;
        }
        invokeMethod(method.orElseThrow(), null, arguments);
        return true;
    }

    static Optional<Object> asOptional(final Object value) {
        if (value == null) {
            return Optional.empty();
        }
        if (value instanceof Optional<?> optional) {
            return optional.map(item -> item);
        }
        return Optional.of(value);
    }

    private static Method findMethod(
            final Class<?> type,
            final String name,
            final boolean requireStatic,
            final Object[] arguments) {
        return findOptionalMethod(type, name, requireStatic, arguments)
                .orElseThrow(() -> new IllegalStateException(
                        "No compatible method " + name + " found on " + type.getName()));
    }

    private static Optional<Method> findOptionalMethod(
            final Class<?> type,
            final String name,
            final boolean requireStatic,
            final Object[] arguments) {
        return Arrays.stream(type.getMethods())
                .filter(method -> method.getName().equals(name))
                .filter(method -> !requireStatic || Modifier.isStatic(method.getModifiers()))
                .filter(method -> compatible(method.getParameterTypes(), arguments))
                .findFirst();
    }

    private static Object invokeMethod(
            final Method method,
            final Object target,
            final Object[] arguments) {
        try {
            return method.invoke(target, arguments);
        } catch (IllegalAccessException | InvocationTargetException exception) {
            throw integrationFailure(
                    "invoke " + method.getDeclaringClass().getName() + '#' + method.getName(),
                    exception);
        }
    }

    private static boolean compatible(final Class<?>[] parameters, final Object[] arguments) {
        if (parameters.length != arguments.length) {
            return false;
        }
        for (int index = 0; index < parameters.length; index++) {
            final Object argument = arguments[index];
            if (argument == null) {
                if (parameters[index].isPrimitive()) {
                    return false;
                }
                continue;
            }
            if (!boxed(parameters[index]).isAssignableFrom(argument.getClass())) {
                return false;
            }
        }
        return true;
    }

    private static Class<?> boxed(final Class<?> type) {
        if (!type.isPrimitive()) {
            return type;
        }
        if (type == boolean.class) {
            return Boolean.class;
        }
        if (type == byte.class) {
            return Byte.class;
        }
        if (type == short.class) {
            return Short.class;
        }
        if (type == int.class) {
            return Integer.class;
        }
        if (type == long.class) {
            return Long.class;
        }
        if (type == float.class) {
            return Float.class;
        }
        if (type == double.class) {
            return Double.class;
        }
        if (type == char.class) {
            return Character.class;
        }
        return type;
    }

    private static IllegalStateException integrationFailure(
            final String action,
            final ReflectiveOperationException exception) {
        final Throwable cause = exception instanceof InvocationTargetException invocation
                && invocation.getCause() != null
                ? invocation.getCause()
                : exception;
        return new IllegalStateException("Optional hologram integration failed to " + action, cause);
    }
}
