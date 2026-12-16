package com.deliverfood.repository;

import java.math.BigDecimal;
import com.deliverfood.entity.CartEntity;
import org.springframework.data.jdbc.repository.query.Modifying;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;

public interface CartRepository extends ListCrudRepository<CartEntity, Long> {

    CartEntity getByCustomerId(Long customerId);

    @Modifying
    @Query("UPDATE carts SET total_price = :totalPrice WHERE id = :cartId")
    void updateTotalPrice(Long cartId, BigDecimal totalPrice);

    // the addition happens inside the database, so concurrent adds cannot overwrite each other;
    // the statement also locks the cart row until the transaction ends
    @Modifying
    @Query("UPDATE carts SET total_price = total_price + :amount WHERE id = :cartId")
    void addToTotalPrice(Long cartId, BigDecimal amount);
}
