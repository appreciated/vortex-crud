package com.github.appreciated.vortex_crud.core.workflow;

import com.github.appreciated.vortex_crud.core.entity.data_store.HookValidationException;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BiPredicate;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/** An immutable, ordered definition of state transitions shared by views and services. */
public final class StateWorkflow<S, C> {
    public record Transition<S, C>(S from, S to, C context) {}

    private record Rule<S, C>(BiPredicate<S, S> matches, List<Consumer<Transition<S, C>>> checks,
                              List<Consumer<Transition<S, C>>> actions) {}

    private final List<Rule<S, C>> rules;

    private StateWorkflow(List<Rule<S, C>> rules) {
        this.rules = List.copyOf(rules);
    }

    public static <S, C> Builder<S, C> builder() {
        return new Builder<>();
    }

    /** Preview the available edges. Subject-specific checks run at write time. */
    public boolean isTransitionAllowed(S from, S to) {
        return Objects.equals(from, to) || ruleFor(from, to).isPresent();
    }

    /**
     * Runs the matched rule's checks, attempts the guarded write, then runs its actions.
     * Enclose the operation in a transaction when its write and actions must commit together.
     * Saving a record without changing its state runs only the write.
     */
    public boolean apply(S from, S to, C context, BooleanSupplier write) {
        if (Objects.equals(from, to)) {
            return write.getAsBoolean();
        }
        Rule<S, C> rule = ruleFor(from, to).orElseThrow(() ->
                HookValidationException.of("Transition from " + from + " to " + to + " is not allowed."));
        var transition = new Transition<>(from, to, context);
        rule.checks().forEach(check -> check.accept(transition));
        if (!write.getAsBoolean()) {
            return false;
        }
        rule.actions().forEach(action -> action.accept(transition));
        return true;
    }

    private Optional<Rule<S, C>> ruleFor(S from, S to) {
        return rules.stream().filter(rule -> rule.matches().test(from, to)).findFirst();
    }

    public static final class Builder<S, C> {
        private final List<Rule<S, C>> rules = new ArrayList<>();

        public Builder<S, C> transition(S from, S to) {
            return transition(from, to, rule -> {});
        }

        public Builder<S, C> transition(S from, S to, Consumer<TransitionBuilder<S, C>> configure) {
            return transitionsWhen((source, target) -> Objects.equals(from, source) && Objects.equals(to, target), configure);
        }

        /** Declare a group of edges or resolve their availability from stored definitions. */
        public Builder<S, C> transitionsWhen(BiPredicate<S, S> matches, Consumer<TransitionBuilder<S, C>> configure) {
            var rule = new TransitionBuilder<S, C>();
            configure.accept(rule);
            rules.add(new Rule<>(Objects.requireNonNull(matches), List.copyOf(rule.checks), List.copyOf(rule.actions)));
            return this;
        }

        public StateWorkflow<S, C> build() {
            return new StateWorkflow<>(rules);
        }
    }

    public static final class TransitionBuilder<S, C> {
        private final List<Consumer<Transition<S, C>>> checks = new ArrayList<>();
        private final List<Consumer<Transition<S, C>>> actions = new ArrayList<>();

        /** Reject by throwing a validation exception before the write. */
        public TransitionBuilder<S, C> check(Consumer<Transition<S, C>> check) {
            checks.add(Objects.requireNonNull(check));
            return this;
        }

        public TransitionBuilder<S, C> action(Consumer<Transition<S, C>> action) {
            actions.add(Objects.requireNonNull(action));
            return this;
        }
    }
}
