package com.deliverfood;

import com.deliverfood.entity.CartEntity;
import com.deliverfood.entity.MenuItemEntity;
import com.deliverfood.entity.OrderItemEntity;
import com.deliverfood.model.CartDto;
import com.deliverfood.repository.CartRepository;
import com.deliverfood.repository.MenuItemRepository;
import com.deliverfood.repository.OrderItemRepository;
import com.deliverfood.service.CartService;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.Set;

@ExtendWith(MockitoExtension.class)
public class CartServiceTests {

    @Mock
    private CartRepository cartRepository;

    @Mock
    private MenuItemRepository menuItemRepository;

    @Mock
    private OrderItemRepository orderItemRepository;

    private CartService cartService;

    @BeforeEach
    void setup() {
        cartService = new CartService(cartRepository, menuItemRepository, orderItemRepository);
    }

    @Test
    void addMenuItemToCart_shouldLockTheCartBeforeChangingItsItems() {
        // Mock data
        long customerId = 1L;
        long menuItemId = 2L;
        long cartId = 3L;
        CartEntity cartEntity = new CartEntity(cartId, customerId, new BigDecimal("0.0"));
        MenuItemEntity menuItem = new MenuItemEntity(menuItemId, 1L, "Name", "", new BigDecimal("10.0"), "");

        // Mock repository method calls
        Mockito.when(cartRepository.getByCustomerId(customerId)).thenReturn(cartEntity);
        Mockito.when(menuItemRepository.findById(menuItemId)).thenReturn(Optional.of(menuItem));

        // Perform the method under test
        cartService.addMenuItemToCart(customerId, menuItemId);

        // Verify the repository method calls, in order
        InOrder inOrder = Mockito.inOrder(cartRepository, orderItemRepository);
        inOrder.verify(cartRepository).addToTotalPrice(cartId, new BigDecimal("10.0"));
        inOrder.verify(orderItemRepository).addOne(cartId, menuItemId, new BigDecimal("10.0"));
    }

    @Test
    void getCart_shouldReturnCartDto() {
        // Mock data
        long customerId = 1L;
        long cartId = 3L;
        CartEntity cartEntity = new CartEntity(cartId, customerId, new BigDecimal("21.0"));
        List<OrderItemEntity> orderItems = List.of(
                new OrderItemEntity(1L, 1L, cartId, new BigDecimal("10.0"), 1),
                new OrderItemEntity(2L, 2L, cartId, new BigDecimal("10.0"), 2)
        );
        List<MenuItemEntity> menuItems = List.of(
                new MenuItemEntity(1L, 1L, "Name1", "", new BigDecimal("1.0"), ""),
                new MenuItemEntity(2L, 1L, "Name2", "", new BigDecimal("10.0"), "")
        );

        // Mock repository method calls
        Mockito.when(cartRepository.getByCustomerId(customerId)).thenReturn(cartEntity);
        Mockito.when(orderItemRepository.getAllByCartId(cartEntity.id())).thenReturn(orderItems);
        Mockito.when(menuItemRepository.findAllById(List.of(1L, 2L))).thenReturn(menuItems);

        // Perform the method under test
        CartDto cartDto = cartService.getCart(customerId);

        // Verify the expected CartDto properties
        Assertions.assertEquals(cartId, cartDto.id());
        Assertions.assertEquals(cartEntity.totalPrice(), cartDto.totalPrice());
        Assertions.assertEquals(orderItems.size(), cartDto.orderItems().size());
        // one query for all the dishes, not one per order item
        Mockito.verify(menuItemRepository, Mockito.never()).findById(Mockito.anyLong());
    }

    @Test
    void clearCart_shouldRemoveAllItemsAndResetTotalPrice() {
        // Mock data
        long customerId = 1L;
        long cartId = 2L;
        CartEntity cartEntity = new CartEntity(cartId, customerId, new BigDecimal("21.0"));

        // Mock repository method calls
        Mockito.when(cartRepository.getByCustomerId(customerId)).thenReturn(cartEntity);

        // Perform the method under test
        cartService.clearCart(customerId);

        // Verify the repository method calls, in order
        InOrder inOrder = Mockito.inOrder(cartRepository, orderItemRepository);
        inOrder.verify(cartRepository).updateTotalPrice(cartId, BigDecimal.ZERO);
        inOrder.verify(orderItemRepository).deleteByCartId(cartId);
    }
}
