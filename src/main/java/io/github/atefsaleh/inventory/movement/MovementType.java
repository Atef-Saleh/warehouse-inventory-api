package io.github.atefsaleh.inventory.movement;

/** Stored as text; keep in sync with ck_stock_movements_type in V4. */
public enum MovementType {
    /** Goods received: stock goes up. */
    IN,
    /** Goods shipped or used: stock goes down, never below zero. */
    OUT
}
