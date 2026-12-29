package com.github.appreciated.vortex_crud.demo.shopping;

public enum OrderStatus {
    PLACED, READY, PICKED_UP, CANCELLED;

    boolean cancellable() {
        return this == PLACED || this == READY;
    }
}
