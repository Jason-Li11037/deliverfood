package com.deliverfood.controller;

import com.deliverfood.model.CustomerDto;
import com.deliverfood.model.RegisterBody;
import com.deliverfood.service.CustomerService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.User;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class CustomerController {

    private final CustomerService customerService;

    public CustomerController(CustomerService customerService) {
        this.customerService = customerService;
    }

    // lets the client find out after a page reload whether its session cookie is still valid
    @GetMapping("/me")
    public CustomerDto me(@AuthenticationPrincipal User user) {
        return new CustomerDto(customerService.getCustomerByEmail(user.getUsername()));
    }

    @PostMapping("/signup")
    @ResponseStatus(value = HttpStatus.CREATED)
    public void signUp(@RequestBody RegisterBody body) {
        if (!StringUtils.hasText(body.email()) || !StringUtils.hasText(body.password())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "email and password are required");
        }
        customerService.signUp(body.email(), body.password(), body.firstName(), body.lastName());
    }
}
