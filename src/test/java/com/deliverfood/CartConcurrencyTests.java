package com.deliverfood;

import com.deliverfood.entity.CartEntity;
import com.deliverfood.entity.OrderItemEntity;
import com.deliverfood.repository.CartRepository;
import com.deliverfood.repository.OrderItemRepository;
import com.deliverfood.service.CartService;
import com.deliverfood.service.CustomerService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.assertEquals;

// runs against a real database: a mocked repository cannot show a race between two transactions
@SpringBootTest
@ActiveProfiles("dev")
class CartConcurrencyTests {

    private static final int THREADS = 20;

    @Autowired
    private CartService cartService;

    @Autowired
    private CustomerService customerService;

    @Autowired
    private CartRepository cartRepository;

    @Autowired
    private OrderItemRepository orderItemRepository;

    private long customerId;

    @BeforeEach
    void createCustomer() {
        String email = UUID.randomUUID() + "@example.com";
        customerService.signUp(email, "pass1234", "Test", "User");
        customerId = customerService.getCustomerByEmail(email).id();
    }

    @Test
    void addMenuItemToCart_whenCalledConcurrently_shouldCountEveryAdd() throws Exception {
        runTogether(i -> cartService.addMenuItemToCart(customerId, 1L));

        CartEntity cart = cartRepository.getByCustomerId(customerId);
        List<OrderItemEntity> items = orderItemRepository.getAllByCartId(cart.id());
        assertEquals(1, items.size());
        assertEquals(THREADS, items.get(0).quantity());
        assertAmountEquals(items.get(0).price().multiply(BigDecimal.valueOf(THREADS)), cart.totalPrice());
    }

    @RepeatedTest(5)
    void totalPrice_whenAddsRaceWithCheckout_shouldStillMatchTheItems() throws Exception {
        runTogether(i -> {
            if (i % 4 == 0) {
                cartService.clearCart(customerId);
            } else {
                cartService.addMenuItemToCart(customerId, 1L);
            }
        });

        CartEntity cart = cartRepository.getByCustomerId(customerId);
        BigDecimal expected = orderItemRepository.getAllByCartId(cart.id()).stream()
                .map(item -> item.price().multiply(BigDecimal.valueOf(item.quantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        assertAmountEquals(expected, cart.totalPrice());
    }

    // compareTo ignores the scale, so 0 and 0.00 are the same amount
    private void assertAmountEquals(BigDecimal expected, BigDecimal actual) {
        assertEquals(0, expected.compareTo(actual), () -> "expected " + expected + " but was " + actual);
    }

    private interface Action {
        void run(int index);
    }

    // starts all threads at the same moment and rethrows the first failure
    private void runTogether(Action action) throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        try (ExecutorService pool = Executors.newFixedThreadPool(THREADS)) {
            List<Future<?>> results = new ArrayList<>();
            for (int i = 0; i < THREADS; i++) {
                int index = i;
                results.add(pool.submit(() -> {
                    start.await();
                    action.run(index);
                    return null;
                }));
            }
            start.countDown();
            for (Future<?> result : results) {
                result.get();
            }
        }
    }
}
