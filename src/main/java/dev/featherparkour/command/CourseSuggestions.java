package dev.featherparkour.command;

import com.mojang.brigadier.suggestion.SuggestionProvider;
import dev.featherparkour.course.CourseManager;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/** Supplies cached course names and fixed enum values without database access. */
public final class CourseSuggestions {
    private final CourseManager courses;

    public CourseSuggestions(final CourseManager courses) {
        this.courses = Objects.requireNonNull(courses, "courses");
    }

    /** Suggests currently cached course names. */
    public SuggestionProvider<CommandSourceStack> courseNames() {
        return (context, builder) -> {
            final String remaining = builder.getRemainingLowerCase();
            for (final String course : this.courses.courseNames()) {
                final String suggestion = escapeIfRequired(course);
                if (course.toLowerCase(Locale.ROOT).startsWith(unquote(remaining))
                        || suggestion.toLowerCase(Locale.ROOT).startsWith(remaining)) {
                    builder.suggest(suggestion);
                }
            }
            return builder.buildFuture();
        };
    }

    /** Suggests one of the supplied fixed values. */
    public static SuggestionProvider<CommandSourceStack> values(final List<String> values) {
        final List<String> copy = List.copyOf(values);
        return (context, builder) -> {
            final String remaining = builder.getRemainingLowerCase();
            for (final String value : copy) {
                if (value.toLowerCase(Locale.ROOT).startsWith(remaining)) {
                    builder.suggest(value);
                }
            }
            return builder.buildFuture();
        };
    }

    private static String escapeIfRequired(final String value) {
        if (value.chars().allMatch(character ->
                !Character.isWhitespace(character)
                        && character != '"'
                        && character != '\\')) {
            return value;
        }
        return '"' + value.replace("\\", "\\\\").replace("\"", "\\\"") + '"';
    }

    private static String unquote(final String value) {
        return value.startsWith("\"") ? value.substring(1) : value;
    }
}
