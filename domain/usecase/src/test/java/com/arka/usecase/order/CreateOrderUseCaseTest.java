package com.arka.usecase.order;

import com.arka.entities.information.Contact;
import com.arka.entities.product.Product;
import com.arka.entities.product.ProductCategory;
import com.arka.exceptions.InsufficientStockException;
import com.arka.exceptions.NotFoundException;
import com.arka.inventory.service.WarehouseInventoryService;
import com.arka.order.CreateOrderUseCase;
import com.arka.order.dto.CreateOrderIn;
import com.arka.enums.OrderType;
import com.arka.order.gateway.OrderGateway;
import com.arka.party.service.ContactService;
import com.arka.product.gateway.ProductGateway;
import com.arka.product.service.ProductService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CreateOrderUseCaseTest {

    @Mock
    private OrderGateway orderGateway;

    @Mock
    private ContactService contactService;

    @Mock
    private ProductGateway productGateway;

    @Mock
    private WarehouseInventoryService inventoryService;

    @InjectMocks
    private CreateOrderUseCase useCase;

    private Contact contact;

    private final String OWNER_EMAIL = "jhon.conor@example.com";

    @BeforeEach
    void setUp() {
        contact = new Contact(
                1L,
                "Jhon",
                "Conor",
                "Test Position",
                null,
                OWNER_EMAIL,
                new ArrayList<>(),
                new ArrayList<>(),
                true);
    }

    private Product buildProduct(long id, BigDecimal basePrice) {
        return new Product(
                id,
                "PT-00" + id,
                "test product-" + id,
                null,
                basePrice,
                new HashMap<>(),
                ProductCategory.create("Test category"),
                true
        );
    }

    // --- input validation ---

    @Test
    void shouldThrowWhenInputIsNull() {
        assertThrows(IllegalArgumentException.class,
                () -> useCase.execute(null, null));
    }

    @Test
    void shouldCreateOrderWithInputItems() {
        //Arrange

        Long itemProductId = 1L;
        int itemQuantity = 10;

        Product product = buildProduct(1L, BigDecimal.valueOf(10.00));

        CreateOrderIn input = new CreateOrderIn(
                null,
                OrderType.SALES,
                List.of(new CreateOrderIn.Item(itemProductId, itemQuantity)));

        when(contactService.findByEmail(OWNER_EMAIL)).thenReturn(contact);
        when(productGateway.existsById(1L)).thenReturn(true);
        doNothing().when(inventoryService)
                .validateGeneralStockAvailability(itemProductId, itemQuantity);
        when(productGateway.findById(1L)).thenReturn(Optional.of(product));
        when(orderGateway.save(any()))
                .thenAnswer(i -> i.getArgument(0));

        //Act
        useCase.execute(input, OWNER_EMAIL);

        //Assert
        verify(orderGateway).save(argThat(order ->
                order.getItems().size() == 1 &&
                        order.getItems().getFirst().getQuantity() == 10));
    }

    @Test
    void shouldAlwaysCallGatewaySave() {

        //Arrange
        Long itemProductId = 1L;
        int itemQuantity = 10;

        Product product = buildProduct(itemProductId, BigDecimal.valueOf(10.00));

        CreateOrderIn input = new CreateOrderIn(
                null,
                OrderType.SALES,
                List.of(new CreateOrderIn.Item(itemProductId, itemQuantity)));

        when(contactService.findByEmail(OWNER_EMAIL)).thenReturn(contact);
        when(productGateway.existsById(1L)).thenReturn(true);
        doNothing().when(inventoryService)
                .validateGeneralStockAvailability(itemProductId, itemQuantity);
        when(productGateway.findById(1L)).thenReturn(Optional.of(product));
        when(orderGateway.save(any()))
                .thenAnswer(i -> i.getArgument(0));

        //Act
        useCase.execute(input, OWNER_EMAIL);

        //Assert
        verify(orderGateway).save(any());

    }

    @Test
    void shouldThrowWhenItemQuantityExceedsAvailableStock() {

        // Arrange
        Long itemProductId = 1L;
        int itemQuantity = 10;

        CreateOrderIn input = new CreateOrderIn(
                null,
                OrderType.SALES,
                List.of(new CreateOrderIn.Item(itemProductId, itemQuantity)));

        when(contactService.findByEmail(OWNER_EMAIL)).thenReturn(contact);
        when(productGateway.existsById(itemProductId)).thenReturn(true);
        doThrow(new InsufficientStockException("Insufficient stock for product 1"))
                .when(inventoryService)
                .validateGeneralStockAvailability(itemProductId, itemQuantity);

        // Act + Assert
        assertThrows(InsufficientStockException.class,
                () -> useCase.execute(input, OWNER_EMAIL));

        // Nothing is loaded or persisted after the stock check fails
        verify(productGateway, never()).findById(any());
        verify(orderGateway, never()).save(any());
    }

    @Test
    void shouldThrowWhenProductDoesNotExist() {

        CreateOrderIn input = new CreateOrderIn(
                null,
                OrderType.SALES,
                List.of(new CreateOrderIn.Item(1L, 10)));

        when(contactService.findByEmail(OWNER_EMAIL)).thenReturn(contact);
        when(productGateway.existsById(1L)).thenReturn(false);

        assertThrows(NotFoundException.class,
                () -> useCase.execute(input, OWNER_EMAIL));

        // The stock is never checked for a product that doesn't exist
        verifyNoInteractions(inventoryService);
        verify(orderGateway, never()).save(any());
    }

    @Test
    void shouldThrowWhenContactDoesNotExists(){

        String nonExistentEmail = "non-existent@mail.com";

        CreateOrderIn input = new CreateOrderIn(
                null,
                OrderType.SALES,
                List.of(new CreateOrderIn.Item(1L, 10)));

        doThrow(new NotFoundException("Contact not found"))
                .when(contactService)
                .findByEmail(nonExistentEmail);

        assertThrows(NotFoundException.class,
                () -> useCase.execute(input, nonExistentEmail));

        verify(productGateway, never()).existsById(any());
        verifyNoInteractions(inventoryService);
        verify(productGateway, never()).findById(any());
        verify(orderGateway, never()).save(any());

    }
}
