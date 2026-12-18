package com.acme.testing;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * Kit de Supervivencia JUnit 5 + Mockito (Spring Boot 3 / Java 17+).
 *
 * <p>Cómo usar este archivo en el examen:
 * <ol>
 *   <li>Copia los bloques que necesites a tu clase {@code *Test.java} en {@code src/test/java/...}.</li>
 *   <li>Si quieres compilar este archivo tal cual, renómbralo a {@code JunitPatternsTest.java}.</li>
 *   <li>Las clases de soporte al final permiten que compile de forma autónoma sin dependencias extra
 *       aparte de {@code spring-boot-starter-test} (JUnit Jupiter + Mockito).</li>
 * </ol>
 *
 * <p>Nota importante: {@code @ExtendWith(MockitoExtension.class)} activa <em>strict stubbing</em>.
 * Crea tus datos de prueba en {@code @BeforeEach}, pero define cada {@code when(...).thenReturn(...)}
 * únicamente en los tests que realmente lo invocan para evitar {@code UnnecessaryStubbingException}.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("OrderPricingService — Plantilla completa JUnit 5 + Mockito")
class JunitPatternsTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private DiscountGateway discountGateway;

    @InjectMocks
    private OrderPricingService service;

    private OrderLine laptopLine;
    private OrderLine mouseLine;

    @BeforeEach
    void setUp() {
        laptopLine = new OrderLine("SKU-LAPTOP", new BigDecimal("100.00"), 2);
        mouseLine = new OrderLine("SKU-MOUSE", new BigDecimal("25.00"), 1);
    }

    // =========================================================================
    // 1. CASOS POSITIVOS, assertAll Y VERIFICACIÓN DE INTERACCIONES MOCKITO
    // =========================================================================

    @Nested
    @DisplayName("1. Creación y cálculo exitoso de pedidos (Happy Path)")
    class CreateOrderHappyPathTests {

        /*
         * ENUNCIADO:
         * Compruebe que `createAndSaveOrder` calcula correctamente el subtotal, aplica el descuento
         * devuelto por `DiscountGateway`, persiste el pedido mediante `OrderRepository.save(...)`
         * y devuelve el pedido guardado con todos sus campos coherentes (agrupando las aserciones
         * con `assertAll` para informar todos los fallos a la vez).
         */
        @Test
        @DisplayName("Debe calcular total con descuento VIP, persistir el pedido y verificar mocks")
        void shouldCreateOrderWithDiscountAndPersist() {
            // Arrange
            List<OrderLine> lines = List.of(laptopLine, mouseLine); // 200 + 25 = 225.00
            when(discountGateway.findExtraDiscountRate("VIP-10")).thenReturn(new BigDecimal("0.10"));
            when(orderRepository.save(any(Order.class))).thenAnswer(invocation -> {
                Order toSave = invocation.getArgument(0);
                return new Order(42L, toSave.customerCode(), toSave.tier(), toSave.subtotal(), toSave.finalTotal(), true);
            });

            // Act
            Order saved = service.createAndSaveOrder("CUST-01", CustomerTier.GOLD, lines, "VIP-10");

            // Assert (assertAll evalúa todas las comprobaciones aunque una falle)
            assertAll("Estado completo del pedido guardado",
                    () -> assertNotNull(saved, "El pedido guardado no debe ser nulo"),
                    () -> assertEquals(42L, saved.id()),
                    () -> assertEquals("CUST-01", saved.customerCode()),
                    () -> assertEquals(new BigDecimal("225.00"), saved.subtotal()),
                    // GOLD (10% por tier >= 100 EUR) + 10% cupón = 20% total -> 225.00 * 0.80 = 180.00
                    () -> assertEquals(new BigDecimal("180.00"), saved.finalTotal()),
                    () -> assertTrue(saved.confirmed(), "El pedido persistido debe quedar confirmado"));

            // Verify + ArgumentCaptor: inspeccionamos el argumento exacto pasado al repositorio
            ArgumentCaptor<Order> orderCaptor = ArgumentCaptor.forClass(Order.class);
            verify(discountGateway, times(1)).findExtraDiscountRate("VIP-10");
            verify(orderRepository, times(1)).save(orderCaptor.capture());
            verifyNoMoreInteractions(discountGateway, orderRepository);

            Order captured = orderCaptor.getValue();
            assertAll("Argumento enviado a orderRepository.save()",
                    () -> assertEquals("CUST-01", captured.customerCode()),
                    () -> assertEquals(new BigDecimal("180.00"), captured.finalTotal()));
        }

        /*
         * ENUNCIADO:
         * Compruebe que si no se proporciona código promocional (`couponCode` es null o vacío),
         * el servicio NO invoca a `DiscountGateway` y aplica únicamente el descuento por nivel
         * de cliente y rango de importe.
         */
        @Test
        @DisplayName("Debe omitir DiscountGateway cuando no se envía cupón")
        void shouldSkipDiscountGatewayWhenNoCouponProvided() {
            // Arrange
            when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

            // Act
            Order result = service.createAndSaveOrder("CUST-02", CustomerTier.STANDARD, List.of(mouseLine), null);

            // Assert
            assertAll(
                    () -> assertEquals(new BigDecimal("25.00"), result.subtotal()),
                    () -> assertEquals(new BigDecimal("25.00"), result.finalTotal()),
                    () -> assertFalse(result.finalTotal().compareTo(result.subtotal()) < 0));

            verifyNoInteractions(discountGateway);
            verify(orderRepository).save(any(Order.class));
        }
    }

    // =========================================================================
    // 2. CASOS NEGATIVOS Y EXCEPCIONES (assertThrows + verify never)
    // =========================================================================

    @Nested
    @DisplayName("2. Casos negativos, validaciones y excepciones")
    class NegativeCasesTests {

        /*
         * ENUNCIADO:
         * Compruebe que intentar buscar un pedido inexistente mediante `getOrderOrThrow(id)`
         * lanza `OrderNotFoundException` con el identificador en el mensaje de error y consulta
         * exactamente una vez a `OrderRepository.findById(id)`.
         */
        @Test
        @DisplayName("Debe lanzar OrderNotFoundException cuando el pedido no existe")
        void shouldThrowWhenOrderDoesNotExist() {
            // Arrange
            when(orderRepository.findById(999L)).thenReturn(Optional.empty());

            // Act & Assert
            OrderNotFoundException ex = assertThrows(
                    OrderNotFoundException.class,
                    () -> service.getOrderOrThrow(999L));

            assertTrue(ex.getMessage().contains("999"));
            verify(orderRepository, times(1)).findById(999L);
            verifyNoMoreInteractions(orderRepository);
        }

        /*
         * ENUNCIADO:
         * Compruebe que si `DiscountGateway` falla lanzando `IllegalStateException` (por ejemplo,
         * cupón caducado), el error se propaga y NUNCA se persiste el pedido en `OrderRepository`.
         */
        @Test
        @DisplayName("Debe propagar error del gateway y no invocar save() si falla el cupón")
        void shouldNotPersistWhenDiscountGatewayFails() {
            // Arrange
            when(discountGateway.findExtraDiscountRate("EXPIRED"))
                    .thenThrow(new IllegalStateException("Coupon expired"));

            // Act & Assert
            IllegalStateException ex = assertThrows(
                    IllegalStateException.class,
                    () -> service.createAndSaveOrder("CUST-03", CustomerTier.STANDARD, List.of(laptopLine), "EXPIRED"));

            assertEquals("Coupon expired", ex.getMessage());
            verify(orderRepository, never()).save(any(Order.class));
        }

        /*
         * ENUNCIADO:
         * Compruebe que un código de cliente nulo, vacío o solo con espacios es rechazado con
         * `IllegalArgumentException` antes de tocar ningún colaborador externo.
         */
        @ParameterizedTest(name = "customerCode=''{0}'' debe lanzar IllegalArgumentException")
        @NullAndEmptySource
        @ValueSource(strings = {"   ", "\t", "\n"})
        @DisplayName("Debe rechazar customerCode nulo, vacío o en blanco")
        void shouldRejectBlankCustomerCode(String invalidCustomerCode) {
            IllegalArgumentException ex = assertThrows(
                    IllegalArgumentException.class,
                    () -> service.createAndSaveOrder(invalidCustomerCode, CustomerTier.STANDARD, List.of(mouseLine), null));

            assertTrue(ex.getMessage().toLowerCase().contains("customer"));
            verifyNoInteractions(orderRepository, discountGateway);
        }

        /*
         * ENUNCIADO:
         * Compruebe que una lista de líneas de pedido nula o vacía es rechazada con
         * `IllegalArgumentException` sin invocar al repositorio ni al gateway.
         */
        @ParameterizedTest(name = "lines={0} debe lanzar IllegalArgumentException")
        @NullAndEmptySource
        @DisplayName("Debe rechazar colecciones de líneas nulas o vacías")
        void shouldRejectNullOrEmptyOrderLines(List<OrderLine> invalidLines) {
            IllegalArgumentException ex = assertThrows(
                    IllegalArgumentException.class,
                    () -> service.createAndSaveOrder("CUST-04", CustomerTier.STANDARD, invalidLines, null));

            assertTrue(ex.getMessage().toLowerCase().contains("lines"));
            verifyNoInteractions(orderRepository, discountGateway);
        }
    }

    // =========================================================================
    // 3. TESTS PARAMETRIZADOS: RAMAS, RANGOS (VALORES FRONTERA) Y BUCLES
    // =========================================================================

    @Nested
    @DisplayName("3. Cobertura parametrizada de ramas, rangos frontera y bucles")
    class ParameterizedBranchesAndLoopsTests {

        /*
         * ENUNCIADO:
         * Verifique todas las ramas y valores frontera de `calculateBaseDiscountRate(tier, subtotal)`:
         * - `STANDARD`: 0% si subtotal < 100.00; 5% si 100.00 <= subtotal < 500.00; 10% si subtotal >= 500.00.
         * - `GOLD`: 5% si subtotal < 100.00; 10% si 100.00 <= subtotal < 500.00; 15% si subtotal >= 500.00.
         * - `PLATINUM`: 15% si subtotal < 500.00; 20% si subtotal >= 500.00.
         * Cubra los límites exactos: 0.00, 99.99, 100.00, 499.99 y 500.00.
         */
        @ParameterizedTest(name = "tier={0}, subtotal={1} -> descuento={2}")
        @CsvSource({
                "STANDARD,   0.00, 0.00",
                "STANDARD,  99.99, 0.00",
                "STANDARD, 100.00, 0.05",
                "STANDARD, 499.99, 0.05",
                "STANDARD, 500.00, 0.10",
                "GOLD,      99.99, 0.05",
                "GOLD,     100.00, 0.10",
                "GOLD,     499.99, 0.10",
                "GOLD,     500.00, 0.15",
                "PLATINUM, 499.99, 0.15",
                "PLATINUM, 500.00, 0.20"
        })
        @DisplayName("Debe devolver la tasa correcta en cada rama y frontera de rango")
        void shouldCalculateDiscountRateAcrossAllBranchesAndBoundaries(
                CustomerTier tier,
                BigDecimal subtotal,
                BigDecimal expectedRate) {

            BigDecimal actualRate = service.calculateBaseDiscountRate(tier, subtotal);
            assertEquals(expectedRate, actualRate);
        }

        /*
         * ENUNCIADO:
         * Verifique que `calculateBaseDiscountRate` rechaza cualquier subtotal negativo
         * (valores frontera negativos como -0.01, -1.00, -500.00) lanzando `IllegalArgumentException`.
         */
        @ParameterizedTest(name = "subtotal negativo {0} debe lanzar IllegalArgumentException")
        @ValueSource(strings = {"-0.01", "-1.00", "-500.00"})
        @DisplayName("Debe rechazar subtotales negativos")
        void shouldRejectNegativeSubtotals(String rawSubtotal) {
            BigDecimal negativeSubtotal = new BigDecimal(rawSubtotal);

            assertThrows(
                    IllegalArgumentException.class,
                    () -> service.calculateBaseDiscountRate(CustomerTier.STANDARD, negativeSubtotal));
        }

        /*
         * ENUNCIADO:
         * Verifique el bucle de cálculo de subtotal (`calculateSubtotal`) en todos los casos
         * estructurales de iteración:
         * - 0 iteraciones: colección nula o vacía -> devuelve 0.00.
         * - 1 iteración: un único elemento.
         * - N iteraciones: múltiples elementos acumulados.
         * - Rama interna del bucle: las líneas con cantidad 0 o nulas se omiten de forma segura.
         */
        @ParameterizedTest(name = "{0} -> subtotal esperado={2}")
        @MethodSource("provideSubtotalLoopScenarios")
        @DisplayName("Debe cubrir 0, 1 y N iteraciones del bucle incluyendo elementos omitidos")
        void shouldCoverZeroOneAndManyLoopIterations(
                String scenario,
                List<OrderLine> lines,
                BigDecimal expectedSubtotal) {

            BigDecimal actual = service.calculateSubtotal(lines);
            assertEquals(expectedSubtotal, actual, "Falló escenario: " + scenario);
        }

        static Stream<Arguments> provideSubtotalLoopScenarios() {
            return Stream.of(
                    Arguments.of("Colección nula (0 iteraciones)", null, new BigDecimal("0.00")),
                    Arguments.of("Colección vacía (0 iteraciones)", List.of(), new BigDecimal("0.00")),
                    Arguments.of(
                            "1 elemento (1 iteración)",
                            List.of(new OrderLine("SKU-1", new BigDecimal("19.95"), 2)),
                            new BigDecimal("39.90")),
                    Arguments.of(
                            "Múltiples elementos (N iteraciones)",
                            List.of(
                                    new OrderLine("SKU-1", new BigDecimal("10.00"), 3),
                                    new OrderLine("SKU-2", new BigDecimal("5.50"), 2),
                                    new OrderLine("SKU-3", new BigDecimal("9.00"), 1)),
                            new BigDecimal("50.00")),
                    Arguments.of(
                            "Línea con cantidad 0 omitida dentro del bucle",
                            List.of(
                                    new OrderLine("SKU-ZERO", new BigDecimal("99.00"), 0),
                                    new OrderLine("SKU-OK", new BigDecimal("12.50"), 2)),
                            new BigDecimal("25.00")));
        }

        /*
         * ENUNCIADO:
         * Compruebe que el descuento total combinado (tier + cupón) queda siempre acotado a un
         * máximo del 50% (rama de techo / clamping) para evitar totales negativos o gratuitos no
         * autorizados.
         */
        @Test
        @DisplayName("Debe limitar el descuento acumulado al máximo permitido del 50%")
        void shouldCapCombinedDiscountAtFiftyPercent() {
            when(discountGateway.findExtraDiscountRate("MEGA-40")).thenReturn(new BigDecimal("0.40"));
            when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

            // PLATINUM (>= 500 -> 20%) + MEGA-40 (40%) = 60% -> acotado a 50% -> 600 * 0.50 = 300.00
            List<OrderLine> bigCart = List.of(new OrderLine("SKU-SRV", new BigDecimal("600.00"), 1));
            Order saved = service.createAndSaveOrder("CUST-VIP", CustomerTier.PLATINUM, bigCart, "MEGA-40");

            assertEquals(new BigDecimal("300.00"), saved.finalTotal());
        }
    }

    // =========================================================================
    // 4. OPTIONAL (PRESENTE VS VACÍO) Y ACTUALIZACIONES CON MOCKITO
    // =========================================================================

    @Nested
    @DisplayName("4. Manejo de Optional y verificación fina de interacciones")
    class OptionalHandlingTests {

        /*
         * ENUNCIADO:
         * Compruebe las dos ramas de `findBestOrderTotalForCustomer(customerCode)`:
         * - Si el repositorio devuelve `Optional.of(order)`, retorna `Optional.of(order.finalTotal())`.
         * - Si el repositorio devuelve `Optional.empty()`, retorna `Optional.empty()`.
         */
        @Test
        @DisplayName("Debe devolver Optional con el importe cuando el cliente tiene mejor pedido")
        void shouldReturnPresentOptionalWhenOrderExists() {
            Order topOrder = new Order(
                    7L, "CUST-07", CustomerTier.GOLD,
                    new BigDecimal("300.00"), new BigDecimal("270.00"), true);
            when(orderRepository.findTopByCustomerCodeOrderByFinalTotalDesc(eq("CUST-07")))
                    .thenReturn(Optional.of(topOrder));

            Optional<BigDecimal> bestTotal = service.findBestOrderTotalForCustomer("CUST-07");

            assertAll(
                    () -> assertTrue(bestTotal.isPresent()),
                    () -> assertEquals(new BigDecimal("270.00"), bestTotal.orElseThrow()));
            verify(orderRepository).findTopByCustomerCodeOrderByFinalTotalDesc("CUST-07");
        }

        @Test
        @DisplayName("Debe devolver Optional.empty() cuando el cliente no tiene pedidos")
        void shouldReturnEmptyOptionalWhenCustomerHasNoOrders() {
            when(orderRepository.findTopByCustomerCodeOrderByFinalTotalDesc("CUST-NEW"))
                    .thenReturn(Optional.empty());

            Optional<BigDecimal> bestTotal = service.findBestOrderTotalForCustomer("CUST-NEW");

            assertTrue(bestTotal.isEmpty());
            verify(orderRepository).findTopByCustomerCodeOrderByFinalTotalDesc("CUST-NEW");
        }
    }

    // =========================================================================
    // CLASES DE SOPORTE (SUT AUTÓNOMO PARA COMPILACIÓN INMEDIATA)
    // En el examen NO copies esta sección: usa tus entidades, repos y servicios reales.
    // =========================================================================

    enum CustomerTier {
        STANDARD, GOLD, PLATINUM
    }

    record OrderLine(String sku, BigDecimal unitPrice, int quantity) {
        OrderLine {
            Objects.requireNonNull(sku, "sku must not be null");
            Objects.requireNonNull(unitPrice, "unitPrice must not be null");
            if (unitPrice.compareTo(BigDecimal.ZERO) < 0) {
                throw new IllegalArgumentException("unitPrice must be >= 0");
            }
            if (quantity < 0) {
                throw new IllegalArgumentException("quantity must be >= 0");
            }
        }
    }

    record Order(
            Long id,
            String customerCode,
            CustomerTier tier,
            BigDecimal subtotal,
            BigDecimal finalTotal,
            boolean confirmed) {
    }

    static class OrderNotFoundException extends RuntimeException {
        OrderNotFoundException(Long id) {
            super("Order not found with id: " + id);
        }
    }

    interface OrderRepository {
        Order save(Order order);
        Optional<Order> findById(Long id);
        Optional<Order> findTopByCustomerCodeOrderByFinalTotalDesc(String customerCode);
    }

    interface DiscountGateway {
        BigDecimal findExtraDiscountRate(String couponCode);
    }

    static class OrderPricingService {

        private static final BigDecimal THRESHOLD_MID = new BigDecimal("100.00");
        private static final BigDecimal THRESHOLD_HIGH = new BigDecimal("500.00");
        private static final BigDecimal MAX_DISCOUNT_RATE = new BigDecimal("0.50");

        private final OrderRepository orderRepository;
        private final DiscountGateway discountGateway;

        OrderPricingService(OrderRepository orderRepository, DiscountGateway discountGateway) {
            this.orderRepository = orderRepository;
            this.discountGateway = discountGateway;
        }

        Order createAndSaveOrder(
                String customerCode,
                CustomerTier tier,
                List<OrderLine> lines,
                String couponCode) {

            if (customerCode == null || customerCode.isBlank()) {
                throw new IllegalArgumentException("Customer code must not be blank");
            }
            if (lines == null || lines.isEmpty()) {
                throw new IllegalArgumentException("Order lines must not be null or empty");
            }
            Objects.requireNonNull(tier, "tier must not be null");

            BigDecimal subtotal = calculateSubtotal(lines);
            BigDecimal baseRate = calculateBaseDiscountRate(tier, subtotal);
            BigDecimal extraRate = BigDecimal.ZERO;

            if (couponCode != null && !couponCode.isBlank()) {
                extraRate = discountGateway.findExtraDiscountRate(couponCode);
            }

            BigDecimal effectiveRate = baseRate.add(extraRate);
            if (effectiveRate.compareTo(MAX_DISCOUNT_RATE) > 0) {
                effectiveRate = MAX_DISCOUNT_RATE;
            }

            BigDecimal multiplier = BigDecimal.ONE.subtract(effectiveRate);
            BigDecimal finalTotal = subtotal.multiply(multiplier).setScale(2, RoundingMode.HALF_UP);

            Order draft = new Order(null, customerCode.trim(), tier, subtotal, finalTotal, false);
            return orderRepository.save(draft);
        }

        BigDecimal calculateSubtotal(List<OrderLine> lines) {
            if (lines == null || lines.isEmpty()) {
                return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            }
            BigDecimal sum = BigDecimal.ZERO;
            for (OrderLine line : lines) {
                if (line == null || line.quantity() == 0) {
                    continue;
                }
                sum = sum.add(line.unitPrice().multiply(BigDecimal.valueOf(line.quantity())));
            }
            return sum.setScale(2, RoundingMode.HALF_UP);
        }

        BigDecimal calculateBaseDiscountRate(CustomerTier tier, BigDecimal subtotal) {
            Objects.requireNonNull(tier, "tier must not be null");
            if (subtotal == null || subtotal.compareTo(BigDecimal.ZERO) < 0) {
                throw new IllegalArgumentException("Subtotal must be >= 0");
            }
            return switch (tier) {
                case STANDARD -> {
                    if (subtotal.compareTo(THRESHOLD_HIGH) >= 0) {
                        yield new BigDecimal("0.10");
                    } else if (subtotal.compareTo(THRESHOLD_MID) >= 0) {
                        yield new BigDecimal("0.05");
                    }
                    yield new BigDecimal("0.00");
                }
                case GOLD -> {
                    if (subtotal.compareTo(THRESHOLD_HIGH) >= 0) {
                        yield new BigDecimal("0.15");
                    } else if (subtotal.compareTo(THRESHOLD_MID) >= 0) {
                        yield new BigDecimal("0.10");
                    }
                    yield new BigDecimal("0.05");
                }
                case PLATINUM -> subtotal.compareTo(THRESHOLD_HIGH) >= 0
                        ? new BigDecimal("0.20")
                        : new BigDecimal("0.15");
            };
        }

        Order getOrderOrThrow(Long id) {
            return orderRepository.findById(id)
                    .orElseThrow(() -> new OrderNotFoundException(id));
        }

        Optional<BigDecimal> findBestOrderTotalForCustomer(String customerCode) {
            return orderRepository.findTopByCustomerCodeOrderByFinalTotalDesc(customerCode)
                    .map(Order::finalTotal);
        }
    }
}
