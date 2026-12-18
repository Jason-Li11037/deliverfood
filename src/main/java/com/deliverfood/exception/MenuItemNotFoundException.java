package com.deliverfood.exception;

public class MenuItemNotFoundException extends RuntimeException {

    public MenuItemNotFoundException(long menuItemId) {
        super("Menu item " + menuItemId + " does not exist");
    }
}
