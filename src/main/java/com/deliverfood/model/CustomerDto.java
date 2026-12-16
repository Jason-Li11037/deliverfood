package com.deliverfood.model;

import com.deliverfood.entity.CustomerEntity;

// the signed-in user as the client sees it: no password hash
public record CustomerDto(
        String email,
        String firstName,
        String lastName
) {
    public CustomerDto(CustomerEntity entity) {
        this(entity.email(), entity.firstName(), entity.lastName());
    }
}
