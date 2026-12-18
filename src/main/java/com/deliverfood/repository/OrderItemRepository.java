package com.deliverfood.repository;

import java.math.BigDecimal;
import com.deliverfood.entity.OrderItemEntity;
import org.springframework.data.jdbc.repository.query.Modifying;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;

import java.util.List;

public interface OrderItemRepository extends ListCrudRepository<OrderItemEntity, Long> {

    List<OrderItemEntity> getAllByCartId(Long cartId);

    // inserts the dish, or adds one to its quantity when the cart already has it, in a single statement
    @Modifying
    @Query("""
            INSERT INTO order_items (menu_item_id, cart_id, price, quantity)
            VALUES (:menuItemId, :cartId, :price, 1)
            ON CONFLICT (cart_id, menu_item_id)
            DO UPDATE SET quantity = order_items.quantity + 1, price = EXCLUDED.price
            """)
    void addOne(Long cartId, Long menuItemId, BigDecimal price);

    @Modifying
    @Query("DELETE FROM order_items WHERE cart_id = :cartId")
    void deleteByCartId(Long cartId);
}
