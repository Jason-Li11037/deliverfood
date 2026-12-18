package com.deliverfood.service;

import java.math.BigDecimal;
import com.deliverfood.entity.CartEntity;
import com.deliverfood.entity.MenuItemEntity;
import com.deliverfood.entity.OrderItemEntity;
import com.deliverfood.exception.MenuItemNotFoundException;
import com.deliverfood.model.CartDto;
import com.deliverfood.model.OrderItemDto;
import com.deliverfood.repository.CartRepository;
import com.deliverfood.repository.MenuItemRepository;
import com.deliverfood.repository.OrderItemRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class CartService {

    private final CartRepository cartRepository;
    private final MenuItemRepository menuItemRepository;
    private final OrderItemRepository orderItemRepository;

    public CartService(
            CartRepository cartRepository,
            MenuItemRepository menuItemRepository,
            OrderItemRepository orderItemRepository) {
        this.cartRepository = cartRepository;
        this.menuItemRepository = menuItemRepository;
        this.orderItemRepository = orderItemRepository;
    }

    @Transactional
    public void addMenuItemToCart(long customerId, long menuItemId) {
        CartEntity cart = cartRepository.getByCustomerId(customerId);
        MenuItemEntity menuItem = menuItemRepository.findById(menuItemId)
                .orElseThrow(() -> new MenuItemNotFoundException(menuItemId));
        // Every method that changes a cart updates the carts row first. That takes the row lock,
        // so two changes to the same cart run one after the other.
        cartRepository.addToTotalPrice(cart.id(), menuItem.price());
        orderItemRepository.addOne(cart.id(), menuItem.id(), menuItem.price());
    }

    public CartDto getCart(Long customerId) {
        CartEntity cart = cartRepository.getByCustomerId(customerId);
        List<OrderItemEntity> orderItems = orderItemRepository.getAllByCartId(cart.id());
        List<OrderItemDto> orderItemDtos = getOrderItemDtos(orderItems);
        return new CartDto(cart, orderItemDtos);
    }

    @Transactional
    public void clearCart(Long customerId) {
        CartEntity cartEntity = cartRepository.getByCustomerId(customerId);
        cartRepository.updateTotalPrice(cartEntity.id(), BigDecimal.ZERO); // first, to take the row lock
        orderItemRepository.deleteByCartId(cartEntity.id());
    }

    // one query for every dish in the cart instead of one per order item
    private List<OrderItemDto> getOrderItemDtos(List<OrderItemEntity> orderItems) {
        List<Long> menuItemIds = orderItems.stream().map(OrderItemEntity::menuItemId).toList();
        Map<Long, MenuItemEntity> menuItems = menuItemRepository.findAllById(menuItemIds).stream()
                .collect(Collectors.toMap(MenuItemEntity::id, Function.identity()));
        List<OrderItemDto> orderItemDtos = new ArrayList<>();
        for (OrderItemEntity orderItem : orderItems) {
            orderItemDtos.add(new OrderItemDto(orderItem, menuItems.get(orderItem.menuItemId())));
        }
        return orderItemDtos;
    }
}
