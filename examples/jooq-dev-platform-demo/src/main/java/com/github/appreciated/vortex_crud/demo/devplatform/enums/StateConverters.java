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

    private static <E extends Enum<E>> E read(Class<E> type, String value) {
        if (value == null) return null;
        try {
            return Enum.valueOf(type, value.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException unknown) {
            return null;
        }
    }
}
