package com.github.appreciated.vortex_forge.core.config.model;

/** Runs in the transaction of a change, so an exception undoes the change as well. */
@FunctionalInterface
public interface RecordChangeHook<ModelClass> {

    void execute(RecordChange<ModelClass> change);
}
