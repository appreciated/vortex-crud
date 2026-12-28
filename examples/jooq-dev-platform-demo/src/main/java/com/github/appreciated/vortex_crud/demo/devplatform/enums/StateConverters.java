package com.github.appreciated.vortex_crud.demo.devplatform.enums;

import org.jooq.impl.AbstractConverter;

import java.util.Locale;

public final class StateConverters {
    private StateConverters() {}

    public static final class Issues extends AbstractConverter<String, IssueState> {
        public Issues() { super(String.class, IssueState.class); }

        @Override public IssueState from(String value) { return read(IssueState.class, value); }

        @Override public String to(IssueState state) { return state == null ? null : state.getValue(); }
    }

    public static final class PullRequests extends AbstractConverter<String, PullRequestState> {
        public PullRequests() { super(String.class, PullRequestState.class); }

        @Override public PullRequestState from(String value) { return read(PullRequestState.class, value); }

        @Override public String to(PullRequestState state) { return state == null ? null : state.getValue(); }
    }

    public static final class Visibilities extends AbstractConverter<String, RepositoryVisibility> {
        public Visibilities() { super(String.class, RepositoryVisibility.class); }

        @Override public RepositoryVisibility from(String value) { return read(RepositoryVisibility.class, value); }

        @Override public String to(RepositoryVisibility value) { return value == null ? null : value.getValue(); }
    }

    public static final class Priorities extends AbstractConverter<String, Priority> {
        public Priorities() { super(String.class, Priority.class); }

        @Override public Priority from(String value) { return read(Priority.class, value); }

        @Override public String to(Priority value) { return value == null ? null : value.getValue(); }
    }

    private static <E extends Enum<E>> E read(Class<E> type, String value) {
        if (value == null) return null;
        try {
            return Enum.valueOf(type, value.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException unknown) {
            return null;
        }
    }
}
