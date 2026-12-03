package com.arka.order;

import com.arka.entities.information.Contact;
import com.arka.entities.order.Order;
import com.arka.entities.order.OrderItem;
import com.arka.entities.product.Product;
import com.arka.exceptions.NotFoundException;
import com.arka.inventory.service.WarehouseInventoryService;
import com.arka.order.dto.CreateOrderIn;
import com.arka.order.dto.CreateOrderOut;
import com.arka.order.gateway.OrderGateway;
import com.arka.order.mapper.OrderMapper;
import com.arka.party.service.ContactService;
import com.arka.product.gateway.ProductGateway;
import com.arka.product.service.ProductService;
import com.arka.report.service.StockDataService;
import com.arka.util.NullValidator;
import lombok.RequiredArgsConstructor;
import org.mapstruct.factory.Mappers;

import java.util.*;

@RequiredArgsConstructor
public class CreateOrderUseCase {

    private final OrderGateway orderGateway;
    private final ProductGateway productGateway;

    private final OrderMapper orderMapper =
            Mappers.getMapper(OrderMapper.class);

    private final ContactService contactService;

    private final WarehouseInventoryService inventoryService;

    public CreateOrderOut execute(CreateOrderIn input, String email) {

        NullValidator.validate(input, "input");

        Order newOrder = this.buildOrder(input, email);

        return orderMapper.toCreateOut(orderGateway.save(newOrder));

    }

    private Order buildOrder(CreateOrderIn input, String contactEmail) {

        Contact existingContact =
                contactService.findByEmail(contactEmail);

        Order order = Order.create(
                input.notes(),
                input.type(),
                existingContact
        );

        addItemsToOrder(order, input.items());

        return order;
    }

    private void addItemsToOrder(Order order, List<CreateOrderIn.Item> inputItems) {

        validateItems(inputItems);

        for (CreateOrderIn.Item item : inputItems) {

            productGateway.findById(item.productId())
                    .ifPresent(product -> {
                        order.addItem(OrderItem.create(product, item.quantity()));
                    });
        }
    }

    private void validateItems(List<CreateOrderIn.Item> inputItems) {

        for (CreateOrderIn.Item item : inputItems) {

            if (!productGateway.existsById(item.productId())) {
                throw new NotFoundException(String.format(
                        "Product with id %d not found", item.productId()));
            }

            inventoryService.validateGeneralStockAvailability(
                    item.productId(), item.quantity());
        }
    }
}
